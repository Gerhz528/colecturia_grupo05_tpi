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
          <Route
            path="/caja/anulaciones"
            element={<EnConstruccion titulo="Anulación de Pago del Día (CU-12)" />}
          />

          {/* Rutas de Miembro */}
          <Route path="/mi-cuenta" element={<MiEstadoCuenta />} />
          <Route path="/mis-comprobantes" element={<MisComprobantes />} />
          <Route path="/historial-offline" element={<HistorialOffline />} />
          <Route path="/verificar-qr/consulta" element={<VerificarQR />} />
          <Route path="/verificar-qr/:codigo" element={<VerificarQR />} />

          {/* Rutas de Colector General y Administración */}
          <Route
            path="/admin/catalogo"
            element={<EnConstruccion titulo="Catálogo de Aranceles y Tarifas (CU-06)" />}
          />
          <Route
            path="/reportes/recaudacion"
            element={<EnConstruccion titulo="Reportes de Recaudación (CU-07)" />}
          />
          <Route
            path="/admin/usuarios-roles"
            element={<EnConstruccion titulo="Usuarios y Roles RBAC (CU-06)" />}
          />
          <Route
            path="/admin/sistema"
            element={<EnConstruccion titulo="Monitor de Entorno Solo Lectura (CU-08)" />}
          />
        </Route>

        <Route path="*" element={<Navigate to="/inicio" replace />} />
      </Routes>
    </BrowserRouter>
  );
}
