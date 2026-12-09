import { useState, useEffect, useMemo } from 'react';
import { useAuthStore } from '../store/authStore';

// Directorio institucional inicial (luego viene de GET /api/admin/usuarios)
const USUARIOS_INICIALES = [
  {
    codigo: 'ADM-01',
    nombre: 'Ing. Sofía Morales',
    correo: 'sofia.morales@ues.edu.sv',
    calidad: 'EMPLEADO',
    unidad: 'Dirección de Tecnologías de Información (DTI)',
    roles: ['ADMIN_TECNICO'],
    activo: true,
    ultimo_acceso: '09/12/2026 · 04:10 p. m.',
  },
  {
    codigo: 'CG-01',
    nombre: 'Lic. Roberto Sandoval',
    correo: 'roberto.sandoval@ues.edu.sv',
    calidad: 'AUTORIDAD',
    unidad: 'Colecturía General Central',
    roles: ['COLECTOR_GENERAL'],
    activo: true,
    ultimo_acceso: '09/12/2026 · 03:55 p. m.',
  },
  {
    codigo: 'C-0102',
    nombre: 'María Elena Vásquez',
    correo: 'maria.vasquez@ues.edu.sv',
    calidad: 'EMPLEADO',
    unidad: 'Colecturía · Ventanilla 01',
    roles: ['COLECTOR', 'MIEMBRO'],
    activo: true,
    ultimo_acceso: '09/12/2026 · 03:42 p. m.',
  },
  {
    codigo: 'C-0108',
    nombre: 'José Luis Hernández',
    correo: 'jose.hernandez@ues.edu.sv',
    calidad: 'EMPLEADO',
    unidad: 'Colecturía · Ventanilla 02',
    roles: ['COLECTOR'],
    activo: true,
    ultimo_acceso: '09/12/2026 · 02:58 p. m.',
  },
  {
    codigo: 'C-0114',
    nombre: 'Ana Patricia Gómez',
    correo: 'ana.gomez@ues.edu.sv',
    calidad: 'EMPLEADO',
    unidad: 'Colecturía · Ventanilla 03',
    roles: ['COLECTOR'],
    activo: true,
    ultimo_acceso: '09/12/2026 · 12:15 p. m.',
  },
  {
    codigo: 'P-00004',
    nombre: 'Ing. Carlos Alberto Mendoza',
    correo: 'carlos.mendoza@ues.edu.sv',
    calidad: 'DOCENTE',
    unidad: 'Escuela de Ingeniería de Sistemas Informáticos',
    roles: ['MIEMBRO'],
    activo: true,
    ultimo_acceso: '09/12/2026 · 01:20 p. m.',
  },
  {
    codigo: 'HC21011',
    nombre: 'Hector Alejandro Castro',
    correo: 'hc21011@ues.edu.sv',
    calidad: 'ESTUDIANTE',
    unidad: 'Facultad de Ingeniería y Arquitectura',
    roles: ['MIEMBRO'],
    activo: true,
    ultimo_acceso: '09/12/2026 · 03:45 p. m.',
  },
  {
    codigo: 'C-0099',
    nombre: 'Luis Fernando Ramírez',
    correo: 'luis.ramirez@ues.edu.sv',
    calidad: 'EMPLEADO',
    unidad: 'Colecturía · Suplencias',
    roles: ['MIEMBRO'],
    activo: false,
    ultimo_acceso: '18/10/2026 · 04:00 p. m.',
  },
];

const CATALOGO_ROLES = [
  {
    id: 'MIEMBRO',
    nombre: 'Miembro Universitario',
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
    id: 'ADMIN_TECNICO',
    nombre: 'Administrador Técnico',
    descripcion: 'Administra cuentas RBAC y monitorea entorno Internet / Intranet.',
    badge: 'bg-violet-100 text-violet-800',
  },
];

const CALIDADES = ['ESTUDIANTE', 'DOCENTE', 'EMPLEADO', 'AUTORIDAD'];

