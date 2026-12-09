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

En pgAdmin, actualiza `colecturia_db → Schemas → public → Tables`. Spring ejecuta `src/main/resources/db/schema.sql` al arrancar y crea las 13 tablas que falten. La carga de `data.sql` sigue desactivada. El script de creación no actualiza por sí solo las columnas de tablas existentes.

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

Se conserva la seguridad predeterminada de la base original. En `http://localhost:8081` puede aparecer el formulario de Spring Security y su contraseña temporal se muestra al arrancar. El inicio de sesión con Keycloak se mantiene a cargo del compañero que lo configuró, en su rama; esta preparación local no modifica ese flujo.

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
