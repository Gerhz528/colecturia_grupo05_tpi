import { useState, useEffect } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';
import { QRCodeSVG } from 'qrcode.react';

// Base de datos simulada de titulares y sus obligaciones pendientes (luego se consulta vía GET /api/cuentas/{codigo})
const TITULARES_EJEMPLO = {
  HC21011: {
    codigo: 'HC21011',
    nombre: 'Hector Alejandro Castro',
    calidad: 'ESTUDIANTE',
    estado: 'ACTIVO',
    obligaciones: [
      { id: 'ORG-101', referencia: 'CARNE-2026-HC21011', concepto: 'Renovación de Carné (Estudiante)', monto: 3.0, vence: '2026-12-20', vencida: false },
      { id: 'ORG-102', referencia: 'MAT-2026-2-HC21011', concepto: 'Matrícula Ciclo II-2026', monto: 10.0, vence: '2026-09-15', vencida: true },
      { id: 'ORG-103', referencia: 'CUO-2026-2-03', concepto: 'Cuota Mensual #3 Ciclo II-2026', monto: 6.0, vence: '2026-11-30', vencida: true },
    ],
  },
  'P-00004': {
    codigo: 'P-00004',
    nombre: 'Ing. Carlos Alberto Mendoza',
    calidad: 'DOCENTE',
    estado: 'ACTIVO',
    obligaciones: [
      { id: 'ORG-201', referencia: 'CARNE-2026-P00004', concepto: 'Renovación de Carné (Docente)', monto: 5.0, vence: '2026-12-30', vencida: false },
      { id: 'ORG-202', referencia: 'LIB-9012', concepto: 'Multa Biblioteca (6 días a $0.25)', monto: 1.5, vence: '2026-12-01', vencida: true },
    ],
  },
  RP21022: {
    codigo: 'RP21022',
    nombre: 'Katya Raquel Raymundo Pérez',
    calidad: 'ESTUDIANTE',
    estado: 'ACTIVO',
    obligaciones: [
      { id: 'ORG-301', referencia: 'MAT-2026-2-RP21022', concepto: 'Matrícula Ciclo II-2026', monto: 10.0, vence: '2026-09-15', vencida: true },
      { id: 'ORG-302', referencia: 'LIB-8842', concepto: 'Multa Biblioteca (4 días)', monto: 1.0, vence: '2026-11-28', vencida: true },
    ],
  },
};

