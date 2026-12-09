import { useState, useEffect, useMemo } from 'react';
import { useAuthStore } from '../store/authStore';

// Cobros de la jornada actual (luego viene de GET /api/caja/cobros-dia)
const COBROS_JORNADA_INICIAL = [
  {
    cobro_id: 1045,
    qr: '990e8400-e29b-41d4-a716-446655440010',
    fecha: '09/12/2026',
    hora: '03:42:15 p. m.',
    caja: 'CAJA-01',
    turno_id: 14,
    estado_turno: 'ABIERTA',
    cajero_nombre: 'María Elena Vásquez',
    cajero_codigo: 'C-0102',
    titular_codigo: 'HC21011',
    titular_nombre: 'Hector Alejandro Castro',
    titular_calidad: 'ESTUDIANTE',
    medio: 'EFECTIVO',
    importe: 10.0,
    estado: 'VALIDO',
    detalles: [{ id: 'D-201', concepto: 'Matrícula Ciclo II-2026', monto: 10.0 }],
    auditoria_anulacion: null,
  },
  {
    cobro_id: 1044,
    qr: '990e8400-e29b-41d4-a716-446655440011',
    fecha: '09/12/2026',
    hora: '02:58:04 p. m.',
    caja: 'CAJA-02',
    turno_id: 15,
    estado_turno: 'ABIERTA',
    cajero_nombre: 'José Luis Hernández',
    cajero_codigo: 'C-0108',
    titular_codigo: 'RP21022',
    titular_nombre: 'Katya Raquel Raymundo Pérez',
    titular_calidad: 'ESTUDIANTE',
    medio: 'TARJETA',
    importe: 11.0,
    estado: 'VALIDO',
    detalles: [
      { id: 'D-202', concepto: 'Matrícula Ciclo II-2026', monto: 10.0 },
      { id: 'D-203', concepto: 'Multa Biblioteca (4 días)', monto: 1.0 },
    ],
    auditoria_anulacion: null,
  },
  {
    cobro_id: 1041,
    qr: '990e8400-e29b-41d4-a716-446655440012',
    fecha: '09/12/2026',
    hora: '11:15:30 a. m.',
    caja: 'CAJA-03',
    turno_id: 12,
    estado_turno: 'CERRADA',
    cajero_nombre: 'Ana Patricia Gómez',
    cajero_codigo: 'C-0114',
    titular_codigo: 'P-00004',
    titular_nombre: 'Ing. Carlos Alberto Mendoza',
    titular_calidad: 'DOCENTE',
    medio: 'EFECTIVO',
    importe: 5.0,
    estado: 'VALIDO',
    detalles: [{ id: 'D-204', concepto: 'Reposición de Carné (Docente)', monto: 5.0 }],
    auditoria_anulacion: null,
  },
  {
    cobro_id: 1038,
    qr: '550e8400-e29b-41d4-a716-446655440002',
    fecha: '09/12/2026',
    hora: '09:20:00 a. m.',
    caja: 'CAJA-01',
    turno_id: 14,
    estado_turno: 'ABIERTA',
    cajero_nombre: 'María Elena Vásquez',
    cajero_codigo: 'C-0102',
    titular_codigo: 'P-00004',
    titular_nombre: 'Ing. Carlos Alberto Mendoza',
    titular_calidad: 'DOCENTE',
    medio: 'TARJETA',
    importe: 5.0,
    estado: 'ANULADO',
    detalles: [{ id: 'D-205', concepto: 'Reposición de Carné (Docente)', monto: 5.0 }],
    auditoria_anulacion: {
      causal: 'ERROR_ARANCEL',
      motivo: 'Se cobró arancel duplicado reportado de inmediato en ventanilla.',
      supervisor_nombre: 'Lic. Roberto Sandoval',
      supervisor_codigo: 'CG-01',
      fecha_hora: '09/12/2026, 09:32:10 a. m.',
    },
  },
];

