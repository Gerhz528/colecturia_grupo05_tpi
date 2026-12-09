# Backend: ejecución local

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

Para repetir las cinco pruebas con rollback sobre tu base de trabajo, **aplica primero la migración del bloque 2** y ejecuta `test-postgres.ps1` como antes. Esas cinco pruebas no incluyen las pruebas concurrentes que confirman transacciones.

El parámetro opcional `-InitialSchema <archivo.sql>` permite iniciar el cluster desechable con un esquema anterior y después aplicar la migración del bloque 2. Se verificó este recorrido con el esquema del bloque 1 y un cierre histórico sintético: se conservaron su fecha y estado, con los campos nuevos en `NULL`. También se verificó que la migración rechace turnos abiertos duplicados y revierta sus cambios parciales. La ejecución completa finalizó con **100 pruebas, cero fallos y cero errores**. Las pruebas usan identidades sintéticas para ejercitar los roles locales; la prueba de extremo a extremo con el proveedor OIDC real requiere la configuración del compañero.
