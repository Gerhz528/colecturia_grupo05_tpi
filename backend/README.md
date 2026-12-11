# Backend: ejecución local

## Notificaciones de pagos con Mensajería (grupo 7)

El backend guarda un aviso junto a cada cobro nuevo y procesa sus envíos después de confirmar la transacción. El envío está desactivado por defecto. Antes de reiniciar una base existente, aplica [20261211_05_notificaciones.sql](src/main/resources/db/migrations/20261211_05_notificaciones.sql) con el backend detenido. No se agregan tablas: se amplía `notificacion`, conservando los avisos anteriores como históricos.

La configuración, el comando con entrada oculta de la clave API, el destinatario de prueba y las consultas de seguimiento se describen en [NOTIFICACIONES.md](NOTIFICACIONES.md). La aceptación por Mensajería y la llegada al buzón son verificaciones distintas.

## Integración del navegador sin inicio de sesión

El comando habitual `run-local.ps1` selecciona explícitamente `dev-local`, también si la terminal conservaba otro perfil. La selección se restaura al finalizar el script. Para ejecutar OIDC posteriormente, utiliza `-ApplicationProfile oidc` y la configuración real de Gerson.

En `dev-local`, el backend escucha en `127.0.0.1:8081`. El frontend de Vite usa `http://localhost:5173` y envía `/api` al puerto 8081. Los operadores de caja se seleccionan explícitamente entre los usuarios activos existentes con rol `COLECTOR` o `COLECTOR_GENERAL`:

| Método y ruta | Uso |
| --- | --- |
| `GET /api/v1/local/operadores` | Lista los operadores disponibles; existe solo con `dev-local` y sin `oidc`. |
| `GET /api/v1/estado-cuenta?carnet=...` | Busca al titular por código institucional, ignorando mayúsculas. Requiere operador local o colector autenticado. |
| `GET /api/v1/cobros?carnet=...&pagina=0&tamanio=20` | Historial de comprobantes. El carnet es opcional para colectores; el tamaño máximo es 50. |

El navegador envía `X-Operador-Local: <usuario.id>` para las operaciones de desarrollo. El servidor comprueba que ese usuario exista, esté activo y tenga un rol de caja; utiliza ese id para la propiedad del turno, la idempotencia y la auditoría. No genera JWT ni toma roles del navegador. El adaptador local se excluye cuando está activo `oidc`; ese encabezado no autentica solicitudes OIDC.

El listado devuelve `{items, pagina, tamanio, totalElementos, totalPaginas}`. Los miembros autenticados quedan limitados a sus propios comprobantes y no pueden consultar el catálogo de titulares por carnet. Estado de cuenta y solvencia por UUID comprueban también la propiedad de la persona para miembros. Las personas o comprobantes inexistentes devuelven 404 con el error estructurado; esto actualiza el antiguo 400 genérico de solvencia.

Las consultas de cuenta, solvencia y operador comparten ahora los errores `{error_code, message, path, timestamp, details}` de cobros. Las consultas no crean personas, obligaciones ni usuarios. La integración no modifica la estructura de la base.

El QR del PDF local apunta por defecto a `http://localhost:5173/verificar-qr/{UUID}`. `QR_PUBLIC_BASE_URL` conserva prioridad para un dominio acordado con el equipo.

El recorrido manual del navegador está descrito en [frontend/README.md](../frontend/README.md). Para la validación automática se añaden pruebas HTTP con el perfil local, verificando selección de operadores, propiedad del turno, persistencia, idempotencia, PDF/QR y cierre. La validación manual contra la base de trabajo debe realizarse aparte; no se considera completada solo por aprobar esas pruebas automáticas.

## Consulta del catálogo de aranceles y tarifas

El catálogo es de lectura. Reutiliza el operador existente del modo `dev-local` mediante `X-Operador-Local`; con OIDC utiliza el JWT y los roles locales existentes. Se requiere `COLECTOR` o `COLECTOR_GENERAL` activo, y no se necesita tener una caja abierta.