const CAUSALES_ANULACION = [
  { value: 'ERROR_ARANCEL', label: 'Error en selección de arancel o concepto cobrado' },
  { value: 'ERROR_TITULAR', label: 'Cobro aplicado a carné / código de titular equivocado' },
  { value: 'ERROR_MEDIO_PAGO', label: 'Registro incorrecto de medio de pago (Efectivo/POS)' },
  { value: 'DUPLICIDAD_COBRO', label: 'Duplicidad de transacción en el mismo turno' },
  { value: 'RECHAZO_POS', label: 'Reverso o fallo de confirmación en terminal bancaria POS' },
];

export default function Anulaciones() {
  const usuario = useAuthStore((state) => state.usuario);
  const [enLinea, setEnLinea] = useState(navigator.onLine);
  const [cobros, setCobros] = useState(COBROS_JORNADA_INICIAL);

  // Filtros
  const [busqueda, setBusqueda] = useState('');
  const [filtroCaja, setFiltroCaja] = useState('TODAS');
  const [filtroEstado, setFiltroEstado] = useState('TODOS');

  // Estado del modal/panel de anulación
  const [reciboSeleccionado, setReciboSeleccionado] = useState(null);
  const [causal, setCausal] = useState('ERROR_ARANCEL');
  const [motivoDetalle, setMotivoDetalle] = useState('');
  const [confirmacionCheck, setConfirmacionCheck] = useState(false);
  const [errorForm, setErrorForm] = useState('');
  const [alertaExito, setAlertaExito] = useState(null);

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

  const roles = usuario?.roles || [];
  const esColectorGeneral = roles.includes('COLECTOR_GENERAL');

  const cobrosFiltrados = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    const soloNumero = busqueda.trim().replace(/^#/, '');

    return cobros.filter((c) => {
      const cumpleCaja = filtroCaja === 'TODAS' || c.caja === filtroCaja;
      const cumpleEstado = filtroEstado === 'TODOS' || c.estado === filtroEstado;
      if (!q) return cumpleCaja && cumpleEstado;

      const coincideNum = String(c.cobro_id).includes(soloNumero);
      const coincideCarnet = c.titular_codigo.toLowerCase().includes(q);
      const coincideNombre = c.titular_nombre.toLowerCase().includes(q);
      const coincideUUID = c.qr.toLowerCase().includes(q);

      return (
        cumpleCaja &&
        cumpleEstado &&
        (coincideNum || coincideCarnet || coincideNombre || coincideUUID)
      );
    });
  }, [cobros, busqueda, filtroCaja, filtroEstado]);

  const abrirPanelAnulacion = (recibo) => {
    setReciboSeleccionado(recibo);
    setCausal('ERROR_ARANCEL');
    setMotivoDetalle('');
    setConfirmacionCheck(false);
    setErrorForm('');
    setAlertaExito(null);
  };

  const ejecutarAnulacion = (e) => {
    e.preventDefault();
    setErrorForm('');

    if (!esColectorGeneral) {
      setErrorForm('Acceso denegado: Solo el perfil COLECTOR_GENERAL puede ejecutar anulaciones.');
      return;
    }

    if (!enLinea) {
      setErrorForm('No es posible anular comprobantes sin conexión a internet.');
      return;
    }

    if (reciboSeleccionado.estado_turno !== 'ABIERTA') {
      setErrorForm('La caja correspondiente ya realizó cierre de turno. No procede anulación directa.');
      return;
    }

    if (motivoDetalle.trim().length < 15) {
      setErrorForm('Debes ingresar una justificación detallada de al menos 15 caracteres para auditoría.');
      return;
    }

    if (!confirmacionCheck) {
      setErrorForm('Debes marcar la casilla de confirmación antes de revocar el comprobante.');
      return;
    }

    const fechaHoraActual = new Date().toLocaleString('es-SV');
    const registroAuditoria = {
      causal,
      motivo: motivoDetalle.trim(),
      supervisor_nombre: usuario?.nombre || 'Lic. Roberto Sandoval',
      supervisor_codigo: usuario?.codigo || 'CG-01',
      fecha_hora: fechaHoraActual,
    };

    setCobros((prev) =>
      prev.map((item) =>
        item.cobro_id === reciboSeleccionado.cobro_id
          ? {
              ...item,
              estado: 'ANULADO',
              auditoria_anulacion: registroAuditoria,
            }
          : item
      )
    );

    setAlertaExito({
      cobro_id: reciboSeleccionado.cobro_id,
      titular: `${reciboSeleccionado.titular_nombre} (${reciboSeleccionado.titular_codigo})`,
      importe: reciboSeleccionado.importe,
      fecha_hora: fechaHoraActual,
    });

    setReciboSeleccionado(null);
  };

  // Guard de seguridad visual si entra alguien sin el rol autorizado
  if (!esColectorGeneral) {
    return (
      <div className="mx-auto max-w-2xl rounded-xl border-l-4 border-rose-600 bg-rose-50 p-6 text-rose-950 shadow-sm ring-1 ring-rose-200">
        <h2 className="text-base font-bold">Acceso Restringido · CU-12</h2>
        <p className="mt-1 text-sm">
          La anulación de comprobantes de pago es una función exclusiva del{' '}
          <strong>Colector General</strong> por control interno y auditoría.
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Encabezado */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <span className="font-mono text-xs font-bold text-rose-700">
              CU-12 · CONTROL INTERNO Y AUDITORÍA
            </span>
            <h1 className="text-xl font-bold text-slate-900">
              Anulación Auditada de Pagos del Día
            </h1>
            <p className="mt-1 text-xs text-slate-600">
              Revoca recibos emitidos durante la jornada actual antes del cierre de caja, invalidando su QR y restableciendo la deuda del titular.
            </p>
          </div>

          <div className="rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-2 text-right text-xs">
            <span className="block text-slate-500">Supervisor Autorizado</span>
            <strong className="text-slate-900">
              {usuario?.nombre || 'Lic. Roberto Sandoval'} ({usuario?.codigo || 'CG-01'})
            </strong>
          </div>
        </div>

        {/* Filtros de búsqueda */}
        <div className="mt-4 grid gap-3 border-t border-slate-100 pt-4 sm:grid-cols-4">
          <input
            type="text"
            value={busqueda}
            onChange={(e) => setBusqueda(e.target.value)}
            placeholder="Buscar por N° recibo, carné o titular..."
            className="sm:col-span-2 rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-red-800 focus:outline-none"
          />

          <select
            value={filtroCaja}
            onChange={(e) => setFiltroCaja(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-700 focus:border-red-800 focus:outline-none"
          >
            <option value="TODAS">Todas las cajas</option>
            <option value="CAJA-01">CAJA-01</option>
            <option value="CAJA-02">CAJA-02</option>
            <option value="CAJA-03">CAJA-03</option>
          </select>

          <select
            value={filtroEstado}
            onChange={(e) => setFiltroEstado(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-700 focus:border-red-800 focus:outline-none"
          >
            <option value="TODOS">Todos los estados</option>
            <option value="VALIDO">Solo Válidos (Anulables)</option>
            <option value="ANULADO">Solo Anulados</option>
          </select>
        </div>
      </section>

      {/* Banner de confirmación tras anular */}
      {alertaExito && (
        <div className="rounded-xl border-l-4 border-emerald-600 bg-emerald-50 p-4 text-xs text-emerald-950 ring-1 ring-emerald-200 flex items-center justify-between gap-3">
          <div>
            <p className="font-bold text-sm">
              ✓ Comprobante #{alertaExito.cobro_id} anulado y registrado en bitácora
            </p>
            <p className="mt-0.5">
              Titular: <strong>{alertaExito.titular}</strong> · Monto restablecido a deuda:{' '}
              <strong>${alertaExito.importe.toFixed(2)}</strong> · Fecha/Hora:{' '}
              {alertaExito.fecha_hora}
            </p>
          </div>
          <button
            type="button"
            onClick={() => setAlertaExito(null)}
            className="rounded bg-emerald-800 px-3 py-1.5 font-semibold text-white hover:bg-emerald-900 cursor-pointer"
          >
            Entendido
          </button>
        </div>
      )}

      {/* Formulario activo de anulación auditada */}
      {reciboSeleccionado && (
        <section className="rounded-xl border-2 border-rose-600 bg-white p-5 shadow-md">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-rose-100 pb-3">
            <div>
              <span className="rounded bg-rose-100 px-2 py-0.5 font-mono text-[11px] font-bold text-rose-800">
                PROCESO DE REVOCACIÓN IRREVERSIBLE
              </span>
              <h2 className="mt-1 text-lg font-extrabold text-slate-900">
                Anular Recibo #{reciboSeleccionado.cobro_id} — $
                {reciboSeleccionado.importe.toFixed(2)}
              </h2>
            </div>
            <button
              type="button"
              onClick={() => setReciboSeleccionado(null)}
              className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
            >
              Cancelar
            </button>
          </div>

          <div className="mt-4 grid gap-3 rounded-lg bg-slate-50 p-3.5 text-xs ring-1 ring-slate-200 sm:grid-cols-3">
            <div>
              <span className="block text-slate-500">Titular del Pago</span>
              <strong className="text-slate-900">
                {reciboSeleccionado.titular_nombre} ({reciboSeleccionado.titular_codigo})
              </strong>
            </div>
            <div>
              <span className="block text-slate-500">Ventanilla y Cajero Emisor</span>
              <strong className="text-slate-900">
                {reciboSeleccionado.caja} (Turno #{reciboSeleccionado.turno_id}) ·{' '}
                {reciboSeleccionado.cajero_nombre}
              </strong>
            </div>
            <div>
              <span className="block text-slate-500">Conceptos a Revertir</span>
              <strong className="text-slate-900">
                {reciboSeleccionado.detalles.map((d) => d.concepto).join(' + ')}
              </strong>
            </div>
          </div>

          <form onSubmit={ejecutarAnulacion} className="mt-4 space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label className="block text-xs font-bold uppercase text-slate-700">
                  1. Causal Tipificada de Anulación
                </label>
                <select
                  value={causal}
                  onChange={(e) => setCausal(e.target.value)}
                  className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-rose-700 focus:outline-none"
                >
                  {CAUSALES_ANULACION.map((item) => (
                    <option key={item.value} value={item.value}>
                      {item.label}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="block text-xs font-bold uppercase text-slate-700">
                  2. Justificación Detallada para Auditoría (Obligatoria)
                </label>
                <textarea
                  rows={2}
                  value={motivoDetalle}
                  onChange={(e) => setMotivoDetalle(e.target.value)}
                  placeholder="Describe el motivo exacto, respaldo documental o solicitud del cajero/titular..."
                  className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-rose-700 focus:outline-none"
                />
              </div>
            </div>

            <label className="flex items-start gap-2.5 rounded-lg bg-rose-50 p-3 text-xs text-rose-950 ring-1 ring-rose-200 cursor-pointer">
              <input
                type="checkbox"
                checked={confirmacionCheck}
                onChange={(e) => setConfirmacionCheck(e.target.checked)}
                className="mt-0.5 h-4 w-4 accent-rose-700"
              />
              <span>
                Confirmo que he verificado el comprobante físico/digital y autorizo invalidar el
                código QR <strong>{reciboSeleccionado.qr}</strong>, descontar{' '}
                <strong>${reciboSeleccionado.importe.toFixed(2)}</strong> del arqueo de{' '}
                <strong>{reciboSeleccionado.caja}</strong> y reactivar la obligación pendiente del
                titular.
              </span>
            </label>

            {errorForm && (
              <p className="rounded-lg bg-rose-100 px-3 py-2 text-xs font-bold text-rose-900">
                {errorForm}
              </p>
            )}

            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setReciboSeleccionado(null)}
                className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
              >
                Cancelar
              </button>
              <button
                type="submit"
                className="rounded-lg bg-rose-700 px-5 py-2 text-xs font-bold text-white shadow-xs transition hover:bg-rose-800 cursor-pointer"
              >
                Confirmar Anulación Auditada
              </button>
            </div>
          </form>
        </section>
      )}

      {/* Tabla de movimientos de la jornada */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
          <h2 className="text-base font-bold text-slate-900">
            Comprobantes Emitidos en la Jornada ({cobrosFiltrados.length})
          </h2>
          <span className="text-xs text-slate-500">
            Solo se permiten anulaciones en cajas con <strong>Turno Abierto</strong>.
          </span>
        </div>

        <div className="overflow-x-auto rounded-lg border border-slate-200">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-[11px] font-bold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Recibo / Hora</th>
                <th className="px-4 py-3">Caja / Cajero</th>
                <th className="px-4 py-3">Titular y Concepto</th>
                <th className="px-4 py-3">Estado</th>
                <th className="px-4 py-3 text-right">Importe</th>
                <th className="px-4 py-3 text-right">Acción</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {cobrosFiltrados.map((c) => {
                const puedeAnular = c.estado === 'VALIDO' && c.estado_turno === 'ABIERTA';

                return (
                  <tr key={c.cobro_id} className="hover:bg-slate-50">
                    <td className="px-4 py-3">
                      <span className="font-mono font-bold text-slate-900">#{c.cobro_id}</span>
                      <span className="block text-xs text-slate-500">{c.hora}</span>
                    </td>

                    <td className="px-4 py-3">
                      <span className="font-mono text-xs font-bold text-slate-800">
                        {c.caja} · Turno #{c.turno_id}
                      </span>
                      <span className="block text-xs text-slate-500">{c.cajero_nombre}</span>
                    </td>

                    <td className="px-4 py-3">
                      <span className="font-semibold text-slate-900">
                        {c.titular_nombre} ({c.titular_codigo})
                      </span>
                      <span className="block text-xs text-slate-600">
                        {c.detalles.map((d) => d.concepto).join(' + ')} ·{' '}
                        <strong>{c.medio}</strong>
                      </span>
                      {c.auditoria_anulacion && (
                        <span className="mt-1 block rounded bg-rose-50 px-2 py-1 text-[11px] text-rose-900 ring-1 ring-rose-200">
                          <strong>Anulado por {c.auditoria_anulacion.supervisor_nombre}:</strong>{' '}
                          {c.auditoria_anulacion.motivo} ({c.auditoria_anulacion.fecha_hora})
                        </span>
                      )}
                    </td>

                    <td className="px-4 py-3">
                      {c.estado === 'VALIDO' ? (
                        <span className="rounded bg-emerald-100 px-2 py-0.5 text-[10px] font-bold text-emerald-800">
                          VÁLIDO
                        </span>
                      ) : (
                        <span className="rounded bg-rose-100 px-2 py-0.5 text-[10px] font-bold text-rose-800">
                          ANULADO
                        </span>
                      )}
                      {c.estado === 'VALIDO' && c.estado_turno !== 'ABIERTA' && (
                        <span className="mt-1 block text-[10px] font-semibold text-amber-700">
                          Caja Cerrada
                        </span>
                      )}
                    </td>

                    <td
                      className={`px-4 py-3 text-right font-extrabold ${
                        c.estado === 'VALIDO'
                          ? 'text-slate-900'
                          : 'text-rose-700 line-through'
                      }`}
                    >
                      ${c.importe.toFixed(2)}
                    </td>

                    <td className="px-4 py-3 text-right">
                      {puedeAnular ? (
                        <button
                          type="button"
                          onClick={() => abrirPanelAnulacion(c)}
                          className="rounded-lg bg-rose-700 px-3 py-1.5 text-xs font-bold text-white transition hover:bg-rose-800 cursor-pointer"
                        >
                          Anular Pago
                        </button>
                      ) : (
                        <span className="text-xs text-slate-400">
                          {c.estado === 'ANULADO' ? 'Revocado' : 'Bloqueado (Cierre)'}
                        </span>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}