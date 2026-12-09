import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import MainLayout from './components/MainLayout';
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


function EnConstruccion({ titulo }) {
  return (
    <div className="rounded-xl bg-white p-6 shadow-sm ring-1 ring-slate-200">
      <h2 className="text-lg font-bold text-slate-900">{titulo}</h2>
      <p className="mt-1 text-sm text-slate-600">
        Módulo listo para implementar en el siguiente paso.
      </p>
    </div>
  );
}

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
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