| Método y ruta | Parámetros |
| --- | --- |
| `GET /api/v1/catalogo/aranceles` | `busqueda` (nombre, hasta 100 caracteres), `estado` (`TODOS`, `ACTIVOS`, `INACTIVOS`), `pagina` y `tamanio`. |
| `GET /api/v1/catalogo/aranceles/{arancelId}/tarifas` | `fecha` opcional en formato `YYYY-MM-DD`, `pagina` y `tamanio`. |

Las páginas comienzan en 0, el tamaño predeterminado es 20 y el máximo es 50. La búsqueda ignora mayúsculas y trata `%` y `_` como texto literal. La lista de aranceles devuelve `{items, pagina, tamanio, totalElementos, totalPaginas}`; cada elemento contiene `arancelId`, `nombre`, `descripcion` y `activo`.

La consulta de tarifas añade `arancel` y `fechaConsulta`. Cada tarifa contiene `tarifaId`, `calidad`, `monto`, `vigenteDesde`, `vigenteHasta` y `vigencia`. Si no se envía fecha, se utiliza el día actual en `America/El_Salvador`. Las fechas inicial y final son inclusivas; una fecha final nula significa que no hay límite final. Se distingue `VIGENTE`, `FUTURA`, `VENCIDA` e `INCONSISTENTE` (fechas ausentes o rango invertido). Esta evaluación es por fechas: no convierte en activo al arancel ni calcula importes nuevos para obligaciones existentes.

Un arancel sin tarifas devuelve 200 con una lista vacía. Un arancel inexistente devuelve 404 y los filtros o identificadores inválidos, 400, con el error estructurado de la API. Las respuestas usan `Cache-Control: no-store`. Estas consultas no crean registros ni actualizan importes y no cambian la estructura de la base.

## Requisitos

- JDK 21 y `JAVA_HOME` apuntando a su carpeta de instalación.
- PostgreSQL activo en `localhost:5432`.
- Base de datos `colecturia_db` creada en pgAdmin.
- PowerShell en Windows. El repositorio incluye Maven Wrapper, que prepara Maven en la primera ejecución.

## Arrancar desde la raíz del proyecto

```powershell
.\backend\run-local.ps1
```

Si Windows indica que el script no está firmado, puedes ejecutarlo con una excepción de política para ese proceso:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File ".\backend\run-local.ps1"
```

Introduce tu contraseña local de PostgreSQL cuando la terminal la solicite. La entrada está oculta. El script usa el usuario `postgres` y entrega las credenciales al proceso mediante variables de entorno; no escribe la contraseña en archivos. Al finalizar, restaura los valores anteriores del entorno de la terminal.

Si tu usuario es diferente:

```powershell
.\backend\run-local.ps1 -DatabaseUser mi_usuario
```

El servidor utiliza el puerto **8081**. Espera el mensaje `Started BackendApplication` y mantén abierta la terminal. Para detenerlo, pulsa `Ctrl+C`.

En pgAdmin, actualiza `colecturia_db → Schemas → public → Tables`. Spring ejecuta `src/main/resources/db/schema.sql` al arrancar y crea las 14 tablas que falten, incluida `solicitud_cobro`. La carga de `data.sql` sigue desactivada. El script de creación no actualiza por sí solo las columnas de tablas existentes: aplica las migraciones indicadas abajo antes de arrancar una instalación anterior.

## Actualizar una base creada antes de los avances de Melissa

1. Detén el backend con `Ctrl+C`.
2. En pgAdmin, selecciona `colecturia_db` y abre **Query Tool**.
3. Abre el archivo [20261208_01_columnas_mel.sql](src/main/resources/db/migrations/20261208_01_columnas_mel.sql) desde el botón de abrir archivo, o pega su contenido completo en el editor.
4. Ejecuta todo el script con **F5**. Si tienes un fragmento seleccionado, deselecciónalo para ejecutar el archivo completo.
5. Comprueba que finalice sin errores y muestre **7 filas** en la consulta de verificación.
6. Actualiza las tablas en pgAdmin y vuelve a arrancar el backend.

La actualización agrega siete columnas y las tres relaciones con personas, tarifas y ciclos. Conserva los registros existentes y puede volver a ejecutarse. Los enlaces históricos nuevos quedan sin asignar (`NULL`); no se inventan tarifas ni ciclos para cargos previos. El valor inicial de la nueva columna `unidades` es 1.

El archivo se ejecuta manualmente y no está añadido al arranque automático. Si aparece un error durante la transacción, ejecuta `ROLLBACK;` en Query Tool antes de corregirlo y volver a ejecutar todo el archivo. Si indica que no pudo obtener un bloqueo, confirma que el backend esté detenido y vuelve a intentarlo.

El script inicial `schema.sql` crea `persona` antes de `usuario` para respetar la relación entre ambas tablas en bases nuevas. Referencia: [ALTER TABLE en PostgreSQL 16](https://www.postgresql.org/docs/16/sql-altertable.html).

Se conserva la seguridad predeterminada de la base original. En `http://localhost:8081` puede aparecer el formulario de Spring Security y su contraseña temporal se muestra al arrancar. El inicio de sesión con Keycloak se mantiene a cargo del compañero que lo configuró; se reutiliza su configuración existente.

