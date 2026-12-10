import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import axios from 'axios';
import { useAuthStore } from '../store/authStore';

export default function InicioAdmin() {
  const usuario = useAuthStore((state) => state.usuario);
  const [enLinea, setEnLinea] = useState(navigator.onLine);
  
  // Estados para los datos dinámicos
  const [stats, setStats] = useState({
    totalUsuarios: 0,
    distribucionRoles: { COLECTOR: 0, COLECTOR_GENERAL: 0, ADMIN_TECNICO: 0 }
  });
  const [estadoMonitor, setEstadoMonitor] = useState({
    estadoServidor: 'Cargando...',
    estadoDb: 'Cargando...',
    latencia: 0,
    memoria: 0
  });

  // Headers para el entorno de pruebas
  const headers = { 'X-Operador-Local': 'PON_AQUI_TU_UUID_DE_ADMIN' };

  useEffect(() => {
    const cargarDatos = async () => {
      try {
        // 1. Obtener estadísticas de usuarios
        const resUsers = await axios.get('http://localhost:8081/api/v1/usuarios/estadisticas', { headers });
        setStats(resUsers.data);

        // 2. Obtener estado del monitor
        const resMonitor = await axios.get('http://localhost:8081/api/v1/monitor/estado', { headers });
        setEstadoMonitor({
          estadoServidor: resMonitor.data.estadoServidor,
          estadoDb: resMonitor.data.baseDatos.estado,
          latencia: resMonitor.data.latenciaMs,
          memoria: resMonitor.data.memoriaUsadaMb
        });
      } catch (error) {
        console.error("Error al cargar datos del panel:", error);
      }
    };

    cargarDatos();

    const onOnline = () => setEnLinea(true);
    const onOffline = () => setEnLinea(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  return (
    <div className="space-y-6">
      {/* Encabezado de Administración Técnica */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="font-mono text-xs font-bold text-violet-700">
            CU-05 · ADMINISTRACIÓN TÉCNICA Y SEGURIDAD RBAC
          </span>
          <h1 className="mt-0.5 text-xl font-bold text-slate-900">
            Bienvenido/a, {usuario?.nombre || 'Administrador Técnico'}
          </h1>
          <p className="mt-1 text-xs text-slate-600">
            Código: <strong className="font-mono">{usuario?.codigo || 'ADM-01'}</strong> · 
            Calidad: <strong>{usuario?.calidad || 'EMPLEADO'}</strong> · Versión Sistema: <strong>v2.4.1-prod</strong>
          </p>
        </div>

        <div className="rounded-xl border border-slate-300 bg-slate-900 px-4 py-2.5 text-right text-white">
          <span className="block text-[10px] font-bold uppercase tracking-wider text-slate-400">
            Modo de Despliegue Activo
          </span>
          <span className="text-sm font-extrabold text-emerald-400">
            ● INTERNET PÚBLICO (HTTPS)
          </span>
          <span className="block text-[11px] text-slate-300">
            Cliente PWA: {enLinea ? 'Conectado en línea' : 'Sin conexión'}
          </span>
        </div>
      </section>

      {/* KPIs de Infraestructura y Seguridad */}
      <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Usuarios Registrados
          </span>
          <p className="mt-1 text-2xl font-extrabold text-slate-900">
            {stats.totalUsuarios}
          </p>
          <span className="text-xs text-slate-500">Cuentas institucionales en BD</span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Operadores con Rol Caja
          </span>
          <p className="mt-1 text-2xl font-extrabold text-violet-700">
            {stats.distribucionRoles.COLECTOR + stats.distribucionRoles.COLECTOR_GENERAL}
          </p>
          <span className="text-xs text-slate-500">
            {stats.distribucionRoles.COLECTOR} Colectores + {stats.distribucionRoles.COLECTOR_GENERAL} General(es)
          </span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Estado API y Base de Datos
          </span>
          <p className={`mt-1 text-lg font-extrabold ${estadoMonitor.estadoServidor === 'OPERATIVO' ? 'text-emerald-700' : 'text-rose-700'}`}>
            {estadoMonitor.estadoServidor} ({estadoMonitor.latencia} ms)
          </p>
          <span className="text-xs text-slate-500">PostgreSQL: {estadoMonitor.estadoDb}</span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Memoria del Servidor
          </span>
          <p className="mt-1 text-lg font-extrabold text-slate-900">
            {estadoMonitor.memoria} MB
          </p>
          <span className="text-xs text-emerald-700 font-semibold">JVM en ejecución</span>
        </div>
      </section>

      {/* Accesos Directos de Administración Técnica */}
      <section className="space-y-2.5">
        <h2 className="text-xs font-bold uppercase tracking-wider text-slate-500">
          Herramientas de Administración del Sistema
        </h2>
        <div className="grid gap-4 sm:grid-cols-3">
          <Link to="/admin/usuarios-roles" className="rounded-xl border-t-4 border-violet-600 bg-white p-4 shadow-sm ring-1 ring-slate-200 hover:shadow-md transition">
            <span className="font-mono text-xs font-bold text-violet-700">CU-06</span>
            <h3 className="mt-1 font-bold text-slate-900">Usuarios y Roles RBAC →</h3>
            <p className="mt-1 text-xs text-slate-600">Asigna, modifica o revoca perfiles operativos.</p>
          </Link>
          <Link to="/admin/sistema" className="rounded-xl border-t-4 border-slate-700 bg-white p-4 shadow-sm ring-1 ring-slate-200 hover:shadow-md transition">
            <span className="font-mono text-xs font-bold text-slate-700">CU-08</span>
            <h3 className="mt-1 font-bold text-slate-900">Monitor de Entorno →</h3>
            <p className="mt-1 text-xs text-slate-600">Diagnóstico de modo Internet/Intranet y salud de servicios.</p>
          </Link>
          <Link to="/reportes/recaudacion" className="rounded-xl border-t-4 border-cyan-600 bg-white p-4 shadow-sm ring-1 ring-slate-200 hover:shadow-md transition">
            <span className="font-mono text-xs font-bold text-cyan-700">CU-07</span>
            <h3 className="mt-1 font-bold text-slate-900">Reportes de Auditoría →</h3>
            <p className="mt-1 text-xs text-slate-600">Consulta consolidada de transacciones.</p>
          </Link>
        </div>
      </section>

      {/* Bloque Inferior: Distribución de Roles + Bitácora Técnica */}
      <div className="grid gap-6 lg:grid-cols-5">
        {/* Distribución RBAC (Conectada al Backend) */}
        <section className="lg:col-span-2 rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
          <h2 className="mb-3 border-b border-slate-100 pb-3 text-base font-bold text-slate-900">
            Distribución de Perfiles RBAC
          </h2>
          <div className="space-y-3">
            <div className="flex items-center justify-between rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-2.5">
              <div className="flex items-center gap-2.5">
                <span className="h-2.5 w-2.5 rounded-full bg-emerald-600" />
                <div>
                  <p className="text-xs font-bold text-slate-900">Colectores de Caja</p>
                  <p className="font-mono text-[10px] text-slate-500">COLECTOR</p>
                </div>
              </div>
              <span className="text-sm font-extrabold text-slate-900">{stats.distribucionRoles.COLECTOR}</span>
            </div>
            
            <div className="flex items-center justify-between rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-2.5">
              <div className="flex items-center gap-2.5">
                <span className="h-2.5 w-2.5 rounded-full bg-purple-600" />
                <div>
                  <p className="text-xs font-bold text-slate-900">Colector General</p>
                  <p className="font-mono text-[10px] text-slate-500">COLECTOR_GENERAL</p>
                </div>
              </div>
              <span className="text-sm font-extrabold text-slate-900">{stats.distribucionRoles.COLECTOR_GENERAL}</span>
            </div>

            <div className="flex items-center justify-between rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-2.5">
              <div className="flex items-center gap-2.5">
                <span className="h-2.5 w-2.5 rounded-full bg-slate-800" />
                <div>
                  <p className="text-xs font-bold text-slate-900">Administradores Técnicos</p>
                  <p className="font-mono text-[10px] text-slate-500">ADMIN_TECNICO</p>
                </div>
              </div>
              <span className="text-sm font-extrabold text-slate-900">{stats.distribucionRoles.ADMIN_TECNICO}</span>
            </div>
          </div>
        </section>

        {/* Bitácora Técnica (Estática de ejemplo) */}
        <section className="lg:col-span-3 rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
          <div className="mb-3 flex items-center justify-between border-b border-slate-100 pb-3">
            <h2 className="text-base font-bold text-slate-900">Bitácora Técnica y de Seguridad</h2>
            <span className="text-xs text-slate-500">Eventos recientes</span>
          </div>
          <div className="divide-y divide-slate-100">
            <div className="py-3 first:pt-0 last:pb-0">
              <div className="flex items-center justify-between gap-2">
                <span className="rounded bg-slate-100 px-2 py-0.5 font-mono text-[10px] font-bold text-slate-700">SISTEMA · EVT-001</span>
                <span className="text-xs text-slate-400">Hoy</span>
              </div>
              <p className="mt-1 text-xs font-semibold text-slate-900">Servidor Backend y Base de Datos conectados correctamente.</p>
              <p className="text-[11px] text-slate-500">Origen: Spring Boot</p>
            </div>
          </div>
        </section>
      </div>
    </div>
  );
}