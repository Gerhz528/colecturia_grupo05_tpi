import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';

// Resumen consolidado simulado de todas las cajas del día (luego viene de GET /api/supervision/resumen-dia)
const RESUMEN_GLOBAL_DIA = {
  fecha_operativa: '09/12/2026',
  recaudacion_total: 1485.5,
  total_efectivo: 890.5,
  total_tarjeta: 435.0,
  total_transferencia: 160.0,
  comprobantes_emitidos: 64,
  comprobantes_anulados: 2,
  monto_anulado: 15.0,
  cajas: [
    {
      caja: 'CAJA-01',
      turno_id: 14,
      operador: 'María Elena Vásquez',
      codigo_operador: 'C-0102',
      estado: 'ABIERTA',
      apertura: '07:30 a. m.',
      transacciones: 28,
      recaudado: 645.5,
      novedad: null,
    },
    {
      caja: 'CAJA-02',
      turno_id: 15,
      operador: 'José Luis Hernández',
      codigo_operador: 'C-0108',
      estado: 'ABIERTA',
      apertura: '08:00 a. m.',
      transacciones: 22,
      recaudado: 520.0,
      novedad: null,
    },
    {
      caja: 'CAJA-03',
      turno_id: 12,
      operador: 'Ana Patricia Gómez',
      codigo_operador: 'C-0114',
      estado: 'CERRADA_CON_DIFERENCIA',
      apertura: '07:30 a. m.',
      transacciones: 14,
      recaudado: 320.0,
      novedad: 'Faltante de $2.00 reportado en arqueo',
    },
  ],
};