## Ejecutar desde el IDE u otra terminal

Configura las siguientes variables de entorno en el proceso que arranca la aplicación:

| Variable | Valor predeterminado o uso |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/colecturia_db` |
| `DB_USERNAME` | `postgres` |
| `DB_PASSWORD` | Tu contraseña local; sin valor predeterminado guardado. |

También se pueden usar las variables estándar `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD`, que tienen prioridad sobre las propiedades del archivo. El script `run-local.ps1` utiliza estas últimas.

## Comprobar compilación sin arrancar el servidor

Desde la carpeta `backend`:

```powershell
.\mvnw.cmd -DskipTests compile
```

Esta comprobación compila el código; no valida la conexión con PostgreSQL.

La prueba `contextLoads` original requiere una conexión de base de datos configurada.

## Actualizar una base existente para el bloque 2

1. Detén el backend con `Ctrl+C`.
2. En Query Tool de pgAdmin sobre **colecturia_db**, ejecuta completo [20261208_02_caja_idempotencia.sql](src/main/resources/db/migrations/20261208_02_caja_idempotencia.sql). La migración anterior de Melissa debe haberse aplicado primero.
3. Verifica las **dos columnas** de `turno_caja` y los nombres `solicitud_cobro` y `uq_turno_caja_abierto` en los resultados.
4. Reinicia el backend. Comparte este mismo script con el equipo para actualizar sus bases locales.

La migración crea una tabla de idempotencia y agrega `efectivo_contado NUMERIC(14,2)` y `observacion_cierre VARCHAR(1000)` al turno. Reutiliza `evento_auditoria` y conserva los registros existentes. Los cierres históricos mantienen esos campos en `NULL`; no se inventa efectivo contado. Puede ejecutarse nuevamente. Si falla, ejecuta `ROLLBACK;` antes de reintentar. Si detecta varios turnos abiertos para la misma caja, revisa esos registros con el equipo antes de continuar; el script no los cierra ni elimina.

El índice nuevo permite un solo turno abierto por caja, incluso entre fechas distintas y con diferencias de mayúsculas o espacios. Se conserva la regla existente `UNIQUE(caja, fecha)`: una caja tiene un turno por día y no se vuelve a abrir ese día después de cerrarlo.

## API de caja y cobros del bloque 2

Estas operaciones usan **el JWT validado por la configuración OIDC del compañero**, sin cambiar su login. Activa el perfil `oidc` con sus variables `OIDC_ISSUER_URI` y `OIDC_AUDIENCE` ya acordadas con él. El usuario local debe tener `usuario.id` igual al `sub` del JWT, estar activo y tener el rol local `COLECTOR` o `COLECTOR_GENERAL`, conforme al servicio de roles existente. No se usan identidades enviadas en el cuerpo ni tokens inventados. El login local de Spring sin OIDC no proporciona la identidad necesaria para operar caja.

Ambos roles operan sus propios turnos. El usuario se obtiene del token. Los errores de caja y cobros conservan el formato `{error_code, message, path, timestamp, details}`; los demás controladores mantienen su manejo original.

| Método y ruta | Uso |
| --- | --- |
| `POST /api/v1/turnos-caja` | Abre un turno para el usuario autenticado. Devuelve 201 y `Location`. |
| `GET /api/v1/turnos-caja/actual?caja=CAJA-01` | Consulta el turno abierto propio de esa caja. |
| `GET /api/v1/turnos-caja/{turnoId}` | Consulta el turno propio y sus totales por medio de pago. |
| `POST /api/v1/turnos-caja/{turnoId}/cierre` | Guarda el arqueo físico y cierra el turno. |
| `POST /api/v1/cobros` | Registra un cobro propio con `Idempotency-Key` obligatorio. |

Apertura:

```json
{"caja":"CAJA-01"}
```

Cierre:

```json
{"efectivoContado":13.50,"observacion":""}
```

El resumen incluye `totalEfectivo`, `totalCheque`, `totalTarjeta`, `totalCobrado`, `efectivoContado` y `diferenciaEfectivo`. La diferencia es **efectivo contado menos cobros en efectivo**; cheque y tarjeta se reportan aparte. Una diferencia distinta de cero exige observación. El conteo admite cero, hasta dos decimales y ningún valor negativo. Este bloque no administra fondos iniciales, retiros ni devoluciones. Los turnos cerrados rechazan nuevos cobros y un segundo cierre con 409.

### Contrato de idempotencia para el frontend

Envía `Authorization: Bearer <access_token>` y `Idempotency-Key: <UUID>` al registrar un cobro. El cuerpo conserva `personaId`, `turnoCajaId`, `medioPago`, `referenciaPago`, `obligacionesIds` e `importe` del bloque 1. La clave va en el encabezado; se retiró el antiguo campo sin uso `idempotencyKey` del DTO.

- Genera una clave nueva al confirmar **una operación de pago** y conserva esa clave y el cuerpo para sus reintentos, incluso si se pierde la conexión.
- Primer registro: **201**, `Idempotency-Replayed: false`, `Location` y comprobante.
- Mismo usuario, clave y datos: **200**, `Idempotency-Replayed: true`, mismo `Location` y comprobante original, incluso después de cerrar el turno.
- Misma clave con otros datos: **409**. Una clave diferente para obligaciones ya pagadas también devuelve 409.
- El orden de las obligaciones, espacios externos de la referencia y la escala numérica (`13.5` / `13.50`) no cambian la operación.
- Cada clave pertenece al usuario autenticado. La tabla conserva una huella SHA-256, el vínculo al cobro y una copia JSON del comprobante para responder igual aunque después cambie el nombre de la persona.

La reserva, el cobro, los detalles, las obligaciones y la auditoría se confirman juntos. Una falla revierte todo y permite reintentar la misma clave. Las reservas pendientes no se confirman por separado. No se aplica caducidad automática a las claves en este bloque.

Los cobros y el cierre bloquean el mismo turno hasta finalizar la transacción; las obligaciones se bloquean en orden de UUID. Dos turnos que intenten cobrar una misma obligación no generan dos pagos. El índice `uq_detalle_activo` permanece como protección adicional. La auditoría registra `APERTURA_CAJA`, `CIERRE_CAJA` y `REGISTRO_COBRO` con el usuario que ejecutó la operación.

## Pruebas del bloque 2

Desde la raíz del repositorio:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File ".\backend\test-caja-isolated.ps1"
```

