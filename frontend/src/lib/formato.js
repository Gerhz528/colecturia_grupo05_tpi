export const dinero = (valor) => new Intl.NumberFormat('es-SV', { style: 'currency', currency: 'USD' }).format(Number(valor || 0));
export function fecha(valor) {
  if (!valor) return '—';
  const soloDia = /^\d{4}-\d{2}-\d{2}$/.test(valor);
  const dato = new Date(soloDia ? `${valor}T00:00:00` : valor);
  if (Number.isNaN(dato.getTime())) return valor;
  return new Intl.DateTimeFormat('es-SV', soloDia ? { dateStyle: 'medium' } : { dateStyle: 'medium', timeStyle: 'short' }).format(dato);
}
export const centavos = (valor) => Math.round(Number(valor || 0) * 100);
