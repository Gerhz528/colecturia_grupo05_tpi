import { useState, useMemo } from 'react';
import { useAuthStore } from '../store/authStore';

// Resumen simulado de movimientos del turno actual (luego viene de GET /api/caja/turno-actual/resumen)
const TURNO_ACTUAL_DEMO = {
  turno_id: 14,
  caja: 'CAJA-01',
  fecha: '08/12/2026',
  hora_apertura: '08:00:00 a. m.',
  fondo_inicial: 50.0,
  transacciones_validas: 18,
  transacciones_anuladas: 1,
  monto_anulado: 5.0,
  totales_sistema: {
    EFECTIVO: 245.5,
    TARJETA: 85.0,
    TRANSFERENCIA: 40.0,
  },
  movimientos_recientes: [
    { cobro_id: 5189, titular: 'RP21022 - Katya Raymundo', medio: 'EFECTIVO', monto: 11.0, estado: 'VALIDO' },
    { cobro_id: 5188, titular: 'HC21011 - Hector Castro', medio: 'EFECTIVO', monto: 10.0, estado: 'VALIDO' },
    { cobro_id: 5187, titular: 'AG20045 - Ana Gómez', medio: 'TARJETA', monto: 25.0, estado: 'VALIDO' },
    { cobro_id: 5186, titular: 'P-00004 - Ing. Carlos Mendoza', medio: 'TARJETA', monto: 5.0, estado: 'ANULADO' },
    { cobro_id: 5185, titular: 'LM21088 - Luis Martínez', medio: 'TRANSFERENCIA', monto: 40.0, estado: 'VALIDO' },
  ],
};

const DENOMINACIONES = [
  { id: 'b100', etiqueta: 'Billetes de $100.00', valor: 100 },
  { id: 'b50', etiqueta: 'Billetes de $50.00', valor: 50 },
  { id: 'b20', etiqueta: 'Billetes de $20.00', valor: 20 },
  { id: 'b10', etiqueta: 'Billetes de $10.00', valor: 10 },
  { id: 'b5', etiqueta: 'Billetes de $5.00', valor: 5 },
  { id: 'b1', etiqueta: 'Billetes / Monedas de $1.00', valor: 1 },
  { id: 'm025', etiqueta: 'Monedas de $0.25', valor: 0.25 },
  { id: 'm010', etiqueta: 'Monedas de $0.10', valor: 0.1 },
  { id: 'm005', etiqueta: 'Monedas de $0.05', valor: 0.05 },
  { id: 'm001', etiqueta: 'Monedas de $0.01', valor: 0.01 },
];

