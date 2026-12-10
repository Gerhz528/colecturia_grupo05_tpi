import { useState } from 'react';
import { Link } from 'react-router-dom';
import { QRCodeSVG } from 'qrcode.react';
import { descargarComprobante } from '../apis/colecturia';
import { dinero, fecha } from '../lib/formato';
import { useAuthStore } from '../store/authStore';

export function Panel({ titulo, children }) {
  return <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
    {titulo && <h2 className="mb-4 text-lg font-bold text-slate-900">{titulo}</h2>}{children}</section>;
}
export function Aviso({ children, error = false }) {
  if (!children) return null;
  return <p role={error ? 'alert' : 'status'} className={`my-3 rounded-lg p-3 text-sm ${error ? 'bg-rose-50 text-rose-900 ring-1 ring-rose-200' : 'bg-slate-100 text-slate-700'}`}>{children}</p>;
}
export function RequiereOperador({ children }) {
  const usuario = useAuthStore((estado) => estado.usuario);
  return usuario ? children : <Panel titulo="Selecciona un operador de caja"><p>Elige un usuario existente en el selector superior para consultar y registrar operaciones.</p></Panel>;
}
export function DescargarPdf({ id, anulado = false }) {
  const [ocupado, cambiarOcupado] = useState(false);
  const [error, cambiarError] = useState('');
  async function descargar() {
    cambiarOcupado(true); cambiarError('');
    try { await descargarComprobante(id); } catch (e) { cambiarError(e.message); } finally { cambiarOcupado(false); }
  }
  return <span className="inline-flex flex-col gap-1"><button type="button" disabled={ocupado || anulado} onClick={descargar}
    className="rounded-lg bg-red-900 px-3 py-2 text-sm font-semibold text-white disabled:opacity-40">{ocupado ? 'Descargando…' : 'Descargar PDF'}</button>
    {error && <span role="alert" className="text-xs text-rose-800">{error}</span>}</span>;
}
export function Comprobante({ datos }) {
  if (!datos) return null;
  const enlaceQr = `${window.location.origin}/verificar-qr/${datos.codigoQr}`;
  return <Panel titulo="Comprobante registrado"><div className="flex flex-wrap items-start justify-between gap-5">
    <div><p className="break-all font-mono text-xs">{datos.cobroId}</p><p className="mt-2 font-bold">{datos.nombrePersona}</p>
      <p className="text-sm">{datos.carnet} · {fecha(datos.fechaCobro)}</p><p className="text-sm">{datos.medioPago} · {datos.estado || 'VALIDO'}</p></div>
    <QRCodeSVG value={enlaceQr} size={120} level="M" /></div>
    <div className="my-4 divide-y divide-slate-200">{datos.detalles.map((item, indice) => <div key={indice} className="flex justify-between gap-4 py-2 text-sm"><span>{item.arancel}</span><strong>{dinero(item.monto)}</strong></div>)}</div>
    <p className="mb-4 text-right text-xl font-bold">Total: {dinero(datos.total)}</p>
    <div className="flex flex-wrap items-center gap-3"><DescargarPdf id={datos.cobroId} anulado={datos.estado === 'ANULADO'} />
      <Link className="text-sm font-semibold text-red-900 underline" to={`/verificar-qr/${datos.codigoQr}`}>Verificar QR</Link>
      <Link className="text-sm text-slate-700 underline" to={`/caja/comprobantes?id=${datos.cobroId}`}>Abrir consulta del comprobante</Link></div></Panel>;
}

export function TablaComprobantes({ items = [] }) {
  if (!items.length) return <p className="text-sm text-slate-500">No hay comprobantes registrados para esta consulta.</p>;
  return <div className="overflow-x-auto"><table className="w-full text-left text-sm"><thead><tr className="border-b text-xs uppercase text-slate-500"><th className="p-2">Comprobante</th><th className="p-2">Titular</th><th className="p-2">Fecha</th><th className="p-2">Medio</th><th className="p-2">Total</th><th className="p-2">Estado</th><th className="p-2">Acciones</th></tr></thead>
    <tbody>{items.map((c) => <tr key={c.cobroId} className="border-b border-slate-100"><td className="p-2 font-mono text-xs"><Link title={c.cobroId} className="text-red-900 underline" to={`/caja/comprobantes?id=${c.cobroId}`}>{c.cobroId.slice(0, 8)}…</Link></td>
      <td className="p-2"><strong>{c.carnet}</strong><p className="text-xs">{c.nombrePersona}</p></td><td className="p-2">{fecha(c.fechaCobro)}</td><td className="p-2">{c.medioPago}</td><td className="p-2 font-semibold">{dinero(c.total)}</td><td className="p-2">{c.estado}</td>
      <td className="p-2"><DescargarPdf id={c.cobroId} anulado={c.estado === 'ANULADO'} /></td></tr>)}</tbody></table></div>;
}
