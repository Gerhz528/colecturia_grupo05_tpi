import { useState, useEffect, useMemo } from 'react';
import { useAuthStore } from '../store/authStore';
import { solicitar } from '../apis/colecturia';
import { useApiConsulta } from '../hooks/useApiConsulta';



const CAUSALES_ANULACION = [
  { value: 'ERROR_ARANCEL', label: 'Error en selección de arancel o concepto cobrado' },
  { value: 'ERROR_TITULAR', label: 'Cobro aplicado a carné / código de titular equivocado' },
  { value: 'ERROR_MEDIO_PAGO', label: 'Registro incorrecto de medio de pago (Efectivo/POS)' },
  { value: 'DUPLICIDAD_COBRO', label: 'Duplicidad de transacción en el mismo turno' },
  { value: 'RECHAZO_POS', label: 'Reverso o fallo de confirmación en terminal bancaria POS' },
];

function fechaActual() {
  const partes = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'America/El_Salvador',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit'
  }).formatToParts(new Date());

  const obtener = tipo =>
      partes.find(p => p.type === tipo).value;

  return `${obtener('year')}-${obtener('month')}-${obtener('day')}`;
}

export default function Anulaciones() {
  const operadorId = useAuthStore(state => state.usuario?.id);

  return <AnulacionesContenido key={operadorId || 'sin-operador'} />;
      }
