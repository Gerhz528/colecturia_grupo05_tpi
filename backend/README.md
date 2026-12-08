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
