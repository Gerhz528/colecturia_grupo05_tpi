# Frontend de Colecturía

## Integración de vistas

Se incorporan las vistas de Katya desde `frontend-K`, commit `5873032`.

- `/` y `/login` conservan el componente existente `AccesoColecturia` y su callback OIDC en `/`.
- Desde la portada, **Ver vistas de demostración con datos de prueba** abre `/inicio` con los paneles de Katya.
- Las vistas usan perfiles y datos sintéticos de `src/store/authStore.js`. El selector de perfiles y el cierre de sesión de esas vistas son de demostración; no cambian la sesión OIDC ni los permisos del backend.
- La conexión de esos formularios con el JWT real y con la API de cobros, turnos y comprobantes sigue pendiente.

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