export default function InicioColectorGeneral() {
  const usuario = useAuthStore((state) => state.usuario);
  const [enLinea, setEnLinea] = useState(navigator.onLine);

  useEffect(() => {
    const onOnline = () => setEnLinea(true);
    const onOffline = () => setEnLinea(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  const cajasAbiertas = RESUMEN_GLOBAL_DIA.cajas.filter(
    (c) => c.estado === 'ABIERTA'
  ).length;

  return (
    <div className="space-y-6">
      {/* Encabezado de Supervisión */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="font-mono text-xs font-bold text-red-800">
            CU-05 · SUPERVISIÓN DE COLECTURÍA GENERAL
          </span>
          <h1 className="mt-0.5 text-xl font-bold text-slate-900">
            Bienvenido/a, {usuario?.nombre || 'Lic. Roberto Sandoval'}
          </h1>
          <p className="mt-1 text-xs text-slate-600">
            Código: <strong className="font-mono">{usuario?.codigo || 'CG-01'}</strong> ·
            Calidad: <strong>{usuario?.calidad || 'AUTORIDAD'}</strong> · Fecha Operativa:{' '}
            <strong>{RESUMEN_GLOBAL_DIA.fecha_operativa}</strong>
          </p>
        </div>

        <div className="flex items-center gap-3">
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-right">
            <span className="block text-[11px] font-bold uppercase text-emerald-800">
              Ventanillas Activas
            </span>
            <span className="text-sm font-extrabold text-emerald-700">
              {cajasAbiertas} de {RESUMEN_GLOBAL_DIA.cajas.length} Cajas Abiertas
            </span>
            <span className="block text-[11px] text-emerald-700">
              {enLinea ? 'Consolidación en tiempo real' : 'Modo Offline PWA'}
            </span>
          </div>
        </div>
      </section>

      {/* KPIs Consolidados de la Jornada */}
      <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Recaudación Global del Día
          </span>
          <p className="mt-1 text-2xl font-extrabold text-emerald-700">
            ${RESUMEN_GLOBAL_DIA.recaudacion_total.toFixed(2)}
          </p>
          <span className="text-xs text-slate-500">
            {RESUMEN_GLOBAL_DIA.comprobantes_emitidos} recibos válidos emitidos
          </span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Efectivo en Gavetas
          </span>
          <p className="mt-1 text-2xl font-extrabold text-slate-900">
            ${RESUMEN_GLOBAL_DIA.total_efectivo.toFixed(2)}
          </p>
          <span className="text-xs text-slate-500">
            Base + cobros en efectivo
          </span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            POS Tarjeta y Transferencias
          </span>
          <p className="mt-1 text-2xl font-extrabold text-slate-900">
            ${(RESUMEN_GLOBAL_DIA.total_tarjeta + RESUMEN_GLOBAL_DIA.total_transferencia).toFixed(2)}
          </p>
          <span className="text-xs text-slate-500">
            POS: ${RESUMEN_GLOBAL_DIA.total_tarjeta.toFixed(2)} · Transf: $
            {RESUMEN_GLOBAL_DIA.total_transferencia.toFixed(2)}
          </span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Anulaciones del Día
          </span>
          <p className="mt-1 text-2xl font-extrabold text-rose-700">
            {RESUMEN_GLOBAL_DIA.comprobantes_anulados} (${RESUMEN_GLOBAL_DIA.monto_anulado.toFixed(2)})
          </p>
          <span className="text-xs text-slate-500">
            Auditadas antes del cierre
          </span>
        </div>
      </section>

      {/* Accesos Directos Exclusivos de Colector General */}
      <section className="space-y-2.5">
        <h2 className="text-xs font-bold uppercase tracking-wider text-slate-500">
          Gestión y Control Administrativo
        </h2>
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Link
            to="/caja/anulaciones"
            className="rounded-xl border-t-4 border-rose-600 bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:shadow-md"
          >
            <span className="font-mono text-xs font-bold text-rose-700">CU-12</span>
            <h3 className="mt-1 font-bold text-slate-900">Anular Pago del Día →</h3>
            <p className="mt-1 text-xs text-slate-600">
              Revoca recibos emitidos hoy con motivo auditado y restablece deuda.
            </p>
          </Link>

          <Link
            to="/admin/catalogo"
            className="rounded-xl border-t-4 border-purple-600 bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:shadow-md"
          >
            <span className="font-mono text-xs font-bold text-purple-700">CU-06</span>
            <h3 className="mt-1 font-bold text-slate-900">Catálogo de Aranceles →</h3>
            <p className="mt-1 text-xs text-slate-600">
              Administra tarifas vigentes ($3 / $5 carné), multas y matrículas.
            </p>
          </Link>

          <Link
            to="/reportes/recaudacion"
            className="rounded-xl border-t-4 border-cyan-600 bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:shadow-md"
          >
            <span className="font-mono text-xs font-bold text-cyan-700">CU-07</span>
            <h3 className="mt-1 font-bold text-slate-900">Reportes Consolidados →</h3>
            <p className="mt-1 text-xs text-slate-600">
              Consulta ingresos por rango de fechas, concepto, caja y medio de pago.
            </p>
          </Link>

          <Link
            to="/caja/cierre"
            className="rounded-xl border-t-4 border-amber-600 bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:shadow-md"
          >
            <span className="font-mono text-xs font-bold text-amber-700">CU-11</span>
            <h3 className="mt-1 font-bold text-slate-900">Supervisar Cierres →</h3>
            <p className="mt-1 text-xs text-slate-600">
              Verifica arqueos de turnos, sobrantes/faltantes y actas diarias.
            </p>
          </Link>
        </div>
      </section>

      {/* Tabla Monitor de Ventanillas y Turnos */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
          <div>
            <h2 className="text-base font-bold text-slate-900">
              Estado de Ventanillas y Turnos del Día
            </h2>
            <p className="text-xs text-slate-500">
              Supervisión en vivo de colectores asignados y cuadre por caja.
            </p>
          </div>
          <div className="flex gap-2">
            <Link
              to="/colector/consultar"
              className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              Consultar Cuenta (CU-01)
            </Link>
            <Link
              to="/caja/cobro"
              className="rounded-lg bg-red-900 px-3 py-1.5 text-xs font-semibold text-white hover:bg-red-800"
            >
              Apoyar en Cobro (CU-02)
            </Link>
          </div>
        </div>

        <div className="overflow-x-auto rounded-lg border border-slate-200">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-[11px] font-bold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Caja / Turno</th>
                <th className="px-4 py-3">Colector Asignado</th>
                <th className="px-4 py-3">Apertura</th>
                <th className="px-4 py-3">Estado</th>
                <th className="px-4 py-3 text-right">Cobros</th>
                <th className="px-4 py-3 text-right">Recaudado</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {RESUMEN_GLOBAL_DIA.cajas.map((item) => (
                <tr key={item.caja} className="hover:bg-slate-50">
                  <td className="px-4 py-3">
                    <span className="font-mono font-bold text-slate-900">{item.caja}</span>
                    <span className="block text-xs text-slate-500">Turno #{item.turno_id}</span>
                  </td>
                  <td className="px-4 py-3">
                    <span className="font-semibold text-slate-900">{item.operador}</span>
                    <span className="block font-mono text-xs text-slate-500">
                      {item.codigo_operador}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-xs text-slate-600">{item.apertura}</td>
                  <td className="px-4 py-3">
                    {item.estado === 'ABIERTA' ? (
                      <span className="rounded bg-emerald-100 px-2 py-0.5 text-[10px] font-bold text-emerald-800">
                        TURNO ABIERTO
                      </span>
                    ) : (
                      <div>
                        <span className="rounded bg-amber-100 px-2 py-0.5 text-[10px] font-bold text-amber-800">
                          CON OBSERVACIÓN
                        </span>
                        {item.novedad && (
                          <span className="mt-1 block text-[11px] font-medium text-rose-700">
                            {item.novedad}
                          </span>
                        )}
                      </div>
                    )}
                  </td>
                  <td className="px-4 py-3 text-right font-semibold text-slate-700">
                    {item.transacciones}
                  </td>
                  <td className="px-4 py-3 text-right font-extrabold text-slate-900">
                    ${item.recaudado.toFixed(2)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}