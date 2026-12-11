import { useEffect, useState } from 'react';
import { NavLink, Outlet } from 'react-router-dom';
import { solicitar } from '../apis/colecturia';
import { useAuthStore } from '../store/authStore';

const rutas = [['/inicio', 'Panel principal'], ['/colector/consultar', 'Consultar cuenta titular'],
  ['/caja/cobro', 'Registrar cobro y abrir caja'], ['/caja/comprobantes', 'Consultar comprobantes'],
  ['/caja/cierre', 'Cierre y arqueo de caja'], ['/verificar-qr/consulta', 'Verificar QR público'],
  ['/admin/catalogo', 'Catálogo de aranceles'], ['/admin/catalogo', 'Catálogo de aranceles'],
  ['/caja/anulaciones', 'Anulaciones de cobros']];

export default function MainLayout() {
  const { usuario, operadores, seleccionarOperador } = useAuthStore();
  const [error, cambiarError] = useState('');
  const [cargando, cambiarCarga] = useState(true);
  useEffect(() => {
    const controlador = new AbortController();
    solicitar('/local/operadores', { publica: true, signal: controlador.signal })
      .then((lista) => useAuthStore.getState().cargarOperadores(lista))
      .catch((e) => { if (e.name !== 'AbortError') cambiarError(e.message); })
      .finally(() => { if (!controlador.signal.aborted) cambiarCarga(false); });
    return () => controlador.abort();
  }, []);
  return <div className="min-h-screen bg-slate-100 text-slate-800 lg:flex">
    <aside className="bg-slate-900 text-slate-100 lg:w-72 lg:shrink-0">
      <div className="bg-red-950 px-5 py-5"><p className="text-xs uppercase text-red-200">Universidad de El Salvador</p><h1 className="text-xl font-bold">Colecturía</h1></div>
      <nav aria-label="Navegación principal" className="flex flex-wrap gap-1 p-3 lg:flex-col">{rutas.filter(([ruta]) =>
          ruta !== '/caja/anulaciones' ||
          usuario?.roles?.includes('COLECTOR_GENERAL')
      ).map(([ruta, nombre]) => <NavLink key={ruta} to={ruta}
        className={({ isActive }) => `rounded-lg px-3 py-3 text-sm ${isActive ? 'bg-red-800 text-white' : 'text-slate-200 hover:bg-slate-800'}`}>{nombre}</NavLink>)}</nav>
      <div className="px-5 pb-5 text-xs text-slate-400"><p className="mb-2 font-semibold uppercase">Módulos pendientes de integración</p><p>Edición del catálogo, anulaciones, reportes, administración y portal personal.</p></div>
    </aside>
    <div className="min-w-0 flex-1"><header className="border-b border-slate-200 bg-white px-5 py-4">
      <div className="flex flex-wrap items-center justify-between gap-3"><p className="font-semibold">Sistema de Recaudación de Ingresos</p>
        <label className="flex flex-wrap items-center gap-2 text-sm">Operador de caja<select aria-label="Operador de caja" value={usuario?.id || ''} onChange={(e) => seleccionarOperador(e.target.value)} disabled={cargando}
          className="max-w-full rounded-lg border border-slate-300 p-2"><option value="">{cargando ? 'Cargando usuarios…' : 'Seleccionar usuario existente'}</option>
          {operadores.map((op) => <option key={op.id} value={op.id}>{op.nombre} ({op.username})</option>)}</select></label></div>
      <p className="mt-2 text-xs text-slate-500">Modo local sin inicio de sesión · Las operaciones se guardan en PostgreSQL a nombre del operador seleccionado.</p>
      {usuario && <p className="mt-1 text-xs text-slate-600">{usuario.roles.join(' · ')}</p>}
      {error && <p role="alert" className="mt-3 text-sm text-rose-800">No se pudieron cargar los operadores: {error} Revisa el backend y el perfil dev-local.</p>}
      {!cargando && !error && !operadores.length && <p role="alert" className="mt-3 text-sm text-amber-900">La base no contiene usuarios activos con rol COLECTOR o COLECTOR_GENERAL. Debemos habilitar uno existente antes de registrar cobros.</p>}
    </header><main className="mx-auto max-w-6xl space-y-5 p-4 lg:p-7"><Outlet /></main></div>
  </div>;
}
