import { useState, useMemo } from 'react';
import { useAuthStore } from '../store/authStore';

// Movimientos consolidados simulados (luego viene de GET /api/reportes/recaudacion)
const MOVIMIENTOS_CONSOLIDADOS = [
  {
    cobro_id: 1045,
    fecha: '2026-12-09',
    hora: '03:42 p. m.',
    caja: 'CAJA-01',
    cajero: 'María Elena Vásquez',
    titular_codigo: 'HC21011',
    titular_nombre: 'Hector Alejandro Castro',
    calidad: 'ESTUDIANTE',
    concepto: 'Matrícula Ciclo II-2026',
    categoria: 'ACADÉMICO',
    medio: 'EFECTIVO',
    monto: 10.0,
    estado: 'VALIDO',
  },
  {
    cobro_id: 1044,
    fecha: '2026-12-09',
    hora: '02:58 p. m.',
    caja: 'CAJA-02',
    cajero: 'José Luis Hernández',
    titular_codigo: 'RP21022',
    titular_nombre: 'Katya Raquel Raymundo Pérez',
    calidad: 'ESTUDIANTE',
    concepto: 'Matrícula Ciclo II-2026',
    categoria: 'ACADÉMICO',
    medio: 'TARJETA',
    monto: 10.0,
    estado: 'VALIDO',
  },
  {
    cobro_id: 1044,
    fecha: '2026-12-09',
    hora: '02:58 p. m.',
    caja: 'CAJA-02',
    cajero: 'José Luis Hernández',
    titular_codigo: 'RP21022',
    titular_nombre: 'Katya Raquel Raymundo Pérez',
    calidad: 'ESTUDIANTE',
    concepto: 'Multa Biblioteca (4 días)',
    categoria: 'SANCIONES',
    medio: 'TARJETA',
    monto: 1.0,
    estado: 'VALIDO',
  },
  {
    cobro_id: 1041,
    fecha: '2026-12-09',
    hora: '11:15 a. m.',
    caja: 'CAJA-03',
    cajero: 'Ana Patricia Gómez',
    titular_codigo: 'P-00004',
    titular_nombre: 'Ing. Carlos Alberto Mendoza',
    calidad: 'DOCENTE',
    concepto: 'Reposición de Carné (Docente)',
    categoria: 'IDENTIFICACIÓN',
    medio: 'EFECTIVO',
    monto: 5.0,
    estado: 'VALIDO',
  },
  {
    cobro_id: 1038,
    fecha: '2026-12-09',
    hora: '09:20 a. m.',
    caja: 'CAJA-01',
    cajero: 'María Elena Vásquez',
    titular_codigo: 'P-00004',
    titular_nombre: 'Ing. Carlos Alberto Mendoza',
    calidad: 'DOCENTE',
    concepto: 'Reposición de Carné (Docente)',
    categoria: 'IDENTIFICACIÓN',
    medio: 'TARJETA',
    monto: 5.0,
    estado: 'ANULADO',
  },
  {
    cobro_id: 1032,
    fecha: '2026-12-08',
    hora: '04:10 p. m.',
    caja: 'CAJA-01',
    cajero: 'María Elena Vásquez',
    titular_codigo: 'HC21011',
    titular_nombre: 'Hector Alejandro Castro',
    calidad: 'ESTUDIANTE',
    concepto: 'Renovación de Carné (Estudiante)',
    categoria: 'IDENTIFICACIÓN',
    medio: 'EFECTIVO',
    monto: 3.0,
    estado: 'VALIDO',
  },
  {
    cobro_id: 1029,
    fecha: '2026-12-08',
    hora: '10:35 a. m.',
    caja: 'CAJA-02',
    cajero: 'José Luis Hernández',
    titular_codigo: 'E-00410',
    titular_nombre: 'Licda. Marta Elena Ortiz',
    calidad: 'EMPLEADO',
    concepto: 'Renovación de Carné (Empleado)',
    categoria: 'IDENTIFICACIÓN',
    medio: 'TRANSFERENCIA',
    monto: 5.0,
    estado: 'VALIDO',
  },
  {
    cobro_id: 1018,
    fecha: '2026-12-05',
    hora: '02:20 p. m.',
    caja: 'CAJA-01',
    cajero: 'María Elena Vásquez',
    titular_codigo: 'RP21022',
    titular_nombre: 'Katya Raquel Raymundo Pérez',
    calidad: 'ESTUDIANTE',
    concepto: 'Certificación Global o Parcial de Notas',
    categoria: 'TRÁMITES',
    medio: 'EFECTIVO',
    monto: 3.0,
    estado: 'VALIDO',
  },
];