export default function CierreCaja() {
  const usuario = useAuthStore((state) => state.usuario);

  // Estado para conteo físico de efectivo
  const [conteo, setConteo] = useState({
    b100: 0,
    b50: 2,
    b20: 6,
    b10: 5,
    b5: 4,
    b1: 5,
    m025: 2,
    m010: 0,
    m005: 0,
    m001: 0,
  });

  // Montos declarados de vouchers POS y transferencias
  const [tarjetaDeclarada, setTarjetaDeclarada] = useState('85.00');
  const [transferenciaDeclarada, setTransferenciaDeclarada] = useState('40.00');
  const [observaciones, setObservaciones] = useState('');
  const [errorValidacion, setErrorValidacion] = useState('');
  const [actaCierre, setActaCierre] = useState(null);

  // Cálculo del efectivo físico contado en gaveta
  const efectivoFisicoTotal = useMemo(() => {
    const suma = DENOMINACIONES.reduce((acc, item) => {
      const cantidad = Number(conteo[item.id]) || 0;
      return acc + cantidad * item.valor;
    }, 0);
    return Math.round(suma * 100) / 100;
  }, [conteo]);

  // Efectivo que debe haber en gaveta = Fondo inicial + Cobros en efectivo del turno
  const efectivoEsperadoGaveta =
    TURNO_ACTUAL_DEMO.fondo_inicial + TURNO_ACTUAL_DEMO.totales_sistema.EFECTIVO;

  const diferenciaEfectivo =
    Math.round((efectivoFisicoTotal - efectivoEsperadoGaveta) * 100) / 100;

  const totalRecaudadoSistema =
    TURNO_ACTUAL_DEMO.totales_sistema.EFECTIVO +
    TURNO_ACTUAL_DEMO.totales_sistema.TARJETA +
    TURNO_ACTUAL_DEMO.totales_sistema.TRANSFERENCIA;

  const totalDeclaradoNoEfectivo =
    (parseFloat(tarjetaDeclarada) || 0) + (parseFloat(transferenciaDeclarada) || 0);

  const totalGeneralDeclarado =
    Math.round((efectivoFisicoTotal - TURNO_ACTUAL_DEMO.fondo_inicial + totalDeclaradoNoEfectivo) * 100) / 100;

  const diferenciaGlobal =
    Math.round((totalGeneralDeclarado - totalRecaudadoSistema) * 100) / 100;

  const handleCantidadChange = (id, valor) => {
    const num = Math.max(0, parseInt(valor || '0', 10));
    setConteo((prev) => ({ ...prev, [id]: Number.isNaN(num) ? 0 : num }));
  };

  const handleCerrarTurno = (e) => {
    e.preventDefault();
    setErrorValidacion('');

    if (diferenciaGlobal !== 0 && observaciones.trim().length < 10) {
      setErrorValidacion(
        'Existe una diferencia en el arqueo. Debes ingresar una justificación detallada (mínimo 10 caracteres) para registrar el cierre.'
      );
      return;
    }

    // Simula POST /api/caja/cierre
    setActaCierre({
      acta_id: `CIE-${TURNO_ACTUAL_DEMO.fecha.replace(/\//g, '')}-T${TURNO_ACTUAL_DEMO.turno_id}`,
      fecha_cierre: new Date().toLocaleString('es-SV'),
      colector: usuario?.nombre || 'María Elena Vásquez',
      colector_codigo: usuario?.codigo || 'DEV-001',
      caja: TURNO_ACTUAL_DEMO.caja,
      turno_id: TURNO_ACTUAL_DEMO.turno_id,
      fondo_inicial: TURNO_ACTUAL_DEMO.fondo_inicial,
      efectivo_esperado: efectivoEsperadoGaveta,
      efectivo_contado: efectivoFisicoTotal,
      diferencia_efectivo: diferenciaEfectivo,
      tarjeta_sistema: TURNO_ACTUAL_DEMO.totales_sistema.TARJETA,
      tarjeta_declarada: parseFloat(tarjetaDeclarada) || 0,
      transferencia_sistema: TURNO_ACTUAL_DEMO.totales_sistema.TRANSFERENCIA,
      transferencia_declarada: parseFloat(transferenciaDeclarada) || 0,
      total_sistema: totalRecaudadoSistema,
      total_declarado: totalGeneralDeclarado,
      diferencia_global: diferenciaGlobal,
      observaciones: observaciones.trim() || 'Arqueo cuadrado sin novedades.',
    });
  };

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      {/* Encabezado del Turno */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 print:hidden">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <span className="font-mono text-xs font-bold text-red-800">
              CU-11 · CIERRE Y ARQUEO DIARIO DE CAJA
            </span>
            <h1 className="text-xl font-bold text-slate-900">
              Conciliación de Turno #{TURNO_ACTUAL_DEMO.turno_id} ({TURNO_ACTUAL_DEMO.caja})
            </h1>
            <p className="mt-0.5 text-xs text-slate-600">
              Fecha: <strong>{TURNO_ACTUAL_DEMO.fecha}</strong> · Apertura:{' '}
              <strong>{TURNO_ACTUAL_DEMO.hora_apertura}</strong> · Colector:{' '}
              <strong>{usuario?.nombre || 'María Elena Vásquez'}</strong>
            </p>
          </div>

          <span
            className={`rounded-full px-3.5 py-1 text-xs font-bold ${
              actaCierre
                ? 'bg-slate-200 text-slate-800'
                : 'bg-emerald-100 text-emerald-800 ring-1 ring-emerald-300'
            }`}
          >
            {actaCierre ? 'TURNO CERRADO' : 'TURNO ABIERTO EN OPERACIÓN'}
          </span>
        </div>

        {/* Tarjetas KPI de recaudación del sistema */}
        <div className="mt-5 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <div className="rounded-lg border border-slate-200 bg-slate-50 p-3.5">
            <span className="text-[11px] font-bold uppercase text-slate-500">
              Recaudado en Efectivo
            </span>
            <p className="mt-1 text-xl font-extrabold text-slate-900">
              ${TURNO_ACTUAL_DEMO.totales_sistema.EFECTIVO.toFixed(2)}
            </p>
            <span className="text-[11px] text-slate-500">
              + ${TURNO_ACTUAL_DEMO.fondo_inicial.toFixed(2)} fondo inicial
            </span>
          </div>

          <div className="rounded-lg border border-slate-200 bg-slate-50 p-3.5">
            <span className="text-[11px] font-bold uppercase text-slate-500">
              Tarjeta (POS)
            </span>
            <p className="mt-1 text-xl font-extrabold text-slate-900">
              ${TURNO_ACTUAL_DEMO.totales_sistema.TARJETA.toFixed(2)}
            </p>
            <span className="text-[11px] text-slate-500">Vouchers bancarios</span>
          </div>

          <div className="rounded-lg border border-slate-200 bg-slate-50 p-3.5">
            <span className="text-[11px] font-bold uppercase text-slate-500">
              Transferencias
            </span>
            <p className="mt-1 text-xl font-extrabold text-slate-900">
              ${TURNO_ACTUAL_DEMO.totales_sistema.TRANSFERENCIA.toFixed(2)}
            </p>
            <span className="text-[11px] text-slate-500">Depósitos verificados</span>
          </div>

          <div className="rounded-lg border border-red-200 bg-red-50/70 p-3.5">
            <span className="text-[11px] font-bold uppercase text-red-900">
              Total Neto Sistema
            </span>
            <p className="mt-1 text-xl font-extrabold text-red-900">
              ${totalRecaudadoSistema.toFixed(2)}
            </p>
            <span className="text-[11px] text-red-800">
              {TURNO_ACTUAL_DEMO.transacciones_validas} válidos ·{' '}
              {TURNO_ACTUAL_DEMO.transacciones_anuladas} anulado ($
              {TURNO_ACTUAL_DEMO.monto_anulado.toFixed(2)})
            </span>
          </div>
        </div>
      </section>

      {/* Acta Oficial de Cierre Generada */}
      {actaCierre && (
        <section className="overflow-hidden rounded-xl border-2 border-slate-800 bg-white shadow-md">
          <div className="flex flex-wrap items-center justify-between gap-3 bg-slate-900 px-6 py-4 text-white">
            <div>
              <p className="font-mono text-[11px] uppercase tracking-wider text-slate-300">
                Documento Oficial de Auditoría · {actaCierre.acta_id}
              </p>
              <h2 className="text-lg font-extrabold">
                ACTA DE CIERRE Y ARQUEO DE CAJA
              </h2>
            </div>
            <button
              type="button"
              onClick={() => window.print()}
              className="rounded-lg bg-white px-4 py-2 text-xs font-bold text-slate-900 hover:bg-slate-100 cursor-pointer print:hidden"
            >
              Imprimir Acta de Cierre
            </button>
          </div>

          <div className="p-6 space-y-5 text-sm">
            <div className="grid gap-4 sm:grid-cols-3 border-b border-slate-200 pb-4 text-xs">
              <div>
                <span className="block text-slate-400">Caja y Turno</span>
                <strong className="text-slate-900">
                  {actaCierre.caja} · Turno #{actaCierre.turno_id}
                </strong>
              </div>
              <div>
                <span className="block text-slate-400">Responsable de Ventanilla</span>
                <strong className="text-slate-900">
                  {actaCierre.colector} ({actaCierre.colector_codigo})
                </strong>
              </div>
              <div>
                <span className="block text-slate-400">Fecha y Hora de Cierre</span>
                <strong className="text-slate-900">{actaCierre.fecha_cierre}</strong>
              </div>
            </div>

            <div className="overflow-x-auto rounded-lg border border-slate-200">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50 text-slate-600 uppercase">
                  <tr>
                    <th className="px-4 py-2.5">Concepto / Medio</th>
                    <th className="px-4 py-2.5 text-right">Según Sistema</th>
                    <th className="px-4 py-2.5 text-right">Declarado / Contado</th>
                    <th className="px-4 py-2.5 text-right">Diferencia</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  <tr>
                    <td className="px-4 py-2.5 font-medium">
                      Efectivo en Gaveta (incluye fondo ${actaCierre.fondo_inicial.toFixed(2)})
                    </td>
                    <td className="px-4 py-2.5 text-right font-mono">
                      ${actaCierre.efectivo_esperado.toFixed(2)}
                    </td>
                    <td className="px-4 py-2.5 text-right font-mono">
                      ${actaCierre.efectivo_contado.toFixed(2)}
                    </td>
                    <td
                      className={`px-4 py-2.5 text-right font-mono font-bold ${
                        actaCierre.diferencia_efectivo === 0
                          ? 'text-emerald-700'
                          : 'text-rose-700'
                      }`}
                    >
                      ${actaCierre.diferencia_efectivo.toFixed(2)}
                    </td>
                  </tr>
                  <tr>
                    <td className="px-4 py-2.5 font-medium">Cierre Lote Tarjeta (POS)</td>
                    <td className="px-4 py-2.5 text-right font-mono">
                      ${actaCierre.tarjeta_sistema.toFixed(2)}
                    </td>
                    <td className="px-4 py-2.5 text-right font-mono">
                      ${actaCierre.tarjeta_declarada.toFixed(2)}
                    </td>
                    <td className="px-4 py-2.5 text-right font-mono">
                      ${(actaCierre.tarjeta_declarada - actaCierre.tarjeta_sistema).toFixed(2)}
                    </td>
                  </tr>
                  <tr>
                    <td className="px-4 py-2.5 font-medium">Transferencias Bancarias</td>
                    <td className="px-4 py-2.5 text-right font-mono">
                      ${actaCierre.transferencia_sistema.toFixed(2)}
                    </td>
                    <td className="px-4 py-2.5 text-right font-mono">
                      ${actaCierre.transferencia_declarada.toFixed(2)}
                    </td>
                    <td className="px-4 py-2.5 text-right font-mono">
                      $
                      {(
                        actaCierre.transferencia_declarada - actaCierre.transferencia_sistema
                      ).toFixed(2)}
                    </td>
                  </tr>
                  <tr className="bg-slate-50 font-bold text-slate-900">
                    <td className="px-4 py-3">TOTAL NETO RECAUDADO</td>
                    <td className="px-4 py-3 text-right font-mono">
                      ${actaCierre.total_sistema.toFixed(2)}
                    </td>
                    <td className="px-4 py-3 text-right font-mono">
                      ${actaCierre.total_declarado.toFixed(2)}
                    </td>
                    <td
                      className={`px-4 py-3 text-right font-mono ${
                        actaCierre.diferencia_global === 0
                          ? 'text-emerald-700'
                          : 'text-rose-700'
                      }`}
                    >
                      ${actaCierre.diferencia_global.toFixed(2)}
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>

            <div className="rounded-lg bg-slate-50 p-3.5 text-xs text-slate-700">
              <strong>Observaciones del Cierre:</strong> {actaCierre.observaciones}
            </div>

            <div className="grid grid-cols-2 gap-8 pt-8 text-center text-xs text-slate-600">
              <div className="border-t border-slate-400 pt-2">
                Firma Colector de Ventanilla
                <br />
                <span className="font-semibold text-slate-800">{actaCierre.colector}</span>
              </div>
              <div className="border-t border-slate-400 pt-2">
                Vo.Bo. Colector General / Supervisor
                <br />
                <span className="text-slate-400">Sello y Firma de Recepción</span>
              </div>
            </div>
          </div>
        </section>
      )}

      {/* Formulario de Arqueo Físico (visible mientras no se haya cerrado el turno) */}
      {!actaCierre && (
        <form onSubmit={handleCerrarTurno} className="grid gap-6 lg:grid-cols-5 print:hidden">
          {/* Columna izquierda: Conteo de denominaciones */}
          <section className="lg:col-span-3 rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 space-y-4">
            <div className="border-b border-slate-100 pb-3">
              <h2 className="text-base font-bold text-slate-900">
                1. Desglose Físico de Efectivo en Gaveta
              </h2>
              <p className="text-xs text-slate-500">
                Ingresa la cantidad de billetes y monedas contados físicamente al finalizar el turno.
              </p>
            </div>

            <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
              {DENOMINACIONES.map((den) => {
                const cantidad = conteo[den.id] || 0;
                const subtotal = Math.round(cantidad * den.valor * 100) / 100;
                return (
                  <div
                    key={den.id}
                    className="flex items-center justify-between gap-3 px-4 py-2 text-sm"
                  >
                    <span className="font-medium text-slate-700">{den.etiqueta}</span>
                    <div className="flex items-center gap-3">
                      <input
                        type="number"
                        min="0"
                        value={cantidad}
                        onChange={(e) => handleCantidadChange(den.id, e.target.value)}
                        className="w-20 rounded-md border border-slate-300 px-2.5 py-1 text-right font-mono text-sm focus:border-red-800 focus:outline-none"
                      />
                      <span className="w-24 text-right font-mono font-bold text-slate-900">
                        ${subtotal.toFixed(2)}
                      </span>
                    </div>
                  </div>
                );
              })}
            </div>
          </section>

          {/* Columna derecha: Otros medios, cuadre y confirmación */}
          <section className="lg:col-span-2 space-y-5">
            <div className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 space-y-4">
              <div className="border-b border-slate-100 pb-3">
                <h2 className="text-base font-bold text-slate-900">
                  2. Cierre de Lotes y Cuadre Final
                </h2>
                <p className="text-xs text-slate-500">
                  Verifica los totales de vouchers POS y transferencias contra el sistema.
                </p>
              </div>

              <div className="space-y-3 text-sm">
                <div>
                  <label className="block text-xs font-bold text-slate-700">
                    Total Cierre Lote POS / Tarjeta ($)
                  </label>
                  <input
                    type="number"
                    step="0.01"
                    min="0"
                    value={tarjetaDeclarada}
                    onChange={(e) => setTarjetaDeclarada(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 font-mono text-sm focus:border-red-800 focus:outline-none"
                  />
                </div>

                <div>
                  <label className="block text-xs font-bold text-slate-700">
                    Total Transferencias Verificadas ($)
                  </label>
                  <input
                    type="number"
                    step="0.01"
                    min="0"
                    value={transferenciaDeclarada}
                    onChange={(e) => setTransferenciaDeclarada(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 font-mono text-sm focus:border-red-800 focus:outline-none"
                  />
                </div>
              </div>

              {/* Resumen comparativo */}
              <div className="space-y-2 rounded-lg bg-slate-50 p-4 text-xs ring-1 ring-slate-200">
                <div className="flex justify-between">
                  <span className="text-slate-600">Efectivo esperado en gaveta:</span>
                  <strong className="font-mono text-slate-900">
                    ${efectivoEsperadoGaveta.toFixed(2)}
                  </strong>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-600">Efectivo físico contado:</span>
                  <strong className="font-mono text-slate-900">
                    ${efectivoFisicoTotal.toFixed(2)}
                  </strong>
                </div>
                <div className="flex justify-between border-t border-slate-200 pt-2">
                  <span className="font-bold text-slate-700">Diferencia en efectivo:</span>
                  <strong
                    className={`font-mono ${
                      diferenciaEfectivo === 0
                        ? 'text-emerald-700'
                        : diferenciaEfectivo > 0
                        ? 'text-amber-700'
                        : 'text-rose-700'
                    }`}
                  >
                    {diferenciaEfectivo === 0
                      ? '$0.00 (CUADRADO)'
                      : `${diferenciaEfectivo > 0 ? '+' : ''}$${diferenciaEfectivo.toFixed(2)} (${
                          diferenciaEfectivo > 0 ? 'SOBRANTE' : 'FALTANTE'
                        })`}
                  </strong>
                </div>

                <div className="flex justify-between border-t border-slate-200 pt-2 text-sm">
                  <span className="font-extrabold text-slate-900">Diferencia Global:</span>
                  <strong
                    className={`font-mono font-extrabold ${
                      diferenciaGlobal === 0 ? 'text-emerald-700' : 'text-rose-700'
                    }`}
                  >
                    {diferenciaGlobal === 0
                      ? '$0.00'
                      : `${diferenciaGlobal > 0 ? '+' : ''}$${diferenciaGlobal.toFixed(2)}`}
                  </strong>
                </div>
              </div>

              <div>
                <label className="block text-xs font-bold text-slate-700">
                  Observaciones / Justificación de Arqueo
                </label>
                <textarea
                  rows="3"
                  value={observaciones}
                  onChange={(e) => setObservaciones(e.target.value)}
                  placeholder="Ej. Cierre sin novedades, o detalle del motivo en caso de sobrante/faltante..."
                  className="mt-1 w-full rounded-lg border border-slate-300 p-2.5 text-xs focus:border-red-800 focus:outline-none"
                />
              </div>

              {errorValidacion && (
                <div
                  role="alert"
                  className="rounded-lg border border-rose-300 bg-rose-50 p-3 text-xs font-medium text-rose-800"
                >
                  {errorValidacion}
                </div>
              )}

              <button
                type="submit"
                className="w-full rounded-lg bg-red-900 px-4 py-2.5 text-sm font-bold text-white shadow-xs transition hover:bg-red-800 cursor-pointer"
              >
                Confirmar Cierre y Generar Acta
              </button>
            </div>
          </section>
        </form>
      )}
    </div>
  );
}