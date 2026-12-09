import { useState, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';

// Resumen simulado de operaciones recientes en el turno (luego viene de GET /api/caja/turno-actual)
const ULTIMOS_COBROS_TURNO = [
  {
    cobro_id: 1042,
    hora: '14:15',
    titular: 'HC21011 · Hector Alejandro Castro',
    concepto: 'Matrícula Ciclo II-2026',
    medio: 'EFECTIVO',
    monto: 10.0,
    estado: 'VALIDO',
  },
  {
    cobro_id: 1041,
    hora: '13:50',
    titular: 'P-00004 · Ing. Carlos Alberto Mendoza',
    concepto: 'Renovación de Carné (Docente)',
    medio: 'TARJETA',
    monto: 5.0,
    estado: 'VALIDO',
  },
  {
    cobro_id: 1040,
    hora: '13:22',
    titular: 'RP21022 · Katya Raquel Raymundo Pérez',
    concepto: 'Multa Biblioteca (4 días)',
    medio: 'EFECTIVO',
    monto: 1.0,
    estado: 'VALIDO',
  },
];

export default function InicioColector() {
  const navigate = useNavigate();
  const { usuario, turnoCaja } = useAuthStore();
  const [busquedaCarnet, setBusquedaCarnet] = useState('');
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

  const handleBuscarTitular = (e) => {
    e.preventDefault();
    const codigo = busquedaCarnet.trim().toUpperCase();
    if (!codigo) return;
    navigate(`/colector/consultar?codigo=${encodeURIComponent(codigo)}`);
  };

  return (
    <div className="space-y-6">
      {/* 1. Encabezado del Colector y Estado del Turno */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="font-mono text-xs font-bold uppercase tracking-wider text-red-800">
            Módulo de Ventanilla · Colector
          </span>
          <h1 className="mt-0.5 text-xl font-bold text-slate-900">
            Bienvenido(a), {usuario?.nombre || 'Colector de Caja'}
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Código Operador: <span className="font-mono font-semibold text-slate-800">{usuario?.codigo}</span> ·
            Calidad: <span className="rounded bg-slate-100 px-2 py-0.5 font-semibold text-slate-800">{usuario?.calidad}</span>
          </p>
        </div>

        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-right">
          <p className="text-xs font-bold uppercase text-emerald-800">
            {turnoCaja?.caja || 'CAJA-01'} · Turno #{turnoCaja?.id || 14}
          </p>
          <p className="text-sm font-extrabold text-emerald-700">
            {turnoCaja?.abierto ? 'TURNO ABIERTO' : 'TURNO CERRADO'}
          </p>
          <p className="text-xs text-emerald-800">
            Recaudado en turno: <strong>${(turnoCaja?.recaudadoHoy ?? 148.5).toFixed(2)}</strong>
          </p>
        </div>
      </section>

      {/* Aviso si se pierde la red (los cobros requieren conexión activa) */}
      {!enLinea && (
        <div
          role="alert"
          className="rounded-xl border-l-4 border-amber-500 bg-amber-50 p-4 text-sm text-amber-900 ring-1 ring-amber-200"
        >
          <strong>Modo Offline Detectado:</strong> El registro de nuevos cobros y el cierre de caja están pausados hasta recuperar la conexión. Puedes seguir consultando comprobantes en caché.
        </div>
      )}

      {/* 2. Buscador Rápido de Atención en Ventanilla (CU-01) */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <span className="font-mono text-xs font-bold text-slate-500">ATENCIÓN INMEDIATA · CU-01</span>
            <h2 className="text-base font-bold text-slate-900">
              Consultar Estado de Cuenta del Titular
            </h2>
          </div>
          <span className="text-xs text-slate-500">
            Estudiante, Docente, Empleado o Autoridad
          </span>
        </div>

        <p className="mt-1 text-sm text-slate-600">
          Ingresa el carné estudiantil o código institucional para verificar aranceles vigentes, mora y proceder al cobro.
        </p>

        <form onSubmit={handleBuscarTitular} className="mt-3 flex flex-wrap gap-2.5">
          <input
            type="text"
            value={busquedaCarnet}
            onChange={(e) => setBusquedaCarnet(e.target.value)}
            placeholder="Ej. HC21011, RP21022 o P-00004"
            className="flex-1 min-w-[240px] rounded-lg border border-slate-300 px-3.5 py-2 text-sm uppercase focus:border-red-800 focus:outline-none"
          />
          <button
            type="submit"
            className="rounded-lg bg-red-900 px-5 py-2 text-sm font-semibold text-white transition hover:bg-red-800 cursor-pointer"
          >
            Buscar Cuenta →
          </button>
        </form>
      </section>

      {/* 3. Accesos Directos de Operación del Colector */}
      <section className="space-y-3">
        <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500">
          Operaciones de Caja Disponibles
        </h3>

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Link
            to="/caja/cobro"
            className="rounded-xl border-t-4 border-emerald-600 bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:shadow-md"
          >
            <span className="font-mono text-xs font-bold text-emerald-700">CU-02</span>
            <h4 className="mt-1 font-bold text-slate-900">Registrar Cobro</h4>
            <p className="mt-1 text-xs text-slate-600">
              Cobra aranceles en Efectivo, Cheque o Tarjeta con emisión de QR.
            </p>
          </Link>

          <Link
            to="/caja/comprobantes"
            className="rounded-xl border-t-4 border-indigo-600 bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:shadow-md"
          >
            <span className="font-mono text-xs font-bold text-indigo-700">CU-03</span>
            <h4 className="mt-1 font-bold text-slate-900">Comprobantes y QR</h4>
            <p className="mt-1 text-xs text-slate-600">
              Emite o reimprime recibos emitidos durante el turno actual.
            </p>
          </Link>

          <Link
            to="/caja/cierre"
            className="rounded-xl border-t-4 border-amber-600 bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:shadow-md"
          >
            <span className="font-mono text-xs font-bold text-amber-700">CU-11</span>
            <h4 className="mt-1 font-bold text-slate-900">Cierre y Arqueo</h4>
            <p className="mt-1 text-xs text-slate-600">
              Cuadra los medios de pago y genera el acta diaria de caja.
            </p>
          </Link>

          <Link
            to="/historial-offline"
            className="rounded-xl border-t-4 border-slate-600 bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:shadow-md"
          >
            <span className="font-mono text-xs font-bold text-slate-700">CU-09 · PWA</span>
            <h4 className="mt-1 font-bold text-slate-900">Caché Offline</h4>
            <p className="mt-1 text-xs text-slate-600">
              Consulta comprobantes guardados localmente sin conexión.
            </p>
          </Link>
        </div>
      </section>

      {/* 4. Últimas Transacciones Registradas en el Turno */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="flex items-center justify-between border-b border-slate-100 pb-3">
          <div>
            <h3 className="text-sm font-bold text-slate-900">
              Últimos Cobros del Turno #{turnoCaja?.id || 14}
            </h3>
            <p className="text-xs text-slate-500">
              Movimientos recientes registrados en {turnoCaja?.caja || 'CAJA-01'}
            </p>
          </div>
          <Link
            to="/caja/comprobantes"
            className="text-xs font-semibold text-red-800 hover:underline"
          >
            Ver todos →
          </Link>
        </div>

        <div className="mt-3 overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-slate-200 text-xs uppercase text-slate-500">
                <th className="py-2 pr-3">Recibo</th>
                <th className="py-2 pr-3">Hora</th>
                <th className="py-2 pr-3">Titular</th>
                <th className="py-2 pr-3">Concepto</th>
                <th className="py-2 pr-3">Medio</th>
                <th className="py-2 text-right">Monto</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {ULTIMOS_COBROS_TURNO.map((item) => (
                <tr key={item.cobro_id} className="hover:bg-slate-50">
                  <td className="py-2.5 pr-3 font-mono text-xs font-bold text-slate-800">
                    #{item.cobro_id}
                  </td>
                  <td className="py-2.5 pr-3 text-xs text-slate-500">{item.hora}</td>
                  <td className="py-2.5 pr-3 text-xs font-medium text-slate-800">{item.titular}</td>
                  <td className="py-2.5 pr-3 text-xs text-slate-600">{item.concepto}</td>
                  <td className="py-2.5 pr-3">
                    <span className="rounded bg-slate-100 px-2 py-0.5 text-[11px] font-semibold text-slate-700">
                      {item.medio}
                    </span>
                  </td>
                  <td className="py-2.5 text-right font-bold text-emerald-700">
                    ${item.monto.toFixed(2)}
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