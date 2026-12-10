import { useState } from 'react';
import { useAuthStore } from '../store/authStore';
import { useApiConsulta } from '../hooks/useApiConsulta';
import { solicitar } from '../apis/colecturia';
import { Aviso, Panel } from './OperacionUi';
import { dinero } from '../lib/formato';

export default function TurnoCajaPanel({ onCambio }) {
  const caja = useAuthStore((estado) => estado.caja);
  const [entrada, cambiarEntrada] = useState(caja);
  const [ocupado, cambiarOcupado] = useState(false);
  const [error, cambiarError] = useState('');
  const turno = useApiConsulta(`/turnos-caja/actual?caja=${encodeURIComponent(caja)}`);
  async function abrir() {
    cambiarOcupado(true); cambiarError('');
    try { await solicitar('/turnos-caja', { metodo: 'POST', cuerpo: { caja } }); turno.refrescar(); onCambio?.(); }
    catch (e) { cambiarError(e.message); } finally { cambiarOcupado(false); }
  }
  return <Panel titulo="Caja y turno"><form className="flex flex-wrap items-end gap-3" onSubmit={(e) => { e.preventDefault(); cambiarError(''); useAuthStore.getState().establecerCaja(entrada); }}>
    <label className="text-sm">Nombre de caja<input aria-label="Nombre de caja" required maxLength={20} value={entrada} onChange={(e) => cambiarEntrada(e.target.value)} className="ml-2 rounded-lg border border-slate-300 p-2 uppercase" /></label>
    <button className="rounded-lg border border-slate-300 px-3 py-2 text-sm">Consultar caja</button><button type="button" onClick={turno.refrescar} className="px-2 py-2 text-sm underline">Actualizar</button></form>
    {turno.cargando && <Aviso>Consultando turno de {caja}…</Aviso>}
    {turno.error?.estado === 404 && <div className="mt-4 flex flex-wrap items-center gap-3"><span className="text-sm">{caja} no tiene un turno abierto.</span><button type="button" onClick={abrir} disabled={ocupado} className="rounded-lg bg-emerald-700 px-4 py-2 text-sm font-bold text-white disabled:opacity-50">{ocupado ? 'Abriendo…' : 'Abrir caja'}</button></div>}
    {turno.error && turno.error.estado !== 404 && <Aviso error>{turno.error.message}</Aviso>}
    {turno.datos && <div className="mt-4 rounded-lg bg-emerald-50 p-3 text-sm text-emerald-950"><strong>{turno.datos.caja} · {turno.datos.estado}</strong><p className="break-all font-mono text-xs">Turno: {turno.datos.turnoCajaId}</p><p className="mt-1">Efectivo: {dinero(turno.datos.totalEfectivo)} · Cheque: {dinero(turno.datos.totalCheque)} · Tarjeta: {dinero(turno.datos.totalTarjeta)}</p></div>}
    <Aviso error>{error}</Aviso></Panel>;
}
