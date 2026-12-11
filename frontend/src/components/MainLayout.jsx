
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

  ['/caja/comprobantes', 'Consultar comprobantes', CAJA],

  ['/caja/cierre', 'Cierre y arqueo de caja', CAJA],

  ['/admin/catalogo', 'Catálogo de aranceles', CAJA],

  ['/caja/anulaciones', 'Anulaciones de cobros', ['COLECTOR_GENERAL']],

  ['/admin/reportes', 'Reportes de recaudación', ['COLECTOR_GENERAL']],

  ['/mi-cuenta', 'Mi estado de cuenta', ['ESTUDIANTE', 'DOCENTE']],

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
}

