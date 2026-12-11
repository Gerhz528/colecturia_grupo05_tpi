import { useState, useEffect, useMemo } from 'react';
import axios from 'axios';
import { useAuthStore } from '../store/authStore';

const CATALOGO_ROLES = [
  {
    id: 'ESTUDIANTE',
    nombre: 'Estudiante',
    descripcion: 'Consulta su propio estado de cuenta, solvencia y comprobantes QR.',
    badge: 'bg-sky-100 text-sky-800',
  },
  {
    id: 'DOCENTE',
    nombre: 'Docente',
    descripcion: 'Consulta su propio estado de cuenta, solvencia y comprobantes QR.',
    badge: 'bg-sky-100 text-sky-800',
  },
  {
    id: 'COLECTOR',
    nombre: 'Colector de Caja',
    descripcion: 'Opera ventanilla: consulta cuentas, registra cobros y cierra su turno.',
    badge: 'bg-emerald-100 text-emerald-800',
  },
  {
    id: 'COLECTOR_GENERAL',
    nombre: 'Colector General',
    descripcion: 'Supervisa cajas, anula pagos del día, gestiona aranceles y reportes.',
    badge: 'bg-purple-100 text-purple-800',
  },
  {
    id: 'ADMIN_LOCAL',
    nombre: 'Administrador Local',
    descripcion: 'Administra cuentas RBAC y monitorea entorno Internet / Intranet.',
    badge: 'bg-violet-100 text-violet-800',
  },
];

const CALIDADES = ['ESTUDIANTE', 'DOCENTE', 'EMPLEADO', 'AUTORIDAD'];

