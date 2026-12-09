import { useState, useMemo } from 'react';
import { QRCodeSVG } from 'qrcode.react';
import { useAuthStore } from '../store/authStore';

// Historial simulado de comprobantes personales (luego viene de GET /api/mi-cuenta/comprobantes)
const COMPROBANTES_POR_TITULAR = {
  RP21022: [
    {
      cobro_id: 5189,
      qr: '85dcfa44-d3d1-439b-bd35-1bc5591d7831',
      estado: 'VALIDO',
      emitido: '08/12/2026, 7:51:00 p. m.',
      caja: 'CAJA-01',
      medio: 'EFECTIVO',
      importe: 11.0,
      detalles: [
        { id: 'D-10', concepto: 'Matrícula Ciclo II-2026', monto: 10.0 },
        { id: 'D-11', concepto: 'Multa Biblioteca (4 días)', monto: 1.0 },
      ],
    },
    {
      cobro_id: 4820,
      qr: '71a9b200-1122-4455-8899-aabbccddeeff',
      estado: 'VALIDO',
      emitido: '15/07/2026, 10:20:00 a. m.',
      caja: 'CAJA-02',
      medio: 'TARJETA',
      importe: 3.0,
      detalles: [
        { id: 'D-09', concepto: 'Certificación de Notas Parciales', monto: 3.0 },
      ],
    },
  ],
  HC21011: [
    {
      cobro_id: 1042,
      qr: '550e8400-e29b-41d4-a716-446655440001',
      estado: 'VALIDO',
      emitido: '08/12/2026, 2:15:10 p. m.',
      caja: 'CAJA-01',
      medio: 'EFECTIVO',
      importe: 10.0,
      detalles: [
        { id: 'D-1', concepto: 'Matrícula Ciclo II-2026', monto: 10.0 },
      ],
    },
    {
      cobro_id: 1039,
      qr: '550e8400-e29b-41d4-a716-446655440003',
      estado: 'VALIDO',
      emitido: '05/12/2026, 10:12:00 a. m.',
      caja: 'CAJA-02',
      medio: 'EFECTIVO',
      importe: 3.0,
      detalles: [
        { id: 'D-3', concepto: 'Renovación de Carné (Estudiante)', monto: 3.0 },
      ],
    },
  ],
  'P-00004': [
    {
      cobro_id: 1038,
      qr: '550e8400-e29b-41d4-a716-446655440002',
      estado: 'ANULADO',
      motivo_anulacion: 'Error en selección de arancel reportado por el titular en ventanilla.',
      fecha_anulacion: '08/12/2026, 1:40:00 p. m.',
      emitido: '08/12/2026, 1:25:00 p. m.',
      caja: 'CAJA-01',
      medio: 'TARJETA',
      importe: 5.0,
      detalles: [
        { id: 'D-2', concepto: 'Reposición de Carné (Docente)', monto: 5.0 },
      ],
    },
    {
      cobro_id: 985,
      qr: '99112233-e29b-41d4-a716-446655440777',
      estado: 'VALIDO',
      emitido: '01/11/2026, 9:05:00 a. m.',
      caja: 'CAJA-01',
      medio: 'EFECTIVO',
      importe: 5.0,
      detalles: [
        { id: 'D-8', concepto: 'Reposición de Carné (Docente)', monto: 5.0 },
      ],
    },
  ],
};

