import { BrowserRouter, Routes, Route, Navigate, Link } from 'react-router-dom';
import MainLayout from './components/MainLayout';
import AccesoColecturia from './AccesoColecturia.jsx';
import Inicio from './Inicio';
import VerificarQR from './VerificarQR';
import HistorialOffline from './HistorialOffline';

// Vistas de la carpeta src/Colector
import ConsultaCuenta from './Colector/ConsultaCuenta';
import Cobros from './Colector/Cobros';
import CierreCaja from './Colector/CierreCaja';
import ComprobantesQR from './Colector/ComprobantesQR';

// Vistas de la carpeta src/Miembro
import MisComprobantes from './Miembro/MisComprobantes';
import MiEstadoCuenta from './Miembro/MiEstadoCuenta';

// Vistas de la carpeta src/ColectorGeneral
import Anulaciones from './ColectorGeneral/Anulaciones';
import CatalogoAranceles from './ColectorGeneral/CatalogoAranceles';
import ReportesRecaudacion from './ColectorGeneral/ReportesRecaudacion';

// Vistas de la carpeta src/Admin
import UsuariosRoles from './Admin/UsuariosRoles';
import MonitorEntorno from './Admin/MonitorEntorno';

function PantallaAcceso() {
  return (
    <main className="mx-auto max-w-xl space-y-6 p-6">
      <h1 className="text-2xl font-bold text-slate-900">Colecturía</h1>
      <AccesoColecturia />
      <Link className="inline-block text-red-800 underline" to="/inicio">
        Ver vistas de demostración con datos de prueba
      </Link>
    </main>
  );
}

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        {/* Conserva el acceso OIDC y su callback en la raiz; las vistas aun usan datos de demostracion. */}
        <Route path="/" element={<PantallaAcceso />} />
        <Route path="/login" element={<PantallaAcceso />} />
        <Route element={<MainLayout />}>
          {/* Enrutador de portada según rol activo (Colector vs Miembro) */}
            <Route path="/inicio" element={<Inicio />} />
            <Route path="/inicio-general" element={<Inicio />} />

          {/* Rutas de Colector */}
            <Route path="/caja/cobro" element={<Cobros />} />
            <Route path="/colector/consultar" element={<ConsultaCuenta />} />
            <Route path="/caja/comprobantes" element={<ComprobantesQR />} />
            <Route path="/caja/cierre" element={<CierreCaja />} />
            
          {/* Rutas de Miembro */}
            <Route path="/mi-cuenta" element={<MiEstadoCuenta />} />
            <Route path="/mis-comprobantes" element={<MisComprobantes />} />
            <Route path="/historial-offline" element={<HistorialOffline />} />
            <Route path="/verificar-qr/consulta" element={<VerificarQR />} />
            <Route path="/verificar-qr/:codigo" element={<VerificarQR />} />

          {/* Rutas de Colector General */}
            <Route path="/caja/anulaciones" element={<Anulaciones />} />
            <Route path="/admin/catalogo" element={<CatalogoAranceles />} />
            <Route path="/reportes/recaudacion" element={<ReportesRecaudacion />} />
            
          {/* Rutas de Administración */}
            <Route path="/admin/usuarios-roles" element={<UsuariosRoles />} />
            <Route path="/admin/sistema" element={<MonitorEntorno />} />
        </Route>
        <Route path="*" element={<Navigate to="/inicio" replace />} />
      </Routes>
    </BrowserRouter>
  );
}
