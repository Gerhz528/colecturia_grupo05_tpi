# Confirmación de pagos mediante Mensajería

## Alcance

Se integra el contrato del grupo 7: `POST /api/v1/integracion/notificaciones`, autenticado con `X-API-Key`. Funciona en el modo local sin inicio de sesión y conserva las configuraciones OIDC/campus del equipo.

Cada cobro nuevo guarda una notificación en la misma transacción. El aviso conserva su destinatario, origen, asunto, cuerpo y clave `colecturia-cobro-<UUID-del-cobro>`. Un reintento del registro del cobro recupera su comprobante y no crea otro aviso.

El destinatario se obtiene de `usuario.email`, mediante `usuario.persona_id = cobro.persona_id`. Debe existir exactamente un usuario activo relacionado con el titular y su correo debe ser utilizable. Un correo técnico terminado en `.invalid`, un vínculo ausente o varios usuarios activos producen un aviso `BLOQUEADA` sin impedir el pago. No se toma el correo del cajero ni un destinatario enviado desde el navegador.

El cuerpo confirma el registro del pago con identificador, fecha, importe y medio de pago. No incorpora enlaces locales ni afirma que el pago conserve su validez después de una eventual anulación.

## Actualizar PostgreSQL antes de reiniciar

1. Detén el backend con `Ctrl+C`.
2. En pgAdmin selecciona `colecturia_db` y abre **Query Tool**.
3. Abre `backend/src/main/resources/db/migrations/20261211_04_notificaciones.sql` con el botón de abrir archivo.
4. Ejecuta el archivo completo con **F5**. El resultado debe mostrar las 19 columnas de `notificacion`.
5. Reinicia el backend normalmente. El comando habitual `run-local.ps1` no habilita notificaciones salvo que su entorno las habilite expresamente.

La migración puede repetirse. Conserva `persona_id`, `tipo`, `mensaje` y `enviada_en` de registros existentes y los clasifica como `HISTORICA`. No genera avisos de pagos anteriores. Retira el valor automático de `enviada_en`: los avisos nuevos la mantienen nula hasta recibir una aceptación válida. No modifica importes, obligaciones ni comprobantes. Si una ejecución falla dentro de la transacción, ejecuta `ROLLBACK;` antes de corregir y repetir.

Una instalación nueva obtiene la estructura completa desde `schema.sql`. La creación inicial no sustituye la migración sobre tablas existentes.

## Configuración

| Variable de entorno | Uso |
| --- | --- |
| `NOTIFICACIONES_HABILITADAS` | `false` por defecto; `true` activa el procesamiento real. |
| `NOTIFICACIONES_URL` | URL HTTPS completa del endpoint. Para el servidor informado: `https://10.77.7.70:9443/api/v1/integracion/notificaciones`. |
| `NOTIFICACIONES_API_KEY` | Clave autorizada para Colecturía; solo en el entorno local del proceso. |
| `NOTIFICACIONES_CA_PEM` | Ruta absoluta al certificado público o cadena PEM suministrada por Mensajería. Si se omite, se utiliza la confianza normal de Java. |
| `NOTIFICACIONES_ORIGEN` | `Colecturia` por defecto; debe coincidir con el valor acordado con Mensajería antes de crear los avisos. |
| `NOTIFICACIONES_DESTINATARIO_PERMITIDO` | Si contiene un correo, solo se procesan los avisos de ese destinatario, ignorando mayúsculas. Los demás siguen pendientes sin consumir intentos. Vacío permite todos los destinatarios resueltos. |

El certificado se carga en la confianza del cliente HTTP de esta integración; no se instala globalmente ni cambia la confianza de OIDC. Se mantienen las validaciones de cadena y nombre/IP del servidor. No se siguen redirecciones con la clave API.

Opciones de Spring: `colecturia.notificaciones.timeout-conexion` (3s), `timeout-solicitud` (8s), `max-intentos` (5), `lote` (10), `intervalo-ms` (15000), `reintento-inicial` (30s) y `reintento-maximo` (30m). Se rechazan configuraciones inválidas. La habilitación requiere HTTPS y una clave no vacía; no hace falta proporcionar esos datos para iniciar con el envío desactivado.

La API key no se almacena en la base, el repositorio, los mensajes ni los logs. Los certificados públicos pueden compartirse; las claves privadas y claves API deben permanecer fuera del repositorio.

## Comando para la prueba coordinada

Primero aplica la migración, verifica la relación del titular y coordina el envío con el grupo 7. Desde la raíz del proyecto, con `server.crt` en esa carpeta y el backend anterior detenido:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
powershell.exe -NoProfile -ExecutionPolicy Bypass -File '.\backend\run-local-notificaciones.ps1' -DestinatarioPrueba 'ce24001@ues.edu.sv'
```

El script solicita la clave API de forma oculta y después la contraseña de PostgreSQL mediante el lanzador habitual. No utiliza argumentos de línea de comandos para secretos ni los guarda en archivos. Restaura el entorno al terminar. Admite `-CaPem`, `-MensajeriaUrl`, `-Origen`, `-DatabaseUser` y `-DatabaseUrl` cuando corresponda.

Este comando procesa los avisos pendientes del correo indicado, incluidos los creados mientras el envío estaba desactivado. No cambia el destinatario de otros titulares ni vincula automáticamente cuentas. Para una operación general posterior puede utilizarse la configuración por variables de entorno con el destinatario permitido vacío.

Antes de la prueba, comprueba en pgAdmin la cuenta local, sin escribir datos:

```sql
SELECT u.id, u.username, u.email, u.activo AS usuario_activo,
       u.persona_id, p.carnet, p.nombre, p.activo AS titular_activo
