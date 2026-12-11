import { useState, useEffect } from 'react';
import axios from 'axios';
import { useAuthStore } from '../store/authStore';
import { Link } from 'react-router-dom';

export default function InicioColectorGeneral() {
  const usuario = useAuthStore((state) => state.usuario);
  const [stats, setStats] = useState(null);
  const [cargando, setCargando] = useState(true);

  const hoy = new Date().toISOString().split('T')[0];
  const headers = { 'X-Operador-Local': 'b838274b-c49d-46e7-9716-9ccf0176d8e0' }; // UUID del CG-01

  useEffect(() => {
    const cargarStats = async () => {
      try {
        const res = await axios.get(`http://localhost:8081/api/v1/reportes/recaudacion?inicio=${hoy}&fin=${hoy}`, { headers });
        setStats(res.data);
      } catch (err) {
        console.error(err);
      } finally {
        setCargando(false);
      }
    };
    cargarStats();
  }, []);

  if (cargando) return <p className="p-6">Cargando panel...</p>;

  return (
    <div className="p-6 space-y-6">
      <h1 className="text-2xl font-bold">Panel del Colector General</h1>
      
      {stats && (
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div className="bg-white p-6 rounded shadow border border-emerald-200">
            <p className="text-gray-500 text-sm">Recaudación de Hoy</p>
            <p className="text-3xl font-extrabold text-emerald-700">${stats.totalGeneral}</p>
            <p className="text-xs text-gray-500 mt-1">Total cobrado en el día</p>
          </div>
          <div className="bg-white p-6 rounded shadow border border-blue-200">
            <p className="text-gray-500 text-sm">Cobros en Efectivo</p>
            <p className="text-3xl font-extrabold text-blue-700">${stats.totalEfectivo}</p>
            <p className="text-xs text-gray-500 mt-1">Ingreso por caja</p>
          </div>
          <div className="bg-white p-6 rounded shadow border border-purple-200">
            <p className="text-gray-500 text-sm">Cobros con Tarjeta</p>
            <p className="text-3xl font-extrabold text-purple-700">${stats.totalTarjeta}</p>
            <p className="text-xs text-gray-500 mt-1">Ingreso electrónico</p>
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <Link to="/reportes/recaudacion" className="bg-white p-4 rounded shadow hover:shadow-md transition border">
          <h3 className="font-bold">Ver Reportes Completos →</h3>
          <p className="text-sm text-gray-500">Consulta el detalle por rango de fechas y medio de pago.</p>
        </Link>
        <Link to="/caja/anulaciones" className="bg-white p-4 rounded shadow hover:shadow-md transition border">
          <h3 className="font-bold">Gestionar Anulaciones →</h3>
          <p className="text-sm text-gray-500">Anula cobros del día actual con auditoría.</p>
        </Link>
      </div>
    </div>
  );
}