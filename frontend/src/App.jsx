import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import MainLayout from './components/MainLayout';
import Inicio from './Inicio';
import ConsultaCuenta from './Colector/ConsultaCuenta';
import Cobros from './Colector/Cobros';
import CierreCaja from './Colector/CierreCaja';
import ComprobantesQR from './Colector/ComprobantesQR';
import VerificarQR from './VerificarQR';
import ConsultaCatalogo from './ColectorGeneral/ConsultaCatalogo';
import Anulaciones from './ColectorGeneral/Anulaciones';

export default function App() {
  return <BrowserRouter><Routes><Route element={<MainLayout />}>
    <Route path="/inicio" element={<Inicio />} /><Route path="/inicio-general" element={<Inicio />} />
    <Route path="/colector/consultar" element={<ConsultaCuenta />} /><Route path="/caja/cobro" element={<Cobros />} />
    <Route path="/caja/comprobantes" element={<ComprobantesQR />} /><Route path="/caja/cierre" element={<CierreCaja />} />
    <Route path="/admin/catalogo" element={<ConsultaCatalogo />} />
    <Route path="/verificar-qr/consulta" element={<VerificarQR />} /><Route path="/verificar-qr/:codigo" element={<VerificarQR />} />
    <Route path="/caja/anulaciones" element={<Anulaciones />} />
  </Route><Route path="*" element={<Navigate to="/inicio" replace />} /></Routes></BrowserRouter>;
}
