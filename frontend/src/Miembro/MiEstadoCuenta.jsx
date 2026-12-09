import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';

// Datos simulados por titular (luego se consulta vía GET /api/mi-cuenta/estado)
const ESTADOS_CUENTA = {
  HC21011: {
    codigo: 'HC21011',
    nombre: 'Hector Alejandro Castro',
    calidad: 'ESTUDIANTE',
    estado: 'ACTIVO',
    unidad: 'Facultad de Ingeniería y Arquitectura',
    obligaciones: [
      { id: 'ORG-102', referencia: 'MAT-2026-2-HC21011', concepto: 'Matrícula Ciclo II-2026', vence: '15/09/2026', monto: 10.0, vencida: true },
      { id: 'ORG-103', referencia: 'CUO-2026-2-03', concepto: 'Cuota Mensual #3 Ciclo II-2026', vence: '30/11/2026', monto: 6.0, vencida: true },
      { id: 'ORG-101', referencia: 'CARNE-2026-HC21011', concepto: 'Renovación de Carné (Estudiante)', vence: '20/12/2026', monto: 3.0, vencida: false },
    ],
  },
  'P-00004': {
    codigo: 'P-00004',
    nombre: 'Ing. Carlos Alberto Mendoza',
    calidad: 'DOCENTE',
    estado: 'ACTIVO',
    unidad: 'Escuela de Ingeniería de Sistemas Informáticos',
    obligaciones: [
      { id: 'ORG-202', referencia: 'LIB-9012', concepto: 'Multa Biblioteca (6 días a $0.25)', vence: '01/12/2026', monto: 1.5, vencida: true },
      { id: 'ORG-201', referencia: 'CARNE-2026-P00004', concepto: 'Renovación de Carné (Docente)', vence: '30/12/2026', monto: 5.0, vencida: false },
    ],
  },
  RP21022: {
    codigo: 'RP21022',
    nombre: 'Katya Raquel Raymundo Pérez',
    calidad: 'ESTUDIANTE',
    estado: 'ACTIVO',
    unidad: 'Facultad de Ingeniería y Arquitectura',
    obligaciones: [
      { id: 'ORG-301', referencia: 'MAT-2026-2-RP21022', concepto: 'Matrícula Ciclo II-2026', vence: '15/09/2026', monto: 10.0, vencida: true },
      { id: 'ORG-302', referencia: 'LIB-8842', concepto: 'Multa Biblioteca (4 días)', vence: '28/11/2026', monto: 1.0, vencida: true },
    ],
  },
};

export default function MiEstadoCuenta() {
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

  const codigoActual = (usuario?.codigo || 'HC21011').toUpperCase();
  const cuenta = ESTADOS_CUENTA[codigoActual] || {
    codigo: codigoActual,
    nombre: usuario?.nombre || 'Miembro Universitario',
    calidad: usuario?.calidad || 'ESTUDIANTE',
    estado: 'ACTIVO',
    unidad: 'Universidad de El Salvador',
    obligaciones: [],
  };

  const totalPendiente = cuenta.obligaciones.reduce((acc, item) => acc + item.monto, 0);
  const totalEnMora = cuenta.obligaciones
    .filter((item) => item.vencida)
    .reduce((acc, item) => acc + item.monto, 0);

  return (
    <div className="space-y-6">
      {/* Encabezado personal */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <span className="font-mono text-xs font-bold text-red-800">
              CU-01 · MI PORTAL UNIVERSITARIO
            </span>
            <h1 className="text-xl font-bold text-slate-900">Mi Estado de Cuenta</h1>
            <p className="mt-1 text-xs text-slate-500">
              Consulta personal de aranceles vigentes, recargos por mora y estado de solvencia institucional.
            </p>
          </div>

          <div className="flex items-center gap-2">
            <span className="rounded-full bg-emerald-100 px-3 py-1 text-xs font-bold text-emerald-800">
              {cuenta.estado}
            </span>
            <span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-700">
              Calidad: {cuenta.calidad}
            </span>
          </div>
        </div>

        {/* Tarjeta resumen del titular autenticado */}
        <div className="mt-4 grid gap-4 rounded-xl border border-slate-200 bg-slate-50 p-4 sm:grid-cols-3 items-center">
          <div className="sm:col-span-2">
            <span className="rounded bg-slate-900 px-2 py-0.5 font-mono text-xs font-bold text-white">
              {cuenta.codigo}
            </span>
            <h2 className="mt-1.5 text-lg font-extrabold text-slate-900">{cuenta.nombre}</h2>
            <p className="text-xs text-slate-600">Unidad / Facultad: {cuenta.unidad}</p>
          </div>

          <div className="text-left sm:text-right">
            <span className="block text-[11px] font-bold uppercase text-slate-500">
              Saldo Pendiente Total
            </span>
            <span className="text-2xl font-extrabold text-slate-900">
              ${totalPendiente.toFixed(2)}
            </span>
            {totalEnMora > 0 ? (
              <span className="block text-xs font-bold text-rose-700">
                (${totalEnMora.toFixed(2)} en mora)
              </span>
            ) : (
              <span className="block text-xs font-bold text-emerald-700">
                Sin mora pendiente
              </span>
            )}
          </div>
        </div>
      </section>

      {/* Aviso de pago presencial */}
      <div className="rounded-xl border-l-4 border-sky-600 bg-sky-50 p-4 text-xs text-sky-950 ring-1 ring-sky-200 flex flex-wrap items-center justify-between gap-3">
        <div>
          <strong>¿Cómo cancelar tus obligaciones?</strong> Acércate a cualquier ventanilla de Colecturía indicando tu código institucional (<strong className="font-mono">{cuenta.codigo}</strong>).
          {!enLinea && ' (Estás viendo tu último estado sincronizado sin conexión).'}
        </div>
        <Link
          to="/mis-comprobantes"
          className="rounded-lg bg-sky-800 px-3.5 py-1.5 font-bold text-white hover:bg-sky-900"
        >
          Ver Mis Recibos Pagados →
        </Link>
      </div>

      {/* Tabla de obligaciones propias */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="mb-3 border-b border-slate-100 pb-3">
          <h3 className="text-base font-bold text-slate-900">
            Mis Obligaciones Pendientes ({cuenta.obligaciones.length})
          </h3>
        </div>

        {cuenta.obligaciones.length === 0 ? (
          <div className="rounded-lg bg-emerald-50 p-5 text-center text-sm font-medium text-emerald-900 ring-1 ring-emerald-200">
            ✓ Te encuentras solvente. No posees aranceles ni multas pendientes de pago.
          </div>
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
                {cuenta.obligaciones.map((item) => (
                  <tr key={item.id} className="hover:bg-slate-50">
                    <td className="px-4 py-3 font-mono text-xs text-slate-600">
                      {item.referencia}
                    </td>
                    <td className="px-4 py-3 font-semibold text-slate-900">
                      {item.concepto}
                    </td>
                    <td className="px-4 py-3 text-xs text-slate-600">{item.vence}</td>
                    <td className="px-4 py-3">
                      {item.vencida ? (
                        <span className="rounded bg-rose-100 px-2 py-0.5 text-[10px] font-bold text-rose-800">
                          EN MORA
                        </span>
                      ) : (
                        <span className="rounded bg-amber-100 px-2 py-0.5 text-[10px] font-bold text-amber-800">
                          VIGENTE
                        </span>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right font-extrabold text-slate-900">
                      ${item.monto.toFixed(2)}
                    </td>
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