
import { useState } from 'react';
import { NavLink, Outlet } from 'react-router-dom';
import { solicitar } from '../apis/colecturia';
import { useAuthStore } from '../store/authStore';

const CAJA = ['COLECTOR', 'COLECTOR_GENERAL'];

const TODOS = [
  'COLECTOR',
  'COLECTOR_GENERAL',
  'ESTUDIANTE',
  'DOCENTE'
];

const rutas = [
  ['/inicio', 'Panel principal', TODOS],
  ['/colector/consultar', 'Consultar cuenta titular', CAJA],
  ['/caja/cobro', 'Registrar cobro y abrir caja', CAJA],
  ['/caja/mensualidades', 'Generar mensualidades', CAJA],
  ['/caja/comprobantes', 'Consultar comprobantes', CAJA],
  ['/caja/cierre', 'Cierre y arqueo de caja', CAJA],
  ['/admin/catalogo', 'Catálogo de aranceles', CAJA],
  ['/caja/anulaciones', 'Anulaciones de cobros', ['COLECTOR_GENERAL']],
  ['/admin/reportes', 'Reportes de recaudación', ['COLECTOR_GENERAL']],
  ['/mi-cuenta', 'Estado de cuenta pendientes', ['ESTUDIANTE', 'DOCENTE']],
  ['/mis-comprobantes', 'Mis comprobantes', ['ESTUDIANTE', 'DOCENTE']],
  ['/verificar-qr/consulta', 'Verificar QR público', TODOS]
];

export default function MainLayout() {

  const usuario = useAuthStore(state => state.usuario);

  const limpiarSesion = useAuthStore(
      state => state.limpiarSesion
  );

  const [cerrando, setCerrando] = useState(false);
  const [error, setError] = useState('');

  async function cerrarSesion() {

    if (cerrando) return;

    setCerrando(true);
    setError('');

    try {

      await solicitar('/sesion/logout', {
        metodo: 'POST'
      });

      limpiarSesion();

    } catch (e) {

      if (e.estado === 401) {
        limpiarSesion();
      } else {
        setError(e.message);
      }

    } finally {
      setCerrando(false);
    }
  }

  const esColector = CAJA.some(
      rol => usuario?.roles?.includes(rol)
  );

  const rutasPermitidas = rutas.filter(
      ([ruta, , roles]) => {

        const esRutaPersonal = [
          '/mi-cuenta',
          '/mis-comprobantes'
        ].includes(ruta);

        return !(esRutaPersonal && esColector)
            && roles.some(
                rol => usuario?.roles?.includes(rol)
            );
      }
  );

  return (

      <div className="min-h-screen bg-slate-100 flex flex-col lg:flex-row">

        {/* MENU LATERAL */}

        <aside className="w-full lg:w-72 shrink-0 bg-red-950 text-white">

          <div className="p-6 border-b border-red-800">

            <p className="text-xs text-red-200">
              UNIVERSIDAD DE EL SALVADOR
            </p>

            <h1 className="text-2xl font-bold mt-2">
              Colecturía
            </h1>

            <p className="text-sm text-red-200 mt-1">
              Sistema de gestión de pagos
            </p>

          </div>

          <div className="p-4 border-b border-red-800">

            <p className="font-semibold">
              {usuario?.nombre}
            </p>

            <div className="flex flex-wrap gap-2 mt-2">

              {usuario?.roles?.map(rol => (

                  <span
                      key={rol}
                      className="text-xs bg-red-800 px-2 py-1 rounded"
                  >
                                {rol.replace(/_/g, ' ')}
                            </span>

              ))}

            </div>

          </div>

          {/* NAVEGACION SEGUN EL ROL */}

          <nav className="p-3 space-y-1">

            {rutasPermitidas.map(([ruta, nombre]) => (

                <NavLink
                    key={ruta}
                    to={ruta}
                    className={({ isActive }) =>
                        `block px-4 py-3 rounded-lg text-sm transition-colors ${
                            isActive
                                ? 'bg-white text-red-950 font-semibold'
                                : 'text-red-100 hover:bg-red-800'
                        }`
                    }
                >
                  {nombre}
                </NavLink>

            ))}

          </nav>

          {/* CIERRE DE SESION */}

          <div className="p-4 border-t border-red-800">

            <button
                type="button"
                onClick={cerrarSesion}
                disabled={cerrando}
                className="w-full rounded-lg bg-red-800 hover:bg-red-700 px-4 py-3 font-semibold disabled:opacity-50"
            >
              {cerrando
                  ? 'Cerrando sesión...'
                  : 'Cerrar sesión'}
            </button>

            {error && (

                <p
                    role="alert"
                    className="mt-3 text-sm text-red-200"
                >
                  {error}
                </p>

            )}

          </div>

        </aside>

        {/* CONTENIDO PRINCIPAL */}

        <div className="flex-1 min-w-0">

          <header className="bg-white border-b border-slate-200 px-6 py-4">

            <div className="flex flex-wrap items-center justify-between gap-3">

              <div>

                <h2 className="font-bold text-slate-800">
                  Sistema de Colecturía
                </h2>

                <p className="text-sm text-slate-500">
                  Portal institucional
                </p>

              </div>

              <div className="flex items-center gap-2">

                <span className="w-2 h-2 bg-green-500 rounded-full" />

                <span className="text-sm text-slate-600">
                                Sesión institucional activa
                            </span>

              </div>

            </div>

          </header>

          <main className="p-4 lg:p-6">

            <Outlet />

          </main>

        </div>

      </div>

  );
}


