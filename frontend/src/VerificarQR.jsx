import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useApiConsulta } from './hooks/useApiConsulta';
import { Aviso, Panel } from './components/OperacionUi';
import { dinero, fecha } from './lib/formato';

export default function VerificarQR() {
  const { codigo } = useParams();
  const navigate = useNavigate();
  const [error, cambiarError] = useState('');
  const consulta = useApiConsulta(codigo ? `/public/qr/${encodeURIComponent(codigo)}` : null, true);
  const comprobante = consulta.datos;
  function verificar(e) {
    e.preventDefault(); cambiarError('');
    let valor = new FormData(e.currentTarget).get('qr').trim();
    try { valor = new URL(valor).pathname.split('/').filter(Boolean).pop() || ''; } catch { /* También admite el UUID directamente. */ }
    if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(valor)) { cambiarError('Ingresa el UUID del QR o la dirección de verificación del comprobante.'); return; }
    if (valor === codigo) consulta.refrescar(); else navigate(`/verificar-qr/${valor}`);
  }
  return <><Panel titulo="Verificación pública de comprobantes"><p className="mb-4 text-sm text-slate-600">Consulta el estado actual del comprobante en Colecturía.</p><form onSubmit={verificar} className="flex flex-wrap items-end gap-3"><label className="flex-1 text-sm">Código QR o dirección de verificación<input key={codigo || ''} name="qr" required defaultValue={codigo || ''} className="mt-1 block w-full rounded-lg border border-slate-300 p-3" /></label><button className="rounded-lg bg-red-900 px-5 py-3 font-semibold text-white">Verificar comprobante</button></form>
    {consulta.cargando && <Aviso>Verificando en la API…</Aviso>}<Aviso error>{error || consulta.error?.message}</Aviso></Panel>
    {comprobante && <Panel titulo={comprobante.estado === 'VALIDO' ? 'Comprobante válido' : 'Comprobante anulado'}>
      <p className="break-all font-mono text-xs">QR: {comprobante.qr}</p>
      {comprobante.estado === 'ANULADO' ? <Aviso error>Este comprobante fue anulado el {fecha(comprobante.anulado)}.</Aviso> : <><div className="my-4 grid gap-3 sm:grid-cols-3"><div><p className="text-sm text-slate-500">Código del titular</p><strong>{comprobante.titular_codigo}</strong></div><div><p className="text-sm text-slate-500">Emisión</p><strong>{fecha(comprobante.emitido)}</strong></div><div><p className="text-sm text-slate-500">Medio</p><strong>{comprobante.medio}</strong></div></div>
        <div className="divide-y divide-slate-200">{comprobante.detalles.map((item, indice) => <div key={indice} className="flex justify-between gap-4 py-3 text-sm"><span>{item.concepto}</span><strong>{dinero(item.monto)}</strong></div>)}</div><p className="mt-4 text-right text-2xl font-bold">Total: {dinero(comprobante.importe)}</p></>}
    </Panel>}</>;
}
