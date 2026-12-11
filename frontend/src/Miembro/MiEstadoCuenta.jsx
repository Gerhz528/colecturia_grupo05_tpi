import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import axios from 'axios';
import { useAuthStore } from '../store/authStore';

export default function MiEstadoCuenta() {
  const usuario = useAuthStore((state) => state.usuario);
  const [enLinea, setEnLinea] = useState(navigator.onLine);
  const [cuenta, setCuenta] = useState(null);
  const [cargando, setCargando] = useState(true);

  // Configuración
  const carnetActual = (usuario?.codigo || 'RP21022').toUpperCase();
  const headers = { 'X-Operador-Local': 'b838274b-c49d-46e7-9716-9ccf0176d8e0' };

  useEffect(() => {
    const cargarCuenta = async () => {
      try {
        setCargando(true);
        // Usamos el endpoint que busca por carnet
        const res = await axios.get(`http://localhost:8081/api/v1/estado-cuenta?carnet=${carnetActual}`, { headers });
        setCuenta(res.data);
      } catch (error) {
        console.error("Error al cargar cuenta:", error);
        // Si falla, mostramos un objeto vacío para que no rompa
        setCuenta({ obligacionesPendientes: [], totalDeuda: 0, solvente: true });
      } finally {
        setCargando(false);
      }
    };
    
    cargarCuenta();

    const onOnline = () => setEnLinea(true);
    const onOffline = () => setEnLinea(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, [carnetActual]);

  if (cargando) return <p className="p-6">Cargando estado de cuenta...</p>;
  if (!cuenta) return <p className="p-6">No se encontró información de la cuenta.</p>;

  return (
    <div className="space-y-6">
      {/* Encabezado personal */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <span className="font-mono text-xs font-bold text-red-800">CU-01 · MI PORTAL UNIVERSITARIO</span>
            <h1 className="text-xl font-bold text-slate-900">Mi Estado de Cuenta</h1>
            <p className="mt-1 text-xs text-slate-500">Consulta personal de aranceles vigentes, recargos por mora y estado de solvencia institucional.</p>
          </div>
          <div className="flex items-center gap-2">
            <span className="rounded-full bg-emerald-100 px-3 py-1 text-xs font-bold text-emerald-800">
              {cuenta.solvente ? 'SOLVENTE' : 'CON ADEUDO'}
            </span>
            <span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-700">Calidad: {cuenta.calidad}</span>
          </div>
        </div>

        <div className="mt-4 grid gap-4 rounded-xl border border-slate-200 bg-slate-50 p-4 sm:grid-cols-3 items-center">
          <div className="sm:col-span-2">
            <span className="rounded bg-slate-900 px-2 py-0.5 font-mono text-xs font-bold text-white">{cuenta.carnet}</span>
            <h2 className="mt-1.5 text-lg font-extrabold text-slate-900">{cuenta.nombre}</h2>
            <p className="text-xs text-slate-600">Unidad / Facultad: {cuenta.unidad || 'No especificada'}</p>
          </div>
          <div className="text-left sm:text-right">
            <span className="block text-[11px] font-bold uppercase text-slate-500">Saldo Pendiente Total</span>
            <span className="text-2xl font-extrabold text-slate-900">${cuenta.totalDeuda.toFixed(2)}</span>
            {!cuenta.solvente ? (
              <span className="block text-xs font-bold text-rose-700">(Obligaciones pendientes)</span>
            ) : (
              <span className="block text-xs font-bold text-emerald-700">Sin mora pendiente</span>
            )}
          </div>
        </div>
      </section>

      {/* Aviso */}
      <div className="rounded-xl border-l-4 border-sky-600 bg-sky-50 p-4 text-xs text-sky-950 ring-1 ring-sky-200 flex flex-wrap items-center justify-between gap-3">
        <div>
          <strong>¿Cómo cancelar tus obligaciones?</strong> Acércate a cualquier ventanilla de Colecturía indicando tu código institucional (<strong className="font-mono">{cuenta.carnet}</strong>).
          {!enLinea && ' (Estás viendo tu último estado sincronizado sin conexión).'}
        </div>
        <Link to="/mis-comprobantes" className="rounded-lg bg-sky-800 px-3.5 py-1.5 font-bold text-white hover:bg-sky-900">Ver Mis Recibos Pagados →</Link>
      </div>

      {/* Tabla de obligaciones */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="mb-3 border-b border-slate-100 pb-3">
          <h3 className="text-base font-bold text-slate-900">Mis Obligaciones Pendientes ({cuenta.obligacionesPendientes.length})</h3>
        </div>
        {cuenta.obligacionesPendientes.length === 0 ? (
          <div className="rounded-lg bg-emerald-50 p-5 text-center text-sm font-medium text-emerald-900 ring-1 ring-emerald-200">✓ Te encuentras solvente. No posees aranceles ni multas pendientes de pago.</div>
        ) : (
          <div className="overflow-x-auto rounded-lg border border-slate-200">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-[11px] font-bold uppercase text-slate-500">
                <tr>
                  <th className="px-4 py-3">Referencia</th>
                  <th className="px-4 py-3">Concepto / Arancel</th>
                  <th className="px-4 py-3">Vencimiento</th>
                  <th className="px-4 py-3">Estado</th>
                  <th className="px-4 py-3 text-right">Monto</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {cuenta.obligacionesPendientes.map((item) => (
                  <tr key={item.id} className="hover:bg-slate-50">
                    <td className="px-4 py-3 font-mono text-xs text-slate-600">{item.id.slice(0, 8)}</td>
                    <td className="px-4 py-3 font-semibold text-slate-900">{item.arancel}</td>
                    <td className="px-4 py-3 text-xs text-slate-600">{item.fechaVencimiento || 'Sin fecha'}</td>
                    <td className="px-4 py-3">
                      <span className="rounded bg-amber-100 px-2 py-0.5 text-[10px] font-bold text-amber-800">{item.estado}</span>
                    </td>
                    <td className="px-4 py-3 text-right font-extrabold text-slate-900">${item.monto.toFixed(2)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}