export default function Cobro() {
  const { turnoCaja } = useAuthStore();
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const [enLinea, setEnLinea] = useState(navigator.onLine);

  // Estados de búsqueda y selección
  const [codigoBusqueda, setCodigoBusqueda] = useState('');
  const [titular, setTitular] = useState(null);
  const [errorBusqueda, setErrorBusqueda] = useState('');
  const [seleccionadas, setSeleccionadas] = useState([]);

  // Estados del formulario de pago (CU-02)
  const [medioPago, setMedioPago] = useState('EFECTIVO');
  const [referenciaMedio, setReferenciaMedio] = useState('');
  const [efectivoRecibido, setEfectivoRecibido] = useState('');
  const [errorCobro, setErrorCobro] = useState('');

  // Comprobante generado tras confirmar el cobro
  const [comprobanteGenerado, setComprobanteGenerado] = useState(null);

  // Función reutilizable para cargar titular por código/carné
  const cargarTitularPorCodigo = (codigoRaw) => {
    setErrorBusqueda('');
    setErrorCobro('');
    setComprobanteGenerado(null);

    const clave = (codigoRaw || '').trim().toUpperCase();
    if (!clave) {
      setErrorBusqueda('Ingresa un carné o código institucional para buscar.');
      return;
    }

    const encontrado = TITULARES_EJEMPLO[clave];
    if (!encontrado) {
      setTitular(null);
      setSeleccionadas([]);
      setErrorBusqueda(`No se encontró ningún miembro activo con el código "${clave}". Prueba con HC21011, P-00004 o RP21022.`);
      return;
    }

    setCodigoBusqueda(clave);
    setTitular(encontrado);
    setSeleccionadas(encontrado.obligaciones.map((o) => o.id));
    setReferenciaMedio('');
    setEfectivoRecibido('');
  };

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

  // Detecta si venimos desde "Ir a Cobrar →" con un carné o código
  useEffect(() => {
    const codigoRecibido =
      location.state?.codigo ||
      location.state?.carnet ||
      searchParams.get('carnet') ||
      searchParams.get('codigo');

    if (codigoRecibido) {
      cargarTitularPorCodigo(codigoRecibido);
    }
  }, [location.state, searchParams]);

  const buscarTitular = (e) => {
    e.preventDefault();
    cargarTitularPorCodigo(codigoBusqueda);
  };

  const toggleObligacion = (id) => {
    setErrorCobro('');
    setSeleccionadas((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  const obligacionesElegidas = titular
    ? titular.obligaciones.filter((o) => seleccionadas.includes(o.id))
    : [];

  const totalAPagar = obligacionesElegidas.reduce((acc, item) => acc + item.monto, 0);
  const cambioEfectivo =
    medioPago === 'EFECTIVO' && efectivoRecibido !== ''
      ? parseFloat(efectivoRecibido) - totalAPagar
      : 0;

  const confirmarCobro = (e) => {
    e.preventDefault();
    setErrorCobro('');

    if (!enLinea) {
      setErrorCobro('Sin conexión a la red: los cobros en caja están bloqueados en modo Offline (EF-06).');
      return;
    }
    if (!turnoCaja?.abierto) {
      setErrorCobro('No existe un turno de caja abierto para registrar transacciones.');
      return;
    }
    if (obligacionesElegidas.length === 0) {
      setErrorCobro('Selecciona al menos una obligación pendiente para cobrar.');
      return;
    }
    if ((medioPago === 'CHEQUE' || medioPago === 'TARJETA') && !referenciaMedio.trim()) {
      setErrorCobro(`El número de referencia o autorización es obligatorio para pagos con ${medioPago}.`);
      return;
    }
    if (medioPago === 'EFECTIVO' && efectivoRecibido !== '' && parseFloat(efectivoRecibido) < totalAPagar) {
      setErrorCobro('El efectivo recibido no puede ser menor al total exacto a cobrar.');
      return;
    }

    // Genera el comprobante con QR único (CU-02 / CU-03)
    const uuidSimulado = crypto.randomUUID
      ? crypto.randomUUID()
      : '550e8400-e29b-41d4-a716-446655440999';

    const nuevoComprobante = {
      cobro_id: Math.floor(1000 + Math.random() * 9000),
      qr: uuidSimulado,
      estado: 'VALIDO',
      caja: turnoCaja.caja,
      turno_id: turnoCaja.id,
      titular_codigo: titular.codigo,
      titular_nombre: titular.nombre,
      titular_calidad: titular.calidad,
      medio: medioPago,
      referencia_medio: medioPago === 'EFECTIVO' ? null : referenciaMedio.trim().toUpperCase(),
      importe: totalAPagar,
      emitido: new Date().toLocaleString('es-SV'),
      detalles: obligacionesElegidas,
    };

    // Actualiza la lista local removiendo las obligaciones ya canceladas
    const restantes = titular.obligaciones.filter((o) => !seleccionadas.includes(o.id));
    setTitular({ ...titular, obligaciones: restantes });
    setSeleccionadas([]);
    setReferenciaMedio('');
    setEfectivoRecibido('');
    setComprobanteGenerado(nuevoComprobante);
  };

  return (
    <div className="space-y-6">
      {/* Encabezado del módulo */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="font-mono text-xs font-bold text-emerald-700">CU-02 · VENTANILLA</span>
          <h1 className="text-xl font-bold text-slate-900">Registrar Cobro en Caja</h1>
          <p className="mt-0.5 text-sm text-slate-600">
            Busca al titular, selecciona los aranceles a cancelar y emite el comprobante con código QR.
          </p>
        </div>

        <div className="flex items-center gap-3">
          <div className="rounded-lg border border-emerald-200 bg-emerald-50 px-3.5 py-2 text-right">
            <p className="text-[11px] font-bold uppercase text-emerald-800">
              {turnoCaja?.caja || 'CAJA-01'} · Turno #{turnoCaja?.id || 14}
            </p>
            <p className="text-xs font-extrabold text-emerald-700">
              {turnoCaja?.abierto ? 'TURNO ABIERTO' : 'TURNO CERRADO'}
            </p>
          </div>
        </div>
      </section>

      {/* Aviso si se pierde conexión */}
      {!enLinea && (
        <div
          role="alert"
          className="rounded-xl border-l-4 border-amber-500 bg-amber-50 p-4 text-sm text-amber-900 ring-1 ring-amber-200"
        >
          <strong>Sin conexión a la red:</strong> No es posible registrar cobros en caja mientras el navegador esté en modo Offline.
        </div>
      )}

      {/* Paso 1: Buscador de titular */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500">
          1. Identificar Titular de la Cuenta
        </h2>
        <form onSubmit={buscarTitular} className="mt-3 flex flex-wrap gap-3">
          <input
            type="text"
            value={codigoBusqueda}
            onChange={(e) => setCodigoBusqueda(e.target.value)}
            placeholder="Carné o código institucional (Ej. HC21011, P-00004, RP21022)"
            className="flex-1 min-w-[250px] rounded-lg border border-slate-300 px-3.5 py-2 text-sm uppercase focus:border-red-800 focus:outline-none"
          />
          <button
            type="submit"
            className="rounded-lg bg-red-900 px-5 py-2 text-sm font-semibold text-white transition hover:bg-red-800 cursor-pointer"
          >
            Consultar Obligaciones
          </button>
        </form>

        {errorBusqueda && (
          <p className="mt-3 rounded-lg bg-rose-50 px-3.5 py-2 text-xs font-medium text-rose-800 ring-1 ring-rose-200">
            {errorBusqueda}
          </p>
        )}
      </section>

      {/* Paso 2 y 3: Selección de aranceles + Formulario de pago */}
      {titular && (
        <div className="grid gap-6 lg:grid-cols-5">
          {/* Columna izquierda: Datos del titular y tabla de deudas */}
          <section className="lg:col-span-3 space-y-4">
            <div className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
                <div>
                  <h3 className="text-base font-bold text-slate-900">{titular.nombre}</h3>
                  <p className="text-xs text-slate-500">
                    Código: <strong className="font-mono text-slate-700">{titular.codigo}</strong> ·
                    Calidad: <strong className="text-slate-700">{titular.calidad}</strong>
                  </p>
                </div>
                <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-bold text-emerald-800">
                  {titular.estado}
                </span>
              </div>

              <h4 className="mt-4 mb-2.5 text-xs font-bold uppercase tracking-wider text-slate-500">
                2. Selecciona los conceptos a cobrar ({titular.obligaciones.length} pendientes)
              </h4>

              {titular.obligaciones.length === 0 ? (
                <div className="rounded-lg bg-emerald-50 p-4 text-sm text-emerald-900 ring-1 ring-emerald-200">
                  Este titular no posee obligaciones pendientes de pago (Estado Solvente).
                </div>
              ) : (
                <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
                  {titular.obligaciones.map((item) => {
                    const marcado = seleccionadas.includes(item.id);
                    return (
                      <label
                        key={item.id}
                        className={`flex cursor-pointer items-center justify-between gap-3 p-3.5 transition ${
                          marcado ? 'bg-red-50/40' : 'hover:bg-slate-50'
                        }`}
                      >
                        <div className="flex items-start gap-3">
                          <input
                            type="checkbox"
                            checked={marcado}
                            onChange={() => toggleObligacion(item.id)}
                            className="mt-1 h-4 w-4 rounded border-slate-300 text-red-900 focus:ring-red-800"
                          />
                          <div>
                            <p className="text-sm font-semibold text-slate-900">{item.concepto}</p>
                            <p className="text-xs text-slate-500">
                              Ref: <span className="font-mono">{item.referencia}</span> · Vence:{' '}
                              {item.vence}
                              {item.vencida && (
                                <span className="ml-2 rounded bg-rose-100 px-1.5 py-0.5 text-[10px] font-bold text-rose-800">
                                  EN MORA
                                </span>
                              )}
                            </p>
                          </div>
                        </div>
                        <span className="text-sm font-bold text-slate-900">
                          ${item.monto.toFixed(2)}
                        </span>
                      </label>
                    );
                  })}
                </div>
              )}
            </div>
          </section>

          {/* Columna derecha: Medio de pago y confirmación */}
          <section className="lg:col-span-2">
            <form
              onSubmit={confirmarCobro}
              className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 space-y-4"
            >
              <h4 className="text-xs font-bold uppercase tracking-wider text-slate-500">
                3. Medio de Pago y Confirmación
              </h4>

              {/* Selector de medio de pago */}
              <div>
                <label className="mb-1.5 block text-xs font-semibold text-slate-700">
                  Medio de Pago
                </label>
                <div className="grid grid-cols-3 gap-2">
                  {['EFECTIVO', 'CHEQUE', 'TARJETA'].map((medio) => (
                    <button
                      key={medio}
                      type="button"
                      onClick={() => {
                        setMedioPago(medio);
                        setErrorCobro('');
                      }}
                      className={`rounded-lg border py-2 text-xs font-bold transition cursor-pointer ${
                        medioPago === medio
                          ? 'border-red-900 bg-red-900 text-white'
                          : 'border-slate-200 bg-slate-50 text-slate-700 hover:bg-slate-100'
                      }`}
                    >
                      {medio}
                    </button>
                  ))}
                </div>
              </div>

              {/* Campo condicional según el medio de pago */}
              {medioPago === 'EFECTIVO' ? (
                <div className="rounded-lg bg-slate-50 p-3 ring-1 ring-slate-200 space-y-2">
                  <label className="block text-xs font-semibold text-slate-700">
                    Efectivo recibido (Opcional para calcular vuelto)
                  </label>
                  <input
                    type="number"
                    step="0.01"
                    min="0"
                    value={efectivoRecibido}
                    onChange={(e) => setEfectivoRecibido(e.target.value)}
                    placeholder={`Ej. ${totalAPagar > 0 ? (Math.ceil(totalAPagar / 5) * 5).toFixed(2) : '0.00'}`}
                    className="w-full rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm focus:border-red-800 focus:outline-none"
                  />
                  {efectivoRecibido !== '' && parseFloat(efectivoRecibido) >= totalAPagar && (
                    <p className="text-xs font-semibold text-emerald-700">
                      Cambio / Vuelto a entregar: ${cambioEfectivo.toFixed(2)}
                    </p>
                  )}
                </div>
              ) : (
                <div>
                  <label className="mb-1 block text-xs font-semibold text-slate-700">
                    {medioPago === 'CHEQUE'
                      ? 'Número de Cheque y Banco *'
                      : 'Número de Autorización / Voucher *'}
                  </label>
                  <input
                    type="text"
                    required
                    value={referenciaMedio}
                    onChange={(e) => setReferenciaMedio(e.target.value)}
                    placeholder={medioPago === 'CHEQUE' ? 'Ej. CHQ-448910 Agrícola' : 'Ej. AUT-99812'}
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm uppercase focus:border-red-800 focus:outline-none"
                  />
                </div>
              )}

              {/* Resumen del importe exacto */}
              <div className="border-t border-slate-200 pt-3">
                <div className="flex items-center justify-between text-xs text-slate-500">
                  <span>Conceptos seleccionados:</span>
                  <span>{obligacionesElegidas.length}</span>
                </div>
                <div className="mt-1 flex items-center justify-between">
                  <span className="text-sm font-bold text-slate-800">Total Exacto a Cobrar:</span>
                  <span className="text-2xl font-extrabold text-slate-900">
                    ${totalAPagar.toFixed(2)}
                  </span>
                </div>
              </div>

              {errorCobro && (
                <p className="rounded-lg bg-rose-50 p-2.5 text-xs font-medium text-rose-800 ring-1 ring-rose-200">
                  {errorCobro}
                </p>
              )}

              <button
                type="submit"
                disabled={!enLinea || obligacionesElegidas.length === 0}
                className="w-full rounded-lg bg-emerald-700 py-2.5 text-sm font-bold text-white shadow-sm transition hover:bg-emerald-800 disabled:cursor-not-allowed disabled:bg-slate-300 cursor-pointer"
              >
                Confirmar Cobro y Emitir QR
              </button>
            </form>
          </section>
        </div>
      )}

      {/* Comprobante emitido tras confirmar el pago (CU-03) */}
      {comprobanteGenerado && (
        <section className="rounded-xl border-2 border-emerald-600 bg-white p-6 shadow-md">
          <div className="flex flex-wrap items-start justify-between gap-4 border-b border-dashed border-slate-300 pb-4">
            <div>
              <span className="inline-block rounded bg-emerald-100 px-2.5 py-0.5 text-xs font-bold text-emerald-800">
                ✓ COBRO REGISTRADO · COMPROBANTE #{comprobanteGenerado.cobro_id}
              </span>
              <h3 className="mt-1.5 text-lg font-extrabold text-slate-900">
                {comprobanteGenerado.titular_nombre} ({comprobanteGenerado.titular_codigo})
              </h3>
              <p className="text-xs text-slate-500">
                Emitido: {comprobanteGenerado.emitido} · {comprobanteGenerado.caja} (Turno #
                {comprobanteGenerado.turno_id}) · Medio: <strong>{comprobanteGenerado.medio}</strong>
                {comprobanteGenerado.referencia_medio &&
                  ` (Ref: ${comprobanteGenerado.referencia_medio})`}
              </p>
            </div>

            <div className="text-right">
              <span className="block text-xs uppercase text-slate-500">Importe Cancelado</span>
              <span className="text-2xl font-extrabold text-emerald-700">
                ${comprobanteGenerado.importe.toFixed(2)}
              </span>
            </div>
          </div>

          <div className="mt-4 grid gap-4 sm:grid-cols-3 items-center">
            <div className="sm:col-span-2 space-y-1.5 text-sm">
              <p className="text-xs font-bold uppercase text-slate-500">Detalle Cancelado:</p>
              {comprobanteGenerado.detalles.map((d) => (
                <div key={d.id} className="flex justify-between border-b border-slate-100 py-1">
                  <span>{d.concepto}</span>
                  <span className="font-semibold">${d.monto.toFixed(2)}</span>
                </div>
              ))}
              <p className="pt-2 font-mono text-xs text-slate-500 break-all">
                Token QR: {comprobanteGenerado.qr}
              </p>
            </div>

            <div className="flex flex-col items-center justify-center rounded-lg bg-slate-50 p-3 ring-1 ring-slate-200">
              <div className="rounded-lg border border-slate-200 bg-white p-2 shadow-xs">
                <QRCodeSVG
                  value={`${window.location.origin}/verificar-qr/${comprobanteGenerado.qr}`}
                  size={96}
                  level="M"
                />
              </div>
              <div className="mt-3 flex w-full gap-2">
                <button
                  type="button"
                  onClick={() => window.print()}
                  className="flex-1 rounded bg-red-900 py-1.5 text-xs font-semibold text-white hover:bg-red-800 cursor-pointer"
                >
                  Imprimir
                </button>
                <Link
                  to={`/verificar-qr/${comprobanteGenerado.qr}`}
                  className="flex-1 rounded bg-slate-200 py-1.5 text-center text-xs font-semibold text-slate-800 hover:bg-slate-300"
                >
                  Verificar
                </Link>
              </div>
            </div>
          </div>
        </section>
      )}
    </div>
  );
}