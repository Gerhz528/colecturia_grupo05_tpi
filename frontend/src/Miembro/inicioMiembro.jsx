import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { QRCodeSVG } from 'qrcode.react';
import { useAuthStore } from '../store/authStore';

// Datos resumidos por titular para el dashboard personal (luego se consulta vía GET /api/mi-cuenta/resumen)
const RESUMEN_TITULARES = {
  HC21011: {
    codigo: 'HC21011',
    nombre: 'Hector Alejandro Castro',
    calidad: 'ESTUDIANTE',
    unidad: 'Facultad de Ingeniería y Arquitectura',
    saldo_pendiente: 19.0,
    monto_en_mora: 16.0,
    total_pagado_ciclo: 13.0,
    cantidad_comprobantes: 2,
    obligaciones_proximas: [
      { id: 'ORG-102', concepto: 'Matrícula Ciclo II-2026', vence: '15/09/2026', monto: 10.0, vencida: true },
      { id: 'ORG-103', concepto: 'Cuota Mensual #3 Ciclo II-2026', vence: '30/11/2026', monto: 6.0, vencida: true },
      { id: 'ORG-101', concepto: 'Renovación de Carné (Estudiante)', vence: '20/12/2026', monto: 3.0, vencida: false },
    ],
    ultimo_comprobante: {
      cobro_id: 1042,
      qr: '550e8400-e29b-41d4-a716-446655440001',
      concepto: 'Matrícula Ciclo II-2026',
      importe: 10.0,
      emitido: '08/12/2026, 2:15:10 p. m.',
    },
  },
  'P-00004': {
    codigo: 'P-00004',
    nombre: 'Ing. Carlos Alberto Mendoza',
    calidad: 'DOCENTE',
    unidad: 'Escuela de Ingeniería de Sistemas Informáticos',
    saldo_pendiente: 6.5,
    monto_en_mora: 1.5,
    total_pagado_ciclo: 5.0,
    cantidad_comprobantes: 2,
    obligaciones_proximas: [
      { id: 'ORG-202', concepto: 'Multa Biblioteca (6 días a $0.25)', vence: '01/12/2026', monto: 1.5, vencida: true },
      { id: 'ORG-201', concepto: 'Renovación de Carné (Docente)', vence: '30/12/2026', monto: 5.0, vencida: false },
    ],
    ultimo_comprobante: {
      cobro_id: 985,
      qr: '99112233-e29b-41d4-a716-446655440777',
      concepto: 'Reposición de Carné (Docente)',
      importe: 5.0,
      emitido: '01/11/2026, 9:05:00 a. m.',
    },
  },
  RP21022: {
    codigo: 'RP21022',
    nombre: 'Katya Raquel Raymundo Pérez',
    calidad: 'ESTUDIANTE',
    unidad: 'Facultad de Ingeniería y Arquitectura',
    saldo_pendiente: 11.0,
    monto_en_mora: 11.0,
    total_pagado_ciclo: 14.0,
    cantidad_comprobantes: 2,
    obligaciones_proximas: [
      { id: 'ORG-301', concepto: 'Matrícula Ciclo II-2026', vence: '15/09/2026', monto: 10.0, vencida: true },
      { id: 'ORG-302', concepto: 'Multa Biblioteca (4 días)', vence: '28/11/2026', monto: 1.0, vencida: true },
    ],
    ultimo_comprobante: {
      cobro_id: 5189,
      qr: '85dcfa44-d3d1-439b-bd35-1bc5591d7831',
      concepto: 'Matrícula Ciclo II-2026 + Multa Biblioteca',
      importe: 11.0,
      emitido: '08/12/2026, 7:51:00 p. m.',
    },
  },
};

