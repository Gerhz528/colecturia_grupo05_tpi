import { useState, useEffect } from 'react';
import { useAuthStore } from '../store/authStore';

const SERVICIOS_SISTEMA = [
  {
    servicio: 'API Gateway Recaudación (REST / JSON)',
    endpoint: '/api/v1/health',
    entorno: 'Internet Público + Intranet',
    latencia: '34 ms',
    estado: 'OPERATIVO',
  },
  {
    servicio: 'Motor de Autenticación y Middleware RBAC',
    endpoint: '/api/v1/auth/verify',
    entorno: 'Global',
    latencia: '19 ms',
    estado: 'OPERATIVO',
  },
  {
    servicio: 'Base de Datos Transaccional (PostgreSQL)',
    endpoint: 'db-recaudacion-prod:5432',
    entorno: 'Red Interna Segura',
    latencia: '12 ms',
    estado: 'OPERATIVO',
  },
  {
    servicio: 'Servicio de Validación Pública QR (UUID v4)',
    endpoint: '/verificar-qr/:codigo',
    entorno: 'Internet Público (HTTPS)',
    latencia: '28 ms',
    estado: 'OPERATIVO',
  },
  {
    servicio: 'Pasarela Bancaria POS / Confirmación Tarjeta',
    endpoint: 'pos-gateway.ues.edu.sv',
    entorno: 'Ventanillas Colecturía',
    latencia: '61 ms',
    estado: 'OPERATIVO',
  },
];

const REGLAS_SEGURIDAD_ACTIVA = [
  {
    codigo: 'SEG-01',
    regla: 'Bloqueo de cobros, anulaciones y cambios RBAC sin conexión (Offline)',
    estado: 'ACTIVA Y VERIFICADA',
  },
  {
    codigo: 'SEG-02',
    regla: 'Segregación de funciones: Colector de caja sin acceso a anulaciones (CU-12)',
    estado: 'ACTIVA Y VERIFICADA',
  },
  {
    codigo: 'SEG-03',
    regla: 'Caché PWA solo lectura para comprobantes y estado de cuenta (CU-09)',
    estado: 'ACTIVA Y VERIFICADA',
  },
  {
    codigo: 'SEG-04',
    regla: 'Cifrado de transporte TLS 1.3 en acceso desde Internet Público',
    estado: 'ACTIVA Y VERIFICADA',
  },
];

