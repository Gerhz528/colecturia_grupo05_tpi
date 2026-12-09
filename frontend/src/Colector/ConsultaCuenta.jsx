import { useState, useEffect } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';

// Base simulada de cuentas institucionales (luego se consulta vía GET /api/cuentas/{codigo})
const CUENTAS_DEMO = {
  HC21011: {
    codigo: 'HC21011',
    nombre: 'Hector Alejandro Castro',
    calidad: 'ESTUDIANTE',
    facultad: 'Ingeniería y Arquitectura',
    estado: 'ACTIVO',
    obligaciones: [
      {
        id: 'ORG-101',
        referencia: 'CARNE-2026-HC21011',
        concepto: 'Renovación de Carné (Estudiante)',
        monto: 3.0,
        vence: '2026-12-20',
        vencida: false,
      },
      {
        id: 'ORG-102',
        referencia: 'MAT-2026-2-HC21011',
        concepto: 'Matrícula Ciclo II-2026',
        monto: 10.0,
        vence: '2026-09-15',
        vencida: true,
      },
      {
        id: 'ORG-103',
        referencia: 'CUO-2026-2-03',
        concepto: 'Cuota Mensual #3 Ciclo II-2026',
        monto: 6.0,
        vence: '2026-11-30',
        vencida: true,
      },
    ],
    pagosRecientes: [
      {
        cobro_id: 985,
        fecha: '2026-10-12',
        concepto: 'Cuota Mensual #2 Ciclo II-2026',
        medio: 'EFECTIVO',
        monto: 6.0,
      },
    ],
  },
  'P-00004': {
    codigo: 'P-00004',
    nombre: 'Ing. Carlos Alberto Mendoza',
    calidad: 'DOCENTE',
    facultad: 'Escuela de Ingeniería de Sistemas Informáticos',
    estado: 'ACTIVO',
    obligaciones: [
      {
        id: 'ORG-201',
        referencia: 'CARNE-2026-P00004',
        concepto: 'Renovación de Carné (Docente)',
        monto: 5.0,
        vence: '2026-12-30',
        vencida: false,
      },
      {
        id: 'ORG-202',
        referencia: 'LIB-9012',
        concepto: 'Multa Biblioteca (6 días a $0.25)',
        monto: 1.5,
        vence: '2026-12-01',
        vencida: true,
      },
    ],
    pagosRecientes: [],
  },
  RP21022: {
    codigo: 'RP21022',
    nombre: 'Katya Raquel Raymundo Pérez',
    calidad: 'ESTUDIANTE',
    facultad: 'Ingeniería y Arquitectura',
    estado: 'ACTIVO',
    obligaciones: [
      {
        id: 'ORG-301',
        referencia: 'MAT-2026-2-RP21022',
        concepto: 'Matrícula Ciclo II-2026',
        monto: 10.0,
        vence: '2026-09-15',
        vencida: true,
      },
      {
        id: 'ORG-302',
        referencia: 'LIB-8842',
        concepto: 'Multa Biblioteca (4 días)',
        monto: 1.0,
        vence: '2026-11-28',
        vencida: true,
      },
    ],
    pagosRecientes: [
      {
        cobro_id: 910,
        fecha: '2026-08-20',
        concepto: 'Renovación de Carné (Estudiante)',
        medio: 'TARJETA',
        monto: 3.0,
      },
    ],
  },
  'E-00410': {
    codigo: 'E-00410',
    nombre: 'Ana Sofía Morales',
    calidad: 'EMPLEADO',
    facultad: 'Administración Académica',
    estado: 'ACTIVO',
    obligaciones: [],
    pagosRecientes: [
      {
        cobro_id: 1015,
        fecha: '2026-11-18',
        concepto: 'Reposición de Carné (Empleado)',
        medio: 'EFECTIVO',
        monto: 5.0,
      },
    ],
  },
};