export default function InicioMiembro() {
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
  const datos = RESUMEN_TITULARES[codigoActual] || {
    codigo: codigoActual,
    nombre: usuario?.nombre || 'Miembro Universitario',
    calidad: usuario?.calidad || 'ESTUDIANTE',
    unidad: 'Universidad de El Salvador · Sede Central',
    saldo_pendiente: 0.0,
    monto_en_mora: 0.0,
    total_pagado_ciclo: 10.0,
    cantidad_comprobantes: 1,
    obligaciones_proximas: [],
    ultimo_comprobante: RESUMEN_TITULARES.HC21011.ultimo_comprobante,
  };

  const tieneMora = datos.monto_en_mora > 0;
  const esSolvente = datos.saldo_pendiente === 0;

  return (
    <div className="space-y-6">
      {/* Banner institucional de bienvenida */}
      <section className="rounded-xl bg-gradient-to-r from-red-950 via-red-900 to-red-800 p-6 text-white shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="space-y-1">
            <span className="inline-block rounded bg-white/15 px-2.5 py-0.5 font-mono text-[11px] font-bold tracking-wider text-red-100">
              CU-05 · MI PORTAL UNIVERSITARIO
            </span>
            <h1 className="text-2xl font-extrabold tracking-tight">
              Bienvenido/a, {datos.nombre}
            </h1>
            <p className="text-xs text-red-100">
              Identificador: <strong className="font-mono text-white">{datos.codigo}</strong> ·
              Calidad: <strong className="text-white">{datos.calidad}</strong> · {datos.unidad}
            </p>
          </div>

          <div className="flex flex-col items-end gap-1.5">
            <span
              className={`rounded-full px-3.5 py-1 text-xs font-extrabold shadow-xs ${
                esSolvente
                  ? 'bg-emerald-500 text-white'
                  : tieneMora
                  ? 'bg-amber-400 text-slate-950'
                  : 'bg-white text-red-950'
              }`}
            >
              {esSolvente
                ? '✓ ESTADO SOLVENTE'
                : tieneMora
                ? '⚠ OBLIGACIONES EN MORA'
                : 'SALDO PENDIENTE VIGENTE'}
            </span>
            <span className="text-[11px] text-red-200">
              {enLinea ? 'Datos sincronizados en tiempo real' : 'Modo Offline PWA activo'}
            </span>
          </div>
        </div>
      </section>

      {/* Tarjetas KPI personales */}
      <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Saldo Pendiente Total
          </span>
          <p className="mt-1 text-2xl font-extrabold text-slate-900">
            ${datos.saldo_pendiente.toFixed(2)}
          </p>
          <span className="text-xs text-slate-500">
            {datos.obligaciones_proximas.length} obligación(es) por pagar
          </span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Monto en Mora
          </span>
          <p
            className={`mt-1 text-2xl font-extrabold ${
              tieneMora ? 'text-rose-700' : 'text-emerald-700'
            }`}
          >
            ${datos.monto_en_mora.toFixed(2)}
          </p>
          <span className="text-xs text-slate-500">
            {tieneMora ? 'Requiere cancelación en caja' : 'Sin recargos vencidos'}
          </span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Pagado en el Ciclo
          </span>
          <p className="mt-1 text-2xl font-extrabold text-emerald-700">
            ${datos.total_pagado_ciclo.toFixed(2)}
          </p>
          <span className="text-xs text-slate-500">Aranceles validados</span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Comprobantes QR
          </span>
          <p className="mt-1 text-2xl font-extrabold text-slate-900">
            {datos.cantidad_comprobantes}
          </p>
          <span className="text-xs text-slate-500">Disponibles para descarga</span>
        </div>
      </section>

      {/* Accesos rápidos del miembro */}
      <section className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <Link
          to="/mi-cuenta"
          className="group rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:border-red-800 hover:ring-red-800"
        >
          <span className="font-mono text-[11px] font-bold text-red-800">CU-01</span>
          <h2 className="mt-1 text-sm font-bold text-slate-900 group-hover:text-red-900">
            Mi Estado de Cuenta →
          </h2>
          <p className="mt-1 text-xs text-slate-500">
            Consulta el detalle de aranceles pendientes y fechas de vencimiento.
          </p>
        </Link>

        <Link
          to="/mis-comprobantes"
          className="group rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:border-red-800 hover:ring-red-800"
        >
          <span className="font-mono text-[11px] font-bold text-red-800">CU-03</span>
          <h2 className="mt-1 text-sm font-bold text-slate-900 group-hover:text-red-900">
            Mis Comprobantes y QR →
          </h2>
          <p className="mt-1 text-xs text-slate-500">
            Filtra tus recibos pagados, muestra tu QR en ventanilla o imprime PDF.
          </p>
        </Link>

        <Link
          to="/verificar-qr/consulta"
          className="group rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:border-red-800 hover:ring-red-800"
        >
          <span className="font-mono text-[11px] font-bold text-red-800">CU-03</span>
          <h2 className="mt-1 text-sm font-bold text-slate-900 group-hover:text-red-900">
            Validar Comprobante QR →
          </h2>
          <p className="mt-1 text-xs text-slate-500">
            Verifica la autenticidad de un recibo mediante número o código UUID.
          </p>
        </Link>

        <Link
          to="/historial-offline"
          className="group rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:border-red-800 hover:ring-red-800"
        >
          <span className="font-mono text-[11px] font-bold text-red-800">CU-09</span>
          <h2 className="mt-1 text-sm font-bold text-slate-900 group-hover:text-red-900">
            Historial Caché Offline →
          </h2>
          <p className="mt-1 text-xs text-slate-500">
            Exhibe tus últimos recibos guardados aunque no tengas conexión a internet.
          </p>
        </Link>
      </section>

      {/* Bloque inferior: Obligaciones pendientes + Último comprobante QR */}
      <div className="grid gap-6 lg:grid-cols-5">
        {/* Columna izquierda: Obligaciones pendientes */}
        <section className="lg:col-span-3 rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
          <div className="mb-3 flex items-center justify-between border-b border-slate-100 pb-3">
            <div>
              <h2 className="text-base font-bold text-slate-900">
                Obligaciones Pendientes de Pago
              </h2>
              <p className="text-xs text-slate-500">
                Presenta tu carné o código institucional en cualquier caja de Colecturía para cancelar.
              </p>
            </div>
            <Link
              to="/mi-cuenta"
              className="text-xs font-bold text-red-800 hover:underline"
            >
              Ver todo
            </Link>
          </div>

          {datos.obligaciones_proximas.length === 0 ? (
            <div className="rounded-lg bg-emerald-50 p-4 text-sm text-emerald-900 ring-1 ring-emerald-200">
              No tienes pagos pendientes registrados en este momento.
            </div>
          ) : (
            <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
              {datos.obligaciones_proximas.map((item) => (
                <div
                  key={item.id}
                  className="flex items-center justify-between gap-3 p-3.5"
                >
                  <div>
                    <p className="text-sm font-semibold text-slate-900">{item.concepto}</p>
                    <p className="text-xs text-slate-500">
                      Vencimiento: {item.vence}
                      {item.vencida && (
                        <span className="ml-2 rounded bg-rose-100 px-1.5 py-0.5 text-[10px] font-bold text-rose-800">
                          EN MORA
                        </span>
                      )}
                    </p>
                  </div>
                  <span className="text-sm font-extrabold text-slate-900">
                    ${item.monto.toFixed(2)}
                  </span>
                </div>
              ))}
            </div>
          )}
        </section>

        {/* Columna derecha: Último comprobante QR emitido */}
        <section className="lg:col-span-2 rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 flex flex-col justify-between">
          <div>
            <div className="mb-3 border-b border-slate-100 pb-3">
              <span className="font-mono text-[11px] font-bold text-emerald-700">
                ÚLTIMO PAGO VALIDADO
              </span>
              <h2 className="text-base font-bold text-slate-900">
                Recibo #{datos.ultimo_comprobante.cobro_id}
              </h2>
            </div>

            <div className="flex items-center gap-4">
              <div className="rounded-lg border border-slate-200 bg-slate-50 p-2.5">
                <QRCodeSVG
                  value={`${window.location.origin}/verificar-qr/${datos.ultimo_comprobante.qr}`}
                  size={88}
                  level="M"
                />
              </div>
              <div className="space-y-1 text-xs">
                <p className="font-bold text-slate-900">
                  {datos.ultimo_comprobante.concepto}
                </p>
                <p className="text-slate-500">{datos.ultimo_comprobante.emitido}</p>
                <p className="text-base font-extrabold text-emerald-700">
                  ${datos.ultimo_comprobante.importe.toFixed(2)}
                </p>
              </div>
            </div>
          </div>

          <div className="mt-4 flex gap-2 pt-3 border-t border-slate-100">
            <Link
              to={`/verificar-qr/${datos.ultimo_comprobante.qr}`}
              className="flex-1 rounded-lg bg-red-900 py-2 text-center text-xs font-bold text-white transition hover:bg-red-800"
            >
              Abrir Comprobante
            </Link>
            <Link
              to="/mis-comprobantes"
              className="flex-1 rounded-lg border border-slate-300 bg-white py-2 text-center text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              Ver Historial
            </Link>
          </div>
        </section>
      </div>
    </div>
  );
}