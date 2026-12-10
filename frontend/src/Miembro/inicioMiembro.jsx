import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { QRCodeSVG } from 'qrcode.react';
import axios from 'axios';
import { useAuthStore } from '../store/authStore';

export default function InicioMiembro() {
  const usuario = useAuthStore((state) => state.usuario);
  const [enLinea, setEnLinea] = useState(navigator.onLine);
  const [datos, setDatos] = useState(null);
  const [ultimoComprobante, setUltimoComprobante] = useState(null);
  const [cargando, setCargando] = useState(true);

  const codigoActual = (usuario?.codigo || 'RP21022').toUpperCase();
  const headers = { 'X-Operador-Local': 'b838274b-c49d-46e7-9716-9ccf0176d8e0' };

  useEffect(() => {
    const cargarDatos = async () => {
      try {
        setCargando(true);
        
        // 1. Cargar estado de cuenta
        const resCuenta = await axios.get(`http://localhost:8081/api/v1/estado-cuenta?carnet=${codigoActual}`, { headers });
        setDatos(resCuenta.data);

        // 2. Cargar último comprobante
        const resComprobantes = await axios.get(`http://localhost:8081/api/v1/cobros?carnet=${codigoActual}&tamanio=1`, { headers });
        if (resComprobantes.data.items && resComprobantes.data.items.length > 0) {
          setUltimoComprobante(resComprobantes.data.items[0]);
        }
      } catch (error) {
        console.error("Error al cargar datos:", error);
      } finally {
        setCargando(false);
      }
    };
    cargarDatos();

    const onOnline = () => setEnLinea(true);
    const onOffline = () => setEnLinea(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, [codigoActual]);

  if (cargando) return <p className="p-6">Cargando dashboard...</p>;
  if (!datos) return <p className="p-6">No se pudo cargar la información.</p>;

  const tieneMora = datos.totalDeuda > 0; // Si hay deuda, se considera en mora
  const esSolvente = datos.solvente;

  return (
    <div className="space-y-6">
      <section className="rounded-xl bg-gradient-to-r from-red-950 via-red-900 to-red-800 p-6 text-white shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="space-y-1">
            <span className="inline-block rounded bg-white/15 px-2.5 py-0.5 font-mono text-[11px] font-bold tracking-wider text-red-100">CU-05 · MI PORTAL UNIVERSITARIO</span>
            <h1 className="text-2xl font-extrabold tracking-tight">Bienvenido/a, {datos.nombre}</h1>
            <p className="text-xs text-red-100">Identificador: <strong className="font-mono text-white">{datos.carnet}</strong> · Calidad: <strong className="text-white">{datos.calidad}</strong></p>
          </div>
          <div className="flex flex-col items-end gap-1.5">
            <span className={`rounded-full px-3.5 py-1 text-xs font-extrabold shadow-xs ${esSolvente ? 'bg-emerald-500 text-white' : tieneMora ? 'bg-amber-400 text-slate-950' : 'bg-white text-red-950'}`}>
              {esSolvente ? '✓ ESTADO SOLVENTE' : '⚠ OBLIGACIONES EN MORA'}
            </span>
            <span className="text-[11px] text-red-200">{enLinea ? 'Datos sincronizados en tiempo real' : 'Modo Offline PWA activo'}</span>
          </div>
        </div>
      </section>

      <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">Saldo Pendiente Total</span>
          <p className="mt-1 text-2xl font-extrabold text-slate-900">${datos.totalDeuda.toFixed(2)}</p>
          <span className="text-xs text-slate-500">{datos.obligacionesPendientes.length} obligación(es) por pagar</span>
        </div>
        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">Monto en Mora</span>
          <p className={`mt-1 text-2xl font-extrabold ${tieneMora ? 'text-rose-700' : 'text-emerald-700'}`}>${tieneMora ? datos.totalDeuda.toFixed(2) : '0.00'}</p>
          <span className="text-xs text-slate-500">{tieneMora ? 'Requiere cancelación en caja' : 'Sin recargos vencidos'}</span>
        </div>
        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">Pagado en el Ciclo</span>
          <p className="mt-1 text-2xl font-extrabold text-emerald-700">${ultimoComprobante ? ultimoComprobante.total.toFixed(2) : '0.00'}</p>
          <span className="text-xs text-slate-500">Último movimiento</span>
        </div>
        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">Comprobantes QR</span>
          <p className="mt-1 text-2xl font-extrabold text-slate-900">{ultimoComprobante ? 1 : 0}</p>
          <span className="text-xs text-slate-500">Disponibles para descarga</span>
        </div>
      </section>

      {/* Accesos rápidos */}
      <section className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <Link to="/mi-cuenta" className="group rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:border-red-800 hover:ring-red-800">
          <span className="font-mono text-[11px] font-bold text-red-800">CU-01</span>
          <h2 className="mt-1 text-sm font-bold text-slate-900 group-hover:text-red-900">Mi Estado de Cuenta →</h2>
          <p className="mt-1 text-xs text-slate-500">Consulta el detalle de aranceles pendientes y fechas de vencimiento.</p>
        </Link>
        <Link to="/mis-comprobantes" className="group rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:border-red-800 hover:ring-red-800">
          <span className="font-mono text-[11px] font-bold text-red-800">CU-03</span>
          <h2 className="mt-1 text-sm font-bold text-slate-900 group-hover:text-red-900">Mis Comprobantes y QR →</h2>
          <p className="mt-1 text-xs text-slate-500">Filtra tus recibos pagados, muestra tu QR en ventanilla o imprime PDF.</p>
        </Link>
        <Link to="/verificar-qr/consulta" className="group rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:border-red-800 hover:ring-red-800">
          <span className="font-mono text-[11px] font-bold text-red-800">CU-03</span>
          <h2 className="mt-1 text-sm font-bold text-slate-900 group-hover:text-red-900">Validar Comprobante QR →</h2>
          <p className="mt-1 text-xs text-slate-500">Verifica la autenticidad de un recibo mediante número o código UUID.</p>
        </Link>
        <Link to="/historial-offline" className="group rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:border-red-800 hover:ring-red-800">
          <span className="font-mono text-[11px] font-bold text-red-800">CU-09</span>
          <h2 className="mt-1 text-sm font-bold text-slate-900 group-hover:text-red-900">Historial Caché Offline →</h2>
          <p className="mt-1 text-xs text-slate-500">Exhibe tus últimos recibos guardados aunque no tengas conexión a internet.</p>
        </Link>
      </section>

      {/* Bloque inferior */}
      <div className="grid gap-6 lg:grid-cols-5">
        <section className="lg:col-span-3 rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
          <div className="mb-3 flex items-center justify-between border-b border-slate-100 pb-3">
            <div>
              <h2 className="text-base font-bold text-slate-900">Obligaciones Pendientes de Pago</h2>
              <p className="text-xs text-slate-500">Presenta tu carné o código institucional en cualquier caja de Colecturía para cancelar.</p>
            </div>
            <Link to="/mi-cuenta" className="text-xs font-bold text-red-800 hover:underline">Ver todo</Link>
          </div>
          {datos.obligacionesPendientes.length === 0 ? (
            <div className="rounded-lg bg-emerald-50 p-4 text-sm text-emerald-900 ring-1 ring-emerald-200">No tienes pagos pendientes registrados en este momento.</div>
          ) : (
            <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
              {datos.obligacionesPendientes.map((item) => (
                <div key={item.id} className="flex items-center justify-between gap-3 p-3.5">
                  <div>
                    <p className="text-sm font-semibold text-slate-900">{item.arancel}</p>
                    <p className="text-xs text-slate-500">Vencimiento: {item.fechaVencimiento || 'Sin fecha'}</p>
                  </div>
                  <span className="text-sm font-extrabold text-slate-900">${item.monto.toFixed(2)}</span>
                </div>
              ))}
            </div>
          )}
        </section>

        <section className="lg:col-span-2 rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 flex flex-col justify-between">
          <div>
            <div className="mb-3 border-b border-slate-100 pb-3">
              <span className="font-mono text-[11px] font-bold text-emerald-700">ÚLTIMO PAGO VALIDADO</span>
              <h2 className="text-base font-bold text-slate-900">{ultimoComprobante ? `Recibo #${ultimoComprobante.cobroId.slice(0, 8)}` : 'Sin comprobantes'}</h2>
            </div>
            {ultimoComprobante ? (
              <div className="flex items-center gap-4">
                <div className="rounded-lg border border-slate-200 bg-slate-50 p-2.5">
                  <QRCodeSVG value={ultimoComprobante.urlVerificacion || 'https://ues.edu.sv'} size={88} level="M" />
                </div>
                <div className="space-y-1 text-xs">
                  <p className="font-bold text-slate-900">{ultimoComprobante.detalles?.map(d => d.arancel).join(' + ')}</p>
                  <p className="text-slate-500">{new Date(ultimoComprobante.fechaCobro).toLocaleString('es-SV')}</p>
                  <p className="text-base font-extrabold text-emerald-700">${ultimoComprobante.total.toFixed(2)}</p>
                </div>
              </div>
            ) : (
              <p className="text-sm text-slate-500">Aún no tienes comprobantes registrados.</p>
            )}
          </div>
          <div className="mt-4 flex gap-2 pt-3 border-t border-slate-100">
            {ultimoComprobante && <Link to={`/verificar-qr/${ultimoComprobante.codigoQr}`} className="flex-1 rounded-lg bg-red-900 py-2 text-center text-xs font-bold text-white transition hover:bg-red-800">Abrir Comprobante</Link>}
            <Link to="/mis-comprobantes" className="flex-1 rounded-lg border border-slate-300 bg-white py-2 text-center text-xs font-semibold text-slate-700 hover:bg-slate-50">Ver Historial</Link>
          </div>
        </section>
      </div>
    </div>
  );
}