import { useState } from 'react';
import { QRCodeSVG } from 'qrcode.react';

// Base de datos simulada de comprobantes de la institución (luego viene de GET /api/colector/comprobantes)
const COMPROBANTES_INSTITUCIONALES = [
  {
    cobro_id: 5189,
    qr: '85dcfa44-d3d1-439b-bd35-1bc5591d7831',
    estado: 'VALIDO',
    titular_codigo: 'RP21022',
    titular_nombre: 'Katya Raquel Raymundo Pérez',
    titular_correo: 'rp21022@ues.edu.sv',
    titular_calidad: 'ESTUDIANTE',
    emitido: '08/12/2026, 7:51:00 p. m.',
    caja: 'CAJA-01',
    turno_id: 14,
    medio: 'EFECTIVO',
    referencia_medio: null,
    importe: 11.0,
    detalles: [
      { id: 'D-10', concepto: 'Matrícula Ciclo II-2026', monto: 10.0 },
      { id: 'D-11', concepto: 'Multa Biblioteca (4 días)', monto: 1.0 },
    ],
  },
  {
    cobro_id: 1042,
    qr: '550e8400-e29b-41d4-a716-446655440001',
    estado: 'VALIDO',
    titular_codigo: 'HC21011',
    titular_nombre: 'Hector Alejandro Castro',
    titular_correo: 'hc21011@ues.edu.sv',
    titular_calidad: 'ESTUDIANTE',
    emitido: '08/12/2026, 2:15:10 p. m.',
    caja: 'CAJA-01',
    turno_id: 14,
    medio: 'EFECTIVO',
    referencia_medio: null,
    importe: 10.0,
    detalles: [
      { id: 'D-1', concepto: 'Matrícula Ciclo II-2026', monto: 10.0 },
    ],
  },
  {
    cobro_id: 1039,
    qr: '550e8400-e29b-41d4-a716-446655440003',
    estado: 'VALIDO',
    titular_codigo: 'HC21011',
    titular_nombre: 'Hector Alejandro Castro',
    titular_correo: 'hc21011@ues.edu.sv',
    titular_calidad: 'ESTUDIANTE',
    emitido: '05/12/2026, 10:12:00 a. m.',
    caja: 'CAJA-02',
    turno_id: 11,
    medio: 'EFECTIVO',
    referencia_medio: null,
    importe: 3.0,
    detalles: [
      { id: 'D-3', concepto: 'Renovación de Carné (Estudiante)', monto: 3.0 },
    ],
  },
  {
    cobro_id: 1038,
    qr: '550e8400-e29b-41d4-a716-446655440002',
    estado: 'ANULADO',
    motivo_anulacion: 'Error en selección de arancel reportado por el titular en ventanilla.',
    fecha_anulacion: '08/12/2026, 1:40:00 p. m.',
    titular_codigo: 'P-00004',
    titular_nombre: 'Ing. Carlos Alberto Mendoza',
    titular_correo: 'carlos.mendoza@ues.edu.sv',
    titular_calidad: 'DOCENTE',
    emitido: '08/12/2026, 1:25:00 p. m.',
    caja: 'CAJA-01',
    turno_id: 14,
    medio: 'TARJETA',
    referencia_medio: 'AUT-77412',
    importe: 5.0,
    detalles: [
      { id: 'D-2', concepto: 'Reposición de Carné (Docente)', monto: 5.0 },
    ],
  },
];

