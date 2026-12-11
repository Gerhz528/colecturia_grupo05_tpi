import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import axios from 'axios';
import { useAuthStore } from '../store/authStore';

export default function HistorialOffline() {
  const usuario = useAuthStore((state) => state.usuario);
  const [enLinea, setEnLinea] = useState(navigator.onLine);
  const [ultimaSync, setUltimaSync] = useState(localStorage.getItem('ultimaSync') || 'Nunca');
  const [sincronizando, setSincronizando] = useState(false);
  const [mensajeSistema, setMensajeSistema] = useState('');
  const [registros, setRegistros] = useState([]);

  const codigoTitular = (usuario?.codigo || 'RP21022').toUpperCase();
  const headers = { 'X-Operador-Local': 'b838274b-c49d-46e7-9716-9ccf0176d8e0' };

  // Cargar registros del localStorage al inicio
  useEffect(() => {
    const guardados = JSON.parse(localStorage.getItem('comprobantes_cache') || '[]');
    setRegistros(guardados);
  }, []);

  const handleSincronizarAhora = async () => {
    if (!enLinea) {
      setMensajeSistema('No es posible sincronizar sin conexión a internet. Los datos locales siguen disponibles en modo lectura.');
      return;
    }
    setSincronizando(true);
    setMensajeSistema('');

    try {
      // Descargamos los comprobantes reales
      const res = await axios.get(`http://localhost:8081/api/v1/cobros?carnet=${codigoTitular}&tamanio=20`, { headers });
      const items = res.data.items || [];
      
      // Guardamos en localStorage
      localStorage.setItem('comprobantes_cache', JSON.stringify(items));
      localStorage.setItem('ultimaSync', new Date().toLocaleString('es-SV'));
      
      setRegistros(items);
      setUltimaSync(new Date().toLocaleString('es-SV'));
      setMensajeSistema('Caché local actualizada correctamente con el servidor central.');
    } catch (error) {
      console.error("Error al sincronizar:", error);
      setMensajeSistema('Error al sincronizar. Revisa la conexión con el servidor.');
    } finally {
      setSincronizando(false);
    }
  };

  const handleLimpiarCache = () => {
    localStorage.removeItem('comprobantes_cache');
    localStorage.removeItem('ultimaSync');
    setRegistros([]);
    setUltimaSync('Nunca');
    setMensajeSistema('Caché local vaciada. Presiona "Sincronizar Ahora" cuando tengas red para descargar respaldos.');
  };

  // Los roles y la privacidad
  const roles = usuario?.roles || [];
  const esOperadorCaja = roles.includes('COLECTOR') || roles.includes('COLECTOR_GENERAL');
  
  const comprobantesVisibles = esOperadorCaja
    ? registros
    : registros.filter(c => c.carnet?.toUpperCase() === codigoTitular);

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <span className="font-mono text-xs font-bold text-red-800">CU-09 · PERSISTENCIA LOCAL PWA</span>
            <h1 className="text-xl font-bold text-slate-900">Historial y Respaldo en Caché Offline</h1>
            <p className="mt-1 text-sm text-slate-600">Consulta de solo lectura de los últimos comprobantes descargados en este dispositivo.</p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button type="button" onClick={handleSincronizarAhora} disabled={sincronizando} className="rounded-lg bg-red-900 px-4 py-2 text-xs font-bold text-white shadow-xs transition hover:bg-red-800 disabled:opacity-50">
              {sincronizando ? 'Sincronizando...' : '↻ Sincronizar Ahora'}
            </button>
            {esOperadorCaja && registros.length > 0 && (
              <button type="button" onClick={handleLimpiarCache} className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50">Limpiar Caché</button>
            )}
          </div>
        </div>
        <div className="mt-4 grid gap-3 sm:grid-cols-3 rounded-lg bg-slate-50 p-3.5 text-xs ring-1 ring-slate-200">
          <div><span className="block text-slate-500">Estado de Conectividad</span><strong className={enLinea ? 'text-emerald-700' : 'text-amber-700'}>{enLinea ? '● En línea' : '● Modo Offline'}</strong></div>
          <div><span className="block text-slate-500">Última Sincronización Exitosa</span><strong className="font-mono text-slate-800">{ultimaSync}</strong></div>
          <div><span className="block text-slate-500">Comprobantes en Dispositivo</span><strong className="text-slate-800">{comprobantesVisibles.length} registro(s)</strong></div>
        </div>
        {mensajeSistema && <div className="mt-3 rounded-lg border border-slate-200 bg-slate-100 px-3.5 py-2 text-xs font-medium text-slate-800">{mensajeSistema}</div>}
      </section>

      <div className="rounded-xl border-l-4 border-amber-500 bg-amber-50 p-4 text-xs text-amber-950 ring-1 ring-amber-200">
        <strong>Nota operativa (Modo Sin Conexión):</strong> Esta vista permite exhibir comprobantes previamente descargados, pero <strong>no permite registrar nuevos cobros</strong> hasta restablecer conexión.
      </div>

      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="mb-3 border-b border-slate-100 pb-3">
          <h2 className="text-base font-bold text-slate-900">{esOperadorCaja ? 'Comprobantes en Caché Local' : 'Mis Comprobantes Guardados en Caché Local'}</h2>
        </div>
        {comprobantesVisibles.length === 0 ? (
          <div className="rounded-lg border border-slate-200 bg-slate-50 p-5 text-center text-sm text-slate-600">No hay comprobantes almacenados en la caché local. Presiona "Sincronizar Ahora".</div>
        ) : (
          <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
            {comprobantesVisibles.map((item) => (
              <div key={item.cobroId} className="flex flex-wrap items-center justify-between gap-3 p-4 hover:bg-slate-50">
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-mono text-sm font-bold text-slate-900">Recibo #{item.cobroId.slice(0, 8)}</span>
                    <span className={`rounded px-2 py-0.5 text-[10px] font-bold ${item.estado === 'VALIDO' ? 'bg-emerald-100 text-emerald-800' : 'bg-rose-100 text-rose-800'}`}>{item.estado}</span>
                    <span className="rounded bg-slate-100 px-2 py-0.5 font-mono text-[10px] text-slate-600">Caché Local</span>
                  </div>
                  <p className="text-xs font-semibold text-slate-800">{item.nombrePersona} ({item.carnet})</p>
                  <p className="text-xs text-slate-600">{item.detalles?.map(d => d.arancel).join(' + ')}</p>
                  <p className="font-mono text-[11px] text-slate-400">Emitido: {new Date(item.fechaCobro).toLocaleString('es-SV')} · UUID: {item.codigoQr}</p>
                </div>
                <div className="flex items-center gap-3">
                  <span className={`text-base font-extrabold ${item.estado === 'VALIDO' ? 'text-slate-900' : 'text-rose-700 line-through'}`}>${item.total.toFixed(2)}</span>
                  <Link to={esOperadorCaja ? '/caja/comprobantes' : `/verificar-qr/${item.codigoQr}`} className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100">Ver Detalle</Link>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}