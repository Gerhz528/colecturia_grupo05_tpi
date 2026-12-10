import { useAuthStore } from '../store/authStore';

export class ErrorApi extends Error {
  constructor(mensaje, estado) { super(mensaje); this.estado = estado; }
}
export async function solicitar(ruta, { metodo = 'GET', cuerpo, publica = false, archivo = false, signal, cabeceras = {} } = {}) {
  const headers = { ...cabeceras };
  const operador = useAuthStore.getState().usuario?.id;
  if (!publica && operador) headers['X-Operador-Local'] = operador;
  if (cuerpo !== undefined) headers['Content-Type'] = 'application/json';
  let respuesta;
  try {
    respuesta = await fetch(`/api/v1${ruta}`, { method: metodo, headers,
      body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo), cache: 'no-store', credentials: 'omit', signal });
  } catch (error) {
    if (error.name === 'AbortError') throw error;
    throw new ErrorApi('No se pudo conectar con la API. Comprueba que el backend este encendido.', 0);
  }
  if (!respuesta.ok) {
    const detalle = await respuesta.json().catch(() => null);
    throw new ErrorApi(detalle?.message || detalle?.error || `La API respondio HTTP ${respuesta.status}.`, respuesta.status);
  }
  if (archivo) return respuesta.blob();
  return respuesta.status === 204 ? null : respuesta.json();
}
export async function descargarComprobante(id) {
  const archivo = await solicitar(`/cobros/${encodeURIComponent(id)}/pdf`, { archivo: true });
  const url = URL.createObjectURL(archivo);
  const enlace = document.createElement('a'); enlace.href = url; enlace.download = `comprobante-${id}.pdf`; enlace.click();
  setTimeout(() => URL.revokeObjectURL(url), 10000);
}
export function nuevaClave() {
  if (crypto.randomUUID) return crypto.randomUUID();
  const bytes = crypto.getRandomValues(new Uint8Array(16)); bytes[6] = (bytes[6] & 15) | 64; bytes[8] = (bytes[8] & 63) | 128;
  const hex = Array.from(bytes, (n) => n.toString(16).padStart(2, '0')).join('');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}
