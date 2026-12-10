import { useState, useEffect, useMemo } from 'react';
import { QRCodeSVG } from 'qrcode.react';
import axios from 'axios';
import { useAuthStore } from '../store/authStore';

export default function MisComprobantes() {
  const usuario = useAuthStore((state) => state.usuario);
  const [comprobantes, setComprobantes] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [filtroTexto, setFiltroTexto] = useState('');
  const [filtroEstado, setFiltroEstado] = useState('TODOS');
  const [reciboActivo, setReciboActivo] = useState(null);

  const codigoTitular = (usuario?.codigo || 'RP21022').toUpperCase();
  const headers = { 'X-Operador-Local': 'b838274b-c49d-46e7-9716-9ccf0176d8e0' };

  useEffect(() => {
    const cargarComprobantes = async () => {
      try {
        setCargando(true);
        // El endpoint espera el parámetro "carnet"
        const res = await axios.get(`http://localhost:8081/api/v1/cobros?carnet=${codigoTitular}&pagina=0&tamanio=20`, { headers });
        setComprobantes(res.data.items || []);
      } catch (error) {
        console.error("Error al cargar comprobantes:", error);
        setComprobantes([]);
      } finally {
        setCargando(false);
      }
    };
    cargarComprobantes();
  }, [codigoTitular]);

  const recibosFiltrados = useMemo(() => {
    const q = filtroTexto.trim().toLowerCase();
    const soloNumero = filtroTexto.trim().replace(/^#/, '');
    return comprobantes.filter((recibo) => {
      const cumpleEstado = filtroEstado === 'TODOS' || recibo.estado === filtroEstado;
      if (!q) return cumpleEstado;
      const coincideNumero = String(recibo.cobroId).includes(soloNumero);
      const coincideUUID = recibo.codigoQr.toLowerCase().includes(q);
      return cumpleEstado && (coincideNumero || coincideUUID);
    });
  }, [comprobantes, filtroTexto, filtroEstado]);

  const totalPagadoValido = useMemo(() => {
    return comprobantes.filter((r) => r.estado === 'VALIDO').reduce((acc, r) => acc + r.total, 0);
  }, [comprobantes]);

  if (cargando) return <p className="p-6">Cargando comprobantes...</p>;

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 print:hidden">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <span className="font-mono text-xs font-bold text-red-800">CU-03 · PORTAL DEL MIEMBRO UNIVERSITARIO</span>
            <h1 className="text-xl font-bold text-slate-900">Mis Comprobantes y Códigos QR</h1>
            <p className="mt-0.5 text-xs text-slate-600">Titular: <strong>{usuario?.nombre || 'Estudiante'}</strong> · Código: <strong className="font-mono">{codigoTitular}</strong></p>
          </div>
          <div className="rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-2 text-right">
            <span className="block text-[10px] font-bold uppercase text-emerald-800">Total Histórico Validado</span>
            <span className="text-lg font-extrabold text-emerald-700">${totalPagadoValido.toFixed(2)}</span>
          </div>
        </div>
        <div className="mt-4 flex flex-wrap items-center gap-3 border-t border-slate-100 pt-4">
          <input type="text" value={filtroTexto} onChange={(e) => setFiltroTexto(e.target.value)} placeholder="Filtrar por N° de recibo o concepto..." className="flex-1 min-w-[240px] rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-red-800 focus:outline-none" />
          <select value={filtroEstado} onChange={(e) => setFiltroEstado(e.target.value)} className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 focus:border-red-800 focus:outline-none">
            <option value="TODOS">Todos los estados</option>
            <option value="VALIDO">Solo Válidos</option>
            <option value="ANULADO">Solo Anulados</option>
          </select>
        </div>
      </section>

      {/* Visor de comprobante seleccionado (igual que tu diseño original) */}
      {reciboActivo && (
        <section className={`overflow-hidden rounded-xl border-2 bg-white shadow-md ${reciboActivo.estado === 'VALIDO' ? 'border-emerald-600' : 'border-rose-600'}`}>
          <div className={`flex flex-wrap items-center justify-between gap-3 px-6 py-4 text-white ${reciboActivo.estado === 'VALIDO' ? 'bg-emerald-700' : 'bg-rose-700'}`}>
            <div>
              <p className="text-[11px] font-bold uppercase tracking-wider opacity-90">Comprobante Oficial de Pago · Universidad de El Salvador</p>
              <h2 className="text-lg font-extrabold">RECIBO #{reciboActivo.cobroId.slice(0, 8)} — {reciboActivo.estado}</h2>
            </div>
            <div className="flex items-center gap-2 print:hidden">
              {reciboActivo.estado === 'VALIDO' && <button type="button" onClick={() => window.print()} className="rounded-md bg-white px-3.5 py-1.5 text-xs font-bold text-emerald-900 hover:bg-emerald-50">Imprimir / Guardar PDF</button>}
              <button type="button" onClick={() => setReciboActivo(null)} className="rounded-md bg-black/25 px-3 py-1.5 text-xs font-semibold text-white hover:bg-black/40">Cerrar</button>
            </div>
          </div>
          <div className="p-6 space-y-5">
            <div className="grid gap-4 sm:grid-cols-3 items-center border-b border-slate-100 pb-5">
              <div className="sm:col-span-2 space-y-2">
                <div>
                  <span className="text-[11px] font-bold uppercase text-slate-400">Titular del Pago</span>
                  <p className="text-base font-bold text-slate-900">{reciboActivo.nombrePersona}</p>
                  <p className="text-xs text-slate-600">Identificador: <strong className="font-mono">{reciboActivo.carnet}</strong></p>
                </div>
                <div className="grid grid-cols-2 gap-2 pt-1 text-xs">
                  <div><span className="block text-slate-400">Fecha de Emisión</span><strong className="text-slate-800">{new Date(reciboActivo.fechaCobro).toLocaleString('es-SV')}</strong></div>
                  <div><span className="block text-slate-400">Medio de Pago</span><strong className="text-slate-800">{reciboActivo.medioPago}</strong></div>
                </div>
              </div>
              <div className="flex flex-col items-center justify-center rounded-lg bg-slate-50 p-3 ring-1 ring-slate-200">
                <QRCodeSVG value={reciboActivo.urlVerificacion || 'https://ues.edu.sv'} size={108} level="M" />
                <span className="mt-2 font-mono text-[10px] text-slate-500">Escanea para validar</span>
              </div>
            </div>
            <div>
              <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-500">Conceptos Pagados</h3>
              <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
                {reciboActivo.detalles.map((d, idx) => (
                  <div key={idx} className="flex items-center justify-between px-4 py-2.5 text-sm">
                    <span className="text-slate-800">{d.arancel}</span>
                    <span className="font-bold text-slate-900">${d.monto.toFixed(2)}</span>
                  </div>
                ))}
                <div className="flex items-center justify-between bg-slate-50 px-4 py-3">
                  <span className="text-sm font-bold text-slate-800">Total Comprobante</span>
                  <span className={`text-xl font-extrabold ${reciboActivo.estado === 'VALIDO' ? 'text-emerald-700' : 'text-rose-700 line-through'}`}>${reciboActivo.total.toFixed(2)}</span>
                </div>
              </div>
            </div>
          </div>
        </section>
      )}

      {/* Listado de comprobantes */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 print:hidden">
        <h2 className="mb-3 border-b border-slate-100 pb-3 text-base font-bold text-slate-900">Historial Personal de Pagos ({recibosFiltrados.length})</h2>
        {recibosFiltrados.length === 0 ? (
          <div className="rounded-lg border border-slate-200 bg-slate-50 p-5 text-center text-sm text-slate-600">No se encontraron comprobantes propios.</div>
        ) : (
          <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
            {recibosFiltrados.map((recibo) => (
              <div key={recibo.cobroId} className="flex flex-wrap items-center justify-between gap-3 p-4 transition hover:bg-slate-50">
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-mono text-sm font-bold text-slate-900">Recibo #{recibo.cobroId.slice(0, 8)}</span>
                    <span className={`rounded px-2 py-0.5 text-[10px] font-bold ${recibo.estado === 'VALIDO' ? 'bg-emerald-100 text-emerald-800' : 'bg-rose-100 text-rose-800'}`}>{recibo.estado}</span>
                    <span className="text-xs text-slate-500">· {new Date(recibo.fechaCobro).toLocaleString('es-SV')}</span>
                  </div>
                  <p className="text-sm font-medium text-slate-800">{recibo.detalles?.map(d => d.arancel).join(' + ')}</p>
                  <p className="font-mono text-[11px] text-slate-400">{recibo.medioPago} · UUID: {recibo.codigoQr}</p>
                </div>
                <div className="flex items-center gap-3">
                  <span className={`text-base font-extrabold ${recibo.estado === 'VALIDO' ? 'text-slate-900' : 'text-rose-700 line-through'}`}>${recibo.total.toFixed(2)}</span>
                  <button type="button" onClick={() => setReciboActivo(recibo)} className="rounded-lg bg-red-900 px-3.5 py-1.5 text-xs font-semibold text-white transition hover:bg-red-800">Mostrar QR / Imprimir</button>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}