export default function ConsultaCuenta() {
  const [searchParams, setSearchParams] = useSearchParams();
  const navigate = useNavigate();

  const codigoUrl = searchParams.get('codigo') || '';
  const [busqueda, setBusqueda] = useState(codigoUrl);
  const [cuenta, setCuenta] = useState(null);
  const [error, setError] = useState('');

  // Si llega con ?codigo=... desde inicioColector.jsx, busca automáticamente
  useEffect(() => {
    if (!codigoUrl) return;
    const clave = codigoUrl.trim().toUpperCase();
    setBusqueda(clave);
    const encontrada = CUENTAS_DEMO[clave];
    if (encontrada) {
      setCuenta(encontrada);
      setError('');
    } else {
      setCuenta(null);
      setError(
        `No se encontró ningún titular activo con el código "${clave}". Prueba con HC21011, P-00004, RP21022 o E-00410.`
      );
    }
  }, [codigoUrl]);

  const handleBuscar = (e) => {
    e.preventDefault();
    const clave = busqueda.trim().toUpperCase();
    if (!clave) {
      setError('Ingresa un carné o código institucional para consultar.');
      setCuenta(null);
      return;
    }
    setSearchParams({ codigo: clave });
  };

  const totalPendiente = cuenta
    ? cuenta.obligaciones.reduce((sum, o) => sum + o.monto, 0)
    : 0;
  const totalMora = cuenta
    ? cuenta.obligaciones.filter((o) => o.vencida).reduce((sum, o) => sum + o.monto, 0)
    : 0;

  return (
    <div className="space-y-6">
      {/* Encabezado */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <span className="font-mono text-xs font-bold text-red-800">CU-01 · VENTANILLA</span>
        <h1 className="text-xl font-bold text-slate-900">
          Consulta de Estado de Cuenta del Titular
        </h1>
        <p className="mt-0.5 text-sm text-slate-600">
          Verifica la calidad institucional, solvencia y obligaciones pendientes antes de procesar un cobro.
        </p>

        <form onSubmit={handleBuscar} className="mt-4 flex flex-wrap gap-2.5">
          <input
            type="text"
            value={busqueda}
            onChange={(e) => setBusqueda(e.target.value)}
            placeholder="Carné o código (Ej. HC21011, P-00004, RP21022, E-00410)"
            className="flex-1 min-w-[250px] rounded-lg border border-slate-300 px-3.5 py-2 text-sm uppercase focus:border-red-800 focus:outline-none"
          />
          <button
            type="submit"
            className="rounded-lg bg-red-900 px-5 py-2 text-sm font-semibold text-white transition hover:bg-red-800 cursor-pointer"
          >
            Buscar Titular
          </button>
        </form>

        {error && (
          <p className="mt-3 rounded-lg bg-rose-50 px-3.5 py-2 text-xs font-medium text-rose-800 ring-1 ring-rose-200">
            {error}
          </p>
        )}
      </section>

      {/* Resultado de la cuenta consultada */}
      {cuenta && (
        <>
          {/* Ficha del titular + Resumen de deuda */}
          <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 flex flex-wrap items-center justify-between gap-4">
            <div className="space-y-1">
              <div className="flex flex-wrap items-center gap-2">
                <span className="rounded bg-slate-900 px-2 py-0.5 font-mono text-xs font-bold text-white">
                  {cuenta.codigo}
                </span>
                <span className="rounded bg-emerald-100 px-2 py-0.5 text-xs font-bold text-emerald-800">
                  {cuenta.estado}
                </span>
                <span className="rounded bg-slate-100 px-2 py-0.5 text-xs font-semibold text-slate-700">
                  Calidad: {cuenta.calidad}
                </span>
              </div>
              <h2 className="text-lg font-bold text-slate-900">{cuenta.nombre}</h2>
              <p className="text-xs text-slate-500">Unidad / Facultad: {cuenta.facultad}</p>
            </div>

            <div className="flex flex-wrap items-center gap-4">
              <div className="text-right">
                <span className="block text-[11px] font-semibold uppercase text-slate-500">
                  Saldo Pendiente Total
                </span>
                <span className="text-2xl font-extrabold text-slate-900">
                  ${totalPendiente.toFixed(2)}
                </span>
                {totalMora > 0 && (
                  <span className="block text-xs font-semibold text-rose-700">
                    (${totalMora.toFixed(2)} en mora)
                  </span>
                )}
              </div>

              {cuenta.obligaciones.length > 0 && (
                <button
                  type="button"
                  onClick={() =>
                    navigate(`/caja/cobro?codigo=${encodeURIComponent(cuenta.codigo)}`)
                  }
                  className="rounded-lg bg-emerald-700 px-4 py-2.5 text-sm font-bold text-white shadow-sm transition hover:bg-emerald-800 cursor-pointer"
                >
                  Ir a Cobrar →
                </button>
              )}
            </div>
          </section>

          {/* Tabla de Obligaciones Pendientes */}
          <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
            <h3 className="text-sm font-bold text-slate-900">
              Obligaciones Pendientes ({cuenta.obligaciones.length})
            </h3>

            {cuenta.obligaciones.length === 0 ? (
              <div className="mt-3 rounded-lg border-l-4 border-emerald-600 bg-emerald-50 p-4 text-sm text-emerald-900">
                <strong>Titular Solvente:</strong> No registra deudas ni multas pendientes en Colecturía.
              </div>
            ) : (
              <div className="mt-3 overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead>
                    <tr className="border-b border-slate-200 text-xs uppercase text-slate-500">
                      <th className="py-2 pr-3">Referencia</th>
                      <th className="py-2 pr-3">Concepto / Arancel</th>
                      <th className="py-2 pr-3">Vencimiento</th>
                      <th className="py-2 pr-3">Estado</th>
                      <th className="py-2 text-right">Monto</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {cuenta.obligaciones.map((item) => (
                      <tr key={item.id} className="hover:bg-slate-50">
                        <td className="py-2.5 pr-3 font-mono text-xs text-slate-600">
                          {item.referencia}
                        </td>
                        <td className="py-2.5 pr-3 font-medium text-slate-900">
                          {item.concepto}
                        </td>
                        <td className="py-2.5 pr-3 text-xs text-slate-600">{item.vence}</td>
                        <td className="py-2.5 pr-3">
                          {item.vencida ? (
                            <span className="rounded bg-rose-100 px-2 py-0.5 text-[11px] font-bold text-rose-800">
                              EN MORA
                            </span>
                          ) : (
                            <span className="rounded bg-amber-100 px-2 py-0.5 text-[11px] font-bold text-amber-800">
                              VIGENTE
                            </span>
                          )}
                        </td>
                        <td className="py-2.5 text-right font-bold text-slate-900">
                          ${item.monto.toFixed(2)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          {/* Historial rápido de últimos pagos del titular */}
          <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
            <h3 className="text-sm font-bold text-slate-900">
              Últimos Pagos Registrados ({cuenta.pagosRecientes.length})
            </h3>

            {cuenta.pagosRecientes.length === 0 ? (
              <p className="mt-2 text-xs text-slate-500">
                No hay pagos recientes registrados en el ciclo actual.
              </p>
            ) : (
              <div className="mt-3 overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead>
                    <tr className="border-b border-slate-200 text-xs uppercase text-slate-500">
                      <th className="py-2 pr-3">Recibo</th>
                      <th className="py-2 pr-3">Fecha</th>
                      <th className="py-2 pr-3">Concepto</th>
                      <th className="py-2 pr-3">Medio</th>
                      <th className="py-2 text-right">Pagado</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {cuenta.pagosRecientes.map((pago) => (
                      <tr key={pago.cobro_id}>
                        <td className="py-2 pr-3 font-mono text-xs font-bold text-slate-700">
                          #{pago.cobro_id}
                        </td>
                        <td className="py-2 pr-3 text-xs text-slate-500">{pago.fecha}</td>
                        <td className="py-2 pr-3 text-xs text-slate-800">{pago.concepto}</td>
                        <td className="py-2 pr-3 text-xs text-slate-600">{pago.medio}</td>
                        <td className="py-2 text-right text-xs font-bold text-emerald-700">
                          ${pago.monto.toFixed(2)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}