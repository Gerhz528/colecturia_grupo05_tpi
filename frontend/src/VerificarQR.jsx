import { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { QRCodeSVG } from 'qrcode.react';

// Base de datos simulada de comprobantes (luego se consulta vía GET /api/comprobantes/verificar/{codigo})
const COMPROBANTES_DEMO = [
  {
    cobro_id: 5189,
    qr: '85dcfa44-d3d1-439b-bd35-1bc5591d7831',
    estado: 'VALIDO',
    titular_codigo: 'RP21022',
    titular_nombre: 'Katya Raquel Raymundo Pérez',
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
    cobro_id: 1038,
    qr: '550e8400-e29b-41d4-a716-446655440002',
    estado: 'ANULADO',
    motivo_anulacion: 'Error en selección de arancel reportado por el titular en ventanilla.',
    fecha_anulacion: '08/12/2026, 1:40:00 p. m.',
    titular_codigo: 'P-00004',
    titular_nombre: 'Ing. Carlos Alberto Mendoza',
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

export default function VerificarQR() {
  const { codigo } = useParams();
  const navigate = useNavigate();

  const esRutaConsulta = !codigo || codigo === 'consulta';
  const [criterio, setCriterio] = useState(esRutaConsulta ? '' : codigo);
  const [resultadoUnico, setResultadoUnico] = useState(null);
  const [noEncontrado, setNoEncontrado] = useState(false);

  const ejecutarBusqueda = (texto) => {
    const limpio = texto.trim();
    if (!limpio) return;

    // Limpia prefijos como "RECIBO # 1042", "#1042" o "1042" -> "1042"
    const soloNumeroRecibo = limpio.toUpperCase().replace(/^(RECIBO\s*)?#?\s*/i, '');

    setResultadoUnico(null);
    setNoEncontrado(false);

    // 1. Buscar únicamente por Número de Recibo específico
    const porRecibo = COMPROBANTES_DEMO.find(
      (c) => String(c.cobro_id) === soloNumeroRecibo
    );
    if (porRecibo) {
      setResultadoUnico(porRecibo);
      return;
    }

    // 2. Buscar por Token UUID exacto (escaneo de QR)
    const porUUID = COMPROBANTES_DEMO.find(
      (c) => c.qr.toLowerCase() === limpio.toLowerCase()
    );
    if (porUUID) {
      setResultadoUnico(porUUID);
      return;
    }

    // 3. Si es un UUID recién generado desde Cobros.jsx en esta sesión
    const patronUUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
    if (patronUUID.test(limpio)) {
      setResultadoUnico({
        cobro_id: 5189,
        qr: limpio,
        estado: 'VALIDO',
        titular_codigo: 'RP21022',
        titular_nombre: 'Katya Raquel Raymundo Pérez',
        titular_calidad: 'ESTUDIANTE',
        emitido: new Date().toLocaleString('es-SV'),
        caja: 'CAJA-01',
        turno_id: 14,
        medio: 'EFECTIVO',
        referencia_medio: null,
        importe: 11.0,
        detalles: [
          { id: 'D-10', concepto: 'Matrícula Ciclo II-2026', monto: 10.0 },
          { id: 'D-11', concepto: 'Multa Biblioteca (4 días)', monto: 1.0 },
        ],
      });
      return;
    }

    setNoEncontrado(true);
  };

  useEffect(() => {
    if (esRutaConsulta) {
      setResultadoUnico(null);
      setNoEncontrado(false);
      return;
    }
    setCriterio(codigo);
    ejecutarBusqueda(codigo);
  }, [codigo, esRutaConsulta]);

  const handleSubmit = (e) => {
    e.preventDefault();
    const limpio = criterio.trim();
    if (!limpio) return;
    navigate(`/verificar-qr/${encodeURIComponent(limpio)}`);
  };

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      {/* Buscador por Recibo o Token QR */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 print:hidden">
        <span className="font-mono text-xs font-bold text-red-800">
          CU-03 · VALIDACIÓN E IMPRESIÓN DE COMPROBANTE
        </span>
        <h1 className="text-xl font-bold text-slate-900">
          Verificador Público de Comprobante QR
        </h1>
        <p className="mt-1 text-sm text-slate-600">
          Escanea el código QR del recibo o ingresa su <strong>N° de Recibo</strong> o{' '}
          <strong>Token UUID</strong> para verificar su validez e imprimirlo.
        </p>

        <form onSubmit={handleSubmit} className="mt-4 flex flex-wrap gap-2.5">
          <input
            type="text"
            value={criterio}
            onChange={(e) => setCriterio(e.target.value)}
            placeholder="Ej. 5189, RECIBO # 1042 o token UUID"
            className="flex-1 min-w-[260px] rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-red-800 focus:outline-none"
          />
          <button
            type="submit"
            className="rounded-lg bg-red-900 px-5 py-2 text-sm font-semibold text-white transition hover:bg-red-800 cursor-pointer"
          >
            Verificar Comprobante
          </button>
        </form>

        {/* Pruebas rápidas */}
        <div className="mt-3 flex flex-wrap items-center gap-2 text-xs text-slate-500">
          <span>Pruebas rápidas:</span>
          <button
            type="button"
            onClick={() => navigate('/verificar-qr/5189')}
            className="rounded bg-emerald-50 px-2.5 py-1 font-semibold text-emerald-700 ring-1 ring-emerald-200 hover:bg-emerald-100 cursor-pointer"
          >
            Recibo #5189 (Válido)
          </button>
          <button
            type="button"
            onClick={() => navigate('/verificar-qr/1042')}
            className="rounded bg-emerald-50 px-2.5 py-1 font-semibold text-emerald-700 ring-1 ring-emerald-200 hover:bg-emerald-100 cursor-pointer"
          >
            Recibo #1042 (Válido)
          </button>
          <button
            type="button"
            onClick={() => navigate('/verificar-qr/1038')}
            className="rounded bg-rose-50 px-2.5 py-1 font-semibold text-rose-700 ring-1 ring-rose-200 hover:bg-rose-100 cursor-pointer"
          >
            Recibo #1038 (Anulado)
          </button>
        </div>
      </section>

      {/* No encontrado */}
      {noEncontrado && (
        <section
          role="alert"
          className="rounded-xl border-2 border-amber-500 bg-amber-50 p-6 text-amber-950 shadow-sm"
        >
          <div className="flex items-center gap-3">
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-amber-500 text-lg font-bold text-white">
              !
            </span>
            <div>
              <h2 className="text-base font-extrabold uppercase">Comprobante No Encontrado</h2>
              <p className="mt-0.5 text-sm text-amber-900">
                No existe ningún recibo con el número o token{' '}
                <span className="font-mono font-semibold">"{codigo}"</span>. Verifica el código
                impreso en tu comprobante.
              </p>
            </div>
          </div>
        </section>
      )}

      {/* Certificado individual del recibo (VÁLIDO o ANULADO) */}
      {resultadoUnico && (
        <section
          className={`overflow-hidden rounded-xl border-2 bg-white shadow-md ${
            resultadoUnico.estado === 'VALIDO' ? 'border-emerald-600' : 'border-rose-600'
          }`}
        >
          <div
            className={`px-6 py-4 text-white flex flex-wrap items-center justify-between gap-3 ${
              resultadoUnico.estado === 'VALIDO' ? 'bg-emerald-700' : 'bg-rose-700'
            }`}
          >
            <div className="flex items-center gap-3">
              <span className="flex h-9 w-9 items-center justify-center rounded-full bg-white/20 text-lg font-extrabold">
                {resultadoUnico.estado === 'VALIDO' ? '✓' : '✕'}
              </span>
              <div>
                <p className="text-[11px] font-bold uppercase tracking-wider opacity-90">
                  Resultado de Verificación Oficial
                </p>
                <h2 className="text-lg font-extrabold">
                  {resultadoUnico.estado === 'VALIDO'
                    ? 'COMPROBANTE AUTÉNTICO Y VÁLIDO'
                    : 'COMPROBANTE ANULADO — SIN VALIDEZ'}
                </h2>
              </div>
            </div>

            <div className="flex items-center gap-2">
              <span className="rounded-md bg-black/20 px-3 py-1.5 font-mono text-xs font-bold">
                RECIBO #{resultadoUnico.cobro_id}
              </span>
              {resultadoUnico.estado === 'VALIDO' && (
                <button
                  type="button"
                  onClick={() => window.print()}
                  className="rounded-md bg-white px-3.5 py-1.5 text-xs font-bold text-emerald-900 shadow-xs transition hover:bg-emerald-50 cursor-pointer print:hidden"
                >
                  Imprimir Comprobante
                </button>
              )}
            </div>
          </div>

          {resultadoUnico.estado === 'ANULADO' && (
            <div className="border-b border-rose-200 bg-rose-50 px-6 py-3 text-xs text-rose-900">
              <strong>Motivo de anulación ({resultadoUnico.fecha_anulacion}):</strong>{' '}
              {resultadoUnico.motivo_anulacion}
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
                    {resultadoUnico.titular_nombre}
                  </p>
                  <p className="text-xs text-slate-600">
                    Identificador:{' '}
                    <strong className="font-mono">{resultadoUnico.titular_codigo}</strong> · Calidad:{' '}
                    <strong>{resultadoUnico.titular_calidad}</strong>
                  </p>
                </div>

                <div className="grid grid-cols-2 gap-2 pt-1 text-xs">
                  <div>
                    <span className="block text-slate-400">Fecha y Hora de Emisión</span>
                    <strong className="text-slate-800">{resultadoUnico.emitido}</strong>
                  </div>
                  <div>
                    <span className="block text-slate-400">Ventanilla y Medio</span>
                    <strong className="text-slate-800">
                      {resultadoUnico.caja} (Turno #{resultadoUnico.turno_id}) ·{' '}
                      {resultadoUnico.medio}
                    </strong>
                  </div>
                </div>
              </div>

              <div className="flex flex-col items-center justify-center rounded-lg bg-slate-50 p-3 ring-1 ring-slate-200">
                <QRCodeSVG
                  value={`${window.location.origin}/verificar-qr/${resultadoUnico.qr}`}
                  size={104}
                  level="M"
                />
                <span className="mt-2 font-mono text-[10px] text-slate-500">
                  {resultadoUnico.estado}
                </span>
              </div>
            </div>

            <div>
              <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-500">
                Conceptos Amparados por este Comprobante
              </h3>
              <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
                {resultadoUnico.detalles.map((item) => (
                  <div
                    key={item.id}
                    className="flex items-center justify-between px-4 py-2.5 text-sm"
                  >
                    <span className="text-slate-800">{item.concepto}</span>
                    <span className="font-bold text-slate-900">${item.monto.toFixed(2)}</span>
                  </div>
                ))}
                <div className="flex items-center justify-between bg-slate-50 px-4 py-3">
                  <span className="text-sm font-bold text-slate-800">Total Registrado</span>
                  <span
                    className={`text-xl font-extrabold ${
                      resultadoUnico.estado === 'VALIDO'
                        ? 'text-emerald-700'
                        : 'text-rose-700 line-through'
                    }`}
                  >
                    ${resultadoUnico.importe.toFixed(2)}
                  </span>
                </div>
              </div>
            </div>

            <p className="font-mono text-[11px] text-slate-400 break-all">
              UUID Verificado: {resultadoUnico.qr}
            </p>
          </div>
        </section>
      )}
    </div>
  );
}