Requiere PostgreSQL 16 instalado y `JAVA_HOME` válido. El script crea **otro cluster local desechable** bajo `backend/target/pg-bloque2-<UUID>`, escuchando solo en `127.0.0.1:55433`. Si el puerto está ocupado, usa `-Port 55434`. No solicita la contraseña ni se conecta al servidor de trabajo en 5432. La autenticación `trust` se limita a ese cluster de pruebas con datos sintéticos. Al terminar lo detiene y conserva sus archivos de diagnóstico bajo `target/`, ignorado por Git.

Ejecuta las pruebas unitarias/MVC, las cinco pruebas con rollback del bloque 1 y las pruebas de caja con transacciones concurrentes reales. Estas últimas verifican antes la ruta física del cluster aislado y quedan desactivadas en ejecuciones normales. Comprueban idempotencia simultánea, conflicto entre turnos, cierre frente a cobro, arqueo, roles locales, propiedad del turno y rollback ante un fallo real de inserción en auditoría. También se ejecuta dos veces la migración para comprobar que pueda repetirse.

Para repetir las cinco pruebas con rollback sobre tu base de trabajo, **aplica primero las migraciones de los bloques 2 y 3** y ejecuta `test-postgres.ps1` como antes. Esas cinco pruebas no incluyen las pruebas concurrentes que confirman transacciones.