export default function ReportesRecaudacion() {
  const usuario = useAuthStore((state) => state.usuario);

  const [fechaInicio, setFechaInicio] = useState('2026-12-01');
  const [fechaFin, setFechaFin] = useState('2026-12-09');
  const [filtroCaja, setFiltroCaja] = useState('TODAS');
  const [filtroMedio, setFiltroMedio] = useState('TODOS');
  const [filtroCategoria, setFiltroCategoria] = useState('TODAS');
  const [incluirAnulados, setIncluirAnulados] = useState(true);

  const roles = usuario?.roles || [];
  const tienePermiso =
    roles.includes('COLECTOR_GENERAL') || roles.includes('ADMIN_TECNICO');

  const registrosFiltrados = useMemo(() => {
    return MOVIMIENTOS_CONSOLIDADOS.filter((m) => {
      if (fechaInicio && m.fecha < fechaInicio) return false;
      if (fechaFin && m.fecha > fechaFin) return false;
      if (filtroCaja !== 'TODAS' && m.caja !== filtroCaja) return false;
      if (filtroMedio !== 'TODOS' && m.medio !== filtroMedio) return false;
      if (filtroCategoria !== 'TODAS' && m.categoria !== filtroCategoria) return false;
      if (!incluirAnulados && m.estado === 'ANULADO') return false;
      return true;
    });
  }, [fechaInicio, fechaFin, filtroCaja, filtroMedio, filtroCategoria, incluirAnulados]);

  const resumen = useMemo(() => {
    const validos = registrosFiltrados.filter((r) => r.estado === 'VALIDO');
    const anulados = registrosFiltrados.filter((r) => r.estado === 'ANULADO');

    const totalNeto = validos.reduce((acc, r) => acc + r.monto, 0);
    const totalEfectivo = validos
      .filter((r) => r.medio === 'EFECTIVO')
      .reduce((acc, r) => acc + r.monto, 0);
    const totalTarjeta = validos
      .filter((r) => r.medio === 'TARJETA')
      .reduce((acc, r) => acc + r.monto, 0);
    const totalTransferencia = validos
      .filter((r) => r.medio === 'TRANSFERENCIA')
      .reduce((acc, r) => acc + r.monto, 0);
    const totalAnulado = anulados.reduce((acc, r) => acc + r.monto, 0);

    // Agrupación por categoría de arancel
    const porCategoria = validos.reduce((acc, r) => {
      acc[r.categoria] = (acc[r.categoria] || 0) + r.monto;
      return acc;
    }, {});

    return {
      totalNeto,
      totalEfectivo,
      totalTarjeta,
      totalTransferencia,
      totalAnulado,
      cantidadValidos: validos.length,
      cantidadAnulados: anulados.length,
      porCategoria: Object.entries(porCategoria).sort((a, b) => b[1] - a[1]),
    };
  }, [registrosFiltrados]);

  const exportarCSV = () => {
    const encabezados = [
      'Recibo',
      'Fecha',
      'Hora',
      'Caja',
      'Cajero',
      'Codigo Titular',
      'Nombre Titular',
      'Calidad',
      'Categoria',
      'Concepto',
      'Medio Pago',
      'Estado',
      'Monto USD',
    ];

    const filas = registrosFiltrados.map((r) => [
      `#${r.cobro_id}`,
      r.fecha,
      r.hora,
      r.caja,
      `"${r.cajero}"`,
      r.titular_codigo,
      `"${r.titular_nombre}"`,
      r.calidad,
      r.categoria,
      `"${r.concepto}"`,
      r.medio,
      r.estado,
      r.monto.toFixed(2),
    ]);

    const contenidoCSV =
      '\uFEFF' +
      [encabezados.join(','), ...filas.map((f) => f.join(','))].join('\n');

    const blob = new Blob([contenidoCSV], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const enlace = document.createElement('a');
    enlace.href = url;
    enlace.download = `Reporte_Recaudacion_${fechaInicio}_a_${fechaFin}.csv`;
    enlace.click();
    URL.revokeObjectURL(url);
  };

  if (!tienePermiso) {
    return (
      <div className="mx-auto max-w-2xl rounded-xl border-l-4 border-rose-600 bg-rose-50 p-6 text-rose-950 shadow-sm ring-1 ring-rose-200">
        <h2 className="text-base font-bold">Acceso Restringido · CU-07</h2>
        <p className="mt-1 text-sm">
          Los reportes consolidados de recaudación están habilitados únicamente para{' '}
          <strong>Colector General</strong> y <strong>Administrador Técnico</strong>.
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Encabezado y Acciones de Exportación */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <span className="font-mono text-xs font-bold text-cyan-700">
              CU-07 · INTELIGENCIA FINANCIERA Y AUDITORÍA
            </span>
            <h1 className="text-xl font-bold text-slate-900">
              Reportes Consolidados de Recaudación
            </h1>
            <p className="mt-1 text-xs text-slate-600">
              Consulta ingresos institucionales por rango de fechas, ventanilla, categoría de arancel y medio de pago.
            </p>
          </div>

          <div className="flex flex-wrap gap-2 print:hidden">
            <button
              type="button"
              onClick={exportarCSV}
              disabled={registrosFiltrados.length === 0}
              className="rounded-lg bg-emerald-700 px-3.5 py-2 text-xs font-bold text-white shadow-xs transition hover:bg-emerald-800 disabled:opacity-50 cursor-pointer"
            >
              Exportar Excel / CSV
            </button>
            <button
              type="button"
              onClick={() => window.print()}
              className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-bold text-slate-800 hover:bg-slate-50 cursor-pointer"
            >
              Imprimir Informe PDF
            </button>
          </div>
        </div>

        {/* Panel de filtros */}
        <div className="mt-4 grid gap-3 border-t border-slate-100 pt-4 sm:grid-cols-2 lg:grid-cols-6 print:hidden">
          <div>
            <label className="block text-[11px] font-bold uppercase text-slate-500">
              Desde
            </label>
            <input
              type="date"
              value={fechaInicio}
              onChange={(e) => setFechaInicio(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm focus:border-cyan-700 focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-[11px] font-bold uppercase text-slate-500">
              Hasta
            </label>
            <input
              type="date"
              value={fechaFin}
              onChange={(e) => setFechaFin(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm focus:border-cyan-700 focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-[11px] font-bold uppercase text-slate-500">
              Ventanilla
            </label>
            <select
              value={filtroCaja}
              onChange={(e) => setFiltroCaja(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm focus:border-cyan-700 focus:outline-none"
            >
              <option value="TODAS">Todas las cajas</option>
              <option value="CAJA-01">CAJA-01</option>
              <option value="CAJA-02">CAJA-02</option>
              <option value="CAJA-03">CAJA-03</option>
            </select>
          </div>

          <div>
            <label className="block text-[11px] font-bold uppercase text-slate-500">
              Medio de Pago
            </label>
            <select
              value={filtroMedio}
              onChange={(e) => setFiltroMedio(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm focus:border-cyan-700 focus:outline-none"
            >
              <option value="TODOS">Todos los medios</option>
              <option value="EFECTIVO">Efectivo</option>
              <option value="TARJETA">POS Tarjeta</option>
              <option value="TRANSFERENCIA">Transferencia</option>
            </select>
          </div>

          <div>
            <label className="block text-[11px] font-bold uppercase text-slate-500">
              Categoría
            </label>
            <select
              value={filtroCategoria}
              onChange={(e) => setFiltroCategoria(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm focus:border-cyan-700 focus:outline-none"
            >
              <option value="TODAS">Todas las categorías</option>
              <option value="ACADÉMICO">Académico</option>
              <option value="IDENTIFICACIÓN">Identificación</option>
              <option value="TRÁMITES">Trámites</option>
              <option value="SANCIONES">Sanciones / Multas</option>
            </select>
          </div>

          <div className="flex items-end">
            <label className="flex items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-xs font-semibold text-slate-700 w-full cursor-pointer">
              <input
                type="checkbox"
                checked={incluirAnulados}
                onChange={(e) => setIncluirAnulados(e.target.checked)}
                className="h-4 w-4 accent-cyan-700"
              />
              Ver anulados
            </label>
          </div>
        </div>
      </section>

      {/* KPIs Financieros del Rango */}
      <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Recaudación Neta Válida
          </span>
          <p className="mt-1 text-2xl font-extrabold text-emerald-700">
            ${resumen.totalNeto.toFixed(2)}
          </p>
          <span className="text-xs text-slate-500">
            {resumen.cantidadValidos} ítems cobrados válidos
          </span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Total en Efectivo
          </span>
          <p className="mt-1 text-2xl font-extrabold text-slate-900">
            ${resumen.totalEfectivo.toFixed(2)}
          </p>
          <span className="text-xs text-slate-500">
            {resumen.totalNeto > 0
              ? `${((resumen.totalEfectivo / resumen.totalNeto) * 100).toFixed(0)}% del ingreso neto`
              : '0% del ingreso'}
          </span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            POS Tarjeta y Transferencia
          </span>
          <p className="mt-1 text-2xl font-extrabold text-slate-900">
            ${(resumen.totalTarjeta + resumen.totalTransferencia).toFixed(2)}
          </p>
          <span className="text-xs text-slate-500">
            POS: ${resumen.totalTarjeta.toFixed(2)} · Transf: $
            {resumen.totalTransferencia.toFixed(2)}
          </span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Monto Revocado / Anulado
          </span>
          <p className="mt-1 text-2xl font-extrabold text-rose-700">
            ${resumen.totalAnulado.toFixed(2)}
          </p>
          <span className="text-xs text-slate-500">
            {resumen.cantidadAnulados} comprobante(s) anulado(s)
          </span>
        </div>
      </section>

      {/* Desglose por Categoría de Arancel */}
      {resumen.porCategoria.length > 0 && (
        <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
          <h2 className="mb-3 text-xs font-bold uppercase tracking-wider text-slate-500">
            Distribución de Ingresos por Rubro / Categoría
          </h2>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            {resumen.porCategoria.map(([cat, total]) => {
              const porcentaje =
                resumen.totalNeto > 0 ? Math.round((total / resumen.totalNeto) * 100) : 0;
              return (
                <div
                  key={cat}
                  className="rounded-lg border border-slate-200 bg-slate-50 p-3.5"
                >
                  <div className="flex items-center justify-between text-xs">
                    <span className="font-bold text-slate-700">{cat}</span>
                    <span className="font-mono font-bold text-cyan-800">{porcentaje}%</span>
                  </div>
                  <p className="mt-1 text-lg font-extrabold text-slate-900">
                    ${total.toFixed(2)}
                  </p>
                  <div className="mt-2 h-1.5 w-full overflow-hidden rounded-full bg-slate-200">
                    <div
                      className="h-full bg-cyan-700"
                      style={{ width: `${porcentaje}%` }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        </section>
      )}

      {/* Tabla detallada de recaudación */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="mb-3 flex items-center justify-between border-b border-slate-100 pb-3">
          <h2 className="text-base font-bold text-slate-900">
            Detalle Analítico de Movimientos ({registrosFiltrados.length})
          </h2>
          <span className="text-xs text-slate-500">
            Período: <strong>{fechaInicio}</strong> al <strong>{fechaFin}</strong>
          </span>
        </div>

        {registrosFiltrados.length === 0 ? (
          <div className="rounded-lg bg-slate-50 p-6 text-center text-sm text-slate-600">
            No existen registros de recaudación para los filtros seleccionados.
          </div>
        ) : (
          <div className="overflow-x-auto rounded-lg border border-slate-200">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-[11px] font-bold uppercase text-slate-500">
                <tr>
                  <th className="px-4 py-3">Fecha / Recibo</th>
                  <th className="px-4 py-3">Ventanilla</th>
                  <th className="px-4 py-3">Titular</th>
                  <th className="px-4 py-3">Concepto / Categoría</th>
                  <th className="px-4 py-3">Medio</th>
                  <th className="px-4 py-3">Estado</th>
                  <th className="px-4 py-3 text-right">Monto</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {registrosFiltrados.map((item, idx) => (
                  <tr key={`${item.cobro_id}-${idx}`} className="hover:bg-slate-50">
                    <td className="px-4 py-3">
                      <span className="font-mono font-bold text-slate-900">
                        #{item.cobro_id}
                      </span>
                      <span className="block text-xs text-slate-500">
                        {item.fecha} · {item.hora}
                      </span>
                    </td>

                    <td className="px-4 py-3">
                      <span className="font-mono text-xs font-bold text-slate-800">
                        {item.caja}
                      </span>
                      <span className="block text-xs text-slate-500">{item.cajero}</span>
                    </td>

                    <td className="px-4 py-3">
                      <span className="font-semibold text-slate-900">
                        {item.titular_nombre}
                      </span>
                      <span className="block font-mono text-xs text-slate-500">
                        {item.titular_codigo} · {item.calidad}
                      </span>
                    </td>

                    <td className="px-4 py-3">
                      <span className="text-slate-800">{item.concepto}</span>
                      <span className="block text-[10px] font-bold text-cyan-800">
                        {item.categoria}
                      </span>
                    </td>

                    <td className="px-4 py-3 text-xs font-semibold text-slate-700">
                      {item.medio}
                    </td>

                    <td className="px-4 py-3">
                      {item.estado === 'VALIDO' ? (
                        <span className="rounded bg-emerald-100 px-2 py-0.5 text-[10px] font-bold text-emerald-800">
                          VÁLIDO
                        </span>
                      ) : (
                        <span className="rounded bg-rose-100 px-2 py-0.5 text-[10px] font-bold text-rose-800">
                          ANULADO
                        </span>
                      )}
                    </td>

                    <td
                      className={`px-4 py-3 text-right font-extrabold ${
                        item.estado === 'VALIDO'
                          ? 'text-slate-900'
                          : 'text-rose-700 line-through'
                      }`}
                    >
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