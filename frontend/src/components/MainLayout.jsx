import { useState, useEffect } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuthStore, USUARIOS_PRUEBA } from '../store/authStore';

const GRUPOS_NAVEGACION = [
  {
    titulo: 'General',
    items: [
      {
        nombre: 'Panel Principal',
        ruta: '/inicio',
        cu: 'CU-05',
        roles: ['MIEMBRO', 'COLECTOR', 'COLECTOR_GENERAL', 'ADMIN_TECNICO'],
        offline: true,
      },
    ],
  },
  {
    titulo: 'Mi Portal Universitario',
    items: [
      {
        nombre: 'Mi Estado de Cuenta',
        ruta: '/mi-cuenta',
        cu: 'CU-01',
        roles: ['MIEMBRO'],
        offline: true,
      },
      {
        nombre: 'Mis Comprobantes',
        ruta: '/mis-comprobantes',
        cu: 'CU-03',
        roles: ['MIEMBRO'],
        offline: true,
      },
      {
        nombre: 'Comprobante QR',
        ruta: '/verificar-qr/consulta',
        cu: 'CU-03',
        roles: ['MIEMBRO'],
        offline: false,
      },
      {
        nombre: 'Historial Caché Offline',
        ruta: '/historial-offline',
        cu: 'CU-09',
        roles: ['MIEMBRO', 'COLECTOR', 'COLECTOR_GENERAL'],
        offline: true,
      },
    ],
  },
  {
    titulo: 'Operación de Caja',
    items: [
      {
        nombre: 'Consultar Cuenta Titular',
        ruta: '/colector/consultar',
        cu: 'CU-01',
        roles: ['COLECTOR', 'COLECTOR_GENERAL'],
        offline: true,
      },
      {
        nombre: 'Registrar Cobro en Caja',
        ruta: '/caja/cobro',
        cu: 'CU-02',
        roles: ['COLECTOR', 'COLECTOR_GENERAL'],
        offline: false,
      },
      {
        nombre: 'Comprobantes QR Público',
        ruta: '/caja/comprobantes',
        cu: 'CU-03',
        roles: ['COLECTOR', 'COLECTOR_GENERAL'],
        offline: true,
      },
      {
        nombre: 'Cierre y Arqueo Diario',
        ruta: '/caja/cierre',
        cu: 'CU-11',
        roles: ['COLECTOR', 'COLECTOR_GENERAL'],
        offline: false,
      },
      {
        nombre: 'Anular Pago del Día',
        ruta: '/caja/anulaciones',
        cu: 'CU-12',
        roles: ['COLECTOR_GENERAL'],
        offline: false,
      },
    ],
  },
  {
    titulo: 'Gestión y Administración',
    items: [
      {
        nombre: 'Catálogo de Aranceles',
        ruta: '/admin/catalogo',
        cu: 'CU-06',
        roles: ['COLECTOR_GENERAL'],
        offline: false,
      },
      {
        nombre: 'Reportes de Recaudación',
        ruta: '/reportes/recaudacion',
        cu: 'CU-07',
        roles: ['COLECTOR_GENERAL', 'ADMIN_TECNICO'],
        offline: false,
      },
      {
        nombre: 'Usuarios y Roles RBAC',
        ruta: '/admin/usuarios-roles',
        cu: 'CU-06',
        roles: ['ADMIN_TECNICO'],
        offline: false,
      },
      {
        nombre: 'Monitor de Entorno',
        ruta: '/admin/sistema',
        cu: 'CU-08',
        roles: ['ADMIN_TECNICO'],
        offline: false,
      },
    ],
  },
];

const obtenerSubtituloPortal = (roles = []) => {
  if (roles.length > 1 && roles.includes('ADMIN_TECNICO') && roles.includes('COLECTOR')) {
    return 'Modo Desarrollo · Multi-Rol';
  }
  if (roles.includes('ADMIN_TECNICO')) return 'Administración Técnica';
  if (roles.includes('COLECTOR_GENERAL')) return 'Colecturía General';
  if (roles.includes('COLECTOR')) return 'Colecturía · Cajas';
  return 'Portal Universitario';
};