El parámetro opcional `-InitialSchema <archivo.sql>` permite iniciar el cluster desechable con un esquema anterior y después aplicar las migraciones. Se verificó este recorrido con el esquema del bloque 1 y un cierre histórico sintético: se conservaron su fecha y estado, con los campos nuevos en `NULL`. También se verificó que la migración rechace turnos abiertos duplicados y revierta sus cambios parciales. La validación original del bloque 2 finalizó con **100 pruebas, cero fallos y cero errores**. La ejecución actual incluye además las pruebas del bloque 3. Las pruebas usan identidades sintéticas para ejercitar los roles locales; la prueba de extremo a extremo con el proveedor OIDC real requiere la configuración del compañero.

## Bloque 3: comprobantes PDF y verificación QR

### Migración de una base existente

Detén el backend y ejecuta completo [20261209_03_comprobantes.sql](src/main/resources/db/migrations/20261209_03_comprobantes.sql) en Query Tool de pgAdmin sobre `colecturia_db`. Deben estar aplicadas las migraciones anteriores. La verificación debe mostrar una fila: `cobro.anulado`, tipo `timestamp without time zone`, nullable `YES`. Luego reinicia el backend.

La migración agrega únicamente la fecha opcional `anulado`; no anula pagos ni cambia sus importes. Los pagos anteriores quedan con `NULL`. Puede repetirse. Si falla una transacción, ejecuta `ROLLBACK;` antes de volver a ejecutarla. Las instalaciones nuevas ya incluyen esa columna en `schema.sql`.

### Consulta y descarga privadas

| Método y ruta | Respuesta |
| --- | --- |
| `GET /api/v1/cobros/{cobroId}` | JSON con los campos anteriores y `estado`, `anulado`, `urlVerificacion`. |
| `GET /api/v1/cobros/{cobroId}/pdf` | PDF adjunto `comprobante-{UUID}.pdf`, listo para imprimir y con QR legible. |

Ambas operaciones requieren un JWT válido del proveedor existente y un usuario local activo. `COLECTOR` y `COLECTOR_GENERAL` pueden consultar comprobantes; `MIEMBRO` solo los asociados a su `usuario.persona_id`. Un miembro sin esa vinculación recibe 403. No se usa el carnet enviado por el navegador para autorizarlo. El vínculo `usuario.id = JWT sub` sigue siendo el del servicio de roles del compañero.

Las respuestas privadas indican `Cache-Control: no-store`. La descarga usa `Content-Type: application/pdf` y `Content-Disposition: attachment`; los errores conservan JSON y su código HTTP aunque el cliente solicite PDF. Los comprobantes anulados pueden consultarse privadamente por sus usuarios autorizados, pero su descarga como pago válido se rechaza con 409. Este bloque **no implementa el proceso de anulación**: solo reconoce la fecha y evita presentar como válido un cobro ya anulado.

El PDF contiene identificador, fecha, titular, código institucional, conceptos, medio de pago, total y QR. Las reimpresiones conservan el mismo identificador y QR; el archivo binario puede variar en metadatos internos. Para cobros del bloque 2, la consulta y el PDF usan la copia de `solicitud_cobro.respuesta`, conservando nombre, conceptos e importes aunque después cambien los catálogos. Los pagos históricos sin esa copia usan los importes y detalles persistidos; no se reconstruyen nombres históricos que nunca se guardaron.

