
# Proyecto PPI115 - Aplicación Web Progresiva Resiliente (Grupo 05)

Repositorio monorepo para la asignatura **Programación para Internet (PPI115) - Ciclo II-2026**, Universidad de El Salvador.

---

## Arquitectura y Stack Tecnológico Base

* **Frontend (PWA):** React + Vite + Tailwind CSS v4 + Workbox (`vite-plugin-pwa`).
* **Backend:** Java + Spring Boot 4.x + Spring Security + Spring Reactive Web (`WebClient`) + Resilience4j.
* **Persistencia y Sesiones (Pendiente de orquestación):** PostgreSQL + Spring Data JPA y Redis + Spring Session.
* **Infraestructura y Balanceo (Pendiente de orquestación):** Docker, Docker Compose y Nginx (terminación TLS/HTTPS y balanceo de carga).

---

## Estructura Actual del Repositorio

```text
proyecto-ppi115/
├── backend/                  # Módulo Maven con Spring Boot 4.x
│   ├── src/main/java/.../BackendApplication.java
│   ├── src/main/resources/application.properties
│   └── pom.xml
└── frontend/                 # Proyecto Vite con React, Tailwind y Workbox
    ├── public/
    ├── src/index.css
    ├── .env.example
    ├── package.json
    └── vite.config.js

```

---

## Resumen de Configuración Realizada

### 1. Frontend (`frontend/`)

* **Inicialización:** Proyecto creado con `npm create vite@latest frontend -- --template react` utilizando **ESLint** como linter.
* **Estilos:** Instalación y registro de **Tailwind CSS v4** mediante `@tailwindcss/vite` en `vite.config.js` e importado en `src/index.css` (`@import "tailwindcss";`).
* **PWA y Modo Offline:** Instalación de `vite-plugin-pwa` y `workbox-window`. Configurado en `vite.config.js` con registro automático (`autoUpdate`), manifiesto web básico y precarga de recursos estáticos (`**/*.{js,css,html,ico,png,svg}`). *(Nota: Los íconos `pwa-192x192.png` y `pwa-512x512.png` en `public/` quedan pendientes para la demostración final de instalación).*
* **Variables de Entorno:** Archivo `.env.example` creado con `VITE_API_BASE_URL` y `VITE_CDN_ASSETS_URL` para preparar la separación entre entornos de Internet e Intranet sin modificar código.

### 2. Backend (`backend/`)

* **Inicialización:** Módulo Maven creado desde Spring Initializr dentro de IntelliJ IDEA con **Spring Boot 4.x**.
* **Dependencias Activas:**
* `spring-boot-starter-webmvc` (APIs RESTful)
* `spring-boot-starter-webflux` (`WebClient` reactivo)
* `spring-boot-starter-security` y `spring-boot-starter-oauth2-client`
* `spring-cloud-starter-circuitbreaker-resilience4j`
* `spring-boot-starter-actuator`


* **Persistencia local:** Las dependencias de Spring Data JPA y PostgreSQL están activas. El backend crea las tablas mediante `backend/src/main/resources/db/schema.sql`. La integración de Redis queda pendiente.

---

## Ejecución en Entorno Local (Estado Actual)

### Requisitos previos

* Java JDK 21 y `JAVA_HOME` configurado; Maven Wrapper incluido en el backend
* PostgreSQL y la base de datos `colecturia_db`
* Node.js (versión LTS) y npm
* IntelliJ IDEA

### Levantar el Backend

1. Desde una terminal PowerShell en la raíz del proyecto, ejecutar `.\backend\run-local.ps1`.
2. Introducir la contraseña local de PostgreSQL cuando la terminal la solicite.
3. Esperar `Started BackendApplication` y actualizar las tablas en pgAdmin.
4. La API escucha en `http://localhost:8081` y valida access tokens de Keycloak. Sin token, las rutas protegidas devuelven 401 en JSON.

Consulta [la guía del backend](backend/README.md) para configurar otro usuario, ejecutar desde el IDE o verificar la compilación.

### Levantar el Frontend

1. Abrir una terminal en la carpeta `frontend/`:
```bash
cd frontend
npm install
npm run dev

```


2. Verificar en navegador: `http://localhost:5173`.

---

## Próximos Pasos (Pendientes)

* [ ] Configurar CORS, JWT y validación 2FA (TOTP con Google Authenticator) en Spring Security.
* [ ] Implementar endpoint de prueba protegido y servicio externo con `WebClient` + `Resilience4j` (Circuit Breaker).
* [x] Activar PostgreSQL y los scripts iniciales de tablas.
* [ ] Integrar Redis para sesiones compartidas.
* [ ] Crear `Dockerfile` (backend/frontend), `nginx.conf` (SSL/TLS y balanceo de carga) y `docker-compose.yml` para orquestar los 3 nodos.
* [ ] Agregar íconos PNG (`192x192` y `512x512`) en `frontend/public/` para habilitar la instalación de la PWA.

