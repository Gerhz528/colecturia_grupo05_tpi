import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useAuthStore } from './store/authStore';

// Simulación de registros almacenados en IndexedDB / LocalStorage para consulta sin red (CU-09)
const CACHE_DEMO = {
  ultima_sincronizacion: '08/12/2026, 8:45:12 p. m.',
  estado_cuenta_personal: {
    codigo: 'RP21022',
    nombre: 'Katya Raquel Raymundo Pérez',
    saldo_pendiente: 11.0,
    obligaciones: [
      { id: 'ORG-301', concepto: 'Matrícula Ciclo II-2026', monto: 10.0, estado: 'EN MORA' },
      { id: 'ORG-302', concepto: 'Multa Biblioteca (4 días)', monto: 1.0, estado: 'EN MORA' },
    ],
  },
  comprobantes_cacheados: [
    {
      cobro_id: 5189,
      qr: '85dcfa44-d3d1-439b-bd35-1bc5591d7831',
      titular_codigo: 'RP21022',
      titular_nombre: 'Katya Raquel Raymundo Pérez',
      concepto: 'Matrícula Ciclo II-2026 + Multa Biblioteca',
      importe: 11.0,
      emitido: '08/12/2026, 7:51:00 p. m.',
      estado: 'VALIDO',
      sincronizado: true,
    },
    {
      cobro_id: 1042,
      qr: '550e8400-e29b-41d4-a716-446655440001',
      titular_codigo: 'HC21011',
      titular_nombre: 'Hector Alejandro Castro',
      concepto: 'Matrícula Ciclo II-2026',
      importe: 10.0,
      emitido: '08/12/2026, 2:15:10 p. m.',
      estado: 'VALIDO',
      sincronizado: true,
    },
    {
      cobro_id: 1038,
      qr: '550e8400-e29b-41d4-a716-446655440002',
      titular_codigo: 'P-00004',
      titular_nombre: 'Ing. Carlos Alberto Mendoza',
      concepto: 'Reposición de Carné (Docente)',
      importe: 5.0,
      emitido: '08/12/2026, 1:25:00 p. m.',
      estado: 'ANULADO',
      sincronizado: true,
    },
  ],
};

