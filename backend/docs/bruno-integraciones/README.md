# Coleccion Bruno - Integraciones (Biblioteca y Registro de Personas)

## Variables de entorno requeridas antes de arrancar el backend

Configura las credenciales en la terminal antes de iniciar Spring Boot (no se guardan claves reales en el repositorio):

```powershell
$env:BIBLIOTECA_API_KEY = "tu-clave-biblioteca"
$env:REGISTRO_PERSONAS_API_KEY = "tu-clave-registro-personas"
```

## Endpoints incluidos

- `GET /api/v1/integraciones/solvencia/{identificador}`
  - Parametro opcional `concepto`: `GENERAL`, `MATRICULA`, `MENSUALIDAD`, `MULTA_BIBLIOTECA`, `CARNET` o lista separada por comas (ej. `MATRICULA,MENSUALIDAD,MULTA_BIBLIOTECA`).
  - Encabezado requerido: `X-API-Key` (`BIBLIOTECA_API_KEY` o `REGISTRO_PERSONAS_API_KEY`).
- `POST /api/v1/integraciones/biblioteca/multas`
  - Encabezados requeridos: `X-API-Key` (unicamente `BIBLIOTECA_API_KEY`) e `Idempotency-Key`.
  - Cuerpo JSON: `identificador`, `calidad`, `dias_retraso`, `referencia_prestamo`.
