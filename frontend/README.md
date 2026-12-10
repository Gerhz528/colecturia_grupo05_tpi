# Frontend de Colecturía

## Integración de vistas

Se incorporan las vistas de Katya desde `frontend-K`, incluidos los avances de Administración y Colector General. Las operaciones de caja se conectan ahora a la API real.

- El modo actual abre directamente `/inicio`, sin pantalla de inicio de sesión.
- El selector superior obtiene usuarios existentes y activos con rol `COLECTOR` o `COLECTOR_GENERAL` desde `GET /api/v1/local/operadores`. No crea usuarios ni asigna roles.
- La selección identifica al operador para las transacciones y la auditoría; no es autenticación. El adaptador del backend existe solamente bajo `dev-local` y se excluye cuando está activo `oidc`.
- Consulta por carnet, apertura de caja, cobro, historial paginado, PDF, QR público y arqueo/cierre utilizan PostgreSQL a través de la API. Ya no usan las bases simuladas de las vistas.
- La clave y el cuerpo de un cobro pendiente se conservan en el navegador hasta recibir confirmación. El reintento usa la misma clave y los mismos datos.
- `/admin/catalogo` consulta aranceles y tarifas reales. Permite buscar por nombre, filtrar activos/inactivos, paginar y evaluar la vigencia de las tarifas para una fecha. Se accede desde **Catálogo de aranceles** y no requiere abrir un turno.
- Los archivos de las demás vistas se conservan. La creación y edición del catálogo, anulaciones, reportes, administración y portal personal siguen pendientes y no se presentan como operaciones integradas.
- `AccesoColecturia.jsx` y los servicios OIDC/Redis de Gerson se conservan para retomar esa integración posteriormente.

## Prueba manual sobre la base de trabajo

1. Desde la raíz, inicia el backend con `powershell.exe -NoProfile -ExecutionPolicy Bypass -File ".\backend\run-local.ps1"`. Selecciona `dev-local` automáticamente y solicita la contraseña local de PostgreSQL.
2. Desde `frontend`, ejecuta `npm.cmd run dev`. Vite usa el puerto 5173 y dirige `/api` al backend en 8081. Si 5173 está ocupado, conserva una sola instancia de Vite.
3. Abre `http://localhost:5173/inicio` y selecciona un operador. Si no hay operadores disponibles, revisa los usuarios y roles ya existentes en la base; la aplicación no los inventa ni los carga automáticamente.
4. Indica el nombre de caja y pulsa **Consultar caja**. Si no hay un turno abierto, pulsa **Abrir caja**. Se conserva un turno por caja y día; una caja cerrada no puede reabrirse ese mismo día.
5. En **Consultar cuenta titular**, escribe el carnet real de una persona que tenga obligaciones pendientes.
6. Pulsa **Ir a cobrar**, selecciona las obligaciones y el medio de pago. En efectivo indica cuánto recibiste; cheque y tarjeta requieren referencia. Confirma el cobro.
7. Descarga el PDF, abre la verificación QR y consulta el historial. Recarga la cuenta: la obligación debe haber dejado de aparecer como pendiente.
8. En **Cierre y arqueo**, cuenta el efectivo de los cobros del turno. Cheque y tarjeta se muestran aparte. Si hay diferencia, explica el motivo y confirma el cierre.
9. En **Catálogo de aranceles**, busca un concepto y pulsa **Ver tarifas**. Revisa montos, calidad institucional y fechas. Cambia la fecha de consulta para comprobar las etiquetas `VIGENTE`, `VENCIDA` y `FUTURA`; `INCONSISTENTE` identifica un rango de fechas incorrecto. El estado activo/inactivo del arancel se muestra aparte. Si la base no tiene registros, la vista indica que no hay resultados.

Los POST guardan registros en la base configurada en el backend. Antes de cobrar, utiliza una persona y obligación que el equipo haya destinado a la validación manual. No se agregan tablas ni migraciones en esta integración.

Desde esta carpeta, ejecuta `npm ci` para instalar las dependencias, `npm run dev` para abrir el frontend y `npm run build` para comprobar la compilación.

Se mantienen `oidc-client-ts` y `react-oidc-context`, junto con las dependencias de las vistas: `react-router-dom`, `qrcode.react` y `zustand`.

## React + Vite

This template provides a minimal setup to get React working in Vite with HMR and some ESLint rules.

Currently, two official plugins are available:

- [@vitejs/plugin-react](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react) uses [Oxc](https://oxc.rs)
- [@vitejs/plugin-react-swc](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react-swc) uses [SWC](https://swc.rs/)

## React Compiler

The React Compiler is not enabled on this template because of its impact on dev & build performances. To add it, see [this documentation](https://react.dev/learn/react-compiler/installation).

## Expanding the ESLint configuration

If you are developing a production application, we recommend using TypeScript with type-aware lint rules enabled. Check out the [TS template](https://github.com/vitejs/vite/tree/main/packages/create-vite/template-react-ts) for information on how to integrate TypeScript and [`typescript-eslint`](https://typescript-eslint.io) in your project.