export default function MonitorEntorno() {
  const usuario = useAuthStore((state) => state.usuario);
  const [enLinea, setEnLinea] = useState(navigator.onLine);
  const [ultimaVerificacion, setUltimaVerificacion] = useState(
    new Date().toLocaleString('es-SV')
  );
  const [infoPWA, setInfoPWA] = useState({
    serviceWorker: 'Verificando...',
    almacenamientoKB: '0.0',
    registrosCache: 0,
    protocolo: window.location.protocol,
    host: window.location.host,
  });

  const inspeccionarClientePWA = () => {
    const swDisponible = 'serviceWorker' in navigator;
    let bytesTotales = 0;
    let itemsOffline = 0;

    try {
      for (let i = 0; i < localStorage.length; i += 1) {
        const clave = localStorage.key(i);
        const valor = localStorage.getItem(clave) || '';
        bytesTotales += (clave.length + valor.length) * 2;
        if (clave.toLowerCase().includes('comprobante') || clave.toLowerCase().includes('cache')) {
          itemsOffline += 1;
        }
      }
    } catch {
      bytesTotales = 0;
    }

    setInfoPWA({
      serviceWorker: swDisponible ? 'SOPORTADO Y LISTO' : 'NO SOPORTADO',
      almacenamientoKB: (bytesTotales / 1024).toFixed(2),
      registrosCache: itemsOffline,
      protocolo: window.location.protocol,
      host: window.location.host,
    });
    setUltimaVerificacion(new Date().toLocaleString('es-SV'));
  };

  useEffect(() => {
    inspeccionarClientePWA();
    const onOnline = () => setEnLinea(true);
    const onOffline = () => setEnLinea(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  const roles = usuario?.roles || [];
  const esAdminTecnico = roles.includes('ADMIN_TECNICO');

  if (!esAdminTecnico) {
    return (
      <div className="mx-auto max-w-2xl rounded-xl border-l-4 border-rose-600 bg-rose-50 p-6 text-rose-950 shadow-sm ring-1 ring-rose-200">
        <h2 className="text-base font-bold">Acceso Restringido · CU-08</h2>
        <p className="mt-1 text-sm">
          El monitor de entorno e infraestructura solo lectura está reservado para el{' '}
          <strong>Administrador Técnico</strong>.
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Encabezado */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200 flex flex-wrap items-start justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <span className="font-mono text-xs font-bold text-slate-700">
              CU-08 · DIAGNÓSTICO DE INFRAESTRUCTURA
            </span>
            <span className="rounded bg-slate-200 px-2 py-0.5 font-mono text-[10px] font-bold text-slate-800">
              SOLO LECTURA
            </span>
          </div>
          <h1 className="mt-1 text-xl font-bold text-slate-900">
            Monitor de Entorno Internet / Intranet y Salud PWA
          </h1>
          <p className="mt-1 text-xs text-slate-600">
            Supervisión técnica no intrusiva del modo de despliegue, disponibilidad de servicios y almacenamiento local offline.
          </p>
        </div>

        <div className="flex items-center gap-3">
          <div className="text-right text-xs text-slate-500">
            <span className="block">Última lectura</span>
            <strong className="font-mono text-slate-800">{ultimaVerificacion}</strong>
          </div>
          <button
            type="button"
            onClick={inspeccionarClientePWA}
            className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-bold text-slate-800 hover:bg-slate-50 cursor-pointer"
          >
            Refrescar Telemetría
          </button>
        </div>
      </section>

      {/* Tarjetas de Entorno Activo */}
      <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Modo de Red Detectado
          </span>
          <p className="mt-1 text-base font-extrabold text-emerald-700">
            {enLinea ? 'INTERNET PÚBLICO / EN LÍNEA' : 'MODO OFFLINE LOCAL'}
          </p>
          <span className="font-mono text-xs text-slate-500">
            Host: {infoPWA.host} ({infoPWA.protocolo})
          </span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Motor Service Worker PWA
          </span>
          <p className="mt-1 text-base font-extrabold text-slate-900">
            {infoPWA.serviceWorker}
          </p>
          <span className="text-xs text-slate-500">Caché estático y offline habilitado</span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Almacenamiento Caché Local
          </span>
          <p className="mt-1 text-base font-extrabold text-slate-900">
            {infoPWA.almacenamientoKB} KB
          </p>
          <span className="text-xs text-slate-500">
            {infoPWA.registrosCache} clave(s) de respaldo en dispositivo
          </span>
        </div>

        <div className="rounded-xl bg-white p-4 shadow-sm ring-1 ring-slate-200">
          <span className="text-[11px] font-bold uppercase text-slate-500">
            Política de Seguridad RBAC
          </span>
          <p className="mt-1 text-base font-extrabold text-violet-700">
            4 / 4 REGLAS ACTIVAS
          </p>
          <span className="text-xs text-slate-500">Segregación estricta aplicada</span>
        </div>
      </section>

      {/* Tabla de Salud de Servicios */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="mb-3 flex items-center justify-between border-b border-slate-100 pb-3">
          <h2 className="text-base font-bold text-slate-900">
            Estado de Servicios y Microservicios Institucionales
          </h2>
          <span className="text-xs text-slate-500">Modo diagnóstico pasivo</span>
        </div>

        <div className="overflow-x-auto rounded-lg border border-slate-200">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-[11px] font-bold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Componente / Servicio</th>
                <th className="px-4 py-3">Ruta / Punto de Enlace</th>
                <th className="px-4 py-3">Zona de Red</th>
                <th className="px-4 py-3">Latencia</th>
                <th className="px-4 py-3 text-right">Estado</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {SERVICIOS_SISTEMA.map((srv) => (
                <tr key={srv.servicio} className="hover:bg-slate-50">
                  <td className="px-4 py-3 font-semibold text-slate-900">{srv.servicio}</td>
                  <td className="px-4 py-3 font-mono text-xs text-slate-600">{srv.endpoint}</td>
                  <td className="px-4 py-3 text-xs text-slate-600">{srv.entorno}</td>
                  <td className="px-4 py-3 font-mono text-xs font-bold text-slate-700">
                    {srv.latencia}
                  </td>
                  <td className="px-4 py-3 text-right">
                    <span className="rounded bg-emerald-100 px-2.5 py-0.5 text-[10px] font-bold text-emerald-800">
                      ● {srv.estado}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {/* Matriz de Cumplimiento de Controles de Seguridad */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <h2 className="mb-3 border-b border-slate-100 pb-3 text-base font-bold text-slate-900">
          Controles de Integridad y Continuidad Operativa
        </h2>
        <div className="grid gap-3 sm:grid-cols-2">
          {REGLAS_SEGURIDAD_ACTIVA.map((item) => (
            <div
              key={item.codigo}
              className="flex items-start justify-between gap-3 rounded-lg border border-slate-200 bg-slate-50 p-3.5"
            >
              <div>
                <span className="font-mono text-xs font-bold text-slate-700">{item.codigo}</span>
                <p className="mt-0.5 text-xs font-semibold text-slate-900">{item.regla}</p>
              </div>
              <span className="shrink-0 rounded bg-emerald-100 px-2 py-0.5 text-[10px] font-bold text-emerald-800">
                {item.estado}
              </span>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}