export default function MisComprobantes() {
  const usuario = useAuthStore((state) => state.usuario);
  const [filtroTexto, setFiltroTexto] = useState('');
  const [filtroEstado, setFiltroEstado] = useState('TODOS');
  const [reciboActivo, setReciboActivo] = useState(null);

  // Obtiene únicamente los recibos del usuario autenticado (Estudiante, Docente, Empleado o Autoridad)
  const codigoTitular = (usuario?.codigo || 'HC21011').toUpperCase();
  const misRecibos = COMPROBANTES_POR_TITULAR[codigoTitular] || COMPROBANTES_POR_TITULAR.HC21011;

  const recibosFiltrados = useMemo(() => {
    const q = filtroTexto.trim().toLowerCase();
    const soloNumero = filtroTexto.trim().replace(/^#/, '');

    return misRecibos.filter((recibo) => {
      const cumpleEstado =
        filtroEstado === 'TODOS' || recibo.estado === filtroEstado;

      if (!q) return cumpleEstado;

      const coincideNumero = String(recibo.cobro_id).includes(soloNumero);
      const coincideUUID = recibo.qr.toLowerCase().includes(q);
      const coincideConcepto = recibo.detalles.some((d) =>
        d.concepto.toLowerCase().includes(q)
      );

      return cumpleEstado && (coincideNumero || coincideUUID || coincideConcepto);
    });
  }, [misRecibos, filtroTexto, filtroEstado]);

  const totalPagadoValido = useMemo(() => {
    return misRecibos
      .filter((r) => r.estado === 'VALIDO')
      .reduce((acc, r) => acc + r.importe, 0);
  }, [misRecibos]);

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      {/* Encabezado del Portal del Miembro */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 print:hidden">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <span className="font-mono text-xs font-bold text-red-800">
              CU-03 · PORTAL DEL MIEMBRO UNIVERSITARIO
            </span>
            <h1 className="text-xl font-bold text-slate-900">
              Mis Comprobantes y Códigos QR
            </h1>
            <p className="mt-0.5 text-xs text-slate-600">
              Titular: <strong>{usuario?.nombre || 'Hector Alejandro Castro'}</strong> · Código:{' '}
              <strong className="font-mono">{codigoTitular}</strong> · Calidad:{' '}
              <strong>{usuario?.calidad || 'ESTUDIANTE'}</strong>
            </p>
          </div>

          <div className="rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-2 text-right">
            <span className="block text-[10px] font-bold uppercase text-emerald-800">
              Total Histórico Validado
            </span>
            <span className="text-lg font-extrabold text-emerald-700">
              ${totalPagadoValido.toFixed(2)}
            </span>
          </div>
        </div>

        {/* Barra de filtros personales */}
        <div className="mt-4 flex flex-wrap items-center gap-3 border-t border-slate-100 pt-4">
          <input
            type="text"
            value={filtroTexto}
            onChange={(e) => setFiltroTexto(e.target.value)}
            placeholder="Filtrar por N° de recibo, concepto o token UUID..."
            className="flex-1 min-w-[240px] rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-red-800 focus:outline-none"
          />

          <select
            value={filtroEstado}
            onChange={(e) => setFiltroEstado(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 focus:border-red-800 focus:outline-none"
          >
            <option value="TODOS">Todos los estados</option>
            <option value="VALIDO">Solo Válidos</option>
            <option value="ANULADO">Solo Anulados</option>
          </select>
        </div>
      </section>

      {/* Visor de Comprobante y QR seleccionado para presentar o imprimir */}
      {reciboActivo && (
        <section
          className={`overflow-hidden rounded-xl border-2 bg-white shadow-md ${
            reciboActivo.estado === 'VALIDO'
              ? 'border-emerald-600'
              : 'border-rose-600'
          }`}
        >
          <div
            className={`flex flex-wrap items-center justify-between gap-3 px-6 py-4 text-white ${
              reciboActivo.estado === 'VALIDO'
                ? 'bg-emerald-700'
                : 'bg-rose-700'
            }`}
          >
            <div>
              <p className="text-[11px] font-bold uppercase tracking-wider opacity-90">
                Comprobante Oficial de Pago · Universidad de El Salvador
              </p>
              <h2 className="text-lg font-extrabold">
                RECIBO #{reciboActivo.cobro_id} —{' '}
                {reciboActivo.estado === 'VALIDO' ? 'VÁLIDO' : 'ANULADO'}
              </h2>
            </div>

            <div className="flex items-center gap-2 print:hidden">
              {reciboActivo.estado === 'VALIDO' && (
                <button
                  type="button"
                  onClick={() => window.print()}
                  className="rounded-md bg-white px-3.5 py-1.5 text-xs font-bold text-emerald-900 shadow-xs transition hover:bg-emerald-50 cursor-pointer"
                >
                  Imprimir / Guardar PDF
                </button>
              )}
              <button
                type="button"
                onClick={() => setReciboActivo(null)}
                className="rounded-md bg-black/25 px-3 py-1.5 text-xs font-semibold text-white hover:bg-black/40 cursor-pointer"
              >
                Cerrar
              </button>
            </div>
          </div>

          {reciboActivo.estado === 'ANULADO' && (
            <div className="border-b border-rose-200 bg-rose-50 px-6 py-3 text-xs text-rose-900">
              <strong>Comprobante anulado ({reciboActivo.fecha_anulacion}):</strong>{' '}
              {reciboActivo.motivo_anulacion}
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
                    {usuario?.nombre || 'Hector Alejandro Castro'}
                  </p>
                  <p className="text-xs text-slate-600">
                    Identificador: <strong className="font-mono">{codigoTitular}</strong> · Calidad:{' '}
                    <strong>{usuario?.calidad || 'ESTUDIANTE'}</strong>
                  </p>
                </div>

                <div className="grid grid-cols-2 gap-2 pt-1 text-xs">
                  <div>
                    <span className="block text-slate-400">Fecha de Emisión</span>
                    <strong className="text-slate-800">{reciboActivo.emitido}</strong>
                  </div>
                  <div>
                    <span className="block text-slate-400">Ventanilla y Medio</span>
                    <strong className="text-slate-800">
                      {reciboActivo.caja} · {reciboActivo.medio}
                    </strong>
                  </div>
                </div>
              </div>

              <div className="flex flex-col items-center justify-center rounded-lg bg-slate-50 p-3 ring-1 ring-slate-200">
                <QRCodeSVG
                  value={`${window.location.origin}/verificar-qr/${reciboActivo.qr}`}
                  size={108}
                  level="M"
                />
                <span className="mt-2 font-mono text-[10px] text-slate-500">
                  Escanea para validar
                </span>
              </div>
            </div>

            <div>
              <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-500">
                Conceptos Pagados
              </h3>
              <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
                {reciboActivo.detalles.map((d) => (
                  <div
                    key={d.id}
                    className="flex items-center justify-between px-4 py-2.5 text-sm"
                  >
                    <span className="text-slate-800">{d.concepto}</span>
                    <span className="font-bold text-slate-900">${d.monto.toFixed(2)}</span>
                  </div>
                ))}
                <div className="flex items-center justify-between bg-slate-50 px-4 py-3">
                  <span className="text-sm font-bold text-slate-800">Total Comprobante</span>
                  <span
                    className={`text-xl font-extrabold ${
                      reciboActivo.estado === 'VALIDO'
                        ? 'text-emerald-700'
                        : 'text-rose-700 line-through'
                    }`}
                  >
                    ${reciboActivo.importe.toFixed(2)}
                  </span>
                </div>
              </div>
            </div>

            <p className="font-mono text-[11px] text-slate-400 break-all">
              Token de Verificación UUID: {reciboActivo.qr}
            </p>
          </div>
        </section>
      )}

      {/* Listado de comprobantes del miembro */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 print:hidden">
        <h2 className="mb-3 border-b border-slate-100 pb-3 text-base font-bold text-slate-900">
          Historial Personal de Pagos ({recibosFiltrados.length})
        </h2>

        {recibosFiltrados.length === 0 ? (
          <div className="rounded-lg border border-slate-200 bg-slate-50 p-5 text-center text-sm text-slate-600">
            No se encontraron comprobantes propios con ese filtro.
          </div>
        ) : (
          <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
            {recibosFiltrados.map((recibo) => (
              <div
                key={recibo.cobro_id}
                className="flex flex-wrap items-center justify-between gap-3 p-4 transition hover:bg-slate-50"
              >
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-mono text-sm font-bold text-slate-900">
                      Recibo #{recibo.cobro_id}
                    </span>
                    <span
                      className={`rounded px-2 py-0.5 text-[10px] font-bold ${
                        recibo.estado === 'VALIDO'
                          ? 'bg-emerald-100 text-emerald-800'
                          : 'bg-rose-100 text-rose-800'
                      }`}
                    >
                      {recibo.estado}
                    </span>
                    <span className="text-xs text-slate-500">· {recibo.emitido}</span>
                  </div>

                  <p className="text-sm font-medium text-slate-800">
                    {recibo.detalles.map((d) => d.concepto).join(' + ')}
                  </p>
                  <p className="font-mono text-[11px] text-slate-400">
                    {recibo.caja} · {recibo.medio} · UUID: {recibo.qr}
                  </p>
                </div>

                <div className="flex items-center gap-3">
                  <span
                    className={`text-base font-extrabold ${
                      recibo.estado === 'VALIDO'
                        ? 'text-slate-900'
                        : 'text-rose-700 line-through'
                    }`}
                  >
                    ${recibo.importe.toFixed(2)}
                  </span>

                  <button
                    type="button"
                    onClick={() => setReciboActivo(recibo)}
                    className="rounded-lg bg-red-900 px-3.5 py-1.5 text-xs font-semibold text-white transition hover:bg-red-800 cursor-pointer"
                  >
                    Mostrar QR / Imprimir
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