export default function MainLayout() {
  const navigate = useNavigate();
  const { usuario, seleccionarUsuarioPrueba, cerrarSesion } = useAuthStore();
  const [enLinea, setEnLinea] = useState(navigator.onLine);
  const [menuMovilAbierto, setMenuMovilAbierto] = useState(false);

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

  const rolesUsuario = usuario?.roles || [];
  const tienePermiso = (rolesPermitidos) =>
    rolesPermitidos.some((rol) => rolesUsuario.includes(rol));

  const claveActual =
    Object.keys(USUARIOS_PRUEBA).find(
      (k) => USUARIOS_PRUEBA[k].codigo === usuario?.codigo
    ) || 'ESTUDIANTE';

  const handleLogout = () => {
    cerrarSesion();
    navigate('/login');
  };

  return (
    <div className="flex min-h-screen bg-slate-100 text-slate-800">
      {menuMovilAbierto && (
        <div
          onClick={() => setMenuMovilAbierto(false)}
          className="fixed inset-0 z-20 bg-slate-900/50 lg:hidden"
        />
      )}

      {/* MENÚ LATERAL IZQUIERDO */}
      <aside
        className={`fixed inset-y-0 left-0 z-30 flex w-72 flex-col bg-slate-900 text-slate-100 transition-transform duration-200 lg:static lg:translate-x-0 ${
          menuMovilAbierto ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="flex items-center justify-between border-b border-slate-800 bg-red-950 px-5 py-4">
          <div>
            <span className="text-[11px] font-semibold uppercase tracking-wider text-red-300">
              Universidad de El Salvador
            </span>
            <h1 className="text-base font-bold text-white">
              {obtenerSubtituloPortal(rolesUsuario)}
            </h1>
          </div>
          <button
            type="button"
            onClick={() => setMenuMovilAbierto(false)}
            className="rounded p-1 text-red-200 hover:bg-red-900 lg:hidden"
          >
            ✕
          </button>
        </div>

        {/* Opciones filtradas por usuario.roles */}
        <nav className="flex-1 overflow-y-auto px-3 py-4 space-y-5">
          {GRUPOS_NAVEGACION.map((grupo) => {
            const itemsVisibles = grupo.items.filter((item) => tienePermiso(item.roles));
            if (itemsVisibles.length === 0) return null;

            return (
              <div key={grupo.titulo}>
                <p className="mb-1.5 px-3 text-[11px] font-bold uppercase tracking-wider text-slate-400">
                  {grupo.titulo}
                </p>
                <ul className="space-y-1">
                  {itemsVisibles.map((item) => {
                    const bloqueadoOffline = !enLinea && !item.offline;

                    if (bloqueadoOffline) {
                      return (
                        <li
                          key={`${grupo.titulo}-${item.nombre}`}
                          className="flex items-center justify-between rounded-lg px-3 py-2 text-xs text-slate-500 cursor-not-allowed"
                          title="Requiere conexión a internet"
                        >
                          <span>{item.nombre}</span>
                          <span className="rounded bg-slate-800 px-1.5 py-0.5 text-[10px]">
                            Sin red
                          </span>
                        </li>
                      );
                    }

                    return (
                      <li key={`${grupo.titulo}-${item.nombre}`}>
                        <NavLink
                          to={item.ruta}
                          onClick={() => setMenuMovilAbierto(false)}
                          className={({ isActive }) =>
                            `flex items-center justify-between rounded-lg px-3 py-2 text-sm font-medium transition ${
                              isActive
                                ? 'bg-red-800 text-white shadow-sm'
                                : 'text-slate-300 hover:bg-slate-800 hover:text-white'
                            }`
                          }
                        >
                          <span>{item.nombre}</span>
                          <span className="font-mono text-[10px] opacity-70">{item.cu}</span>
                        </NavLink>
                      </li>
                    );
                  })}
                </ul>
              </div>
            );
          })}
        </nav>

        {/* Selector de perfiles reales de prueba */}
        <div className="border-t border-slate-800 bg-slate-950 p-3">
          <label
            htmlFor="selector-perfil-dev"
            className="mb-1 block text-[11px] font-semibold uppercase text-amber-400"
          >
            Probar Perfil de Usuario:
          </label>
          <select
            id="selector-perfil-dev"
            value={claveActual}
            onChange={(e) => {
              seleccionarUsuarioPrueba(e.target.value);
              navigate('/inicio');
            }}
            className="w-full rounded-md border border-slate-700 bg-slate-900 px-2.5 py-1.5 text-xs font-medium text-white focus:border-red-500 focus:outline-none"
          >
            <option value="SUPERUSUARIO_DEV">★ Superusuario Dev (Todos los roles)</option>
            <option value="ESTUDIANTE">Estudiante (Calidad: ESTUDIANTE · MIEMBRO)</option>
            <option value="DOCENTE">Docente (Calidad: DOCENTE · MIEMBRO)</option>
            <option value="COLECTOR">Colector Caja (Calidad: EMPLEADO · COLECTOR)</option>
            <option value="COLECTOR_GENERAL">Colector General (AUTORIDAD · COLECTOR_GENERAL)</option>
            <option value="ADMIN_TECNICO">Admin Técnico (EMPLEADO · ADMIN_TECNICO)</option>
          </select>
        </div>
      </aside>

      {/* COLUMNA DERECHA */}
      <div className="flex flex-1 flex-col min-w-0">
        <header className="sticky top-0 z-10 flex h-16 items-center justify-between border-b border-slate-200 bg-white px-4 shadow-sm lg:px-6">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setMenuMovilAbierto(true)}
              className="rounded-lg border border-slate-200 p-2 text-slate-600 hover:bg-slate-100 lg:hidden"
              aria-label="Abrir menú"
            >
              ☰
            </button>
            <span className="hidden text-sm font-semibold text-slate-700 sm:inline">
              Sistema de Recaudación de Ingresos
            </span>
          </div>

          <div className="flex items-center gap-3">
            <span
              className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold ${
                enLinea
                  ? 'bg-emerald-50 text-emerald-700 ring-1 ring-emerald-200'
                  : 'bg-amber-50 text-amber-700 ring-1 ring-amber-200'
              }`}
            >
              <span
                className={`h-2 w-2 rounded-full ${
                  enLinea ? 'bg-emerald-500' : 'bg-amber-500'
                }`}
              />
              {enLinea ? 'En línea' : 'Offline PWA'}
            </span>

            <div className="hidden text-right md:block">
              <p className="text-xs font-bold text-slate-800">{usuario?.nombre}</p>
              <p className="text-[11px] text-slate-500">
                {usuario?.codigo} · Calidad: <strong className="text-slate-700">{usuario?.calidad}</strong> · Rol:{' '}
                <strong className="text-red-800">{rolesUsuario.join(', ')}</strong>
              </p>
            </div>

            <button
              type="button"
              onClick={handleLogout}
              title="Cerrar sesión del sistema"
              className="group inline-flex items-center gap-2 rounded-lg border border-rose-200 bg-rose-50/70 px-3.5 py-1.5 text-xs font-semibold text-rose-800 shadow-xs transition-all duration-150 hover:border-rose-600 hover:bg-rose-600 hover:text-white active:scale-95 cursor-pointer"
            >
              <svg
                xmlns="http://www.w3.org/2000/svg"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2"
                strokeLinecap="round"
                strokeLinejoin="round"
                className="h-4 w-4 transition-transform duration-150 group-hover:translate-x-0.5"
              >
                <path d="M13 4H6a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h7" />
                <path d="M10 12h10" />
                <path d="m17 8 4 4-4 4" />
              </svg>
              <span>Cerrar Sesión</span>
            </button>
          </div>
        </header>

        <main className="flex-1 p-4 lg:p-6">
          <div className="mx-auto max-w-6xl">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
}