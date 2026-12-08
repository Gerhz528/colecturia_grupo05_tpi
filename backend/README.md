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

El backend funciona como API y solicita un token de acceso de Keycloak mediante `Authorization: Bearer`. Una petición a una ruta protegida sin token devuelve **401** en JSON.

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

## Seguridad: conectar con el Keycloak del equipo

El login lo realiza el frontend con el proveedor de identidad. El backend valida la firma RS256 del access token usando las claves públicas JWKS, el emisor `iss`, la audiencia `aud`, la expiración, la fecha de validez y la presencia de `sub`. Además exige `typ=Bearer` en los claims de Keycloak para rechazar ID tokens.

Los valores locales de referencia permiten arrancar sin consultar al proveedor. **Todavía deben confirmarse con quien configuró el login; no representan una conexión verificada al realm del equipo.**

| Variable | Valor de referencia | Uso |
| --- | --- | --- |
| `IDP_ISSUER_URI` | `http://localhost:8080/realms/colecturia` | Debe coincidir exactamente con el `iss` del access token. |
| `IDP_AUDIENCE` | `colecturia-api` | Identificador de la API que debe figurar en `aud`. No es necesariamente el client ID del frontend. |
| `IDP_JWK_SET_URI` | `${IDP_ISSUER_URI}/protocol/openid-connect/certs` | Dirección de las claves públicas; se puede cambiar si el proveedor usa otra ruta. |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Orígenes exactos del frontend separados por comas, sin rutas ni comodines. |

Cuando conozcas los valores reales, configúralos en la misma terminal antes de ejecutar el script. Sustituye los ejemplos:

```powershell
$env:IDP_ISSUER_URI = "http://localhost:8080/realms/REALM_DEL_EQUIPO"
$env:IDP_AUDIENCE = "AUDIENCIA_DEL_BACKEND"
$env:CORS_ALLOWED_ORIGINS = "http://localhost:5173"
.\backend\run-local.ps1
```

Con el compañero de frontend hay que confirmar el valor de `VITE_OIDC_AUTHORITY`, el client ID que utiliza su login y la audiencia que Keycloak incluye en el access token destinado a esta API. El issuer debe coincidir con el proveedor del login. La verificación de JWT con claves públicas no requiere guardar la contraseña del usuario ni un secreto de cliente en el backend.

Referencias: [JWT con Spring Security](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html), [endpoints de Keycloak](https://www.keycloak.org/securing-apps/oidc-layers) y [roles y audiencias de Keycloak](https://www.keycloak.org/docs/latest/server_admin/index.html).

### Endpoints de verificación

| Método y ruta | Acceso | Resultado |
| --- | --- | --- |
| `GET /api/v1/sesion` | Access token válido | Identidad externa y roles reconocidos del token, sin devolver el token ni crear una sesión HTTP. |
| `GET /api/v1/seguridad/prueba-colector` | `COLECTOR` o `COLECTOR_GENERAL` | Confirma autorización de colecturía. Es una comprobación técnica; todavía no registra cobros. |
| `GET /actuator/health` | Público | Estado del servicio, sin publicar detalles internos por defecto. |

Las rutas restantes quedan denegadas hasta implementarlas y definir sus permisos. El formulario predeterminado de login y HTTP Basic están desactivados.

Los roles se leen de `realm_access.roles` y de `resource_access[IDP_AUDIENCE].roles`. Se reconocen `COLECTOR`, `COLECTOR_GENERAL`, `MIEMBRO`, `ADMIN_TECNICO`, `SERVICIO_BIBLIOTECA` y `SERVICIO_GRADO`. Los roles de otros clientes, los scopes y el nombre `ADMIN` de los datos iniciales no conceden permisos operativos. `ADMIN_TECNICO` tampoco concede automáticamente permisos de caja.

La consulta de sesión devuelve esta estructura para un token de ejemplo:

```json
{
  "sujeto": "identificador-externo",
  "emisor": "https://identidad.example/realms/colecturia",
  "nombre_usuario": "usuario.ejemplo",
  "nombre": "Usuario de ejemplo",
  "roles": ["MIEMBRO"]
}
```

### Errores de seguridad

- **401 / `ERR_NO_AUTENTICADO`:** falta el access token o es inválido, expirado o emitido para otra audiencia.
- **403 / `ERR_ACCESO_DENEGADO`:** el token es válido, pero falta un permiso o la ruta está denegada.
- **503 / `ERR_DEPENDENCIA_EXTERNA`:** no fue posible consultar las claves del proveedor para validar el token. Si las claves siguen disponibles en caché, la validación puede continuar.
- **400 / `ERR_SOLICITUD_INVALIDA`:** cabecera de autenticación incompatible con el protocolo Bearer.

Las respuestas anteriores incluyen `error_code`, `message`, `path` y `timestamp`, sin publicar el token ni trazas internas. Las solicitudes CORS desde orígenes no permitidos se rechazan con 403 antes de llegar al controlador.

Esta entrega cubre la validación de tokens y los permisos de los endpoints de verificación. Quedan pendientes el vínculo con las cuentas y asignaciones locales de `usuario_rol`, Redis para sesiones y revocación distribuida, y la integración completa de 2FA/refresh/logout con el proveedor. Hasta integrar la revocación, un token válido puede utilizarse hasta su expiración. No hay operaciones financieras publicadas.

## Ejecutar las pruebas

Desde `backend`:

```powershell
.\mvnw.cmd --batch-mode --no-transfer-progress test
```

Las pruebas de seguridad firman tokens sintéticos y utilizan un servidor JWKS efímero en la interfaz local. Comprueban permisos, tokens inválidos, expiración, emisor, audiencia, CORS y fallo del proveedor. No requieren Keycloak real ni credenciales de PostgreSQL. La prueba de arranque del contexto excluye la conexión a la base de datos; la persistencia real se verifica por separado al arrancar con tu configuración local.

En Windows se activa automáticamente el perfil Maven `windows-tests`, que evita el manifiesto de classpath relativo de Surefire cuando el proyecto y la caché de Maven están en unidades diferentes.
