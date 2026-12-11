import { useState, useEffect } from 'react';
import axios from 'axios';
import { useAuthStore } from '../store/authStore';

export default function ReportesRecaudacion() {
  const usuario = useAuthStore((state) => state.usuario);
  const [reporte, setReporte] = useState(null);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');

  const hoy = new Date().toISOString().split('T')[0];
  const [fechaInicio, setFechaInicio] = useState(hoy);
  const [fechaFin, setFechaFin] = useState(hoy);

  const headers = { 'X-Operador-Local': 'b838274b-c49d-46e7-9716-9ccf0176d8e0' };

  const cargarReporte = async () => {
    try {
      setCargando(true);
      setError('');
      const res = await axios.get(`http://localhost:8081/api/v1/reportes/recaudacion?inicio=${fechaInicio}&fin=${fechaFin}`, { headers });
      setReporte(res.data);
    } catch (err) {
      console.error(err);
      setError('Error al cargar el reporte de recaudación.');
    } finally {
      setCargando(false);
    }
  };

  useEffect(() => {
    cargarReporte();
  }, []);

  return (
    <div className="p-6 space-y-6">
      <h1 className="text-2xl font-bold">Reportes de Recaudación</h1>
      
      <div className="flex gap-4">
        <input type="date" value={fechaInicio} onChange={e => setFechaInicio(e.target.value)} className="border p-2 rounded" />
        <input type="date" value={fechaFin} onChange={e => setFechaFin(e.target.value)} className="border p-2 rounded" />
        <button onClick={cargarReporte} className="bg-blue-600 text-white px-4 py-2 rounded">Filtrar</button>
      </div>

      {cargando && <p>Cargando reporte...</p>}
      {error && <p className="text-red-600">{error}</p>}

      {reporte && (
        <div className="space-y-6">
          <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
            <div className="bg-white p-4 rounded shadow border">
              <p className="text-gray-500 text-sm">Total General</p>
              <p className="text-2xl font-bold">${reporte.totalGeneral}</p>
            </div>
            <div className="bg-white p-4 rounded shadow border">
              <p className="text-gray-500 text-sm">Efectivo</p>
              <p className="text-2xl font-bold text-emerald-600">${reporte.totalEfectivo}</p>
            </div>
            <div className="bg-white p-4 rounded shadow border">
              <p className="text-gray-500 text-sm">Cheque</p>
              <p className="text-2xl font-bold text-blue-600">${reporte.totalCheque}</p>
            </div>
            <div className="bg-white p-4 rounded shadow border">
              <p className="text-gray-500 text-sm">Tarjeta</p>
              <p className="text-2xl font-bold text-purple-600">${reporte.totalTarjeta}</p>
            </div>
          </div>

          <table className="w-full text-left border">
            <thead className="bg-gray-50">
              <tr>
                <th className="p-2 border">Fecha</th>
                <th className="p-2 border">Caja</th>
                <th className="p-2 border">Cobros</th>
                <th className="p-2 border">Efectivo</th>
                <th className="p-2 border">Cheque</th>
                <th className="p-2 border">Tarjeta</th>
                <th className="p-2 border">Anulado</th>
              </tr>
            </thead>
            <tbody>
              {reporte.detalles.map((d, i) => (
                <tr key={i} className="hover:bg-gray-50">
                  <td className="p-2 border">{d.fecha}</td>
                  <td className="p-2 border">{d.caja}</td>
                  <td className="p-2 border">{d.cantidadCobros}</td>
                  <td className="p-2 border">${d.montoEfectivo}</td>
                  <td className="p-2 border">${d.montoCheque}</td>
                  <td className="p-2 border">${d.montoTarjeta}</td>
                  <td className="p-2 border text-red-600">${d.montoAnulado}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}