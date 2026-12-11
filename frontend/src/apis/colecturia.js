
export class ErrorApi extends Error {
  constructor(mensaje, estado) {
    super(mensaje);
    this.estado = estado;
  }
}

async function comprobarRespuesta(respuesta) {
  if (!respuesta.ok) {
    const detalle = await respuesta.json().catch(() => null);

    throw new ErrorApi(
        detalle?.message ||
        detalle?.error ||
        `La API respondio HTTP ${respuesta.status}.`,
        respuesta.status
    );
  }
}

export async function obtenerCsrf(signal) {
  const respuesta = await fetch('/api/v1/sesion/csrf', {
    method: 'GET',
    credentials: 'same-origin',
    cache: 'no-store',
    signal
  });

  await comprobarRespuesta(respuesta);

  const csrf = await respuesta.json();

  if (!csrf.headerName || !csrf.token) {
    throw new ErrorApi('El token CSRF recibido no es valido.', 0);
  }

  return csrf;
}

export async function solicitar(
    ruta,
    {
      metodo = 'GET',
      cuerpo,
      publica = false,
      archivo = false,
      signal,
      cabeceras = {}
    } = {}
) {
  const method = metodo.toUpperCase();
  const headers = { ...cabeceras };

  // No aceptar identificadores de operadores manuales.
  for (const nombre of Object.keys(headers)) {
    if (nombre.toLowerCase() === 'x-operador-local') {
      delete headers[nombre];
    }
  }

  if (cuerpo !== undefined) {
    headers['Content-Type'] = 'application/json';
  }

  const requiereCsrf = ![
    'GET', 'HEAD', 'OPTIONS', 'TRACE'
  ].includes(method);

  let respuesta;

  try {
    if (requiereCsrf) {
      const csrf = await obtenerCsrf(signal);
      headers[csrf.headerName] = csrf.token;
    }

    respuesta = await fetch(`/api/v1${ruta}`, {
      method,
      headers,
      body: cuerpo === undefined
          ? undefined
          : JSON.stringify(cuerpo),
      cache: 'no-store',
      credentials: publica && !requiereCsrf
          ? 'omit'
          : 'same-origin',
      signal
    });

  } catch (error) {
    if (error.name === 'AbortError') throw error;
    if (error instanceof ErrorApi) throw error;

    throw new ErrorApi(
        'No se pudo conectar con la API. Comprueba que el backend este encendido.',
        0
    );
  }

  await comprobarRespuesta(respuesta);

  if (archivo) {
    return respuesta.blob();
  }

  return respuesta.status === 204
      ? null
      : respuesta.json();
}

export async function descargarComprobante(id) {
  const archivo = await solicitar(
      `/cobros/${encodeURIComponent(id)}/pdf`,
      { archivo: true }
  );

  const url = URL.createObjectURL(archivo);
  const enlace = document.createElement('a');

  enlace.href = url;
  enlace.download = `comprobante-${id}.pdf`;
  enlace.click();

  setTimeout(() => URL.revokeObjectURL(url), 10000);
}

export function nuevaClave() {
  if (crypto.randomUUID) {
    return crypto.randomUUID();
  }

  const bytes = crypto.getRandomValues(new Uint8Array(16));

  bytes[6] = (bytes[6] & 15) | 64;
  bytes[8] = (bytes[8] & 63) | 128;

  const hex = Array.from(
      bytes,
      n => n.toString(16).padStart(2, '0')
  ).join('');

  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