function AnulacionesContenido() {
  const usuario = useAuthStore((state) => state.usuario);
  const [enLinea, setEnLinea] = useState(navigator.onLine);
  const [guardando, setGuardando] = useState(false);
  const [pagina, setPagina] = useState(0);

  // Filtros
  const [busqueda, setBusqueda] = useState('');

  const [filtroMedio, setFiltroMedio] = useState('TODOS');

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


  const consulta = useApiConsulta(
      esColectorGeneral && enLinea
          ? `/cobros?pagina=${pagina}&tamanio=20`
          : null
  );

  const cobros = useMemo(() => {
    return (consulta.datos?.items || []).map(c => ({
      cobro_id: c.cobroId,
      qr: c.codigoQr,
      fecha: c.fechaCobro?.slice(0, 10) || '',
      hora: c.fechaCobro?.slice(11, 19) || '',
      titular_codigo: c.carnet || '',
      titular_nombre: c.nombrePersona || '',
      medio: c.medioPago,
      importe: Number(c.total),
      estado: c.estado,
      anulado: c.anulado,

      detalles: (c.detalles || []).map((d, i) => ({
        id: i,
        concepto: d.arancel,
        monto: Number(d.monto)
      }))
    }));
  }, [consulta.datos]);



  const cobrosFiltrados = useMemo(() => {

    const q = busqueda.trim()
        .replace(/^#/, '')
        .toLowerCase();

    return cobros.filter(c => {

      const cumpleMedio =
          filtroMedio === 'TODOS' ||
          c.medio === filtroMedio;

      const cumpleEstado =
          filtroEstado === 'TODOS' ||
          c.estado === filtroEstado;

      const coincideBusqueda =
          !q ||
          String(c.cobro_id).toLowerCase().includes(q) ||
          c.titular_codigo.toLowerCase().includes(q) ||
          c.titular_nombre.toLowerCase().includes(q) ||
          c.qr.toLowerCase().includes(q);

      return cumpleMedio &&
          cumpleEstado &&
          coincideBusqueda;
    });

  }, [cobros, busqueda, filtroMedio, filtroEstado]);


  const abrirPanelAnulacion = (recibo) => {
    setReciboSeleccionado(recibo);
    setCausal('ERROR_ARANCEL');
    setMotivoDetalle('');
    setConfirmacionCheck(false);
    setErrorForm('');
    setAlertaExito(null);
  };


  const ejecutarAnulacion = async (e) => {

    e.preventDefault();
    setErrorForm('');

    if (guardando || !reciboSeleccionado) return;

    if (!esColectorGeneral) {
      setErrorForm(
          'Solo el Colector General puede realizar anulaciones.'
      );
      return;
    }

    if (!enLinea) {
      setErrorForm(
          'No es posible anular comprobantes sin conexión.'
      );
      return;
    }

    if (reciboSeleccionado.estado !== 'VALIDO') {
      setErrorForm('El comprobante ya no es válido.');
      return;
    }

    if (reciboSeleccionado.fecha !== fechaActual()) {
      setErrorForm(
          'Solo se pueden anular cobros del día actual.'
      );
      return;
    }

    if (motivoDetalle.trim().length < 15) {
      setErrorForm(
          'Debes ingresar una justificación de al menos 15 caracteres.'
      );
      return;
    }

    if (!confirmacionCheck) {
      setErrorForm(
          'Debes marcar la casilla de confirmación.'
      );
      return;
    }

    setGuardando(true);

    try {

      const resultado = await solicitar(
          `/cobros/${reciboSeleccionado.cobro_id}/anulacion`,
          {
            metodo: 'POST',
            cuerpo: {
              motivo: `${causal}: ${motivoDetalle.trim()}`
            }
          }
      );

      setAlertaExito({
        cobro_id: reciboSeleccionado.cobro_id,

        titular:
            `${reciboSeleccionado.titular_nombre} ` +
            `(${reciboSeleccionado.titular_codigo})`,

        importe: Number(resultado.montoAnulado),

        fecha_hora: resultado.anulado
      });

      setReciboSeleccionado(null);

      consulta.refrescar();

    } catch (error) {

      setErrorForm(error.message);

    } finally {

      setGuardando(false);
    }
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
              {usuario?.nombre} ({usuario?.roles?.join(', ')})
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
              value={filtroMedio}
              onChange={e => setFiltroMedio(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            <option value="TODOS">Todos los medios</option>
            <option value="EFECTIVO">Efectivo</option>
            <option value="CHEQUE">Cheque</option>
            <option value="TARJETA">Tarjeta</option>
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

              <div>
    <span className="block text-slate-500">
        Medio de pago
    </span>
                la caja correspondiente
              </div>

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
                    maxLength={450}
                    disabled={guardando}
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
                disabled={guardando}
                {guardando
                    ? 'Procesando...'
                    : 'Confirmar Anulación Auditada'}

              </button>
            </div>
          </form>
        </section>
      )}

      {/* Tabla de movimientos de la jornada */}

      {consulta.cargando && (
          <p className="text-sm text-slate-600">
            Consultando cobros...
          </p>
      )}

      {consulta.error && (
          <p role="alert" className="rounded bg-red-100 p-3 text-red-800">
            {consulta.error.message}
          </p>
      )}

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
                <th className="px-4 py-3">Medio de pago</th>
                <th className="px-4 py-3">Titular y Concepto</th>
                <th className="px-4 py-3">Estado</th>
                <th className="px-4 py-3 text-right">Importe</th>
                <th className="px-4 py-3 text-right">Acción</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {cobrosFiltrados.map((c) => {
                const puedeAnular =
                    c.estado === 'VALIDO' &&
                    c.fecha === fechaActual() &&
                    enLinea;

                return (
                  <tr key={c.cobro_id} className="hover:bg-slate-50">
                    <td className="px-4 py-3">
                      <span className="font-mono font-bold text-slate-900">#{c.cobro_id}</span>
                      <span className="block text-xs text-slate-500">{c.fecha} · {c.hora}</span>
                    </td>

                    <td className="px-4 py-3">
    <span className="font-semibold text-slate-800">
        {c.medio}
    </span>
                    </td>

                    <td className="px-4 py-3">
                      <span className="font-semibold text-slate-900">
                        {c.titular_nombre} ({c.titular_codigo})
                      </span>
                      <span className="block text-xs text-slate-600">
                        {c.detalles.map((d) => d.concepto).join(' + ')} ·{' '}
                        <strong>{c.medio}</strong>
                      </span>
                      {c.anulado && (
                          <span className="mt-1 block rounded bg-rose-50 px-2 py-1 text-xs text-rose-900">
        Anulado el: {c.anulado.replace('T', ' ')}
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
                          {c.estado === 'ANULADO' ? 'Revocado' : 'No disponible'}
                        </span>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>

        {consulta.datos && (
            <div className="flex items-center justify-between gap-3 p-4">

              <button
                  disabled={pagina === 0 || guardando}
                  onClick={() => {
                    setReciboSeleccionado(null);
                    setPagina(p => p - 1);
                  }}
                  className="rounded border px-3 py-2 disabled:opacity-40"
              >
                Anterior
              </button>

              <span className="text-sm">
            Página {pagina + 1} de {
                Math.max(1, consulta.datos.totalPaginas)
              }
        </span>

              <button
                  disabled={
                      guardando ||
                      pagina + 1 >= consulta.datos.totalPaginas
                  }
                  onClick={() => {
                    setReciboSeleccionado(null);
                    setPagina(p => p + 1);
                  }}
                  className="rounded border px-3 py-2 disabled:opacity-40"
              >
                Siguiente
              </button>

            </div>
        )}

      </section>
    </div>
  );
}