FROM usuario u
LEFT JOIN persona p ON p.id = u.persona_id
WHERE lower(u.email) = lower('ce24001@ues.edu.sv');
```

Si no existe ese usuario o no está vinculado al titular correcto, debe acordarse y registrar ese vínculo con datos reales del equipo antes de cobrar. El correo también debe identificar un usuario activo en Mensajería. No se crean usuarios ni se reasignan titulares desde el adaptador.

Recorrido: seleccionar operador, abrir caja, consultar el carnet vinculado, registrar el pago, revisar `notificacion` y pedir al responsable del buzón que confirme la llegada. Reintentar el mismo cobro con la misma clave no debe crear otro aviso.

```sql
SELECT n.id, n.cobro_id, p.carnet, n.destinatario, n.estado,
       n.intentos, n.ultimo_http, n.id_mensaje, n.ultimo_error,
       n.creada_en, n.proximo_intento_en, n.enviada_en
FROM notificacion n
LEFT JOIN persona p ON p.id = n.persona_id
ORDER BY n.creada_en DESC;
```

## Estados y recuperación

| Estado | Significado |
| --- | --- |
| `HISTORICA` | Registro anterior, excluido del procesamiento. |
| `PENDIENTE` | Aviso nuevo preparado para enviar cuando se habilite el servicio. |
| `EN_PROCESO` | Reservado temporalmente por una instancia. |
| `REINTENTO` | Error temporal; espera su siguiente intento. |
| `ACEPTADA` | Mensajería confirmó el registro mediante 201 o 200 con deduplicación. No confirma entrega al buzón. |
| `BLOQUEADA` | Requiere corregir destinatario, credenciales, TLS, formato o conflicto. |
| `AGOTADA` | Se alcanzó el límite sin confirmación. Puede haber sido aceptada remotamente si se perdió la respuesta. |
| `CANCELADA` | El cobro ya estaba anulado al revisar el aviso antes de reservarlo. |

Las reservas se confirman en una transacción breve antes del HTTP. `FOR UPDATE SKIP LOCKED` permite varias instancias, una reserva con vencimiento recupera trabajo interrumpido y un identificador de reserva evita que un intento antiguo sobrescriba al nuevo. No se mantiene una transacción de cobro abierta esperando a Mensajería.

503, otros 5xx, 408, 429, desconexiones y tiempos agotados generan reintentos con espera exponencial limitada. 401/403, 409, 415, 422 y otros errores permanentes bloquean el aviso. Una respuesta exitosa malformada se trata como resultado no confirmado y se reintenta con la misma clave y contenido. TLS rechazado requiere corregir la configuración, manteniendo la verificación del certificado.

Después de corregir la causa de un aviso que ya tuvo intentos, conserva sus cinco campos del contrato y su clave: cambiar el contenido puede provocar 409. Para solicitar su reintento, con el envío desactivado y tras revisar un registro específico:

```sql
-- Sustituye el UUID por el aviso revisado. No genera una clave nueva.
UPDATE notificacion
SET estado = 'REINTENTO', intentos = 0,
    proximo_intento_en = clock_timestamp(), ultimo_error = NULL
WHERE id = 'UUID-DEL-AVISO-REVISADO'
  AND estado IN ('BLOQUEADA', 'AGOTADA')
  AND destinatario IS NOT NULL
  AND ultimo_error NOT IN ('TITULAR_SIN_USUARIO_ACTIVO',
                          'TITULAR_CON_VARIOS_USUARIOS_ACTIVOS', 'CORREO_NO_UTILIZABLE');
```

Los avisos bloqueados al resolver el destinatario requieren corregir el vínculo y preparar el destinatario del aviso con revisión explícita; no se reactiva un correo técnico o ambiguo automáticamente. El grupo 7 debe confirmar el alcance y duración de su deduplicación antes de reactivar avisos fuera de la ventana garantizada.

## Verificación automática

`test-caja-isolated.ps1 -Port 56133` comprueba cobros, caja, comprobantes y notificaciones en un PostgreSQL temporal. Fuerza el envío automático a desactivado, restaura el entorno y detiene el cluster al terminar. Las pruebas del adaptador usan únicamente servidores HTTP de `127.0.0.1` con claves sintéticas: no llaman al grupo 7.

Se comprueban persistencia y rollback conjunto, reintento del cobro sin duplicar avisos, destinatario distinto del cajero, vínculos ausentes o ambiguos, respuestas del contrato, espera entre intentos, recuperación de reservas, concurrencia, agotamiento, anulación anterior al envío y conservación de avisos históricos. La migración se ejecuta dos veces para comprobar su repetibilidad. La llegada al buzón debe validarse aparte con el equipo 7.