export default function UsuariosRoles() {
  const usuarioActual = useAuthStore((state) => state.usuario);
  const [enLinea, setEnLinea] = useState(navigator.onLine);
  const [usuarios, setUsuarios] = useState([]);
  const [cargando, setCargando] = useState(true);

  // 🔴 CONFIGURACIÓN DE CONEXIÓN AL BACKEND 🔴
  const API_URL = 'http://localhost:8081/api/v1/usuarios';
  // Reemplaza esto con el UUID de un usuario ADMIN de tu base de datos
  const headers = { 'X-Operador-Local': 'b838274b-c49d-46e7-9716-9ccf0176d8e0' };

  // Filtros
  const [busqueda, setBusqueda] = useState('');
  const [filtroRol, setFiltroRol] = useState('TODOS');
  const [filtroEstado, setFiltroEstado] = useState('TODOS');

  // Panel de edición de roles / creación de usuario
  const [panelModo, setPanelModo] = useState(null);
  const [usuarioObjetivo, setUsuarioObjetivo] = useState(null);
  const [rolesSeleccionados, setRolesSeleccionados] = useState([]);
  const [motivoCambio, setMotivoCambio] = useState('');

 // Formulario nuevo usuario
const [nuevoForm, setNuevoForm] = useState({
  codigo: '',
  nombre: '',
  correo: '',
  calidad: 'ESTUDIANTE', // <-- CAMBIADO (antes EMPLEADO)
  unidad: '',
  roles: ['ESTUDIANTE'], // <-- CAMBIADO (antes MIEMBRO)
});
  const [errorForm, setErrorForm] = useState('');
  const [bitacoraRBAC, setBitacoraRBAC] = useState([]);

  // FUNCIÓN PARA CARGAR USUARIOS DESDE EL BACKEND
  const cargarUsuarios = async () => {
    try {
      setCargando(true);
      const res = await axios.get(API_URL, { headers });
      
      // Mapeamos los datos del backend (username, email, activo) al formato de tu UI
      const formateados = res.data.map(u => ({
        id: u.id,
        codigo: u.username,
        nombre: u.username, // Usamos el username como nombre por ahora
        correo: u.email,
        calidad: 'EMPLEADO', // Dato estático por ahora
        unidad: 'Sistema de Colecturía',
        roles: u.activo ? ['ADMIN_LOCAL'] : ['ESTUDIANTE'], // Simulamos roles para la UI
        activo: u.activo,
        ultimo_acceso: 'Reciente',
      }));
      setUsuarios(formateados);
      setErrorForm('');
    } catch (error) {
      console.error("Error al cargar usuarios:", error);
      setErrorForm("No se pudo conectar con el servidor. Verifica que el backend esté encendido.");
    } finally {
      setCargando(false);
    }
  };

  useEffect(() => {
    cargarUsuarios();
    
    const onOnline = () => setEnLinea(true);
    const onOffline = () => setEnLinea(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  const rolesSesion = usuarioActual?.roles || [];
  const esAdminLocal = rolesSesion.includes('ADMIN_LOCAL');

  const usuariosFiltrados = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    return usuarios.filter((u) => {
      const cumpleRol = filtroRol === 'TODOS' || u.roles.includes(filtroRol);
      const cumpleEstado =
        filtroEstado === 'TODOS' ||
        (filtroEstado === 'ACTIVOS' && u.activo) ||
        (filtroEstado === 'SUSPENDIDOS' && !u.activo);

      if (!q) return cumpleRol && cumpleEstado;

      return (
        cumpleRol && cumpleEstado &&
        (u.codigo.toLowerCase().includes(q) || u.nombre.toLowerCase().includes(q) || u.correo.toLowerCase().includes(q))
      );
    });
  }, [usuarios, busqueda, filtroRol, filtroEstado]);

  const abrirEditorRoles = (user) => {
    setUsuarioObjetivo(user);
    setRolesSeleccionados([...user.roles]);
    setMotivoCambio('');
    setErrorForm('');
    setPanelModo('EDITAR_ROLES');
  };

  const abrirNuevoUsuario = () => {
    setUsuarioObjetivo(null);
    setNuevoForm({
      codigo: '', nombre: '', correo: '', calidad: 'EMPLEADO', unidad: '', roles: ['MIEMBRO'],
    });
    setErrorForm('');
    setPanelModo('NUEVO_USUARIO');
  };

  const toggleRolEdicion = (rolId) => {
    setRolesSeleccionados((prev) =>
      prev.includes(rolId) ? prev.filter((r) => r !== rolId) : [...prev, rolId]
    );
  };

  const toggleRolNuevo = (rolId) => {
    setNuevoForm((prev) => {
      const existe = prev.roles.includes(rolId);
      const actualizados = existe ? prev.roles.filter((r) => r !== rolId) : [...prev.roles, rolId];
      return { ...prev, roles: actualizados };
    });
  };

  // GUARDAR CAMBIOS (PUT)
  const guardarCambiosRoles = async (e) => {
    e.preventDefault();
    setErrorForm('');

    if (!enLinea) return setErrorForm('Se requiere conexión para modificar políticas RBAC.');
    if (rolesSeleccionados.length === 0) return setErrorForm('El usuario debe tener al menos un rol.');
    if (motivoCambio.trim().length < 8) return setErrorForm('Indica un motivo de auditoría.');

    try {
      // Hacemos la petición al backend
      await axios.put(`${API_URL}/${usuarioObjetivo.id}`, {
        username: usuarioObjetivo.codigo,
        email: usuarioObjetivo.correo,
        activo: usuarioObjetivo.activo
      }, { headers });

      await cargarUsuarios(); // Recargar

      // Registrar en bitácora visual
      setBitacoraRBAC((prev) => [{
        id: Date.now(),
        fecha: new Date().toLocaleString('es-SV'),
        accion: `Actualizó roles de ${usuarioObjetivo.codigo}`,
        detalle: `Roles: [${rolesSeleccionados.join(', ')}] · Motivo: ${motivoCambio.trim()}`,
        actor: usuarioActual?.nombre || 'Admin',
      }, ...prev]);

      setPanelModo(null);
    } catch (error) {
      setErrorForm('Error al guardar en el servidor.');
    }
  };

  // REGISTRAR NUEVO USUARIO (POST)
  const registrarNuevoUsuario = async (e) => {
    e.preventDefault();
    setErrorForm('');

    if (!enLinea) return setErrorForm('Se requiere conexión para dar de alta usuarios.');
    
    const codigoLimpio = nuevoForm.codigo.trim().toUpperCase();
    if (!codigoLimpio || !nuevoForm.nombre.trim() || !nuevoForm.correo.trim()) {
      return setErrorForm('Código, nombre y correo son obligatorios.');
    }

    try {
      await axios.post(API_URL, {
        username: codigoLimpio,
        email: nuevoForm.correo.toLowerCase(),
        activo: true
      }, { headers });

      await cargarUsuarios();

      setBitacoraRBAC((prev) => [{
        id: Date.now(),
        fecha: new Date().toLocaleString('es-SV'),
        accion: `Creó cuenta ${codigoLimpio}`,
        detalle: `Correo: ${nuevoForm.correo}`,
        actor: usuarioActual?.nombre || 'Admin',
      }, ...prev]);

      setPanelModo(null);
    } catch (error) {
      setErrorForm('Error al crear usuario. El código puede estar repetido.');
    }
  };

  // ALTERNAR ESTADO ACTIVO/INACTIVO (PUT)
  const alternarEstadoCuenta = async (user) => {
    if (!enLinea) return;
    if (user.codigo === usuarioActual?.codigo) return alert('No puedes suspenderte a ti mismo.');

    try {
      await axios.put(`${API_URL}/${user.id}`, {
        username: user.codigo,
        email: user.correo,
        activo: !user.activo // Invertimos
      }, { headers });
      
      await cargarUsuarios();
    } catch (error) {
      alert('Error al cambiar estado');
    }
  };

  if (!esAdminLocal) {
    return (
      <div className="mx-auto max-w-2xl rounded-xl border-l-4 border-rose-600 bg-rose-50 p-6 text-rose-950 shadow-sm ring-1 ring-rose-200">
        <h2 className="text-base font-bold">Acceso Restringido · CU-06 RBAC</h2>
        <p className="mt-1 text-sm">
          La gestión de usuarios y roles está reservada al <strong>Administrador Técnico</strong>.
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <span className="font-mono text-xs font-bold text-violet-700">
              CU-06 · CONTROL DE ACCESO BASADO EN ROLES (RBAC)
            </span>
            <h1 className="text-xl font-bold text-slate-900">Gestión de Usuarios y Permisos</h1>
            <p className="mt-1 text-xs text-slate-600">
              Administra identidades y perfiles operativos.
            </p>
          </div>
          <button type="button" onClick={abrirNuevoUsuario} disabled={!enLinea}
            className="rounded-lg bg-violet-700 px-4 py-2 text-xs font-bold text-white transition hover:bg-violet-800 disabled:opacity-50">
            + Registrar Usuario
          </button>
        </div>

        <div className="mt-4 grid gap-3 border-t border-slate-100 pt-4 sm:grid-cols-4">
          <input type="text" value={busqueda} onChange={(e) => setBusqueda(e.target.value)}
            placeholder="Buscar..." className="sm:col-span-2 rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-violet-700 focus:outline-none" />
          <select value={filtroRol} onChange={(e) => setFiltroRol(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-700 focus:border-violet-700">
            <option value="TODOS">Todos los roles</option>
            {CATALOGO_ROLES.map((r) => (<option key={r.id} value={r.id}>{r.id}</option>))}
          </select>
          <select value={filtroEstado} onChange={(e) => setFiltroEstado(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-700 focus:border-violet-700">
            <option value="TODOS">Todas las cuentas</option>
            <option value="ACTIVOS">Solo Activas</option>
            <option value="SUSPENDIDOS">Solo Suspendidas</option>
          </select>
        </div>
      </section>

      {panelModo === 'EDITAR_ROLES' && usuarioObjetivo && (
        <section className="rounded-xl border-2 border-violet-600 bg-white p-5 shadow-md">
          <div className="flex items-center justify-between border-b border-slate-100 pb-3">
            <div>
              <span className="font-mono text-[11px] font-bold text-violet-700">ASIGNACIÓN DE PRIVILEGIOS</span>
              <h2 className="text-lg font-extrabold text-slate-900">{usuarioObjetivo.nombre}</h2>
            </div>
            <button type="button" onClick={() => setPanelModo(null)} className="rounded-lg border px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50">Cerrar</button>
          </div>
          <form onSubmit={guardarCambiosRoles} className="mt-4 space-y-4">
            <div className="grid gap-3 sm:grid-cols-2">
              {CATALOGO_ROLES.map((rol) => {
                const marcado = rolesSeleccionados.includes(rol.id);
                return (
                  <label key={rol.id} className={`flex items-start gap-3 rounded-xl border p-3.5 cursor-pointer ${marcado ? 'border-violet-600 bg-violet-50/70' : 'border-slate-200 bg-slate-50'}`}>
                    <input type="checkbox" checked={marcado} onChange={() => toggleRolEdicion(rol.id)} className="mt-1 h-4 w-4 accent-violet-700" />
                    <div>
                      <span className={`rounded px-2 py-0.5 font-mono text-[11px] font-bold ${rol.badge}`}>{rol.id}</span>
                      <p className="mt-1 text-xs font-bold text-slate-900">{rol.nombre}</p>
                    </div>
                  </label>
                );
              })}
            </div>
            <div>
              <label className="block text-xs font-bold uppercase text-slate-700">Motivo (Auditoría)</label>
              <input type="text" value={motivoCambio} onChange={(e) => setMotivoCambio(e.target.value)} placeholder="Ej. Cambio de rol..." className="mt-1.5 w-full rounded-lg border px-3.5 py-2 text-sm" />
            </div>
            {errorForm && <p className="rounded-lg bg-rose-100 px-3 py-2 text-xs font-bold text-rose-900">{errorForm}</p>}
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setPanelModo(null)} className="rounded-lg border px-4 py-2 text-xs font-semibold text-slate-700">Cancelar</button>
              <button type="submit" className="rounded-lg bg-violet-700 px-5 py-2 text-xs font-bold text-white hover:bg-violet-800">Guardar</button>
            </div>
          </form>
        </section>
      )}

      {panelModo === 'NUEVO_USUARIO' && (
        <section className="rounded-xl border-2 border-violet-600 bg-white p-5 shadow-md">
          <div className="flex items-center justify-between border-b pb-3">
            <h2 className="text-lg font-extrabold text-slate-900">Registrar Nuevo Usuario</h2>
            <button type="button" onClick={() => setPanelModo(null)} className="rounded-lg border px-3 py-1.5 text-xs font-semibold text-slate-700">Cerrar</button>
          </div>
          <form onSubmit={registrarNuevoUsuario} className="mt-4 space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label className="block text-xs font-bold uppercase text-slate-700">Código / Username</label>
                <input type="text" value={nuevoForm.codigo} onChange={(e) => setNuevoForm({ ...nuevoForm, codigo: e.target.value.toUpperCase() })} placeholder="Ej. C-0120" className="mt-1 w-full rounded-lg border px-3 py-2 text-sm" />
              </div>
              <div>
                <label className="block text-xs font-bold uppercase text-slate-700">Correo</label>
                <input type="email" value={nuevoForm.correo} onChange={(e) => setNuevoForm({ ...nuevoForm, correo: e.target.value })} placeholder="usuario@ues.edu.sv" className="mt-1 w-full rounded-lg border px-3 py-2 text-sm" />
              </div>
            </div>
            <div>
              <label className="block text-xs font-bold uppercase text-slate-700">Nombre completo</label>
              <input type="text" value={nuevoForm.nombre} onChange={(e) => setNuevoForm({ ...nuevoForm, nombre: e.target.value })} placeholder="Ej. Lic. Ricardo Mejía" className="mt-1 w-full rounded-lg border px-3 py-2 text-sm" />
            </div>
            {errorForm && <p className="rounded-lg bg-rose-100 px-3 py-2 text-xs font-bold text-rose-900">{errorForm}</p>}
            <div className="flex justify-end gap-2 border-t pt-3">
              <button type="button" onClick={() => setPanelModo(null)} className="rounded-lg border px-4 py-2 text-xs font-semibold text-slate-700">Cancelar</button>
              <button type="submit" className="rounded-lg bg-violet-700 px-5 py-2 text-xs font-bold text-white hover:bg-violet-800">Crear</button>
            </div>
          </form>
        </section>
      )}

      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="mb-3 flex items-center justify-between border-b pb-3">
          <h2 className="text-base font-bold text-slate-900">Directorio de Cuentas ({usuariosFiltrados.length})</h2>
        </div>
        {cargando ? (
          <p className="text-sm text-slate-500">Cargando usuarios...</p>
        ) : (
          <div className="overflow-x-auto rounded-lg border">
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-[11px] font-bold uppercase text-slate-500">
                <tr>
                  <th className="px-4 py-3">Usuario</th>
                  <th className="px-4 py-3">Correo</th>
                  <th className="px-4 py-3">Estado</th>
                  <th className="px-4 py-3 text-right">Acciones</th>
                </tr>
              </thead>
              <tbody className="divide-y">
                {usuariosFiltrados.map((u) => (
                  <tr key={u.id} className="hover:bg-slate-50">
                    <td className="px-4 py-3 font-mono text-xs font-bold">{u.codigo}</td>
                    <td className="px-4 py-3">{u.correo}</td>
                    <td className="px-4 py-3">
                      {u.activo ? <span className="rounded bg-emerald-100 px-2 py-0.5 text-[10px] font-bold text-emerald-800">ACTIVA</span> : <span className="rounded bg-rose-100 px-2 py-0.5 text-[10px] font-bold text-rose-800">SUSPENDIDA</span>}
                    </td>
                    <td className="px-4 py-3 text-right space-x-2">
                      <button onClick={() => abrirEditorRoles(u)} className="rounded-lg border border-violet-300 bg-violet-50 px-3 py-1.5 text-xs font-bold text-violet-900 hover:bg-violet-100">Roles</button>
                      <button onClick={() => alternarEstadoCuenta(u)} className={`rounded-lg px-3 py-1.5 text-xs font-semibold text-white ${u.activo ? 'bg-slate-700' : 'bg-emerald-700'}`}>
                        {u.activo ? 'Suspender' : 'Activar'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {bitacoraRBAC.length > 0 && (
        <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
          <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-500">Bitácora de Cambios</h3>
          <div className="divide-y text-xs">
            {bitacoraRBAC.map((log) => (
              <div key={log.id} className="flex justify-between py-2">
                <div><strong className="text-slate-900">{log.accion}</strong> · <span className="text-slate-600">{log.detalle}</span></div>
                <span className="font-mono text-slate-400">{log.fecha}</span>
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}