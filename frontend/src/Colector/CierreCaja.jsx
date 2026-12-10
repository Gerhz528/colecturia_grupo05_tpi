import { useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';
import { useApiConsulta } from '../hooks/useApiConsulta';
import { solicitar } from '../apis/colecturia';
import { Aviso, Panel, RequiereOperador } from '../components/OperacionUi';
import TurnoCajaPanel from '../components/TurnoCajaPanel';
import { centavos, dinero, fecha } from '../lib/formato';

const denominaciones = [10000, 5000, 2000, 1000, 500, 100, 25, 10, 5, 1];

export default function CierreCaja() {
  const { usuario, caja } = useAuthStore();
  const [parametros, cambiarParametros] = useSearchParams();
  const id = parametros.get('turno');
  return <RequiereOperador><Arqueo key={`${usuario?.id}|${caja}|${id}`} caja={caja} id={id} alCerrar={(turno) => cambiarParametros({ turno })} /></RequiereOperador>;
}

function Arqueo({ caja, id, alCerrar }) {
  const consulta = useApiConsulta(id ? `/turnos-caja/${encodeURIComponent(id)}` : `/turnos-caja/actual?caja=${encodeURIComponent(caja)}`);
  const [conteo, cambiarConteo] = useState({});
  const [observacion, cambiarObservacion] = useState('');
  const [error, cambiarError] = useState('');
  const [ocupado, cambiarOcupado] = useState(false);
  const enviando = useRef(false);
  const totalCentavos = denominaciones.reduce((total, valor) => total + valor * (conteo[valor] || 0), 0);
  const turno = consulta.datos;
  const diferencia = turno ? totalCentavos - centavos(turno.totalEfectivo) : 0;
  async function cerrar(e) {
    e.preventDefault(); if (enviando.current || !turno || turno.estado !== 'ABIERTO') return;
    cambiarError('');
    if (diferencia !== 0 && !observacion.trim()) { cambiarError('Explica la diferencia de efectivo antes de cerrar la caja.'); return; }
    enviando.current = true; cambiarOcupado(true);
    try {
      const respuesta = await solicitar(`/turnos-caja/${turno.turnoCajaId}/cierre`, { metodo: 'POST', cuerpo: { efectivoContado: totalCentavos / 100, observacion: observacion.trim() } });
      alCerrar(respuesta.turnoCajaId);
    } catch (e) { cambiarError(e.message); consulta.refrescar(); }
    finally { enviando.current = false; cambiarOcupado(false); }
  }
  return <><TurnoCajaPanel onCambio={consulta.refrescar} /><Panel titulo="Cierre y arqueo de caja">
    {consulta.cargando && <Aviso>Consultando movimientos del turno…</Aviso>}
    <Aviso error={consulta.error?.estado !== 404}>{consulta.error?.estado === 404 ? 'No hay un turno abierto para esta caja. Puedes abrirlo en el panel superior.' : consulta.error?.message}</Aviso>
    {turno && <><p className="font-semibold">{turno.caja} · {turno.estado} · {fecha(turno.fecha)}</p><p className="mb-4 break-all font-mono text-xs">{turno.turnoCajaId}</p>
      <div className="grid gap-3 sm:grid-cols-4">{[['Efectivo', turno.totalEfectivo], ['Cheque', turno.totalCheque], ['Tarjeta', turno.totalTarjeta], ['Total cobrado', turno.totalCobrado]].map(([nombre, valor]) => <div key={nombre} className="rounded-lg bg-slate-100 p-3"><p className="text-sm">{nombre}</p><strong className="text-xl">{dinero(valor)}</strong></div>)}</div>
      {turno.estado === 'CERRADO' ? <div className="mt-5 rounded-lg bg-emerald-50 p-4 text-emerald-950"><strong>Caja cerrada</strong><p>Cierre: {fecha(turno.cerradoEn)}</p><p>Efectivo contado: {dinero(turno.efectivoContado)}</p><p>Diferencia: {dinero(turno.diferenciaEfectivo)}</p><p>{turno.observacionCierre}</p><Link className="mt-3 inline-block underline" to="/caja/cierre">Consultar turno abierto de la caja actual</Link></div> : <form onSubmit={cerrar}>
        <p className="my-5 text-sm text-slate-600">Cuenta el efectivo correspondiente a los cobros del turno. El arqueo no incluye fondos iniciales, retiros ni devoluciones.</p>
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">{denominaciones.map((valor) => <label key={valor} className="rounded-lg border border-slate-200 p-3 text-sm">{dinero(valor / 100)}<input aria-label={`Cantidad de ${dinero(valor / 100)}`} type="number" min="0" max="1000000" step="1" value={conteo[valor] || 0} disabled={ocupado} onChange={(e) => cambiarConteo((actual) => ({ ...actual, [valor]: Math.max(0, Math.min(1000000, Math.trunc(Number(e.target.value) || 0))) }))} className="mt-1 w-full rounded border border-slate-300 p-2" /></label>)}</div>
        <div className="my-5 flex flex-wrap justify-between gap-3"><strong>Efectivo contado: {dinero(totalCentavos / 100)}</strong><strong className={diferencia === 0 ? 'text-emerald-800' : 'text-rose-800'}>Diferencia: {dinero(diferencia / 100)}</strong></div>
        <label className="block text-sm">Observación del cierre{diferencia !== 0 ? ' (obligatoria por la diferencia)' : ''}<textarea required={diferencia !== 0} maxLength={1000} value={observacion} onChange={(e) => cambiarObservacion(e.target.value)} disabled={ocupado} className="mt-1 block w-full rounded-lg border border-slate-300 p-3" /></label>
        <button disabled={ocupado} className="mt-5 rounded-lg bg-red-900 px-5 py-3 font-bold text-white disabled:opacity-40">{ocupado ? 'Cerrando caja…' : 'Confirmar cierre de caja'}</button>
      </form>}</>}
    <Aviso error>{error}</Aviso></Panel></>;
}