export default function UsuariosRoles() {
  const usuarioActual = useAuthStore((state) => state.usuario);
  const [enLinea, setEnLinea] = useState(navigator.onLine);
  const [usuarios, setUsuarios] = useState(USUARIOS_INICIALES);

  // Filtros
  const [busqueda, setBusqueda] = useState('');
  const [filtroRol, setFiltroRol] = useState('TODOS');
  const [filtroEstado, setFiltroEstado] = useState('TODOS');

  // Panel de edición de roles / creación de usuario
  const [panelModo, setPanelModo] = useState(null); // 'EDITAR_ROLES' | 'NUEVO_USUARIO' | null
  const [usuarioObjetivo, setUsuarioObjetivo] = useState(null);
  const [rolesSeleccionados, setRolesSeleccionados] = useState([]);
  const [motivoCambio, setMotivoCambio] = useState('');

  // Formulario nuevo usuario
  const [nuevoForm, setNuevoForm] = useState({
    codigo: '',
    nombre: '',
    correo: '',
    calidad: 'EMPLEADO',
    unidad: '',
    roles: ['MIEMBRO'],
  });

  const [errorForm, setErrorForm] = useState('');
  const [bitacoraRBAC, setBitacoraRBAC] = useState([]);

  useEffect(() => {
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
  const esAdminTecnico = rolesSesion.includes('ADMIN_TECNICO');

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
        cumpleRol &&
        cumpleEstado &&
        (u.codigo.toLowerCase().includes(q) ||
          u.nombre.toLowerCase().includes(q) ||
          u.correo.toLowerCase().includes(q) ||
          u.unidad.toLowerCase().includes(q))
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
      codigo: '',
      nombre: '',
      correo: '',
      calidad: 'EMPLEADO',
      unidad: '',
      roles: ['MIEMBRO'],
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
      const actualizados = existe
        ? prev.roles.filter((r) => r !== rolId)
        : [...prev.roles, rolId];
      return { ...prev, roles: actualizados };
    });
  };

  const guardarCambiosRoles = (e) => {
    e.preventDefault();
    setErrorForm('');

    if (!enLinea) {
      setErrorForm('Se requiere conexión activa para modificar políticas RBAC.');
      return;
    }

    if (rolesSeleccionados.length === 0) {
      setErrorForm('El usuario debe conservar al menos un rol asignado en el sistema.');
      return;
    }

    // Protección contra auto-bloqueo del administrador en sesión
    if (
      usuarioObjetivo.codigo === usuarioActual?.codigo &&
      !rolesSeleccionados.includes('ADMIN_TECNICO')
    ) {
      setErrorForm(
        'Por seguridad no puedes revocar tu propio rol ADMIN_TECNICO durante la sesión activa.'
      );
      return;
    }

    if (motivoCambio.trim().length < 8) {
      setErrorForm('Indica un motivo breve de auditoría (mínimo 8 caracteres).');
      return;
    }

    const adminNombre = usuarioActual?.nombre || 'Ing. Sofía Morales';

    setUsuarios((prev) =>
      prev.map((u) =>
        u.codigo === usuarioObjetivo.codigo ? { ...u, roles: rolesSeleccionados } : u
      )
    );

    setBitacoraRBAC((prev) => [
      {
        id: Date.now(),
        fecha: new Date().toLocaleString('es-SV'),
        accion: `Actualizó roles de ${usuarioObjetivo.codigo} (${usuarioObjetivo.nombre})`,
        detalle: `Roles activos: [${rolesSeleccionados.join(', ')}] · Motivo: ${motivoCambio.trim()}`,
        actor: adminNombre,
      },
      ...prev,
    ]);

    setPanelModo(null);
  };

  const registrarNuevoUsuario = (e) => {
    e.preventDefault();
    setErrorForm('');

    if (!enLinea) {
      setErrorForm('Se requiere conexión activa para dar de alta cuentas institucionales.');
      return;
    }

    const codigoLimpio = nuevoForm.codigo.trim().toUpperCase();
    const nombreLimpio = nuevoForm.nombre.trim();
    const correoLimpio = nuevoForm.correo.trim().toLowerCase();

    if (!codigoLimpio || !nombreLimpio || !correoLimpio) {
      setErrorForm('Código institucional, nombre completo y correo son obligatorios.');
      return;
    }

    if (usuarios.some((u) => u.codigo === codigoLimpio)) {
      setErrorForm(`El identificador ${codigoLimpio} ya está registrado en el directorio.`);
      return;
    }

    if (nuevoForm.roles.length === 0) {
      setErrorForm('Selecciona al menos un rol inicial para la cuenta.');
      return;
    }

    const nuevoRegistro = {
      codigo: codigoLimpio,
      nombre: nombreLimpio,
      correo: correoLimpio,
      calidad: nuevoForm.calidad,
      unidad: nuevoForm.unidad.trim() || 'Universidad de El Salvador',
      roles: nuevoForm.roles,
      activo: true,
      ultimo_acceso: 'Sin ingresos previos',
    };

    const adminNombre = usuarioActual?.nombre || 'Ing. Sofía Morales';

    setUsuarios((prev) => [nuevoRegistro, ...prev]);
    setBitacoraRBAC((prev) => [
      {
        id: Date.now(),
        fecha: new Date().toLocaleString('es-SV'),
        accion: `Creó cuenta ${codigoLimpio} (${nombreLimpio})`,
        detalle: `Calidad: ${nuevoRegistro.calidad} · Roles: [${nuevoRegistro.roles.join(', ')}]`,
        actor: adminNombre,
      },
      ...prev,
    ]);

    setPanelModo(null);
  };

  const alternarEstadoCuenta = (user) => {
    if (!enLinea) return;
    if (user.codigo === usuarioActual?.codigo) {
      alert('No puedes suspender tu propia cuenta de Administrador Técnico en sesión.');
      return;
    }

    const nuevoEstado = !user.activo;
    const adminNombre = usuarioActual?.nombre || 'Ing. Sofía Morales';

    setUsuarios((prev) =>
      prev.map((u) => (u.codigo === user.codigo ? { ...u, activo: nuevoEstado } : u))
    );

    setBitacoraRBAC((prev) => [
      {
        id: Date.now(),
        fecha: new Date().toLocaleString('es-SV'),
        accion: `${nuevoEstado ? 'Reactivó' : 'Suspendió'} acceso a ${user.codigo} (${user.nombre})`,
        detalle: `Estado de cuenta: ${nuevoEstado ? 'ACTIVA' : 'SUSPENDIDA'}`,
        actor: adminNombre,
      },
      ...prev,
    ]);
  };

  if (!esAdminTecnico) {
    return (
      <div className="mx-auto max-w-2xl rounded-xl border-l-4 border-rose-600 bg-rose-50 p-6 text-rose-950 shadow-sm ring-1 ring-rose-200">
        <h2 className="text-base font-bold">Acceso Restringido · CU-06 RBAC</h2>
        <p className="mt-1 text-sm">
          La gestión de usuarios y asignación de roles está reservada exclusivamente al{' '}
          <strong>Administrador Técnico</strong>.
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Encabezado */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <span className="font-mono text-xs font-bold text-violet-700">
              CU-06 · CONTROL DE ACCESO BASADO EN ROLES (RBAC)
            </span>
            <h1 className="text-xl font-bold text-slate-900">
              Gestión de Usuarios y Permisos Institucionales
            </h1>
            <p className="mt-1 text-xs text-slate-600">
              Administra identidades, asigna perfiles operativos y aplica segregación de funciones en el sistema.
            </p>
          </div>

          <button
            type="button"
            onClick={abrirNuevoUsuario}
            disabled={!enLinea}
            className="rounded-lg bg-violet-700 px-4 py-2 text-xs font-bold text-white shadow-xs transition hover:bg-violet-800 disabled:opacity-50 cursor-pointer"
          >
            + Registrar Usuario
          </button>
        </div>

        {/* Filtros */}
        <div className="mt-4 grid gap-3 border-t border-slate-100 pt-4 sm:grid-cols-4">
          <input
            type="text"
            value={busqueda}
            onChange={(e) => setBusqueda(e.target.value)}
            placeholder="Buscar por código, nombre, correo o unidad..."
            className="sm:col-span-2 rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-violet-700 focus:outline-none"
          />

          <select
            value={filtroRol}
            onChange={(e) => setFiltroRol(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-700 focus:border-violet-700 focus:outline-none"
          >
            <option value="TODOS">Todos los roles</option>
            {CATALOGO_ROLES.map((r) => (
              <option key={r.id} value={r.id}>
                {r.id}
              </option>
            ))}
          </select>

          <select
            value={filtroEstado}
            onChange={(e) => setFiltroEstado(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-700 focus:border-violet-700 focus:outline-none"
          >
            <option value="TODOS">Todas las cuentas</option>
            <option value="ACTIVOS">Solo Activas</option>
            <option value="SUSPENDIDOS">Solo Suspendidas</option>
          </select>
        </div>
      </section>

      {/* Panel Desplegable: Editar Roles de Usuario Existente */}
      {panelModo === 'EDITAR_ROLES' && usuarioObjetivo && (
        <section className="rounded-xl border-2 border-violet-600 bg-white p-5 shadow-md">
          <div className="flex items-center justify-between border-b border-slate-100 pb-3">
            <div>
              <span className="font-mono text-[11px] font-bold text-violet-700">
                ASIGNACIÓN DE PRIVILEGIOS RBAC
              </span>
              <h2 className="text-lg font-extrabold text-slate-900">
                {usuarioObjetivo.nombre} ({usuarioObjetivo.codigo})
              </h2>
              <p className="text-xs text-slate-500">
                Calidad: {usuarioObjetivo.calidad} · {usuarioObjetivo.unidad}
              </p>
            </div>
            <button
              type="button"
              onClick={() => setPanelModo(null)}
              className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
            >
              Cerrar
            </button>
          </div>

          <form onSubmit={guardarCambiosRoles} className="mt-4 space-y-4">
            <div className="grid gap-3 sm:grid-cols-2">
              {CATALOGO_ROLES.map((rol) => {
                const marcado = rolesSeleccionados.includes(rol.id);
                return (
                  <label
                    key={rol.id}
                    className={`flex items-start gap-3 rounded-xl border p-3.5 cursor-pointer transition ${
                      marcado
                        ? 'border-violet-600 bg-violet-50/70'
                        : 'border-slate-200 bg-slate-50 hover:bg-slate-100'
                    }`}
                  >
                    <input
                      type="checkbox"
                      checked={marcado}
                      onChange={() => toggleRolEdicion(rol.id)}
                      className="mt-1 h-4 w-4 accent-violet-700"
                    />
                    <div>
                      <span className={`rounded px-2 py-0.5 font-mono text-[11px] font-bold ${rol.badge}`}>
                        {rol.id}
                      </span>
                      <p className="mt-1 text-xs font-bold text-slate-900">{rol.nombre}</p>
                      <p className="text-[11px] text-slate-600">{rol.descripcion}</p>
                    </div>
                  </label>
                );
              })}
            </div>

            <div>
              <label className="block text-xs font-bold uppercase text-slate-700">
                Motivo del Cambio de Permisos (Bitácora de Auditoría)
              </label>
              <input
                type="text"
                value={motivoCambio}
                onChange={(e) => setMotivoCambio(e.target.value)}
                placeholder="Ej. Asignación de ventanilla por cobertura de turno vespertino..."
                className="mt-1.5 w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-violet-700 focus:outline-none"
              />
            </div>

            {errorForm && (
              <p className="rounded-lg bg-rose-100 px-3 py-2 text-xs font-bold text-rose-900">
                {errorForm}
              </p>
            )}

            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setPanelModo(null)}
                className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
              >
                Cancelar
              </button>
              <button
                type="submit"
                className="rounded-lg bg-violet-700 px-5 py-2 text-xs font-bold text-white hover:bg-violet-800 cursor-pointer"
              >
                Guardar Permisos RBAC
              </button>
            </div>
          </form>
        </section>
      )}

      {/* Panel Desplegable: Registrar Nuevo Usuario */}
      {panelModo === 'NUEVO_USUARIO' && (
        <section className="rounded-xl border-2 border-violet-600 bg-white p-5 shadow-md">
          <div className="flex items-center justify-between border-b border-slate-100 pb-3">
            <div>
              <span className="font-mono text-[11px] font-bold text-violet-700">
                ALTA DE IDENTIDAD INSTITUCIONAL
              </span>
              <h2 className="text-lg font-extrabold text-slate-900">
                Registrar Nuevo Usuario en el Sistema
              </h2>
            </div>
            <button
              type="button"
              onClick={() => setPanelModo(null)}
              className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
            >
              Cerrar
            </button>
          </div>

          <form onSubmit={registrarNuevoUsuario} className="mt-4 space-y-4">
            <div className="grid gap-4 sm:grid-cols-3">
              <div>
                <label className="block text-xs font-bold uppercase text-slate-700">
                  Carné / Código Institucional
                </label>
                <input
                  type="text"
                  value={nuevoForm.codigo}
                  onChange={(e) =>
                    setNuevoForm({ ...nuevoForm, codigo: e.target.value.toUpperCase() })
                  }
                  placeholder="Ej. C-0120 o AB22015"
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 font-mono text-sm uppercase focus:border-violet-700 focus:outline-none"
                />
              </div>

              <div className="sm:col-span-2">
                <label className="block text-xs font-bold uppercase text-slate-700">
                  Nombre Completo
                </label>
                <input
                  type="text"
                  value={nuevoForm.nombre}
                  onChange={(e) => setNuevoForm({ ...nuevoForm, nombre: e.target.value })}
                  placeholder="Ej. Lic. Ricardo AntonioMejía"
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-violet-700 focus:outline-none"
                />
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-3">
              <div>
                <label className="block text-xs font-bold uppercase text-slate-700">
                  Correo Institucional
                </label>
                <input
                  type="email"
                  value={nuevoForm.correo}
                  onChange={(e) => setNuevoForm({ ...nuevoForm, correo: e.target.value })}
                  placeholder="usuario@ues.edu.sv"
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-violet-700 focus:outline-none"
                />
              </div>

              <div>
                <label className="block text-xs font-bold uppercase text-slate-700">
                  Calidad Institucional
                </label>
                <select
                  value={nuevoForm.calidad}
                  onChange={(e) => setNuevoForm({ ...nuevoForm, calidad: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-violet-700 focus:outline-none"
                >
                  {CALIDADES.map((c) => (
                    <option key={c} value={c}>
                      {c}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="block text-xs font-bold uppercase text-slate-700">
                  Unidad / Facultad
                </label>
                <input
                  type="text"
                  value={nuevoForm.unidad}
                  onChange={(e) => setNuevoForm({ ...nuevoForm, unidad: e.target.value })}
                  placeholder="Ej. Colecturía · Ventanilla 04"
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-violet-700 focus:outline-none"
                />
              </div>
            </div>

            <div>
              <span className="block text-xs font-bold uppercase text-slate-700">
                Roles Iniciales Asignados
              </span>
              <div className="mt-2 flex flex-wrap gap-2">
                {CATALOGO_ROLES.map((rol) => {
                  const marcado = nuevoForm.roles.includes(rol.id);
                  return (
                    <button
                      key={rol.id}
                      type="button"
                      onClick={() => toggleRolNuevo(rol.id)}
                      className={`rounded-lg px-3 py-1.5 font-mono text-xs font-bold ring-1 transition cursor-pointer ${
                        marcado
                          ? 'bg-violet-700 text-white ring-violet-700'
                          : 'bg-slate-50 text-slate-700 ring-slate-300 hover:bg-slate-100'
                      }`}
                    >
                      {marcado ? '✓ ' : '+ '}
                      {rol.id}
                    </button>
                  );
                })}
              </div>
            </div>

            {errorForm && (
              <p className="rounded-lg bg-rose-100 px-3 py-2 text-xs font-bold text-rose-900">
                {errorForm}
              </p>
            )}

            <div className="flex justify-end gap-2 border-t border-slate-100 pt-3">
              <button
                type="button"
                onClick={() => setPanelModo(null)}
                className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
              >
                Cancelar
              </button>
              <button
                type="submit"
                className="rounded-lg bg-violet-700 px-5 py-2 text-xs font-bold text-white hover:bg-violet-800 cursor-pointer"
              >
                Crear Cuenta Institucional
              </button>
            </div>
          </form>
        </section>
      )}

      {/* Tabla de Directorio RBAC */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="mb-3 flex items-center justify-between border-b border-slate-100 pb-3">
          <h2 className="text-base font-bold text-slate-900">
            Directorio de Cuentas y Roles ({usuariosFiltrados.length})
          </h2>
          <span className="text-xs text-slate-500">
            Principio de mínimo privilegio activo
          </span>
        </div>

        <div className="overflow-x-auto rounded-lg border border-slate-200">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-[11px] font-bold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Usuario / Código</th>
                <th className="px-4 py-3">Calidad y Unidad</th>
                <th className="px-4 py-3">Roles Asignados</th>
                <th className="px-4 py-3">Estado</th>
                <th className="px-4 py-3 text-right">Acciones</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {usuariosFiltrados.map((u) => (
                <tr key={u.codigo} className="hover:bg-slate-50">
                  <td className="px-4 py-3">
                    <span className="font-mono text-xs font-bold text-slate-900">
                      {u.codigo}
                    </span>
                    <p className="font-semibold text-slate-900">{u.nombre}</p>
                    <span className="block text-xs text-slate-500">{u.correo}</span>
                  </td>

                  <td className="px-4 py-3">
                    <span className="rounded bg-slate-100 px-2 py-0.5 text-[10px] font-bold text-slate-700">
                      {u.calidad}
                    </span>
                    <p className="mt-1 text-xs text-slate-600">{u.unidad}</p>
                    <span className="block text-[11px] text-slate-400">
                      Último acceso: {u.ultimo_acceso}
                    </span>
                  </td>

                  <td className="px-4 py-3">
                    <div className="flex flex-wrap gap-1.5">
                      {u.roles.map((r) => {
                        const meta = CATALOGO_ROLES.find((item) => item.id === r);
                        return (
                          <span
                            key={r}
                            className={`rounded px-2 py-0.5 font-mono text-[10px] font-bold ${
                              meta?.badge || 'bg-slate-100 text-slate-800'
                            }`}
                          >
                            {r}
                          </span>
                        );
                      })}
                    </div>
                  </td>

                  <td className="px-4 py-3">
                    {u.activo ? (
                      <span className="rounded bg-emerald-100 px-2 py-0.5 text-[10px] font-bold text-emerald-800">
                        ACTIVA
                      </span>
                    ) : (
                      <span className="rounded bg-rose-100 px-2 py-0.5 text-[10px] font-bold text-rose-800">
                        SUSPENDIDA
                      </span>
                    )}
                  </td>

                  <td className="px-4 py-3 text-right space-x-2">
                    <button
                      type="button"
                      onClick={() => abrirEditorRoles(u)}
                      className="rounded-lg border border-violet-300 bg-violet-50 px-3 py-1.5 text-xs font-bold text-violet-900 hover:bg-violet-100 cursor-pointer"
                    >
                      Gestionar Roles
                    </button>
                    <button
                      type="button"
                      onClick={() => alternarEstadoCuenta(u)}
                      className={`rounded-lg px-3 py-1.5 text-xs font-semibold text-white cursor-pointer ${
                        u.activo
                          ? 'bg-slate-700 hover:bg-slate-800'
                          : 'bg-emerald-700 hover:bg-emerald-800'
                      }`}
                    >
                      {u.activo ? 'Suspender' : 'Activar'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {/* Bitácora de Auditoría RBAC */}
      {bitacoraRBAC.length > 0 && (
        <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
          <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-500">
            Bitácora de Cambios de Seguridad RBAC
          </h3>
          <div className="divide-y divide-slate-100 text-xs">
            {bitacoraRBAC.map((log) => (
              <div key={log.id} className="flex flex-wrap justify-between gap-2 py-2">
                <div>
                  <strong className="text-slate-900">{log.accion}</strong> ·{' '}
                  <span className="text-slate-600">{log.detalle}</span>
                </div>
                <span className="font-mono text-slate-400">
                  {log.fecha} ({log.actor})
                </span>
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}