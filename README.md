# Colecturía — Ecosistema Campus UES

Sistema web de gestión de obligaciones económicas, caja, cobros, comprobantes y solvencia institucional.

**Universidad de El Salvador · TPI115 · Grupo 05**  
**Entorno:** integración académica sobre VPN · **Fecha de referencia:** 12 de diciembre de 2026.

> Este documento describe el despliegue integrado acordado para la demostración. No es una instalación autónoma: el perfil `campus` utiliza el proveedor de identidad del Grupo 1 y determinadas operaciones necesitan otros módulos del ecosistema. Las direcciones IP corresponden a la red de pruebas del proyecto. No se incluyen credenciales ni claves privadas.

## Índice

- [1. Funcionalidades](#1-funcionalidades)
- [2. Arquitectura y tecnologías](#2-arquitectura-y-tecnologías)
- [3. Requisitos previos](#3-requisitos-previos)
- [4. Obtener el código](#4-obtener-el-código)
- [5. Conectar la VPN](#5-conectar-la-vpn)
- [6. Preparar PostgreSQL y Redis](#6-preparar-postgresql-y-redis)
- [7. Inicializar la base de datos](#7-inicializar-la-base-de-datos)
- [8. Configurar identidad y certificados](#8-configurar-identidad-y-certificados)
- [9. Variables de entorno](#9-variables-de-entorno)
- [10. Compilar y ejecutar el backend](#10-compilar-y-ejecutar-el-backend)
- [11. Ejecutar el frontend](#11-ejecutar-el-frontend)
- [12. Configurar Nginx](#12-configurar-nginx)
- [13. Incorporar nodos al balanceador](#13-incorporar-nodos-al-balanceador)
- [14. Integraciones y APIs](#14-integraciones-y-apis)
- [15. Pruebas y verificación](#15-pruebas-y-verificación)
- [16. Operación diaria y solución de problemas](#16-operación-diaria-y-solución-de-problemas)
- [17. Seguridad, limitaciones y estado](#17-seguridad-limitaciones-y-estado)
- [18. Contribuciones](#18-contribuciones)

## 1. Funcionalidades

- Inicio y cierre de sesión con Campus mediante OpenID Connect.
- Autorización por roles y verificación de la asociación local del usuario con su persona institucional.
- Consulta del estado de cuenta, obligaciones y solvencia.
- Apertura y cierre de turnos de caja, arqueo y registro de cobros.
- Comprobantes PDF con código QR y verificación pública.
- Anulación de cobros, auditoría y reportes de recaudación.
- Administración de aranceles y tarifas según permisos.
- Consulta de cuotas y generación de mensualidades mediante Registro de Personas.
- Recepción de multas de Biblioteca y consulta de solvencia por otros módulos.
- Notificaciones de confirmación de pago mediante Mensajería.
- Distribución de solicitudes entre instancias Spring Boot con sesiones compartidas en Redis.

### Roles de Campus

| Función | COLECTOR | COLECTOR_GENERAL | ESTUDIANTE | DOCENTE |
|---|:---:|:---:|:---:|:---:|
| Operaciones de caja y cobro | Sí | Sí | No | No |
| Generar mensualidades | Sí | Sí | No | No |
| Consultar cuenta de otros titulares | Sí | Sí | No | No |
| Consultar su propia cuenta y comprobantes | Según acceso | Según acceso | Sí | Sí |
| Consultar catálogo de aranceles | Sí | Sí | No | No |
| Modificar catálogo y tarifas | No | Sí | No | No |
| Anular cobros y consultar reportes | No | Sí | No | No |

Los cuatro roles anteriores son los vigentes del proveedor para este módulo. La calidad institucional de una persona (`ESTUDIANTE`, `DOCENTE`, `EMPLEADO`, etc.) no es necesariamente su rol de autorización. Un rol administrativo de otro módulo no otorga permisos en Colecturía. Cualquier administración local adicional debe documentarse y habilitarse explícitamente; no es un rol de Campus.

## 2. Arquitectura y tecnologías

```mermaid
flowchart TB
    U[Usuarios y sistemas externos] -->|HTTPS sobre VPN| N[Nginx 10.77.5.10:8090]
    N -->|UI| F[React 10.77.5.14:5173]
    N -->|API y OIDC| B1[Spring Boot .14:8082]
    N --> B2[Spring Boot .14:8083]
    N --> B3[Spring Boot .11:8082]
    N --> B4[Spring Boot .12:8082]
    N --> B5[Spring Boot .13:8082]
    B1 & B2 & B3 & B4 & B5 --> P[(PostgreSQL .14:5433)]
    B1 & B2 & B3 & B4 & B5 --> R[(Redis .14:6379)]
    B1 & B2 & B3 & B4 & B5 --> C[Campus Grupo 1]
    B1 & B2 & B3 & B4 & B5 --> G2[Registro de Personas Grupo 2]
    G4[Biblioteca Grupo 4] -->|API key y HTTPS| N
    G2 -->|Bearer de servicio y HTTPS| N
    B1 -->|Procesador de notificaciones| G7[Mensajería Grupo 7]
```

La topología representa los cinco nodos previstos. Habilitar en Nginx únicamente los que hayan superado las pruebas. Los equipos de los compañeros no son balanceadores: son nodos de aplicación; Nginx realiza el balanceo.

| Equipo / servicio | Dirección VPN | Puerto |
|---|---|---:|
| Laptop coordinadora, Nginx | `10.77.5.10` | `8090` HTTPS |
| PC principal, Spring Boot | `10.77.5.14` | `8082`, `8083` HTTP interno |
| Nodos adicionales | `10.77.5.11`, `.12`, `.13` | `8082` HTTP interno |
| PostgreSQL central | `10.77.5.14` | `5433` (contenedor: `5432`) |
| Redis central | `10.77.5.14` | `6379` |
| React/Vite | `10.77.5.14` | `5173` |
| Campus, Grupo 1 | `10.77.1.10` | `8444` HTTPS |
| Registro de Personas, Grupo 2 | `10.77.2.10` | `9443` HTTPS |
| Mensajería, Grupo 7 | `10.77.7.70` | `9443` HTTPS |

URL de acceso directo: **`https://10.77.5.10:8090/`**. El dominio institucional `https://colecturia.campus.dpdns.org:8443/` requiere coordinación del proxy y del callback OIDC; no se debe dar por habilitado para el login hasta comprobarlo.

### Tecnologías

| Capa | Tecnología |
|---|---|
| Backend | Java 21, Spring Boot 4.2.0 (según POM revisado), Maven Wrapper, Spring Security, JDBC/JPA, OAuth2 Client, Spring Session Data Redis, Actuator |
| Frontend | React 19, Vite 8, Tailwind CSS 4, React Router, Zustand |
| Datos | PostgreSQL 16, Redis 7.4, Docker |
| Infraestructura | SoftEther VPN, Nginx, HTTPS, certificados CA de confianza |
| PDF y QR | Apache PDFBox y ZXing |
| Pruebas | JUnit/Maven, Bruno, pgAdmin y herramientas de red de Windows |

Las versiones definitivas son las declaradas en `backend/pom.xml` y `frontend/package-lock.json` del commit que se despliegue.

### Estructura del repositorio

```text
.
├── backend/
│   ├── pom.xml
│   ├── mvnw.cmd
│   └── src/
│       ├── main/
│       │   ├── java/com/colecturia/backend/
│       │   └── resources/
│       │       ├── application.properties
│       │       ├── application-campus.properties
│       │       ├── application-dev-local.properties
│       │       ├── application-oidc.properties
│       │       └── db/
│       │           ├── schema.sql
│       │           ├── data.sql
│       │           ├── migrations/
│       │           └── manual/
│       └── test/
├── frontend/
│   ├── package.json
│   ├── package-lock.json
│   ├── vite.config.js
│   └── src/
└── README.md
```

Los perfiles `oidc` (pruebas anteriores con JWT/Keycloak) y `dev-local` son de desarrollo. No activarlos junto con `campus` en el entorno oficial ni exponer un perfil local sin autenticación institucional.

## 3. Requisitos previos

Guía orientada a Windows y PowerShell. Los comandos son ejemplos adaptados a la infraestructura del grupo. Instalar las herramientas desde sus distribuidores oficiales:

- [Git](https://git-scm.com/downloads), [Java JDK 21](https://adoptium.net/), [SoftEther VPN](https://www.softether.org/).
- PC central: [Docker Desktop](https://www.docker.com/products/docker-desktop/), [Node.js](https://nodejs.org/) (LTS compatible con el Vite del lockfile; recomendado Node 24 LTS), npm, [pgAdmin](https://www.pgadmin.org/).
- Laptop de entrada: [Nginx para Windows](https://nginx.org/en/download.html), certificados TLS del proyecto.
- Desarrollo: IntelliJ IDEA o VS Code, [Bruno](https://www.usebruno.com/) para pruebas HTTP.
- Nodos adicionales: solo SoftEther Client, Git, JDK 21 y Maven Wrapper del repositorio (VS Code opcional). No necesitan Docker, Node, PostgreSQL, Redis ni Nginx locales.

Se necesita acceso autorizado al repositorio, VPN, credenciales de servicio, certificado público de cada CA y datos institucionales de prueba. Solicitar esos recursos a los responsables de cada módulo. No utilizar contraseñas de ejemplo en el entorno compartido.

## 4. Obtener el código

Desde PowerShell, sustituir `URL_DEL_REPOSITORIO` por la URL Git autorizada:

```powershell
git clone URL_DEL_REPOSITORIO
cd NOMBRE_DEL_REPOSITORIO
git fetch origin
git switch union-colecturia-mensajeria-biblioteca-rpersonas
git pull --ff-only origin union-colecturia-mensajeria-biblioteca-rpersonas
git rev-parse HEAD
```

Si ya existe el repositorio, omitir el clone y guardar primero los cambios locales. La rama indicada es la rama de integración utilizada en el proyecto; si se fusionó o cambió de nombre, utilizar la rama/commit aprobado por el equipo. Todos los nodos deben ejecutar exactamente el mismo commit.

Verificar antes de desplegar que la rama incluye `application-campus.properties`, las integraciones de Biblioteca y Registro de Personas, los controladores de solvencia y mensualidades y las migraciones necesarias. Las copias antiguas del proyecto no contienen todas las funciones de la versión integrada.

## 5. Conectar la VPN

1. Instalar SoftEther VPN Client y conectarse al servidor institucional `vpn-ues.vpnazure.net:443`, Virtual Hub `HUB_GRUPO5`, con la cuenta asignada por coordinación. No publicar las credenciales.
2. Usar la IP VPN asignada a cada equipo en la red institucional `10.77.0.0/16`. No asignar otra IP arbitrariamente.
3. En PowerShell como administrador, comprobar las rutas:

```powershell
ipconfig
route print -4
```

Si falta la ruta institucional y coordinación confirma la puerta de enlace `10.77.5.1`:

```powershell
route -p add 10.77.0.0 mask 255.255.0.0 10.77.5.1
```

Si se requiere resolución de dominios internos y la regla no existe, utilizar el DNS institucional:

```powershell
Add-DnsClientNrptRule -Namespace ".campus.dpdns.org",".campus.ues" -NameServers "10.77.0.2" -DisplayName "DNS Ecosistema UES"
Clear-DnsClientCache
```

Comprobar (una vez que los respectivos servicios estén iniciados):

```powershell
ping 10.77.5.10
Test-NetConnection 10.77.1.10 -Port 8444
Test-NetConnection 10.77.2.10 -Port 9443
```

No duplicar rutas existentes. Una prueba TCP exitosa no valida por sí sola TLS ni la autenticación.

## 6. Preparar PostgreSQL y Redis

Esta sección se ejecuta únicamente en la PC central `.14`.

### 6.1. Instalación existente

Si ya hay contenedores operativos, conservarlos, comprobar sus volúmenes y realizar un respaldo. No recrearlos innecesariamente.

```powershell
docker ps -a --format "table {{.Names}}\t{{.Image}}\t{{.Ports}}"
docker volume ls
```

Iniciar los contenedores ya creados (nombres del entorno del grupo):

```powershell
docker start colecturia_db redis-tpi
```

### 6.2. Instalación nueva (solo si no existen los contenedores)

Crear los servicios con volúmenes persistentes y publicación limitada a localhost. Introducir secretos mediante el prompt de PowerShell; Docker almacena variables de contenedor y puede permitir que administradores locales las inspeccionen. Para producción se necesita una gestión de secretos más robusta.

```powershell
$env:POSTGRES_PASSWORD = ([pscredential]::new("postgres",(Read-Host "Contraseña nueva de postgres" -AsSecureString))).GetNetworkCredential().Password
docker volume create colecturia-postgres-datos
docker run -d --name colecturia_db --restart unless-stopped -p 127.0.0.1:5433:5432 -e POSTGRES_DB=colecturia -e POSTGRES_PASSWORD -v colecturia-postgres-datos:/var/lib/postgresql/data postgres:16
Remove-Item Env:POSTGRES_PASSWORD
```

```powershell
$env:REDIS_PASSWORD = ([pscredential]::new("redis",(Read-Host "Contraseña nueva de Redis" -AsSecureString))).GetNetworkCredential().Password
docker volume create redis-tpi-datos
docker run -d --name redis-tpi --restart unless-stopped -p 127.0.0.1:6379:6379 -e REDIS_PASSWORD -v redis-tpi-datos:/data redis:7.4-alpine sh -c 'exec redis-server --appendonly yes --requirepass "$REDIS_PASSWORD"'
```

Conservar los secretos de forma segura para configurar las aplicaciones. Comprobar:

```powershell
docker exec colecturia_db pg_isready -U postgres -d colecturia
docker exec -it redis-tpi redis-cli --askpass PING
Get-NetTCPConnection -State Listen -LocalPort 5433,6379
```

Redis debe contestar `PONG` después de autenticar. Un volumen persistente no sustituye las copias de seguridad. No ejecutar `docker volume rm` ni `docker compose down -v` sobre datos que deban conservarse.

### 6.3. Habilitar acceso desde los nodos VPN

En `.14`, PowerShell como administrador. Si los servicios escuchan solo en `127.0.0.1`, y aún no hay reglas equivalentes, configurar los proxies TCP:

```powershell
netsh interface portproxy show all
netsh interface portproxy add v4tov4 listenaddress=10.77.5.14 listenport=5433 connectaddress=127.0.0.1 connectport=5433
netsh interface portproxy add v4tov4 listenaddress=10.77.5.14 listenport=6379 connectaddress=127.0.0.1 connectport=6379
```

Crear reglas de firewall limitadas a los nodos autorizados, si todavía no existen:

```powershell
New-NetFirewallRule -DisplayName "Colecturia PostgreSQL VPN" -Direction Inbound -Action Allow -Protocol TCP -LocalAddress 10.77.5.14 -LocalPort 5433 -RemoteAddress 10.77.5.11,10.77.5.12,10.77.5.13
New-NetFirewallRule -DisplayName "Colecturia Redis VPN" -Direction Inbound -Action Allow -Protocol TCP -LocalAddress 10.77.5.14 -LocalPort 6379 -RemoteAddress 10.77.5.11,10.77.5.12,10.77.5.13
```

Verificar que no haya reglas más amplias que expongan los servicios. Desde cada compañero:

```powershell
Test-NetConnection 10.77.5.14 -Port 5433
Test-NetConnection 10.77.5.14 -Port 6379
```

## 7. Inicializar la base de datos

La base compartida se llama **`colecturia`**. Conectar pgAdmin a `127.0.0.1:5433` desde la PC central, con un administrador de PostgreSQL. Para una instalación existente, hacer primero un respaldo (pgAdmin → Backup) y comprobar que puede restaurarse en una base separada.

```sql
SELECT current_database(), current_user;
```

### 7.1. Esquema y migraciones

Para una base vacía, ejecutar una vez `backend/src/main/resources/db/schema.sql` desde Query Tool sobre `colecturia`. El esquema revisado crea tablas y roles base; no habilita por sí solo todas las integraciones. Para una base existente **no volver a cargar datos de prueba ni reinicializarla**.

Revisar `backend/src/main/resources/db/migrations/` de la rama integrada y aplicar las migraciones que falten, una por una, con el responsable de la base de datos. El orden histórico de referencia es:

| Archivo | Finalidad |
|---|---|
| `20261208_01_columnas_mel.sql` | Columnas complementarias de usuario, obligaciones y cobros |
| `20261208_02_caja_idempotencia.sql` | Turnos de caja, restricciones e idempotencia de cobros |
| `20261209_03_comprobantes.sql` | Campos para comprobantes y anulación |
| `20261211_04_identidad_campus.sql` | Asociación issuer/subject y roles Campus |
| `20261211_05_notificaciones.sql` | Outbox y estado de notificaciones |
| `20261211_06_biblioteca.sql` | Idempotencia y arancel de multas |
| `20261211_07_registro_personas.sql` | Unicidad de mensualidad por titular y periodo |

**Advertencia de compatibilidad:** las copias históricas revisadas no constituyen un único snapshot final. Algunas migraciones (01, 02, 03 y una copia de 06) comprueban el nombre antiguo `colecturia_db`; no ejecutar esos archivos sin que el equipo haya revisado y aprobado la variante correspondiente a `colecturia`. El esquema base ya incorpora varias modificaciones; aplicar solo lo que falte. La versión antigua de Biblioteca crea un índice global sobre `referencia_origen`, incompatible con que distintos estudiantes compartan `MENSUALIDAD:AAAA-MM`. La versión integrada debe restringir la unicidad de referencia a Biblioteca y usar un índice por persona y periodo para mensualidades. No eliminar índices ni modificar datos de producción sin respaldo y revisión del código y dependencias.

Comprobar las columnas e índices requeridos:

```sql
SELECT table_name, column_name, data_type
FROM information_schema.columns
WHERE table_schema = 'public'
  AND table_name IN ('usuario','obligacion','cobro','notificacion')
ORDER BY table_name, ordinal_position;

SELECT tablename, indexname, indexdef
FROM pg_indexes
WHERE schemaname = 'public'
  AND tablename IN ('obligacion','usuario','notificacion','turno_caja','detalle_cobro')
ORDER BY tablename, indexname;
```

Confirmar, en particular, `usuario.idp_issuer`, `usuario.idp_subject`, `obligacion.idempotency_key`, `obligacion.huella_solicitud`, la referencia única de Biblioteca (`BIBLIOTECA:%`), el índice único de `idempotency_key` no nula, y el índice único parcial `(persona_id, referencia_origen)` para `MENSUALIDAD:%`. `cobro.anulado` es timestamp: `NULL` significa no anulado.

### 7.2. Usuario de aplicación

En pgAdmin crear un Login/Group Role `colecturia_app` con contraseña privada, permiso LOGIN y sin privilegios de superusuario. Ejecutar sobre `colecturia` como propietario/administrador:

```sql
GRANT CONNECT ON DATABASE colecturia TO colecturia_app;
GRANT USAGE ON SCHEMA public TO colecturia_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO colecturia_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO colecturia_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO colecturia_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO colecturia_app;
```

Los privilegios por defecto aplican al rol que crea los objetos; ejecutarlos como el propietario que realizará futuras migraciones. No usar el superusuario desde Spring Boot.

### 7.3. Datos iniciales y catálogo

Asegurar los cuatro roles vigentes sin depender de sus IDs numéricos:

```sql
INSERT INTO rol(nombre) VALUES
('COLECTOR'), ('COLECTOR_GENERAL'), ('ESTUDIANTE'), ('DOCENTE')
ON CONFLICT (nombre) DO NOTHING;
```

El catálogo debe incluir los conceptos `Matricula`, `Mensualidad`, `Derecho de carnet` y `Multa de biblioteca`, con nombres compatibles con el servicio. Cargar aranceles, tarifas vigentes y ciclos mediante el catálogo o scripts oficiales aprobados. No inventar tarifas reales: la mensualidad se consulta al Grupo 2; la tarifa de multa de prueba de $2.50 por día fue provisional. `data.sql` histórico contiene personas de ejemplo: no ejecutarlo automáticamente en el entorno compartido.

### 7.4. Personas y vinculación de identidad

Para consultar solvencia es necesario registrar la persona institucional, su carnet, calidad y estado; no necesita una cuenta de login local. Para iniciar sesión sí se necesita la asociación `usuario` ↔ `persona` y los roles locales compatibles con Campus. La identidad se vincula por **issuer + subject OIDC verificados**, no por una suposición sobre el correo.

Ejemplo de alta controlada en una base de pruebas, reemplazando los marcadores por datos autorizados:

```sql
INSERT INTO persona(carnet, nombre, calidad, activo)
VALUES ('CARNET_VALIDADO', 'NOMBRE_VALIDADO', 'ESTUDIANTE', TRUE)
ON CONFLICT (carnet) DO NOTHING;
```

Para cuentas de Campus, el administrador de datos debe obtener el `sub` real y el issuer del proveedor; registrar el usuario activo asociado a la persona y conceder los roles autorizados en `usuario_rol`. Ejemplo ilustrativo, ejecutar solo con datos confirmados y revisar conflictos existentes:

```sql
BEGIN;
INSERT INTO usuario(username,email,activo,persona_id,idp_issuer,idp_subject)
SELECT 'USERNAME_VALIDADO','CORREO_VALIDADO',TRUE,id,
       'https://10.77.1.10:8444','SUB_VALIDADO'
FROM persona WHERE carnet='CARNET_VALIDADO' AND activo=TRUE;
INSERT INTO usuario_rol(usuario_id,rol_id)
SELECT u.id,r.id FROM usuario u CROSS JOIN rol r
WHERE u.idp_issuer='https://10.77.1.10:8444'
  AND u.idp_subject='SUB_VALIDADO' AND r.nombre='ESTUDIANTE';
COMMIT;
```

No asignar roles de caja por defecto. El rol efectivo depende también del token de Campus. No registrar una persona real como solvente simplemente para evitar un 404: primero comprobar la integridad de sus obligaciones.

## 8. Configurar identidad y certificados

### 8.1. Campus (Grupo 1)

| Parámetro | Valor |
|---|---|
| Issuer OIDC | `https://10.77.1.10:8444` |
| Registration ID | `campus` |
| Client ID | `grupo-05-app` |
| Client secret | Solicitar al responsable; variable `CAMPUS_OIDC_CLIENT_SECRET` |
| Flujo | Authorization Code con PKCE S256, cliente confidencial |
| Autenticación del cliente | `client_secret_basic` |
| Scopes | `openid profile email` |
| Redirect URI registrada | `https://10.77.5.10:8090/login/oauth2/code/campus` |
| Inicio de login | `/oauth2/authorization/campus` |
| Cookie | `CAMPUS_SESSION`, Secure, HttpOnly, SameSite=Lax, 30 min |
| Namespace Redis | `colecturia:campus:session` |

Roles externos `G05_COLECTOR` y `G05_COLECTOR_GENERAL` se mapean a los respectivos roles locales; `ESTUDIANTE` y `DOCENTE` conservan su nombre. El usuario debe estar vinculado, activo y autorizado también localmente. Coordinar cualquier cambio de hostname, issuer o redirect URI con Grupo 1.

### 8.2. Certificados HTTPS

Solicitar y verificar las huellas SHA-256 por un canal confiable antes de importar certificados. Los nombres de ejemplo usados por el equipo son:

- `rootCA.pem`: CA pública que firma el certificado de Nginx de Colecturía.
- `campus-ca.crt`: CA pública de Campus.
- `CA-VPN-GRUPO2-mkcert-rootCA.pem`: CA del acceso directo a Registro de Personas.
- Certificado/CA pública de Mensajería (`server.crt` en la configuración de pruebas), según el contrato del Grupo 7.

En Windows, importar las CA de Nginx y Campus al almacén de confianza que utilice el navegador. Ejemplo, PowerShell administrador desde la carpeta de certificados:

```powershell
Import-Certificate -FilePath ".\rootCA.pem" -CertStoreLocation Cert:\LocalMachine\Root
Import-Certificate -FilePath ".\campus-ca.crt" -CertStoreLocation Cert:\LocalMachine\Root
```

Si Windows no reconoce el formato PEM, convertir a un certificado público DER/CER con una herramienta apropiada; no importar una clave privada. En cada backend, además, crear un TrustStore Java privado de la aplicación:

```powershell
java -version
$env:JAVA_HOME
New-Item -ItemType Directory -Force "$env:USERPROFILE\colecturia-tls"
$truststore = "$env:USERPROFILE\colecturia-tls\cacerts"
if (-not (Test-Path $truststore)) { Copy-Item "$env:JAVA_HOME\lib\security\cacerts" $truststore }
```

Si `JAVA_HOME` no está definido, configurarlo con la ruta real del JDK 21, no con una ruta inventada. Copiar las CA públicas a la carpeta `colecturia-tls` y, después de verificar sus huellas, importar:

```powershell
& "$env:JAVA_HOME\bin\keytool.exe" -importcert -trustcacerts -alias campus-ca -file "$env:USERPROFILE\colecturia-tls\campus-ca.crt" -keystore $truststore -storepass changeit
& "$env:JAVA_HOME\bin\keytool.exe" -importcert -trustcacerts -alias registro-personas-grupo2 -file "$env:USERPROFILE\colecturia-tls\CA-VPN-GRUPO2-mkcert-rootCA.pem" -keystore $truststore -storepass changeit
```

`changeit` es la contraseña del almacén de confianza usado en la guía del grupo; ajustar si se cambió. Si un alias ya existe, comprobar su huella y vigencia; no sobrescribirlo a ciegas. Respaldar el TrustStore antes de actualizarlo. El cliente de Mensajería utiliza su propia ruta `NOTIFICACIONES_CA_PEM` cuando está habilitado.

```powershell
& "$env:JAVA_HOME\bin\keytool.exe" -list -alias campus-ca -keystore $truststore -storepass changeit
& "$env:JAVA_HOME\bin\keytool.exe" -list -alias registro-personas-grupo2 -keystore $truststore -storepass changeit
```

No desactivar la comprobación TLS ni utilizar `curl -k` para evidencias de integración. Verificar vencimientos: los certificados institucionales de prueba pueden tener vigencias cortas.

## 9. Variables de entorno

Configurar en **la misma terminal** desde la que se ejecutará Spring Boot. Las variables `$env:` se pierden al cerrar la sesión. En IntelliJ, configurarlas en cada Run Configuration junto con las opciones JVM del TrustStore.

| Variable | Valor / finalidad |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `campus` |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://127.0.0.1:5433/colecturia` en PC central; `jdbc:postgresql://10.77.5.14:5433/colecturia` en compañeros |
| `SPRING_DATASOURCE_USERNAME` | `colecturia_app` |
| `SPRING_DATASOURCE_PASSWORD` | Contraseña privada de PostgreSQL |
| `REDIS_HOST` | `127.0.0.1` en PC central; `10.77.5.14` en compañeros |
| `REDIS_PORT` | `6379` |
| `REDIS_PASSWORD` | Contraseña compartida de Redis |
| `CAMPUS_OIDC_CLIENT_SECRET` | Secret del cliente Campus |
| `SPRING_SQL_INIT_MODE` | `never` |
| `BIBLIOTECA_API_KEY` | Token entrante de Biblioteca |
| `REGISTRO_PERSONAS_API_KEY` | Token que Colecturía entrega a Grupo 2 para consultar solvencia |
| `REGISTRO_PERSONAS_CLAVE_EXTERNA` | Token que Grupo 2 entrega a Colecturía para consultar cuotas |
| `REGISTRO_PERSONAS_URL` | `https://10.77.2.10:9443/api/v1/estudiantes/{identificador}/cuota-mensual` |
| `QR_PUBLIC_BASE_URL` | `https://10.77.5.10:8090/api/v1/public/qr` |
| `NOTIFICACIONES_HABILITADAS` | `true` solo en el nodo emisor; `false` en los demás |
| `NOTIFICACIONES_URL` | `https://10.77.7.70:9443/api/v1/integracion/notificaciones` |
| `NOTIFICACIONES_API_KEY` | Token del Grupo 7 (solo procesador activo) |
| `NOTIFICACIONES_ORIGEN` | `Colecturia` |
| `NOTIFICACIONES_CA_PEM` | Ruta absoluta del certificado público/CA del Grupo 7 (solo procesador activo) |
| `NOTIFICACIONES_DESTINATARIO_PERMITIDO` | Filtro de destinatario autorizado durante pruebas; verificar semántica en código antes de habilitar envíos |

Las propiedades nativas `SPRING_DATASOURCE_*` prevalecen normalmente sobre los valores de `application.properties`; algunas copias declaran placeholders `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`. Para mantener compatibilidad con esas configuraciones, el ejemplo también asigna dichos alias en la misma sesión. No guardar ambos conjuntos en archivos de Git.

### 9.1. Configuración común en PowerShell

Elegir una dirección según el equipo. El ejemplo es para los compañeros; en la PC central cambiar `$dataHost` por `127.0.0.1`.

```powershell
$dataHost = "10.77.5.14"
$env:SPRING_PROFILES_ACTIVE = "campus"
$env:SPRING_SQL_INIT_MODE = "never"
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://${dataHost}:5433/colecturia"
$env:SPRING_DATASOURCE_USERNAME = "colecturia_app"
$env:SPRING_DATASOURCE_PASSWORD = ([pscredential]::new("bd",(Read-Host "Contraseña PostgreSQL" -AsSecureString))).GetNetworkCredential().Password
$env:DB_URL = $env:SPRING_DATASOURCE_URL
$env:DB_USERNAME = $env:SPRING_DATASOURCE_USERNAME
$env:DB_PASSWORD = $env:SPRING_DATASOURCE_PASSWORD
$env:REDIS_HOST = $dataHost
$env:REDIS_PORT = "6379"
$env:REDIS_PASSWORD = ([pscredential]::new("redis",(Read-Host "Contraseña Redis" -AsSecureString))).GetNetworkCredential().Password
$env:CAMPUS_OIDC_CLIENT_SECRET = ([pscredential]::new("campus",(Read-Host "Client Secret Campus" -AsSecureString))).GetNetworkCredential().Password
$env:BIBLIOTECA_API_KEY = ([pscredential]::new("bib",(Read-Host "Token Biblioteca" -AsSecureString))).GetNetworkCredential().Password
$env:REGISTRO_PERSONAS_API_KEY = ([pscredential]::new("reg",(Read-Host "Token generado por Colecturia" -AsSecureString))).GetNetworkCredential().Password
$env:REGISTRO_PERSONAS_CLAVE_EXTERNA = ([pscredential]::new("reg",(Read-Host "Token entregado por Grupo 2" -AsSecureString))).GetNetworkCredential().Password
$env:REGISTRO_PERSONAS_URL = "https://10.77.2.10:9443/api/v1/estudiantes/{identificador}/cuota-mensual"
$env:QR_PUBLIC_BASE_URL = "https://10.77.5.10:8090/api/v1/public/qr"
$env:NOTIFICACIONES_HABILITADAS = "false"
$env:NOTIFICACIONES_ORIGEN = "Colecturia"
$truststore = "$env:USERPROFILE\colecturia-tls\cacerts"
```

Todos los nodos necesitan el mismo secreto Campus, la misma contraseña Redis y los mismos tokens entrantes/salientes de las integraciones que atiendan. Las credenciales de PostgreSQL pueden diferir si tienen permisos equivalentes.

### 9.2. Procesador de Mensajería (solo PC central, instancia 8082)

En su terminal independiente o Run Configuration, conservar la configuración anterior y añadir:

```powershell
$env:NOTIFICACIONES_HABILITADAS = "true"
$env:NOTIFICACIONES_URL = "https://10.77.7.70:9443/api/v1/integracion/notificaciones"
$env:NOTIFICACIONES_API_KEY = ([pscredential]::new("msg",(Read-Host "Token Mensajeria" -AsSecureString))).GetNetworkCredential().Password
$env:NOTIFICACIONES_ORIGEN = "Colecturia"
$env:NOTIFICACIONES_CA_PEM = "$env:USERPROFILE\colecturia-tls\server.crt"
$env:NOTIFICACIONES_DESTINATARIO_PERMITIDO = Read-Host "Correo de prueba autorizado"
```

Confirmar la ruta real y las reglas del filtro. No retirar el filtro de pruebas sin autorización. El resto de nodos mantiene el procesador desactivado, aunque los cobros pueden crear registros pendientes en la outbox compartida. No duplicar procesadores sin probar el control de concurrencia y el contrato externo.

### 9.3. Comprobar sin revelar secretos

```powershell
$variables = @("SPRING_PROFILES_ACTIVE","SPRING_SQL_INIT_MODE","SPRING_DATASOURCE_URL","SPRING_DATASOURCE_USERNAME","SPRING_DATASOURCE_PASSWORD","REDIS_HOST","REDIS_PORT","REDIS_PASSWORD","CAMPUS_OIDC_CLIENT_SECRET","BIBLIOTECA_API_KEY","REGISTRO_PERSONAS_API_KEY","REGISTRO_PERSONAS_CLAVE_EXTERNA","REGISTRO_PERSONAS_URL","NOTIFICACIONES_HABILITADAS")
foreach ($v in $variables) {
    if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($v))) {
        Write-Host "${v}: FALTANTE" -ForegroundColor Red
    } else { Write-Host "${v}: CONFIGURADA" -ForegroundColor Green }
}
```

Esto no comprueba que los valores sean correctos. No volcar todas las variables de entorno a un log o una captura. No introducir secretos en variables `VITE_*`: Vite las puede incluir en el frontend público.

## 10. Compilar y ejecutar el backend

Desde la raíz del repositorio, en PowerShell con Java 21 y las variables cargadas:

```powershell
cd backend
java -version
.\mvnw.cmd -DskipTests clean package
Get-ChildItem .\target\*.jar
```

Esperar `BUILD SUCCESS`. El JAR esperado según el POM revisado es `backend-0.0.1-SNAPSHOT.jar`. Ejecutar pruebas antes de publicar cambios (sección 15). No iniciar un JAR antiguo si falla la compilación.

### PC central

```powershell
& "$env:JAVA_HOME\bin\java.exe" "-Djavax.net.ssl.trustStore=$truststore" "-Djavax.net.ssl.trustStorePassword=changeit" -jar ".\target\backend-0.0.1-SNAPSHOT.jar" --spring.profiles.active=campus --server.address=10.77.5.14 --server.port=8082 --spring.sql.init.mode=never
```

Para la segunda instancia abrir otra terminal, cargar las mismas variables, desactivar `NOTIFICACIONES_HABILITADAS` y cambiar `--server.port=8083`. No recompilar mientras otra instancia esté iniciando desde el mismo JAR. En IntelliJ utilizar el perfil `campus`, los mismos argumentos y las opciones JVM:

```text
-Djavax.net.ssl.trustStore=C:/Users/SU_USUARIO/colecturia-tls/cacerts
-Djavax.net.ssl.trustStorePassword=changeit
```

Verificar que el backend arranca y escucha en el puerto previsto. Si el descubrimiento OIDC no puede conectarse a Campus, el perfil puede fallar al iniciar.

Permitir a Nginx entrar a los puertos de backend y Vite en `.14`, si faltan reglas equivalentes (PowerShell administrador):

```powershell
New-NetFirewallRule -DisplayName "Colecturia Backend UI VPN" -Direction Inbound -Action Allow -Protocol TCP -LocalAddress 10.77.5.14 -LocalPort 8082,8083,5173 -RemoteAddress 10.77.5.10
```

## 11. Ejecutar el frontend

En la PC central abrir otra terminal desde la raíz del repositorio:

```powershell
cd frontend
node --version
npm.cmd --version
npm.cmd ci
npm.cmd run build
npm.cmd run dev
```

`npm ci` instala las dependencias fijadas en el lockfile. Si falta el lockfile, coordinar su recuperación en lugar de cambiar dependencias sin control. La configuración integrada de Vite debe escuchar en `10.77.5.14:5173`, con `strictPort: true` y HMR desactivado para el despliegue detrás de Nginx. Ejemplo de los bloques relevantes en `vite.config.js`:

```text
server: { host: '10.77.5.14', port: 5173, strictPort: true, hmr: false },
preview: { host: '10.77.5.14', port: 5173, strictPort: true },
```

No sustituir otros plugins del archivo. La configuración de pruebas deshabilita PWA para evitar caché obsoleta. El frontend llama a `/api/v1` en el mismo origen HTTPS; no almacena tokens de integración. Las operaciones de escritura usan la sesión y CSRF proporcionados por el backend.

Para servir el build durante una demo se puede usar `npm.cmd run preview` **en lugar de** `dev`, no ambos en el mismo puerto. Vite dev/preview no son servidores de producción; para un despliegue permanente se recomienda servir `dist/` con Nginx y fallback SPA.

## 12. Configurar Nginx

En la laptop `.10`, instalar Nginx en `C:\nginx`. El servidor debe estar conectado a la VPN antes de abrir el puerto. Conservar el `nginx.conf` validado del equipo y hacer una copia de respaldo. No sustituirlo sin revisar el comportamiento del proxy institucional.

### 12.1. TLS

La configuración usada por el grupo espera:

```text
C:\nginx\conf\certs\colecturia.pem
C:\nginx\conf\certs\colecturia-key.pem
```

Solicitar al coordinador el certificado válido para la IP `10.77.5.10`. Si se configura desde cero, se puede generar un certificado de laboratorio con [mkcert](https://github.com/FiloSottile/mkcert) en la laptop, previa autorización, y compartir solo la CA pública:

```powershell
New-Item -ItemType Directory -Force C:\nginx\conf\certs
mkcert -install
mkcert -cert-file C:\nginx\conf\certs\colecturia.pem -key-file C:\nginx\conf\certs\colecturia-key.pem 10.77.5.10
mkcert -CAROOT
```

La CA debe ser confiable para clientes del Grupo 5, Biblioteca y Registro de Personas. Si se requiere dominio institucional directo, su SAN y configuración del proxy deben coordinarse. Nunca compartir `colecturia-key.pem` ni `rootCA-key.pem`.

### 12.2. Configuración de referencia

El siguiente es un **ejemplo de instalación nueva**, derivado de las rutas y reglas de la arquitectura acordada; no es una copia verificada del `nginx.conf` final. Revisar especialmente callbacks, límites, cabeceras y rutas institucionales. Los compañeros se dejan `down` hasta validar cada nodo. No configurar reintentos automáticos de escrituras no idempotentes.

En `C:\nginx\conf\proxy-colecturia.conf`:

```nginx
proxy_http_version 1.1;
proxy_set_header Host $http_host;
proxy_set_header X-Real-IP $remote_addr;
proxy_set_header X-Forwarded-For $remote_addr;
proxy_set_header X-Forwarded-Host $http_host;
proxy_set_header X-Forwarded-Proto https;
proxy_set_header X-Forwarded-Port 8090;
proxy_set_header X-Forwarded-Prefix "";
proxy_set_header Forwarded "";
proxy_set_header X-Operador-Local "";
proxy_redirect off;
proxy_cache off;
proxy_connect_timeout 2s;
proxy_read_timeout 30s;
```

En `C:\nginx\conf\nginx.conf` (ejemplo completo mínimo):

```nginx
worker_processes 1;
events { worker_connections 1024; }
http {
    include mime.types;
    default_type application/octet-stream;
    server_tokens off;
    limit_req_zone $binary_remote_addr zone=api_limit:10m rate=10r/s;
    limit_req_status 429;
    upstream colecturia_campus {
        zone colecturia_campus 64k;
        server 10.77.5.14:8082 max_fails=1 fail_timeout=30s;
        server 10.77.5.14:8083 max_fails=1 fail_timeout=30s;
        server 10.77.5.11:8082 down;
        server 10.77.5.12:8082 down;
        server 10.77.5.13:8082 down;
    }
    server {
        listen 10.77.5.10:8090 ssl;
        server_name 10.77.5.10;
        ssl_certificate C:/nginx/conf/certs/colecturia.pem;
        ssl_certificate_key C:/nginx/conf/certs/colecturia-key.pem;
        ssl_protocols TLSv1.2 TLSv1.3;
        add_header X-Content-Type-Options nosniff always;
        add_header X-Frame-Options DENY always;
        add_header Referrer-Policy no-referrer always;
        add_header Permissions-Policy "camera=(), microphone=(), geolocation=()" always;
        add_header X-Campus-Node $upstream_addr always;

        location = /oauth2/authorization/campus {
            access_log off;
            include proxy-colecturia.conf;
            proxy_pass http://colecturia_campus;
            proxy_next_upstream error timeout;
            proxy_next_upstream_tries 3;
        }
        location = /login/oauth2/code/campus {
            access_log off;
            include proxy-colecturia.conf;
            proxy_pass http://colecturia_campus;
            proxy_next_upstream off;
        }
        location = /api/v1/sesion/csrf {
            include proxy-colecturia.conf;
            limit_req zone=api_limit burst=20 nodelay;
            proxy_pass http://colecturia_campus;
            proxy_next_upstream off;
        }
        location = /api/v1/sesion/logout {
            include proxy-colecturia.conf;
            limit_req zone=api_limit burst=20 nodelay;
            proxy_pass http://colecturia_campus;
            proxy_next_upstream off;
        }
        location /api/ {
            include proxy-colecturia.conf;
            limit_req zone=api_limit burst=20 nodelay;
            proxy_pass http://colecturia_campus;
            proxy_next_upstream error timeout;
            proxy_next_upstream_tries 3;
        }
        location / {
            include proxy-colecturia.conf;
            proxy_pass http://10.77.5.14:5173;
        }
    }
}
```

El ejemplo no reproduce otras reglas históricas de seguridad ni la configuración del proxy de coordinación. Evitar registrar códigos OAuth, cookies, tokens o datos personales; limitar la retención y acceso a logs. `X-Campus-Node` es diagnóstico de laboratorio y revela IP interna; retirar o restringir antes de exposición pública. Nginx en Windows es adecuado para esta demo, no una recomendación de despliegue de producción.

### 12.3. Iniciar, recargar y detener

```powershell
cd C:\nginx
.\nginx.exe -p C:/nginx/ -c conf/nginx.conf -t
```

Solo si valida correctamente y no está ejecutándose:

```powershell
Start-Process -FilePath "C:\nginx\nginx.exe" -ArgumentList "-p C:/nginx/ -c conf/nginx.conf" -WorkingDirectory "C:\nginx"
```

Para aplicar cambios sin detener el servicio, volver a ejecutar `-t` y luego:

```powershell
.\nginx.exe -p C:/nginx/ -c conf/nginx.conf -s reload
```

Para cierre ordenado:

```powershell
.\nginx.exe -p C:/nginx/ -c conf/nginx.conf -s quit
```

Si un proceso queda bloqueado, `taskkill /F /IM nginx.exe` es el último recurso; interrumpe solicitudes. Comprobar estado:

```powershell
Get-Process nginx
Get-NetTCPConnection -LocalPort 8090 -State Listen
```

## 13. Incorporar nodos al balanceador

Cada compañero debe seguir secciones 4, 5, 8, 9 y 10: misma versión del backend, misma configuración de integraciones, TrustStore con CA Campus y Grupo 2, conectividad a PostgreSQL y Redis centrales. No crear otra base ni otro Redis.

Desde la carpeta `backend`, con las variables cargadas y el JAR recién compilado, sustituir `SU_IP` por `.11`, `.12` o `.13` completa:

```powershell
$ipNodo = "10.77.5.11" # Cambiar según el equipo
& "$env:JAVA_HOME\bin\java.exe" "-Djavax.net.ssl.trustStore=$truststore" "-Djavax.net.ssl.trustStorePassword=changeit" -jar ".\target\backend-0.0.1-SNAPSHOT.jar" --spring.profiles.active=campus "--server.address=$ipNodo" --server.port=8082 --spring.sql.init.mode=never
```

En otra terminal de PowerShell administrador de cada compañero, si no existe la regla anterior:

```powershell
$ipNodo = "10.77.5.11" # Cambiar según el equipo
New-NetFirewallRule -DisplayName "Colecturia Spring Boot VPN" -Direction Inbound -Action Allow -Protocol TCP -LocalAddress $ipNodo -LocalPort 8082 -RemoteAddress 10.77.5.10
```

Desde la laptop `.10`:

```powershell
11..14 | ForEach-Object { Test-NetConnection "10.77.5.$_" -Port 8082 }
Test-NetConnection 10.77.5.14 -Port 8083
curl.exe -i --max-time 10 http://10.77.5.11:8082/api/v1/sesion/me
```

Repetir la última prueba para cada nodo. Sin login se espera 401; eso no demuestra acceso a la base ni recuperación de sesiones. Habilitar en `upstream colecturia_campus` cada nodo preparado reemplazando `down` por `max_fails=1 fail_timeout=30s`. Validar y recargar Nginx. Mantener las dos instancias propias si forman parte del despliegue aprobado.

Después, realizar pruebas autenticadas, de las integraciones y del failover descritas en la sección 15. El balanceo por defecto es round robin; el reparto puede variar con fallos, concurrencia y reintentos. Nunca habilitar un nodo con tokens antiguos o migraciones incompatibles.

## 14. Integraciones y APIs

Base de la API de Colecturía: `https://10.77.5.10:8090/api/v1`. Los ejemplos de esta sección corresponden a la rama integrada acordada, no a las ramas antiguas de desarrollo. Los identificadores y montos de prueba pueden cambiar con los cobros y la preparación de datos; verificar el estado real antes de presentar evidencias.

### 14.1. Registro de Personas (Grupo 2) — INT-01: solvencia entrante

El Grupo 2 consulta Colecturía antes de los trámites de carné. Usa un Bearer de servicio generado por Colecturía, **no** el JWT de un usuario Campus. El servidor del Grupo 2 debe confiar en la CA de Nginx de Colecturía.

```http
GET /api/v1/solvencia?identificador=ST24077&rol=ESTUDIANTE&tipo_tramite=EMISION
Authorization: Bearer <REGISTRO_PERSONAS_API_KEY>
Accept: application/json
```

| Parámetro | Formato |
|---|---|
| `identificador` | Carnet institucional existente en `persona.carnet`, hasta 20 caracteres para INT-01 |
| `rol` | `ESTUDIANTE`, `DOCENTE` o `EMPLEADO` (calidad institucional) |
| `tipo_tramite` | `EMISION` o `RENOVACION` |

Ejemplo de respuesta `200 OK` sin deuda:

```json
{
  "solvente": true,
  "totalDeuda": 0.00,
  "rubros": []
}
```

Ejemplo con deuda:

```json
{
  "solvente": false,
  "totalDeuda": 10.00,
  "rubros": [
    {"concepto": "MATRICULA", "monto": 10.00, "estado": "PENDIENTE"}
  ]
}
```

Una deuda es una respuesta funcional HTTP 200, no un error de disponibilidad. Una persona inexistente devuelve 404; una credencial inválida, 401; parámetros inválidos o incompatibilidad de calidad/estado deben comprobarse según el contrato implementado. No interpretar errores como solvencia. La ruta final es `/api/v1/solvencia`, **no** `/api/v1/colecturia/solvencia`.

Los identificadores de prueba previamente utilizados fueron `ST24077` (solvente), `ST24075` (matrícula de $10 pendiente) y `ST24076` (mensualidad de $25 pendiente). Verificar que esos datos permanezcan en el ambiente. `SA24006` y `RR24028` devolvieron 404 por falta de registros locales en la comprobación realizada; deben sincronizarse con datos autorizados del Grupo 2 antes de repetir pruebas. La cuenta administrativa del Grupo 2 no necesita existir en Colecturía para consultar a otros titulares.

**Regla provisional:** la implementación consultaba las obligaciones pendientes generales para ambos trámites. Confirmar las reglas definitivas de emisión y renovación con el Grupo 2; no afirmar que ya se aplican todas las excepciones de carné o carta.

### 14.2. Registro de Personas — INT-03: consulta de cuota saliente

Colecturía consume el servicio de Grupo 2 con la credencial emitida por ellos.

```http
GET https://10.77.2.10:9443/api/v1/estudiantes/ST24001/cuota-mensual
Authorization: Bearer <REGISTRO_PERSONAS_CLAVE_EXTERNA>
Accept: application/json
```

Alternativa institucional documentada por Grupo 2: `https://registro.campus.dpdns.org:8443/api/v1/estudiantes/{identificador}/cuota-mensual`. El despliegue del Grupo 5 usa el acceso directo por VPN y su CA. Documentación de Grupo 2: `https://registro.campus.dpdns.org:8443/api/docs`.

Respuesta de ejemplo:

```json
{
  "identificador": "ST24001",
  "estado": "ACTIVO",
  "cuota_mensual": 25.0,
  "calidad": "ESTUDIANTE",
  "cum": 8.5
}
```

Grupo 2 documenta también `ST00003` con cuota cero, `DO24001` con 422 por datos académicos incompletos, 404 para un identificador inexistente y 401 para credencial inválida. El endpoint `/datos-academicos` no está autorizado para Colecturía.

Los operadores `COLECTOR` y `COLECTOR_GENERAL` utilizan las rutas internas:

| Método | Ruta | Función |
|---|---|---|
| GET | `/api/v1/mensualidades/cuota/{identificador}` | Consultar cuota oficial para un estudiante local activo |
| POST | `/api/v1/mensualidades/generar` | Generar obligación mensual con sesión y CSRF |

Cuerpo ilustrativo para diciembre de 2026 (adaptar al mes actual y vencimiento válido):

```json
{
  "identificador": "ST24001",
  "periodo": "2026-12",
  "fechaVencimiento": "2026-12-31"
}
```

El frontend no envía el monto. El backend obtiene el importe del Grupo 2, verifica el estudiante, aplica las restricciones de periodo y vencimiento, e inserta la referencia `MENSUALIDAD:AAAA-MM`. Un índice único por persona y referencia evita duplicados entre nodos. Una obligación nueva devuelve 201; una existente devuelve 200 con `creada: false`. La cuota cero no genera deuda. La creación registra auditoría.

Si Grupo 2 está apagado, no se generan nuevas mensualidades ni se consulta la cuota oficial, pero las obligaciones ya almacenadas pueden consultarse y cobrarse si el resto de la infraestructura está disponible. El manejo actual puede agrupar diferentes fallos del servicio remoto bajo un 503 genérico; revisar la causa en el servicio externo sin imprimir tokens.

### 14.3. Registro de Personas — verificación de pago de carné

Ruta prevista en el código de integración:

```http
GET /api/v1/integraciones/registro-personas/pago-carnet?carnet=ST24001&referencia=REFERENCIA_RENOVACION_VALIDADA
Authorization: Bearer <REGISTRO_PERSONAS_API_KEY>
```

Respuesta prevista: `{"carnet":"ST24001","referencia":"REFERENCIA_RENOVACION_VALIDADA","pagado":false}`. La verificación debe comprobar el derecho de carné vinculado a esa referencia y un pago vigente no anulado. Esta ruta y la generación del derecho asociado a una renovación concreta requieren validación conjunta adicional antes de considerarse cerradas.

### 14.4. Biblioteca (Grupo 4)

Biblioteca consume Colecturía mediante `X-API-Key`; usa la CA pública de Nginx para validar HTTPS.

**Consulta de solvencia:**

```http
GET /api/v1/integraciones/solvencia/BIBTEST001
X-API-Key: <BIBLIOTECA_API_KEY>
```

Filtro opcional por `concepto` (uno o varios: `GENERAL`, `MATRICULA`, `MENSUALIDAD`, `MULTA_BIBLIOTECA`, `CARNET`). Respuesta con la estructura `solvente`, `totalDeuda` y `rubros`. Sin filtro se consultan obligaciones pendientes generales.

**Registro de multa:**

```http
POST /api/v1/integraciones/biblioteca/multas
X-API-Key: <BIBLIOTECA_API_KEY>
Idempotency-Key: biblioteca-prestamo-prueba-001
Content-Type: application/json
```

```json
{
  "identificador": "BIBTEST002",
  "calidad": "ESTUDIANTE",
  "dias_retraso": 3,
  "referencia_prestamo": "PRESTAMO-PRUEBA-001"
}
```

Respuesta ilustrativa, suponiendo una tarifa de prueba vigente de $2.50/día:

```json
{
  "fine_id": "UUID_DE_LA_OBLIGACION",
  "monto": 7.50,
  "estado": "PENDIENTE"
}
```

201 para creación; 200 para repetición idéntica aceptada; 409 ante conflicto de idempotencia. El monto se determina con la tarifa vigente del catálogo, no con una cantidad arbitraria enviada por Biblioteca. Usar una referencia distinta para cada nuevo préstamo y conservar la misma clave en un reintento de la misma operación.

### 14.5. Mensajería (Grupo 7)

Colecturía envía confirmaciones de cobro al servicio externo:

```http
POST https://10.77.7.70:9443/api/v1/integracion/notificaciones
X-API-Key: <NOTIFICACIONES_API_KEY>
Content-Type: application/json
```

El mensaje incluye `origen`, `asunto`, `cuerpo`, `destinatario` y `clave_idempotencia` (formato `colecturia-cobro-<UUID>`). El destinatario debe estar autorizado para las pruebas. El cobro y la entrada de outbox en `notificacion` se guardan transaccionalmente; el envío posterior se procesa con reservas, reintentos y control de concurrencia. Que Mensajería no esté disponible no debe deshacer un cobro confirmado. Una aceptación HTTP del proveedor no equivale por sí sola a la entrega del correo.

### 14.6. Rutas de la aplicación

Resumen de rutas principales (consultar los controladores y `SeguridadCampusConfig` del commit para el contrato completo):

| Método | Ruta |
|---|---|
| GET | `/oauth2/authorization/campus` |
| GET | `/api/v1/sesion/me` |
| GET | `/api/v1/sesion/csrf` |
| POST | `/api/v1/sesion/logout` |
| GET | `/api/v1/estado-cuenta` y `/api/v1/estado-cuenta/{personaId}` |
| GET | `/api/v1/solvencia/{personaId}` (consulta interna, distinta de INT-01) |
| GET, POST | `/api/v1/cobros` |
| GET | `/api/v1/cobros/{cobroId}` y `/api/v1/cobros/{cobroId}/pdf` |
| POST | `/api/v1/cobros/{cobroId}/anulacion` |
| POST | `/api/v1/turnos-caja` |
| GET | `/api/v1/turnos-caja/actual` y `/api/v1/turnos-caja/{turnoId}` |
| POST | `/api/v1/turnos-caja/{turnoId}/cierre` |
| GET | `/api/v1/catalogo/aranceles` y `/api/v1/catalogo/aranceles/{arancelId}/tarifas` |
| POST, PATCH | `/api/v1/catalogo/aranceles` y sus subrutas de administración |
| GET | `/api/v1/reportes/recaudacion` |
| GET | `/api/v1/public/qr/{qrUuid}` (sin sesión) |

Para las operaciones internas, iniciar sesión mediante Campus y usar la cookie de sesión. Obtener `/api/v1/sesion/csrf` y enviar el token con el nombre de cabecera devuelto para operaciones de escritura. Para registro de cobros utilizar la clave de idempotencia que exige el contrato del controlador. No usar el token de un módulo externo como sustituto de una sesión de operador.

## 15. Pruebas y verificación

### 15.1. Pruebas automatizadas

Desde `backend`, con JDK 21:

```powershell
.\mvnw.cmd "-Dtest=MultaServiceTests,SolvenciaIntegracionServiceTests,RegistroPersonasServiceTests,GeneracionMensualidadServiceTests,MensualidadOperacionServiceTests" test
```

Se reportaron 47 pruebas de este conjunto con cero fallos, errores y omisiones en la sesión de trabajo del 12/12/2026. Volver a ejecutarlas sobre el commit final; no todas las copias antiguas contienen esas clases. Para una ejecución completa:

```powershell
.\mvnw.cmd test
```

Configurar cualquier dependencia de pruebas contra un ambiente separado, no contra la base compartida con datos de la demo. Las pruebas con mocks no sustituyen las pruebas HTTP, transacciones reales, rollback y concurrencia.

### 15.2. Pruebas de instalación y autorización

1. Validar conexión VPN, PostgreSQL y Redis desde cada nodo.
2. Abrir `https://10.77.5.10:8090/` en el navegador sin avisos TLS.
3. Iniciar sesión con una cuenta Campus vinculada; revisar `/api/v1/sesion/me` y roles efectivos.
4. Comprobar menús y restricciones de los cuatro roles, también mediante acceso directo a API.
5. Abrir turno de caja, consultar obligaciones, registrar un cobro de prueba y descargar el PDF.
6. Consultar el QR sin sesión. Verificar los efectos de una anulación autorizada y la auditoría.
7. Cerrar sesión y comprobar que una ruta protegida devuelve 401 al reintentar sin sesión.

### 15.3. Bruno: pruebas de integraciones

Crear una colección local con la URL base y credenciales privadas, configurar confianza TLS en el cliente y no guardar/exportar los tokens al repositorio. Para Registro de Personas entrante, seleccionar Bearer Token; para Biblioteca, añadir la cabecera `X-API-Key`. Para consultar Grupo 2 desde Colecturía, emplear **la otra** credencial.

| Prueba | Resultado esperado |
|---|---|
| INT-01: titular válido sin deuda | 200, `solvente: true`, rubros vacíos |
| INT-01: titular válido con deuda | 200, `solvente: false`, monto y rubros coherentes |
| INT-01: titular no registrado | 404; el cliente bloquea el trámite |
| INT-01: token incorrecto | 401 |
| INT-01: estudiante y docente, emisión y renovación | 200 para titulares válidos; verificar reglas acordadas |
| INT-03: ST24001 | Cuota $25 según ficha de prueba vigente |
| INT-03: ST00003 | Cuota cero; no generar obligación |
| INT-03: titular inexistente, 422, 401 o caída | No generar deuda con importe desconocido |
| Mensualidad repetida | Una sola obligación por titular y periodo |
| Biblioteca: multa nueva/repetición/conflicto | 201 / 200 / 409 según corresponda |
| Mensajería: cobro con destinatario autorizado | Outbox procesada y evidencia del correo cuando corresponda |
| Pago de carné | Verificar sin pagar, pagado y anulado; pendiente de cierre conjunto |

Usar los endpoints GET para pruebas repetidas del balanceador. Para POST de cobros/multas, coordinar referencias de prueba y comprobar idempotencia; no repetir escrituras indiscriminadamente. Capturar método, URL sin secretos, HTTP, cuerpo sanitizado, fecha, duración y `X-Campus-Node` si está habilitado.

### 15.4. Sesiones distribuidas y balanceo

Iniciar sesión una vez. Desde las herramientas del navegador (F12 → Red), revisar varias llamadas a `/api/v1/sesion/me` y a una consulta de negocio. Las respuestas deben seguir siendo válidas al cambiar `X-Campus-Node`.

En Bruno, repetir solicitudes GET de solvencia con un titular válido hasta observar cada nodo habilitado. Comprobar además una consulta de cuota saliente desde cada nodo, mediante una sesión autorizada, y una solicitud de Biblioteca. Si un nodo no responde correctamente, marcarlo `down` hasta corregirlo.

Detener **una instancia de prueba** con `Ctrl+C` y comprobar que nuevas solicitudes siguen funcionando en las demás. Repetir de forma controlada dejando al menos una instancia disponible. No detener Redis, PostgreSQL, Nginx o el procesador de notificaciones en medio de una operación real. La detección de fallos no es instantánea; una operación en curso puede fallar y debe reconciliarse antes de repetirla.

### 15.5. Verificar integridad en PostgreSQL

Consultas de lectura útiles para la demo:

```sql
-- Verificación de personas
SELECT carnet,nombre,calidad,activo FROM persona ORDER BY carnet;

-- Mensualidades duplicadas (esperado: ninguna fila)
SELECT persona_id,referencia_origen,COUNT(*)
FROM obligacion
WHERE referencia_origen LIKE 'MENSUALIDAD:%'
GROUP BY persona_id,referencia_origen HAVING COUNT(*)>1;

-- Estado de cuenta de un titular de prueba
SELECT p.carnet,a.nombre AS concepto,o.monto,o.estado,o.referencia_origen
FROM obligacion o JOIN persona p ON p.id=o.persona_id
JOIN arancel a ON a.id=o.arancel_id
WHERE p.carnet='ST24001' ORDER BY o.fecha_emision DESC;

-- Estado de outbox sin mostrar destinatarios ni mensajes
SELECT estado,COUNT(*) FROM notificacion GROUP BY estado ORDER BY estado;

-- Auditoría reciente (sin contenido JSON sensible)
SELECT accion,entidad,entidad_id,creado_en
FROM evento_auditoria ORDER BY creado_en DESC LIMIT 20;
```

No borrar obligaciones pagadas, comprobantes o registros de auditoría para repetir una demo. Utilizar datos de prueba controlados y las operaciones autorizadas de anulación cuando corresponda.

## 16. Operación diaria y solución de problemas

### Orden de encendido

1. Conectar SoftEther en los equipos.
2. Iniciar Docker, PostgreSQL y Redis en `.14`; comprobar conectividad y credenciales.
3. Comprobar disponibilidad de Campus y los módulos externos necesarios.
4. Cargar variables de entorno, arrancar los backends y verificar el nodo emisor de Mensajería.
5. Arrancar React en `.14`.
6. Validar/iniciar Nginx en `.10` y habilitar solo nodos preparados.
7. Realizar login, pruebas rápidas de API y revisión de logs.

Para apagar, retirar los nodos del balanceador o interrumpir el ingreso de nuevas operaciones de forma controlada; detener frontend/backend, cerrar Nginx ordenadamente y apagar los contenedores cuando no haya operaciones pendientes. Conservar volúmenes y backups.

### Diagnóstico rápido

| Síntoma | Revisar |
|---|---|
| Nginx no inicia / bind error | VPN activa, IP asignada, puerto 8090 ocupado, rutas de certificado y configuración `-t` |
| 502 Bad Gateway | Spring Boot/Vite apagados, firewall, IP/puerto incorrectos, nodo no preparado |
| 504 Gateway Timeout | Nodo lento, dependencia externa o DB; revisar logs y tiempos antes de reintentar escrituras |
| 401 intermitente en integraciones | Tokens distintos o faltantes en algún nodo; comparar configuración privada y `X-Campus-Node` |
| 401 en `/sesion/me` sin cookie | Esperado sin sesión; si ya se inició, revisar cookie, Redis y namespace |
| 403 | Rol no permitido, identidad local no vinculada, CSRF faltante o credencial de otro módulo |
| 404 en INT-01 | Titular inexistente o ruta/versión incorrecta; probar titular válido conocido y consultar `persona` |
| 503 al consultar cuota | Grupo 2 caído, error TLS, token expirado/rotado, titular no registrado o datos incompletos; probar el endpoint externo directamente |
| 429 | Rate limit de Nginx; reducir frecuencia de pruebas |
| `PKIX path building failed` | CA incorrecta, vencida o TrustStore no aplicado en el proceso Java |
| `invalid_redirect_uri` | Callback no coincide exactamente con el registrado en Campus |
| Error al arrancar por issuer | VPN, disponibilidad de Campus, DNS/TLS o issuer incorrecto |
| Error de PostgreSQL / permiso denegado | Nombre de base, portproxy, usuario, contraseña, GRANT o migraciones pendientes |
| Error Redis / `NOAUTH` | IP, puerto, contraseña o conexión; revisar contenedor y variables |
| JAR no encontrado | Compilar desde `backend`, revisar `target` y nombre real |
| Error de npm / Vite | Ejecutar desde `frontend`, versión Node compatible y dependencias del lockfile |
| Certificado no confiable en navegador | Importar CA pública correcta, verificar SAN y vigencia, no saltar alertas |

Comandos útiles en Windows:

```powershell
Test-NetConnection 10.77.5.14 -Port 5433
Test-NetConnection 10.77.5.14 -Port 6379
Test-NetConnection 10.77.2.10 -Port 9443
Get-NetTCPConnection -State Listen -LocalPort 8082
Get-Content C:\nginx\logs\error.log -Tail 30
Get-Content C:\nginx\logs\access.log -Tail 20 -Wait
```

Ejecutar los comandos de Nginx en la laptop; los de escucha en el equipo que aloja el servicio. No incluir credenciales ni datos personales en capturas de diagnóstico.

## 17. Seguridad, limitaciones y estado

### Controles de seguridad

- HTTPS con certificados confiables; comunicación institucional por VPN.
- OAuth2/OIDC con Campus; autorización efectiva por roles y asociación de identidad local.
- Cookies seguras y CSRF en operaciones de usuario; credenciales de servicio separadas para integraciones.
- Base de datos y Redis no publicados a Internet; firewall limitado a IP de nodos autorizados.
- Usuario PostgreSQL sin privilegios de superusuario; inicialización SQL desactivada en las instancias.
- Rate limiting de API y cabeceras de seguridad en Nginx.
- Restricciones SQL e idempotencia para operaciones financieras; auditoría y outbox transaccional.
- No registrar secretos, tokens, cookies de sesión ni datos sensibles; rotar credenciales si se exponen.

### Limitaciones conocidas

- Nginx, PostgreSQL, Redis y el frontend central son puntos únicos de fallo. El balanceo de Spring Boot no equivale a alta disponibilidad de todo el sistema.
- PostgreSQL y Redis utilizan el transporte TCP dentro de la VPN de laboratorio. Un ambiente productivo necesita TLS de datos, gestión de secretos, backups verificados, monitoreo, aislamiento y políticas de acceso adicionales.
- El arranque de `campus` puede depender del descubrimiento OIDC y de que Grupo 1 esté disponible.
- No existe sincronización automática completa de titulares con Registro de Personas. Validar carnet, calidad y estado antes de dar de alta a una persona.
- La generación de mensualidades depende del Grupo 2; las obligaciones existentes se pueden cobrar sin consultarlo nuevamente.
- El tratamiento definitivo de solvencia por trámite, la verificación completa de pago de carné, las diferencias entre errores remotos y la causa de un 504 observado requieren cierre o pruebas adicionales.
- Si se cae Mensajería, el procesador activo necesita recuperarse para despachar la outbox. La recepción de un 2xx no garantiza entrega final al destinatario.
- El despliegue institucional por dominio debe confirmarse con coordinación y Campus. Las pruebas directas por IP no sustituyen esa verificación.

### Estado de verificación a la fecha de referencia

| Elemento | Evidencia de la sesión del proyecto |
|---|---|
| Campus y roles | Inicio de sesión, autorización y sesiones distribuidas probados previamente |
| Balanceo | Round robin y failover probados con nodos previos; los cinco nodos previstos deben validarse nuevamente |
| Biblioteca | Prueba conjunta de consulta y multa reportada exitosa; no asumir cobertura de todos los escenarios de concurrencia |
| Mensajería | Confirmación de pago aceptada y correo de prueba recibido |
| Grupo 2 INT-01 | HTTP 200 para ST24077 y otras pruebas de integración reportadas; 404 de titulares ausentes identificado |
| Grupo 2 INT-03 | Consulta de cuota oficial y generación/cobro de mensualidad de ST24001 probados; se confirmó una sola obligación y auditoría |
| Pruebas automatizadas | 47 pruebas reportadas exitosas del conjunto de servicios indicado; repetir con commit final |
| Pago de carné y reglas finales | Pendientes de validación integral |

No se ha ejecutado esta instalación desde cero en el entorno de generación de este README. El código disponible para revisar se encontraba en varias copias de etapas distintas; por ello el responsable del repositorio debe confirmar el commit integrado definitivo, nombres de migraciones, propiedades, certificados, tarifas y configuración Nginx efectiva antes de publicar el documento como instrucciones finales de producción.

## 18. Contribuciones

- Trabajar en una rama de desarrollo y abrir una revisión antes de fusionar cambios.
- No editar directamente el esquema compartido sin coordinar migraciones y respaldos.
- Incluir pruebas de autorización, casos negativos, idempotencia y concurrencia cuando corresponda.
- Actualizar este README si cambian los contratos de API, variables, perfiles o infraestructura.
- Mantener fuera de Git los secretos, archivos `.env` privados, claves TLS, TrustStores locales, copias de bases de datos, `backend/target`, `frontend/node_modules` y artefactos de ejecución. Versionar el Maven Wrapper y el lockfile de npm.

**Equipo:** Grupo 05 — Colecturía, TPI115, Universidad de El Salvador.  

