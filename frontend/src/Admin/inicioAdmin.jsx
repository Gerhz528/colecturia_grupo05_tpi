import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';

const ESTADO_INFRAESTRUCTURA = {
  entorno_activo: 'INTERNET_PUBLICO', // Alternativa: INTRANET_CAMPUS
  version_pwa: 'v2.4.1-prod',
  api_gateway: 'OPERATIVO (38 ms)',
  base_datos: 'CONECTADA · PostgreSQL 16',
  ultimo_respaldo: '09/12/2026, 02:00 a. m.',
  usuarios_totales: 1428,
  distribucion_roles: [
    { rol: 'MIEMBRO', etiqueta: 'Miembros Universitarios', cantidad: 1412, color: 'bg-sky-600' },
    { rol: 'COLECTOR', etiqueta: 'Colectores de Caja', cantidad: 11, color: 'bg-emerald-600' },
    { rol: 'COLECTOR_GENERAL', etiqueta: 'Colector General', cantidad: 2, color: 'bg-purple-600' },
    { rol: 'ADMIN_TECNICO', etiqueta: 'Administradores Técnicos', cantidad: 3, color: 'bg-slate-800' },
  ],
  eventos_recientes: [
    {
      id: 'EVT-901',
      hora: '02:15 p. m.',
      tipo: 'RBAC',
      descripcion: 'Asignación temporal de rol COLECTOR a C-0114 (Ana Patricia Gómez)',
      actor: 'ADM-01 · Ing. Sofía Morales',
    },
    {
      id: 'EVT-900',
      hora: '11:40 a. m.',
      tipo: 'SEGURIDAD',
      descripcion: 'Bloqueo preventivo de acceso a ruta /caja/anulaciones desde perfil COLECTOR',
      actor: 'Middleware RBAC',
    },
    {
      id: 'EVT-899',
      hora: '07:30 a. m.',
      tipo: 'ENTORNO',
      descripcion: 'Verificación de apertura de jornada en modo Internet Público y caché PWA lista',
      actor: 'Sistema Automatizado',
    },
  ],
};