### Verificación pública

`GET /api/v1/public/qr/{qrUuid}` acepta consultas sin token. Es la única excepción GET nueva en `SeguridadOidcConfig`; se conservan el login, la validación JWT y la protección del resto de rutas. Requiere ejecutar la aplicación con el perfil `oidc`, como el resto del flujo real.

Un QR vigente devuelve 200 con `cobro_id`, `qr`, `estado: VALIDO`, `titular_codigo`, `emitido`, `medio`, `importe` y `detalles` (concepto y monto). Los identificadores reales son UUID, aunque las vistas de demostración usen números. No se publica el nombre ni el correo de la persona.

Un QR anulado devuelve 200 y **exactamente tres campos**:

```json
{"qr":"20000000-0000-4000-8000-000000000003","estado":"ANULADO","anulado":"2026-12-09T10:30-06:00"}
```

No se publican titular, importe, conceptos ni motivo de anulación. Un UUID inexistente devuelve 404 y uno mal formado, 400. Las consultas existentes generan `CONSULTA_QR` en `evento_auditoria`, con `usuario_id=NULL` por tratarse de una consulta pública. La verificación no crea cobros ni detalles y responde `Cache-Control: no-store` para consultar el estado actualizado.

Configura `QR_PUBLIC_BASE_URL` con la URL absoluta de la ruta de verificación que usarán los lectores. Su valor local predeterminado es `http://localhost:8081/api/v1/public/qr`. Por ejemplo, detrás de un dominio común puede ser `https://colecturia.example/api/v1/public/qr`. El UUID se agrega automáticamente. No se toma el dominio del encabezado `Host`. Desde un teléfono, `localhost` identifica al propio teléfono: para esa prueba configura el dominio o dirección accesible del servidor. Cuando se conecte la vista real `/verificar-qr/:codigo`, podrá usarse su URL como base; hoy esa vista todavía contiene datos simulados.

### Colección Postman y pruebas

Importa [colecturia.postman_collection.json](docs/colecturia.postman_collection.json). Completa localmente `token`, `personaId` y `obligacionId` con datos de demostración reales y ajusta el importe de ejemplo al total exacto. El token se obtiene con el login existente. Apertura y cobro guardan sus UUID en las variables de la colección. Para otro pago, vacía `idempotencyKey`; para reintentar el mismo pago, consérvala. Usa **Send and Download** para guardar el PDF. La verificación pública y la prueba de descarga sin token tienen autenticación `No Auth`.

El comando `test-caja-isolated.ps1` ejecuta los bloques 1 a 3 en un cluster desechable y repite las migraciones 02 y 03. Comprueba también permisos de miembros, datos originales, privacidad de anulados y descarga sin generar cargos nuevos. Las pruebas de seguridad usan la configuración del equipo con JWT firmados con claves RSA locales: rechazan tokens expirados y firmas incorrectas sin contactar al proveedor real. Las pruebas de PDF extraen el texto, comprueban paginación y decodifican el QR desde la página renderizada. Sus muestras sintéticas quedan bajo `target/bloque3/` y no forman parte del repositorio.

Las dependencias de generación son [Apache PDFBox](https://pdfbox.apache.org/3.0/getting-started.html) y [ZXing](https://github.com/zxing/zxing/releases). El flujo de login y las vistas del frontend no se modifican en este bloque; su conexión con estos endpoints y la prueba completa con el proveedor real corresponden al siguiente paso.

Validación del bloque 3: **118 pruebas aprobadas** (96 unitarias/MVC/seguridad/PDF y 22 con PostgreSQL 16.4 aislado). Se comprobó tanto una instalación nueva como la migración desde el esquema del bloque 2, conservando un cobro histórico sintético con su importe, fecha y QR, y `anulado=NULL`. La migración también rechaza una base con otro nombre. Las muestras PDF de una y nueve páginas se renderizaron y revisaron visualmente.