export default function HistorialOffline() {
  const usuario = useAuthStore((state) => state.usuario);
  const [enLinea, setEnLinea] = useState(navigator.onLine);
  const [ultimaSync, setUltimaSync] = useState(CACHE_DEMO.ultima_sincronizacion);
  const [sincronizando, setSincronizando] = useState(false);
  const [mensajeSistema, setMensajeSistema] = useState('');
  const [registros, setRegistros] = useState(CACHE_DEMO.comprobantes_cacheados);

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
  const esOperadorCaja =
    roles.includes('COLECTOR') || roles.includes('COLECTOR_GENERAL');

  // Privacidad: Si es solo MIEMBRO, filtra únicamente sus propios comprobantes en caché
  const comprobantesVisibles = esOperadorCaja
    ? registros
    : registros.filter(
        (c) =>
          c.titular_codigo.toUpperCase() ===
          (usuario?.codigo || 'RP21022').toUpperCase()
      );

  const handleSincronizarAhora = () => {
    if (!enLinea) {
      setMensajeSistema(
        'No es posible sincronizar sin conexión a internet. Los datos locales siguen disponibles en modo lectura.'
      );
      return;
    }

    setSincronizando(true);
    setMensajeSistema('');

    setTimeout(() => {
      setSincronizando(false);
      setUltimaSync(new Date().toLocaleString('es-SV'));
      setRegistros(CACHE_DEMO.comprobantes_cacheados);
      setMensajeSistema('Caché local actualizada correctamente con el servidor central.');
    }, 600);
  };

  const handleLimpiarCache = () => {
    setRegistros([]);
    setMensajeSistema('Caché local vaciada. Presiona "Sincronizar Ahora" cuando tengas red para descargar respaldos.');
  };

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      {/* Encabezado y estado de red PWA */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <span className="font-mono text-xs font-bold text-red-800">
              CU-09 · PERSISTENCIA LOCAL PWA
            </span>
            <h1 className="text-xl font-bold text-slate-900">
              Historial y Respaldo en Caché Offline
            </h1>
            <p className="mt-1 text-sm text-slate-600">
              Consulta de solo lectura de los últimos comprobantes y saldos descargados en este dispositivo.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={handleSincronizarAhora}
              disabled={sincronizando}
              className="rounded-lg bg-red-900 px-4 py-2 text-xs font-bold text-white shadow-xs transition hover:bg-red-800 disabled:opacity-50 cursor-pointer"
            >
              {sincronizando ? 'Sincronizando...' : '↻ Sincronizar Ahora'}
            </button>
            {esOperadorCaja && registros.length > 0 && (
              <button
                type="button"
                onClick={handleLimpiarCache}
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
              >
                Limpiar Caché
              </button>
            )}
          </div>
        </div>

        {/* Barra de estado de almacenamiento */}
        <div className="mt-4 grid gap-3 sm:grid-cols-3 rounded-lg bg-slate-50 p-3.5 text-xs ring-1 ring-slate-200">
          <div>
            <span className="block text-slate-500">Estado de Conectividad</span>
            <strong className={enLinea ? 'text-emerald-700' : 'text-amber-700'}>
              {enLinea ? '● En línea (Sincronización disponible)' : '● Modo Offline (Solo lectura local)'}
            </strong>
          </div>
          <div>
            <span className="block text-slate-500">Última Sincronización Exitosa</span>
            <strong className="font-mono text-slate-800">{ultimaSync}</strong>
          </div>
          <div>
            <span className="block text-slate-500">Comprobantes en Dispositivo</span>
            <strong className="text-slate-800">
              {comprobantesVisibles.length} registro(s) guardado(s)
            </strong>
          </div>
        </div>

        {mensajeSistema && (
          <div className="mt-3 rounded-lg border border-slate-200 bg-slate-100 px-3.5 py-2 text-xs font-medium text-slate-800">
            {mensajeSistema}
          </div>
        )}
      </section>

      {/* Aviso de regla de negocio Offline (EF-06) */}
      <div className="rounded-xl border-l-4 border-amber-500 bg-amber-50 p-4 text-xs text-amber-950 ring-1 ring-amber-200">
        <strong>Nota operativa (Modo Sin Conexión):</strong> Esta vista permite exhibir comprobantes y saldos previamente descargados ante fallos temporales de red, pero <strong>no permite registrar nuevos cobros ni emitir recibos</strong> hasta restablecer conexión con el servidor.
      </div>

      {/* Lista de comprobantes cacheados */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="mb-3 border-b border-slate-100 pb-3">
          <h2 className="text-base font-bold text-slate-900">
            {esOperadorCaja
              ? 'Últimos Comprobantes del Turno en Caché Local'
              : 'Mis Comprobantes Guardados en Caché Local'}
          </h2>
          <p className="text-xs text-slate-500">
            Disponibles incluso si pierdes conexión a internet o datos móviles.
          </p>
        </div>

        {comprobantesVisibles.length === 0 ? (
          <div className="rounded-lg border border-slate-200 bg-slate-50 p-5 text-center text-sm text-slate-600">
            No hay comprobantes almacenados en la caché local de este navegador.
          </div>
        ) : (
          <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
            {comprobantesVisibles.map((item) => (
              <div
                key={item.cobro_id}
                className="flex flex-wrap items-center justify-between gap-3 p-4 hover:bg-slate-50"
              >
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-mono text-sm font-bold text-slate-900">
                      Recibo #{item.cobro_id}
                    </span>
                    <span
                      className={`rounded px-2 py-0.5 text-[10px] font-bold ${
                        item.estado === 'VALIDO'
                          ? 'bg-emerald-100 text-emerald-800'
                          : 'bg-rose-100 text-rose-800'
                      }`}
                    >
                      {item.estado}
                    </span>
                    <span className="rounded bg-slate-100 px-2 py-0.5 font-mono text-[10px] text-slate-600">
                      Caché Local
                    </span>
                  </div>

                  <p className="text-xs font-semibold text-slate-800">
                    {item.titular_nombre} ({item.titular_codigo})
                  </p>
                  <p className="text-xs text-slate-600">{item.concepto}</p>
                  <p className="font-mono text-[11px] text-slate-400">
                    Emitido: {item.emitido} · UUID: {item.qr}
                  </p>
                </div>

                <div className="flex items-center gap-3">
                  <span
                    className={`text-base font-extrabold ${
                      item.estado === 'VALIDO'
                        ? 'text-slate-900'
                        : 'text-rose-700 line-through'
                    }`}
                  >
                    ${item.importe.toFixed(2)}
                  </span>

                  <Link
                    to={
                      esOperadorCaja
                        ? '/caja/comprobantes'
                        : `/verificar-qr/${item.qr}`
                    }
                    className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                  >
                    Ver Detalle
                  </Link>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}