export default function InicioAdmin() {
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

  return (
    <div className="space-y-6">
      {/* Encabezado de Administración Técnica */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="font-mono text-xs font-bold text-violet-700">
            CU-05 · ADMINISTRACIÓN TÉCNICA Y SEGURIDAD RBAC
          </span>
          <h1 className="mt-0.5 text-xl font-bold text-slate-900">
            Bienvenido/a, {usuario?.nombre || 'Ing. Sofía Morales'}
          </h1>
          <p className="mt-1 text-xs text-slate-600">
            Código: <strong className="font-mono">{usuario?.codigo || 'ADM-01'}</strong> ·
            Calidad: <strong>{usuario?.calidad || 'EMPLEADO'}</strong> · Versión Sistema:{' '}
            <strong className="font-mono">{ESTADO_INFRAESTRUCTURA.version_pwa}</strong>
          </p>
        </div>

        <div className="rounded-xl border border-slate-300 bg-slate-900 px-4 py-2.5 text-right text-white">
          <span className="block text-[10px] font-bold uppercase tracking-wider text-slate-400">
            Modo de Despliegue Activo
          </span>
          <span className="text-sm font-extrabold text-emerald-400">
            {ESTADO_INFRAESTRUCTURA.entorno_activo === 'INTERNET_PUBLICO'
              ? '● INTERNET PÚBLICO (HTTPS)'
              : '● INTRANET INSTITUCIONAL'}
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
            {ESTADO_INFRAESTRUCTURA.usuarios_totales}
          </p>
          <span className="text-xs text-slate-500">Cuentas institucionales activas</span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Operadores con Rol Caja
          </span>
          <p className="mt-1 text-2xl font-extrabold text-violet-700">13</p>
          <span className="text-xs text-slate-500">11 Colectores + 2 Colector General</span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Estado API y Base de Datos
          </span>
          <p className="mt-1 text-lg font-extrabold text-emerald-700">
            {ESTADO_INFRAESTRUCTURA.api_gateway}
          </p>
          <span className="text-xs text-slate-500">{ESTADO_INFRAESTRUCTURA.base_datos}</span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Último Respaldo DB
          </span>
          <p className="mt-1 text-sm font-extrabold text-slate-900">
            {ESTADO_INFRAESTRUCTURA.ultimo_respaldo}
          </p>
          <span className="text-xs text-emerald-700 font-semibold">Integridad verificada</span>
        </div>
      </section>

      {/* Accesos Directos de Administración Técnica */}
      <section className="space-y-2.5">
        <h2 className="text-xs font-bold uppercase tracking-wider text-slate-500">
          Herramientas de Administración del Sistema
        </h2>
        <div className="grid gap-4 sm:grid-cols-3">
          <Link
            to="/admin/usuarios-roles"
            className="rounded-xl border-t-4 border-violet-600 bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:shadow-md"
          >
            <span className="font-mono text-xs font-bold text-violet-700">CU-06</span>
            <h3 className="mt-1 font-bold text-slate-900">Usuarios y Roles RBAC →</h3>
            <p className="mt-1 text-xs text-slate-600">
              Asigna, modifica o revoca perfiles operativos y permisos de acceso.
            </p>
          </Link>

          <Link
            to="/admin/sistema"
            className="rounded-xl border-t-4 border-slate-700 bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:shadow-md"
          >
            <span className="font-mono text-xs font-bold text-slate-700">CU-08</span>
            <h3 className="mt-1 font-bold text-slate-900">Monitor de Entorno →</h3>
            <p className="mt-1 text-xs text-slate-600">
              Diagnóstico solo lectura de modo Internet / Intranet, caché PWA y salud de servicios.
            </p>
          </Link>

          <Link
            to="/reportes/recaudacion"
            className="rounded-xl border-t-4 border-cyan-600 bg-white p-4 shadow-sm ring-1 ring-slate-200 transition hover:shadow-md"
          >
            <span className="font-mono text-xs font-bold text-cyan-700">CU-07</span>
            <h3 className="mt-1 font-bold text-slate-900">Reportes de Auditoría →</h3>
            <p className="mt-1 text-xs text-slate-600">
              Consulta consolidada de transacciones y validación de integridad de registros.
            </p>
          </Link>
        </div>
      </section>

      {/* Bloque Inferior: Distribución de Roles + Bitácora Técnica */}
      <div className="grid gap-6 lg:grid-cols-5">
        {/* Distribución RBAC */}
        <section className="lg:col-span-2 rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
          <h2 className="mb-3 border-b border-slate-100 pb-3 text-base font-bold text-slate-900">
            Distribución de Perfiles RBAC
          </h2>
          <div className="space-y-3">
            {ESTADO_INFRAESTRUCTURA.distribucion_roles.map((item) => (
              <div
                key={item.rol}
                className="flex items-center justify-between rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-2.5"
              >
                <div className="flex items-center gap-2.5">
                  <span className={`h-2.5 w-2.5 rounded-full ${item.color}`} />
                  <div>
                    <p className="text-xs font-bold text-slate-900">{item.etiqueta}</p>
                    <p className="font-mono text-[10px] text-slate-500">{item.rol}</p>
                  </div>
                </div>
                <span className="text-sm font-extrabold text-slate-900">{item.cantidad}</span>
              </div>
            ))}
          </div>
        </section>

        {/* Bitácora Técnica */}
        <section className="lg:col-span-3 rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
          <div className="mb-3 flex items-center justify-between border-b border-slate-100 pb-3">
            <h2 className="text-base font-bold text-slate-900">
              Bitácora Técnica y de Seguridad
            </h2>
            <span className="text-xs text-slate-500">Eventos recientes</span>
          </div>

          <div className="divide-y divide-slate-100">
            {ESTADO_INFRAESTRUCTURA.eventos_recientes.map((ev) => (
              <div key={ev.id} className="py-3 first:pt-0 last:pb-0">
                <div className="flex items-center justify-between gap-2">
                  <span className="rounded bg-slate-100 px-2 py-0.5 font-mono text-[10px] font-bold text-slate-700">
                    {ev.tipo} · {ev.id}
                  </span>
                  <span className="text-xs text-slate-400">{ev.hora}</span>
                </div>
                <p className="mt-1 text-xs font-semibold text-slate-900">{ev.descripcion}</p>
                <p className="text-[11px] text-slate-500">Origen: {ev.actor}</p>
              </div>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
}