export default function ComprobanteQR() {
  const [criterio, setCriterio] = useState('');
  const [resultados, setResultados] = useState(COMPROBANTES_INSTITUCIONALES);
  const [comprobanteSeleccionado, setComprobanteSeleccionado] = useState(null);
  const [busquedaRealizada, setBusquedaRealizada] = useState(false);

  const filtrarComprobantes = (texto) => {
    const limpio = texto.trim();
    setComprobanteSeleccionado(null);

    if (!limpio) {
      setResultados(COMPROBANTES_INSTITUCIONALES);
      setBusquedaRealizada(false);
      return;
    }

    setBusquedaRealizada(true);
    const minus = limpio.toLowerCase();
    const soloNumeroRecibo = limpio.toUpperCase().replace(/^(RECIBO\s*)?#?\s*/i, '');

    const filtrados = COMPROBANTES_INSTITUCIONALES.filter((item) => {
      const coincideRecibo = String(item.cobro_id) === soloNumeroRecibo;
      const coincideCarnet = item.titular_codigo.toLowerCase().includes(minus);
      const coincideCorreo = item.titular_correo.toLowerCase().includes(minus);
      const coincideNombre = item.titular_nombre.toLowerCase().includes(minus);
      const coincideUUID = item.qr.toLowerCase() === minus;

      return (
        coincideRecibo ||
        coincideCarnet ||
        coincideCorreo ||
        coincideNombre ||
        coincideUUID
      );
    });

    setResultados(filtrados);

    // Si la búsqueda arroja exactamente un recibo único (ej. por # de recibo o UUID), lo abre directo
    if (filtrados.length === 1 && (String(filtrados[0].cobro_id) === soloNumeroRecibo || filtrados[0].qr.toLowerCase() === minus)) {
      setComprobanteSeleccionado(filtrados[0]);
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    filtrarComprobantes(criterio);
  };

  const aplicarFiltroRapido = (valor) => {
    setCriterio(valor);
    filtrarComprobantes(valor);
  };

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      {/* Buscador operativo para Colector */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 print:hidden">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <span className="font-mono text-xs font-bold text-red-800">
              CU-03 · GESTIÓN DE COMPROBANTES EN VENTANILLA
            </span>
            <h1 className="text-xl font-bold text-slate-900">
              Consulta y Reimpresión de Comprobantes QR
            </h1>
          </div>
          <span className="rounded-md bg-slate-100 px-2.5 py-1 font-mono text-xs font-semibold text-slate-700">
            Acceso: COLECTOR
          </span>
        </div>

        <p className="mt-1 text-sm text-slate-600">
          Busca entre los trámites registrados por <strong>Carné / Código</strong>,{' '}
          <strong>Correo Institucional</strong>, <strong>Nombre</strong>,{' '}
          <strong>N° de Recibo</strong> o <strong>Token UUID</strong> para validar o reimprimir.
        </p>

        <form onSubmit={handleSubmit} className="mt-4 flex flex-wrap gap-2.5">
          <input
            type="text"
            value={criterio}
            onChange={(e) => setCriterio(e.target.value)}
            placeholder="Ej. HC21011, rp21022@ues.edu.sv, #5189 o token UUID"
            className="flex-1 min-w-[260px] rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-red-800 focus:outline-none"
          />
          <button
            type="submit"
            className="rounded-lg bg-red-900 px-5 py-2 text-sm font-semibold text-white transition hover:bg-red-800 cursor-pointer"
          >
            Buscar Trámites
          </button>
          {criterio && (
            <button
              type="button"
              onClick={() => aplicarFiltroRapido('')}
              className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
            >
              Ver Todos
            </button>
          )}
        </form>

        {/* Filtros rápidos de ventanilla */}
        <div className="mt-3 flex flex-wrap items-center gap-2 text-xs text-slate-500">
          <span>Filtros rápidos:</span>
          <button
            type="button"
            onClick={() => aplicarFiltroRapido('HC21011')}
            className="rounded bg-slate-100 px-2.5 py-1 font-semibold text-slate-700 hover:bg-slate-200 cursor-pointer"
          >
            Carné HC21011
          </button>
          <button
            type="button"
            onClick={() => aplicarFiltroRapido('rp21022@ues.edu.sv')}
            className="rounded bg-slate-100 px-2.5 py-1 font-semibold text-slate-700 hover:bg-slate-200 cursor-pointer"
          >
            Correo rp21022@ues.edu.sv
          </button>
          <button
            type="button"
            onClick={() => aplicarFiltroRapido('1038')}
            className="rounded bg-rose-50 px-2.5 py-1 font-semibold text-rose-700 ring-1 ring-rose-200 hover:bg-rose-100 cursor-pointer"
          >
            Recibo #1038 (Anulado)
          </button>
        </div>
      </section>

      {/* Vista previa de Comprobante Seleccionado para Reimpresión / Verificación */}
      {comprobanteSeleccionado && (
        <section
          className={`overflow-hidden rounded-xl border-2 bg-white shadow-md ${
            comprobanteSeleccionado.estado === 'VALIDO'
              ? 'border-emerald-600'
              : 'border-rose-600'
          }`}
        >
          <div
            className={`px-6 py-4 text-white flex flex-wrap items-center justify-between gap-3 ${
              comprobanteSeleccionado.estado === 'VALIDO'
                ? 'bg-emerald-700'
                : 'bg-rose-700'
            }`}
          >
            <div className="flex items-center gap-3">
              <span className="flex h-9 w-9 items-center justify-center rounded-full bg-white/20 text-lg font-extrabold">
                {comprobanteSeleccionado.estado === 'VALIDO' ? '✓' : '✕'}
              </span>
              <div>
                <p className="text-[11px] font-bold uppercase tracking-wider opacity-90">
                  Comprobante Oficial de Colecturía
                </p>
                <h2 className="text-lg font-extrabold">
                  {comprobanteSeleccionado.estado === 'VALIDO'
                    ? 'COMPROBANTE VÁLIDO'
                    : 'COMPROBANTE ANULADO — SIN VALIDEZ'}
                </h2>
              </div>
            </div>

            <div className="flex items-center gap-2">
              <span className="rounded-md bg-black/20 px-3 py-1.5 font-mono text-xs font-bold">
                RECIBO #{comprobanteSeleccionado.cobro_id}
              </span>
              {comprobanteSeleccionado.estado === 'VALIDO' && (
                <button
                  type="button"
                  onClick={() => window.print()}
                  className="rounded-md bg-white px-3.5 py-1.5 text-xs font-bold text-emerald-900 shadow-xs transition hover:bg-emerald-50 cursor-pointer print:hidden"
                >
                  Imprimir / Reimprimir
                </button>
              )}
              <button
                type="button"
                onClick={() => setComprobanteSeleccionado(null)}
                className="rounded-md bg-black/25 px-3 py-1.5 text-xs font-semibold text-white hover:bg-black/40 cursor-pointer print:hidden"
              >
                Cerrar Vista
              </button>
            </div>
          </div>

          {comprobanteSeleccionado.estado === 'ANULADO' && (
            <div className="border-b border-rose-200 bg-rose-50 px-6 py-3 text-xs text-rose-900">
              <strong>Motivo de anulación ({comprobanteSeleccionado.fecha_anulacion}):</strong>{' '}
              {comprobanteSeleccionado.motivo_anulacion}
            </div>
          )}

          <div className="p-6 space-y-5">
            <div className="grid gap-4 sm:grid-cols-3 items-center border-b border-slate-100 pb-5">
              <div className="sm:col-span-2 space-y-2">
                <div>
                  <span className="text-[11px] font-bold uppercase text-slate-400">
                    Titular del Pago
                  </span>
                  <p className="text-base font-bold text-slate-900">
                    {comprobanteSeleccionado.titular_nombre}
                  </p>
                  <p className="text-xs text-slate-600">
                    Carné / Código:{' '}
                    <strong className="font-mono">{comprobanteSeleccionado.titular_codigo}</strong> ·
                    Correo: <strong>{comprobanteSeleccionado.titular_correo}</strong> · Calidad:{' '}
                    <strong>{comprobanteSeleccionado.titular_calidad}</strong>
                  </p>
                </div>

                <div className="grid grid-cols-2 gap-2 pt-1 text-xs">
                  <div>
                    <span className="block text-slate-400">Fecha y Hora de Emisión</span>
                    <strong className="text-slate-800">{comprobanteSeleccionado.emitido}</strong>
                  </div>
                  <div>
                    <span className="block text-slate-400">Ventanilla y Medio</span>
                    <strong className="text-slate-800">
                      {comprobanteSeleccionado.caja} (Turno #{comprobanteSeleccionado.turno_id}) ·{' '}
                      {comprobanteSeleccionado.medio}
                    </strong>
                  </div>
                </div>
              </div>

              <div className="flex flex-col items-center justify-center rounded-lg bg-slate-50 p-3 ring-1 ring-slate-200">
                <QRCodeSVG
                  value={`${window.location.origin}/verificar-qr/${comprobanteSeleccionado.qr}`}
                  size={104}
                  level="M"
                />
                <span className="mt-2 font-mono text-[10px] text-slate-500">
                  {comprobanteSeleccionado.estado}
                </span>
              </div>
            </div>

            <div>
              <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-500">
                Conceptos Cancelados
              </h3>
              <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
                {comprobanteSeleccionado.detalles.map((item) => (
                  <div
                    key={item.id}
                    className="flex items-center justify-between px-4 py-2.5 text-sm"
                  >
                    <span className="text-slate-800">{item.concepto}</span>
                    <span className="font-bold text-slate-900">${item.monto.toFixed(2)}</span>
                  </div>
                ))}
                <div className="flex items-center justify-between bg-slate-50 px-4 py-3">
                  <span className="text-sm font-bold text-slate-800">Total Comprobante</span>
                  <span
                    className={`text-xl font-extrabold ${
                      comprobanteSeleccionado.estado === 'VALIDO'
                        ? 'text-emerald-700'
                        : 'text-rose-700 line-through'
                    }`}
                  >
                    ${comprobanteSeleccionado.importe.toFixed(2)}
                  </span>
                </div>
              </div>
            </div>

            <p className="font-mono text-[11px] text-slate-400 break-all">
              Token QR Original: {comprobanteSeleccionado.qr}
            </p>
          </div>
        </section>
      )}

      {/* Listado de comprobantes encontrados */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 print:hidden">
        <div className="mb-3 flex items-center justify-between border-b border-slate-100 pb-3">
          <div>
            <h2 className="text-base font-bold text-slate-900">
              {busquedaRealizada
                ? `Resultados de búsqueda (${resultados.length})`
                : 'Comprobantes Emitidos Recientemente'}
            </h2>
            <p className="text-xs text-slate-500">
              Selecciona cualquier recibo para ver su código QR oficial y reimprimirlo en ventanilla.
            </p>
          </div>
        </div>

        {resultados.length === 0 ? (
          <div className="rounded-lg border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">
            No se encontraron comprobantes que coincidan con{' '}
            <strong className="font-mono">"{criterio}"</strong>.
          </div>
        ) : (
          <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
            {resultados.map((comp) => (
              <div
                key={comp.cobro_id}
                className="flex flex-wrap items-center justify-between gap-3 p-3.5 transition hover:bg-slate-50"
              >
                <div className="space-y-0.5">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-mono text-sm font-bold text-slate-900">
                      Recibo #{comp.cobro_id}
                    </span>
                    <span
                      className={`rounded px-2 py-0.5 text-[10px] font-bold ${
                        comp.estado === 'VALIDO'
                          ? 'bg-emerald-100 text-emerald-800'
                          : 'bg-rose-100 text-rose-800'
                      }`}
                    >
                      {comp.estado}
                    </span>
                    <span className="text-xs font-semibold text-slate-700">
                      · {comp.titular_nombre} ({comp.titular_codigo})
                    </span>
                  </div>
                  <p className="text-xs text-slate-500">
                    Correo: {comp.titular_correo} · {comp.emitido} · {comp.caja}
                  </p>
                  <p className="text-xs text-slate-600">
                    {comp.detalles.map((d) => d.concepto).join(', ')}
                  </p>
                </div>

                <div className="flex items-center gap-3">
                  <span
                    className={`text-sm font-extrabold ${
                      comp.estado === 'VALIDO'
                        ? 'text-slate-900'
                        : 'text-rose-700 line-through'
                    }`}
                  >
                    ${comp.importe.toFixed(2)}
                  </span>
                  <button
                    type="button"
                    onClick={() => setComprobanteSeleccionado(comp)}
                    className="rounded-lg bg-red-900 px-3.5 py-1.5 text-xs font-semibold text-white transition hover:bg-red-800 cursor-pointer"
                  >
                    Ver QR / Imprimir
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}