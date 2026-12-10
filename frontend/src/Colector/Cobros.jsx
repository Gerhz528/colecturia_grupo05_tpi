import { useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';
import { useApiConsulta } from '../hooks/useApiConsulta';
import { solicitar, nuevaClave } from '../apis/colecturia';
import { dinero, fecha, centavos } from '../lib/formato';
import { Aviso, Panel, RequiereOperador, Comprobante } from '../components/OperacionUi';
import TurnoCajaPanel from '../components/TurnoCajaPanel';

function leerPendiente(operador) {
  try { const p = JSON.parse(localStorage.getItem(`colecturia.pagoPendiente.${operador}`)); return p?.clave && p?.datos ? p : null; } catch { return null; }
}

export default function Cobros() {
  const operador = useAuthStore((estado) => estado.usuario?.id);
  return <RequiereOperador><FormularioCobro key={operador} operador={operador} /></RequiereOperador>;
}

function FormularioCobro({ operador }) {
  const caja = useAuthStore((estado) => estado.caja);
  const [parametros, cambiarParametros] = useSearchParams();
  const codigo = parametros.get('codigo') || '';
  const cuenta = useApiConsulta(codigo ? `/estado-cuenta?carnet=${encodeURIComponent(codigo)}` : null);
  const turno = useApiConsulta(`/turnos-caja/actual?caja=${encodeURIComponent(caja)}`);
  const [seleccion, cambiarSeleccion] = useState(null);
  const [medio, cambiarMedio] = useState('EFECTIVO');
  const [referencia, cambiarReferencia] = useState('');
  const [recibido, cambiarRecibido] = useState('');
  const [error, cambiarError] = useState('');
  const [ocupado, cambiarOcupado] = useState(false);
  const [comprobante, guardarComprobante] = useState(null);
  const [pendiente, guardarPendiente] = useState(() => leerPendiente(operador));
  const enviando = useRef(false);
  const obligaciones = cuenta.datos?.obligacionesPendientes || [];
  const ids = seleccion?.codigo === codigo ? seleccion.ids : obligaciones.map((o) => o.id);
  const elegidas = obligaciones.filter((o) => ids.includes(o.id));
  const totalCentavos = elegidas.reduce((suma, o) => suma + centavos(o.monto), 0);
  const cambio = recibido === '' ? null : centavos(recibido) - totalCentavos;
  const almacenamiento = `colecturia.pagoPendiente.${operador}`;

  function buscar(e) {
    e.preventDefault(); const valor = new FormData(e.currentTarget).get('carnet').trim();
    cambiarError(''); guardarComprobante(null); cambiarSeleccion(null);
    if (valor === codigo) cuenta.refrescar(); else cambiarParametros({ codigo: valor });
  }
  function marcar(id) { cambiarSeleccion({ codigo, ids: ids.includes(id) ? ids.filter((i) => i !== id) : [...ids, id] }); }
  async function enviar(intento) {
    if (enviando.current) return;
    enviando.current = true; cambiarOcupado(true); cambiarError('');
    try {
      const resultado = await solicitar('/cobros', { metodo: 'POST', cuerpo: intento.datos, cabeceras: { 'Idempotency-Key': intento.clave } });
      guardarComprobante(resultado); guardarPendiente(null);
      try { localStorage.removeItem(almacenamiento); } catch { /* La confirmación ya se recibió. */ }
      cambiarSeleccion({ codigo, ids: [] }); cambiarRecibido(''); cambiarReferencia(''); cuenta.refrescar(); turno.refrescar();
    } catch (e) {
      cambiarError(e.message);
      if (e.estado >= 400 && e.estado < 500 && e.estado !== 408) {
        guardarPendiente(null); try { localStorage.removeItem(almacenamiento); } catch { /* Se informa el rechazo. */ }
      }
    } finally { enviando.current = false; cambiarOcupado(false); }
  }
  function cobrar(e) {
    e.preventDefault(); cambiarError('');
    if (enviando.current || pendiente) return;
    if (!turno.datos || turno.datos.estado !== 'ABIERTO') { cambiarError('Abre un turno propio antes de cobrar.'); return; }
    if (!elegidas.length || totalCentavos <= 0) { cambiarError('Selecciona al menos una obligación pendiente.'); return; }
    if (medio === 'EFECTIVO' && (recibido === '' || !Number.isFinite(Number(recibido)) || cambio < 0)) { cambiarError('El efectivo recibido debe cubrir el total a pagar.'); return; }
    const intento = { clave: nuevaClave(), carnet: cuenta.datos.carnet, datos: {
      personaId: cuenta.datos.personaId, turnoCajaId: turno.datos.turnoCajaId, medioPago: medio,
      referenciaPago: medio === 'EFECTIVO' ? null : referencia.trim(), obligacionesIds: elegidas.map((o) => o.id), importe: totalCentavos / 100,
    } };
    try { localStorage.setItem(almacenamiento, JSON.stringify(intento)); }
    catch { cambiarError('No se pudo conservar la clave del pago en este navegador. Habilita el almacenamiento local antes de cobrar.'); return; }
    guardarPendiente(intento); enviar(intento);
  }
  return <><TurnoCajaPanel onCambio={turno.refrescar} />
    {pendiente && <Panel titulo="Cobro pendiente de confirmación"><p className="text-sm">Titular {pendiente.carnet} · Importe {dinero(pendiente.datos.importe)}. Reintenta la misma operación para recuperar su resultado sin crear otro pago.</p><button type="button" onClick={() => enviar(pendiente)} disabled={ocupado} className="mt-3 rounded-lg bg-amber-700 px-4 py-2 font-semibold text-white disabled:opacity-40">{ocupado ? 'Confirmando…' : 'Reintentar el mismo cobro'}</button><Link className="ml-3 text-sm underline" to={`/caja/comprobantes?carnet=${encodeURIComponent(pendiente.carnet)}`}>Revisar comprobantes</Link></Panel>}
    <Panel titulo="Registrar cobro en caja"><form onSubmit={buscar} className="flex flex-wrap items-end gap-3"><label className="flex-1 text-sm">Carné o código institucional<input key={codigo} name="carnet" required maxLength={20} defaultValue={codigo} className="mt-1 block w-full rounded-lg border border-slate-300 p-3" /></label><button className="rounded-lg bg-red-900 px-5 py-3 font-semibold text-white" disabled={ocupado}>Buscar titular</button></form>
      {cuenta.cargando && <Aviso>Consultando obligaciones…</Aviso>}<Aviso error>{cuenta.error?.message}</Aviso>
    </Panel>
    {cuenta.datos && <Panel titulo={cuenta.datos.nombre}><p className="mb-4 text-sm">{cuenta.datos.carnet} · {cuenta.datos.calidad} · Deuda: {dinero(cuenta.datos.totalDeuda)}</p>
      {cuenta.datos.activo !== true && <Aviso error>La persona está inactiva y no puede recibir nuevos cobros.</Aviso>}
      {!obligaciones.length && <Aviso>La persona no tiene obligaciones pendientes.</Aviso>}
      {!!obligaciones.length && <form onSubmit={cobrar}><div className="divide-y divide-slate-200">{obligaciones.map((o) => <label key={o.id} className="flex items-center gap-3 py-3 text-sm"><input type="checkbox" checked={ids.includes(o.id)} onChange={() => marcar(o.id)} disabled={ocupado || !!pendiente} /><span className="flex-1">{o.arancel}<span className="block text-xs text-slate-500">Vencimiento: {fecha(o.fechaVencimiento)}</span></span><strong>{dinero(o.monto)}</strong></label>)}</div>
        <p className="my-4 text-right text-xl font-bold">Total a pagar: {dinero(totalCentavos / 100)}</p>
        <div className="grid gap-4 sm:grid-cols-2"><label className="text-sm">Medio de pago<select value={medio} onChange={(e) => cambiarMedio(e.target.value)} disabled={ocupado || !!pendiente} className="mt-1 block w-full rounded-lg border border-slate-300 p-3"><option>EFECTIVO</option><option>CHEQUE</option><option>TARJETA</option></select></label>
          {medio === 'EFECTIVO' ? <label className="text-sm">Efectivo recibido<input aria-label="Efectivo recibido" required type="number" min="0" step="0.01" value={recibido} onChange={(e) => cambiarRecibido(e.target.value)} disabled={ocupado || !!pendiente} className="mt-1 block w-full rounded-lg border border-slate-300 p-3" /></label> : <label className="text-sm">Referencia del cheque o autorización<input aria-label="Referencia del pago" required maxLength={200} value={referencia} onChange={(e) => cambiarReferencia(e.target.value)} disabled={ocupado || !!pendiente} className="mt-1 block w-full rounded-lg border border-slate-300 p-3" /></label>}</div>
        {medio === 'EFECTIVO' && cambio !== null && <p className={`mt-3 text-sm ${cambio < 0 ? 'text-rose-800' : 'text-emerald-800'}`}>Cambio: {dinero(cambio / 100)}</p>}
        {!turno.datos && <Aviso>Abre una caja propia para habilitar el cobro.</Aviso>}
        <button disabled={ocupado || !!pendiente || !turno.datos || !elegidas.length || cuenta.datos.activo !== true} className="mt-5 rounded-lg bg-emerald-700 px-5 py-3 font-bold text-white disabled:opacity-40">{ocupado ? 'Registrando…' : 'Confirmar cobro'}</button>
      </form>}</Panel>}
    <Aviso error>{error}</Aviso><Comprobante datos={comprobante} />
  </>;
}
