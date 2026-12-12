
import {
  BrowserRouter,
  Routes,
  Route,
  Navigate,
  Outlet
} from 'react-router-dom';

import AccesoColecturia from './AccesoColecturia';
import MainLayout from './components/MainLayout';
import { useAuthStore } from './store/authStore';

// COMPONENTES GENERALES
import Inicio from './Inicio';
import VerificarQR from './VerificarQR';

// COMPONENTES DEL COLECTOR
import ConsultaCuenta from './Colector/ConsultaCuenta';
import Cobros from './Colector/Cobros';
import CierreCaja from './Colector/CierreCaja';
import ComprobantesQR from './Colector/ComprobantesQR';

// COMPONENTES DEL COLECTOR GENERAL
import ConsultaCatalogo from './ColectorGeneral/ConsultaCatalogo';
import Anulaciones from './ColectorGeneral/Anulaciones';
import ReportesRecaudacion from './ColectorGeneral/ReportesRecaudacion';

// COMPONENTES DE ESTUDIANTES Y DOCENTES
import InicioMiembro from './Miembro/inicioMiembro';
import MiEstadoCuenta from './Miembro/MiEstadoCuenta';
import MisComprobantes from './Miembro/MisComprobantes';


import GenerarMensualidad from './Colector/GenerarMensualidad';
// ROLES AUTORIZADOS

const ROLES_CAJA = [
  'COLECTOR',
  'COLECTOR_GENERAL'
];

const ROLES_PERSONALES = [
  'ESTUDIANTE',
  'DOCENTE'
];


// PROTECCION DE RUTAS SEGUN EL ROL

function RequiereRol({ roles, soloPersonal = false }) {

  const usuario = useAuthStore(
      state => state.usuario
  );

  const autorizado = roles.some(
      rol => usuario?.roles?.includes(rol)
  );

  const esColector = ROLES_CAJA.some(
      rol => usuario?.roles?.includes(rol)
  );

  if (!autorizado || (soloPersonal && esColector)) {
    return <Navigate to="/inicio" replace />;
  }

  return <Outlet />;
}


// PANEL PRINCIPAL SEGUN EL ROL

function InicioSegunRol() {

  const usuario = useAuthStore(
      state => state.usuario
  );

  const esColector = ROLES_CAJA.some(
      rol => usuario?.roles?.includes(rol)
  );

  return esColector
      ? <Inicio />
      : <InicioMiembro />;
}


// CONFIGURACION PRINCIPAL DE RUTAS

export default function App() {

  return (

      <BrowserRouter>

        <Routes>

          {/* RUTAS PUBLICAS */}

          <Route
              path="/verificar-qr/consulta"
              element={<VerificarQR />}
          />

          <Route
              path="/verificar-qr/:codigo"
              element={<VerificarQR />}
          />


          {/* RUTAS PROTEGIDAS POR CAMPUS */}

          <Route element={<AccesoColecturia />}>

            <Route element={<MainLayout />}>


              {/* PANEL PRINCIPAL */}

              <Route
                  path="/inicio"
                  element={<InicioSegunRol />}
              />

              <Route
                  path="/inicio-general"
                  element={<Navigate to="/inicio" replace />}
              />


              {/* COLECTOR Y COLECTOR GENERAL */}

              <Route
                  element={<RequiereRol roles={ROLES_CAJA} />}
              >

                <Route
                    path="/colector/consultar"
                    element={<ConsultaCuenta />}
                />

                <Route
                    path="/caja/cobro"
                    element={<Cobros />}
                />

                <Route
                    path="/caja/mensualidades"
                    element={<GenerarMensualidad />}
                />

                <Route
                    path="/caja/comprobantes"
                    element={<ComprobantesQR />}
                />

                <Route
                    path="/caja/cierre"
                    element={<CierreCaja />}
                />

                <Route
                    path="/admin/catalogo"
                    element={<ConsultaCatalogo />}
                />

              </Route>


              {/* ESTUDIANTES Y DOCENTES */}

              <Route
                  element={
                    <RequiereRol
                        roles={ROLES_PERSONALES}
                        soloPersonal
                    />
                  }
              >

                <Route
                    path="/mi-cuenta"
                    element={<MiEstadoCuenta />}
                />

                <Route
                    path="/mis-comprobantes"
                    element={<MisComprobantes />}
                />

              </Route>


              {/* EXCLUSIVO DEL COLECTOR GENERAL */}

              <Route
                  element={
                    <RequiereRol roles={['COLECTOR_GENERAL']} />
                  }
              >

                <Route
                    path="/caja/anulaciones"
                    element={<Anulaciones />}
                />

                <Route
                    path="/admin/reportes"
                    element={<ReportesRecaudacion />}
                />

              </Route>

            </Route>

          </Route>


          {/* REDIRECCION DE RUTAS DESCONOCIDAS */}

          <Route
              path="*"
              element={<Navigate to="/inicio" replace />}
          />

        </Routes>

      </BrowserRouter>

  );
}

