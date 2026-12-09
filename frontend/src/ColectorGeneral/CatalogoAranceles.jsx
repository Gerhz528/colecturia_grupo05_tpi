import { useState, useEffect, useMemo } from 'react';
import { useAuthStore } from '../store/authStore';

// Catálogo inicial parametrizado (luego viene de GET /api/catalogo/aranceles)
const ARANCELES_INICIALES = [
  {
    id: 'AR-001',
    codigo: 'MAT-CICLO',
    nombre: 'Matrícula de Ciclo Académico',
    categoria: 'ACADÉMICO',
    tipo_tarifa: 'FIJA',
    monto_base: 10.0,
    tarifa_estudiante: 10.0,
    tarifa_personal: null,
    aplica_a: ['ESTUDIANTE'],
    recargo_mora_diario: 0.0,
    activo: true,
    ultima_modificacion: '01/08/2026 · Lic. Roberto Sandoval',
  },
  {
    id: 'AR-002',
    codigo: 'CUO-MENSUAL',
    nombre: 'Cuota Mensual de Escolaridad',
    categoria: 'ACADÉMICO',
    tipo_tarifa: 'FIJA',
    monto_base: 6.0,
    tarifa_estudiante: 6.0,
    tarifa_personal: null,
    aplica_a: ['ESTUDIANTE'],
    recargo_mora_diario: 0.5,
    activo: true,
    ultima_modificacion: '01/08/2026 · Lic. Roberto Sandoval',
  },
  {
    id: 'AR-003',
    codigo: 'CARNE-REN',
    nombre: 'Renovación Anual de Carné Institucional (RN-01)',
    categoria: 'IDENTIFICACIÓN',
    tipo_tarifa: 'DIFERENCIADA',
    monto_base: 3.0,
    tarifa_estudiante: 3.0,
    tarifa_personal: 5.0,
    aplica_a: ['ESTUDIANTE', 'DOCENTE', 'EMPLEADO', 'AUTORIDAD'],
    recargo_mora_diario: 0.0,
    activo: true,
    ultima_modificacion: '15/01/2026 · Lic. Roberto Sandoval',
  },
  {
    id: 'AR-004',
    codigo: 'CARNE-REP',
    nombre: 'Reposición de Carné por Extravío o Deterioro (RN-01)',
    categoria: 'IDENTIFICACIÓN',
    tipo_tarifa: 'DIFERENCIADA',
    monto_base: 3.0,
    tarifa_estudiante: 3.0,
    tarifa_personal: 5.0,
    aplica_a: ['ESTUDIANTE', 'DOCENTE', 'EMPLEADO', 'AUTORIDAD'],
    recargo_mora_diario: 0.0,
    activo: true,
    ultima_modificacion: '15/01/2026 · Lic. Roberto Sandoval',
  },
  {
    id: 'AR-005',
    codigo: 'CERT-NOTAS',
    nombre: 'Certificación Global o Parcial de Notas',
    categoria: 'TRÁMITES',
    tipo_tarifa: 'FIJA',
    monto_base: 3.0,
    tarifa_estudiante: 3.0,
    tarifa_personal: 3.0,
    aplica_a: ['ESTUDIANTE'],
    recargo_mora_diario: 0.0,
    activo: true,
    ultima_modificacion: '10/02/2026 · Lic. Roberto Sandoval',
  },
  {
    id: 'AR-006',
    codigo: 'MULTA-BIB',
    nombre: 'Multa Diaria por Retraso en Biblioteca',
    categoria: 'SANCIONES',
    tipo_tarifa: 'FIJA',
    monto_base: 0.25,
    tarifa_estudiante: 0.25,
    tarifa_personal: 0.25,
    aplica_a: ['ESTUDIANTE', 'DOCENTE', 'EMPLEADO', 'AUTORIDAD'],
    recargo_mora_diario: 0.25,
    activo: true,
    ultima_modificacion: '05/03/2026 · Lic. Roberto Sandoval',
  },
  {
    id: 'AR-007',
    codigo: 'EXAM-SUF',
    nombre: 'Derecho a Examen de Suficiencia',
    categoria: 'ACADÉMICO',
    tipo_tarifa: 'FIJA',
    monto_base: 15.0,
    tarifa_estudiante: 15.0,
    tarifa_personal: null,
    aplica_a: ['ESTUDIANTE'],
    recargo_mora_diario: 0.0,
    activo: false,
    ultima_modificacion: '20/11/2025 · Lic. Roberto Sandoval',
  },
];

const CATEGORIAS = ['ACADÉMICO', 'IDENTIFICACIÓN', 'TRÁMITES', 'SANCIONES'];
const CALIDADES_DISPONIBLES = ['ESTUDIANTE', 'DOCENTE', 'EMPLEADO', 'AUTORIDAD'];

export default function CatalogoAranceles() {
  const usuario = useAuthStore((state) => state.usuario);
  const [enLinea, setEnLinea] = useState(navigator.onLine);
  const [aranceles, setAranceles] = useState(ARANCELES_INICIALES);

  // Filtros de tabla
  const [busqueda, setBusqueda] = useState('');
  const [filtroCategoria, setFiltroCategoria] = useState('TODAS');
  const [filtroEstado, setFiltroEstado] = useState('TODOS');

  // Formulario de creación / edición
  const [modalAbierto, setModalAbierto] = useState(false);
  const [editandoId, setEditandoId] = useState(null);
  const [form, setForm] = useState({
    codigo: '',
    nombre: '',
    categoria: 'ACADÉMICO',
    tipo_tarifa: 'FIJA',
    monto_base: '',
    tarifa_estudiante: '',
    tarifa_personal: '',
    aplica_a: ['ESTUDIANTE'],
    recargo_mora_diario: '0.00',
    activo: true,
  });
  const [errorForm, setErrorForm] = useState('');
  const [bitacoraCambios, setBitacoraCambios] = useState([]);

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

  const roles = usuario?.roles || [];
  const esColectorGeneral = roles.includes('COLECTOR_GENERAL');

  const arancelesFiltrados = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    return aranceles.filter((a) => {
      const cumpleCat = filtroCategoria === 'TODAS' || a.categoria === filtroCategoria;
      const cumpleEst =
        filtroEstado === 'TODOS' ||
        (filtroEstado === 'ACTIVOS' && a.activo) ||
        (filtroEstado === 'INACTIVOS' && !a.activo);

      if (!q) return cumpleCat && cumpleEst;

      return (
        cumpleCat &&
        cumpleEst &&
        (a.codigo.toLowerCase().includes(q) || a.nombre.toLowerCase().includes(q))
      );
    });
  }, [aranceles, busqueda, filtroCategoria, filtroEstado]);

  const abrirNuevo = () => {
    setEditandoId(null);
    setErrorForm('');
    setForm({
      codigo: '',
      nombre: '',
      categoria: 'TRÁMITES',
      tipo_tarifa: 'FIJA',
      monto_base: '',
      tarifa_estudiante: '',
      tarifa_personal: '',
      aplica_a: ['ESTUDIANTE'],
      recargo_mora_diario: '0.00',
      activo: true,
    });
    setModalAbierto(true);
  };

  const abrirEdicion = (item) => {
    setEditandoId(item.id);
    setErrorForm('');
    setForm({
      codigo: item.codigo,
      nombre: item.nombre,
      categoria: item.categoria,
      tipo_tarifa: item.tipo_tarifa,
      monto_base: String(item.monto_base.toFixed(2)),
      tarifa_estudiante:
        item.tarifa_estudiante !== null ? String(item.tarifa_estudiante.toFixed(2)) : '',
      tarifa_personal:
        item.tarifa_personal !== null ? String(item.tarifa_personal.toFixed(2)) : '',
      aplica_a: [...item.aplica_a],
      recargo_mora_diario: String(item.recargo_mora_diario.toFixed(2)),
      activo: item.activo,
    });
    setModalAbierto(true);
  };

  const toggleCalidad = (calidad) => {
    setForm((prev) => {
      const existe = prev.aplica_a.includes(calidad);
      const actualizada = existe
        ? prev.aplica_a.filter((c) => c !== calidad)
        : [...prev.aplica_a, calidad];
      return { ...prev, aplica_a: actualizada };
    });
  };

  const guardarArancel = (e) => {
    e.preventDefault();
    setErrorForm('');

    if (!enLinea) {
      setErrorForm('No puedes modificar el catálogo de tarifas sin conexión a internet.');
      return;
    }

    const codigoLimpio = form.codigo.trim().toUpperCase();
    const nombreLimpio = form.nombre.trim();

    if (!codigoLimpio || !nombreLimpio) {
      setErrorForm('El código interno y el nombre del arancel son obligatorios.');
      return;
    }

    if (form.aplica_a.length === 0) {
      setErrorForm('Selecciona al menos una calidad institucional a la que aplique el arancel.');
      return;
    }

    const montoFijo = parseFloat(form.monto_base) || 0;
    const montoEst = parseFloat(form.tarifa_estudiante) || 0;
    const montoPers = parseFloat(form.tarifa_personal) || 0;
    const moraDiaria = parseFloat(form.recargo_mora_diario) || 0;

    if (form.tipo_tarifa === 'FIJA' && montoFijo <= 0) {
      setErrorForm('El monto fijo debe ser mayor a $0.00.');
      return;
    }

    if (form.tipo_tarifa === 'DIFERENCIADA' && (montoEst <= 0 || montoPers <= 0)) {
      setErrorForm(
        'En tarifas diferenciadas debes indicar tanto el monto de Estudiante como el de Docente/Empleado/Autoridad.'
      );
      return;
    }

    const supervisor = usuario?.nombre || 'Lic. Roberto Sandoval';
    const marcaTiempo = `${new Date().toLocaleDateString('es-SV')} · ${supervisor}`;

    if (editandoId) {
      const anterior = aranceles.find((a) => a.id === editandoId);
      setAranceles((prev) =>
        prev.map((a) =>
          a.id === editandoId
            ? {
                ...a,
                codigo: codigoLimpio,
                nombre: nombreLimpio,
                categoria: form.categoria,
                tipo_tarifa: form.tipo_tarifa,
                monto_base: form.tipo_tarifa === 'FIJA' ? montoFijo : montoEst,
                tarifa_estudiante: form.tipo_tarifa === 'DIFERENCIADA' ? montoEst : montoFijo,
                tarifa_personal: form.tipo_tarifa === 'DIFERENCIADA' ? montoPers : null,
                aplica_a: form.aplica_a,
                recargo_mora_diario: moraDiaria,
                activo: form.activo,
                ultima_modificacion: marcaTiempo,
              }
            : a
        )
      );

      setBitacoraCambios((prev) => [
        {
          id: Date.now(),
          fecha: new Date().toLocaleString('es-SV'),
          accion: `Actualizó tarifa ${codigoLimpio} (${nombreLimpio})`,
          detalle:
            form.tipo_tarifa === 'DIFERENCIADA'
              ? `Estudiante: $${montoEst.toFixed(2)} · Personal: $${montoPers.toFixed(2)}`
              : `Anterior: $${anterior?.monto_base.toFixed(2)} → Nuevo: $${montoFijo.toFixed(2)}`,
          supervisor,
        },
        ...prev,
      ]);
    } else {
      const codigoDuplicado = aranceles.some((a) => a.codigo === codigoLimpio);
      if (codigoDuplicado) {
        setErrorForm(`Ya existe un arancel registrado con el código ${codigoLimpio}.`);
        return;
      }

      const nuevoRegistro = {
        id: `AR-00${aranceles.length + 1}`,
        codigo: codigoLimpio,
        nombre: nombreLimpio,
        categoria: form.categoria,
        tipo_tarifa: form.tipo_tarifa,
        monto_base: form.tipo_tarifa === 'FIJA' ? montoFijo : montoEst,
        tarifa_estudiante: form.tipo_tarifa === 'DIFERENCIADA' ? montoEst : montoFijo,
        tarifa_personal: form.tipo_tarifa === 'DIFERENCIADA' ? montoPers : null,
        aplica_a: form.aplica_a,
        recargo_mora_diario: moraDiaria,
        activo: form.activo,
        ultima_modificacion: marcaTiempo,
      };

      setAranceles((prev) => [nuevoRegistro, ...prev]);
      setBitacoraCambios((prev) => [
        {
          id: Date.now(),
          fecha: new Date().toLocaleString('es-SV'),
          accion: `Creó nuevo arancel ${codigoLimpio} (${nombreLimpio})`,
          detalle:
            form.tipo_tarifa === 'DIFERENCIADA'
              ? `Estudiante: $${montoEst.toFixed(2)} · Personal: $${montoPers.toFixed(2)}`
              : `Tarifa fija: $${montoFijo.toFixed(2)}`,
          supervisor,
        },
        ...prev,
      ]);
    }

    setModalAbierto(false);
  };

  const alternarVigencia = (item) => {
    if (!enLinea) return;
    const supervisor = usuario?.nombre || 'Lic. Roberto Sandoval';
    const nuevoEstado = !item.activo;

    setAranceles((prev) =>
      prev.map((a) =>
        a.id === item.id
          ? {
              ...a,
              activo: nuevoEstado,
              ultima_modificacion: `${new Date().toLocaleDateString('es-SV')} · ${supervisor}`,
            }
          : a
      )
    );

    setBitacoraCambios((prev) => [
      {
        id: Date.now(),
        fecha: new Date().toLocaleString('es-SV'),
        accion: `${nuevoEstado ? 'Activó' : 'Inactivó'} arancel ${item.codigo}`,
        detalle: item.nombre,
        supervisor,
      },
      ...prev,
    ]);
  };

  if (!esColectorGeneral) {
    return (
      <div className="mx-auto max-w-2xl rounded-xl border-l-4 border-rose-600 bg-rose-50 p-6 text-rose-950 shadow-sm ring-1 ring-rose-200">
        <h2 className="text-base font-bold">Acceso Restringido · CU-06</h2>
        <p className="mt-1 text-sm">
          La parametrización del catálogo de aranceles y tarifas está reservada al{' '}
          <strong>Colector General</strong>.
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
            <span className="font-mono text-xs font-bold text-purple-700">
              CU-06 · PARAMETRIZACIÓN DE TARIFAS Y REGLAS DE COBRO
            </span>
            <h1 className="text-xl font-bold text-slate-900">
              Catálogo Institucional de Aranceles
            </h1>
            <p className="mt-1 text-xs text-slate-600">
              Administra conceptos cobrables, tarifas diferenciadas por calidad institucional (RN-01) y recargos diarios por mora.
            </p>
          </div>

          <button
            type="button"
            onClick={abrirNuevo}
            disabled={!enLinea}
            className="rounded-lg bg-red-900 px-4 py-2 text-xs font-bold text-white shadow-xs transition hover:bg-red-800 disabled:opacity-50 cursor-pointer"
          >
            + Nuevo Arancel
          </button>
        </div>

        {/* Barra de filtros */}
        <div className="mt-4 grid gap-3 border-t border-slate-100 pt-4 sm:grid-cols-4">
          <input
            type="text"
            value={busqueda}
            onChange={(e) => setBusqueda(e.target.value)}
            placeholder="Filtrar por código o nombre de arancel..."
            className="sm:col-span-2 rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-red-800 focus:outline-none"
          />

          <select
            value={filtroCategoria}
            onChange={(e) => setFiltroCategoria(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-700 focus:border-red-800 focus:outline-none"
          >
            <option value="TODAS">Todas las categorías</option>
            {CATEGORIAS.map((cat) => (
              <option key={cat} value={cat}>
                {cat}
              </option>
            ))}
          </select>

          <select
            value={filtroEstado}
            onChange={(e) => setFiltroEstado(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-700 focus:border-red-800 focus:outline-none"
          >
            <option value="TODOS">Todos los estados</option>
            <option value="ACTIVOS">Solo Vigentes</option>
            <option value="INACTIVOS">Solo Inactivos</option>
          </select>
        </div>
      </section>

      {/* Formulario de Creación / Edición */}
      {modalAbierto && (
        <section className="rounded-xl border-2 border-purple-600 bg-white p-5 shadow-md">
          <div className="flex items-center justify-between border-b border-slate-100 pb-3">
            <div>
              <span className="font-mono text-[11px] font-bold text-purple-700">
                {editandoId ? `EDITANDO ARANCEL ${editandoId}` : 'NUEVO CONCEPTO DE COBRO'}
              </span>
              <h2 className="text-lg font-extrabold text-slate-900">
                {editandoId ? 'Modificar Tarifa y Reglas' : 'Registrar Arancel en Catálogo'}
              </h2>
            </div>
            <button
              type="button"
              onClick={() => setModalAbierto(false)}
              className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
            >
              Cerrar
            </button>
          </div>

          <form onSubmit={guardarArancel} className="mt-4 space-y-4">
            <div className="grid gap-4 sm:grid-cols-4">
              <div>
                <label className="block text-xs font-bold uppercase text-slate-700">
                  Código Único
                </label>
                <input
                  type="text"
                  value={form.codigo}
                  onChange={(e) => setForm({ ...form, codigo: e.target.value.toUpperCase() })}
                  placeholder="Ej. CERT-EGR"
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 font-mono text-sm uppercase focus:border-purple-700 focus:outline-none"
                />
              </div>

              <div className="sm:col-span-2">
                <label className="block text-xs font-bold uppercase text-slate-700">
                  Nombre Oficial del Concepto
                </label>
                <input
                  type="text"
                  value={form.nombre}
                  onChange={(e) => setForm({ ...form, nombre: e.target.value })}
                  placeholder="Ej. Certificación de Egresado"
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-purple-700 focus:outline-none"
                />
              </div>

              <div>
                <label className="block text-xs font-bold uppercase text-slate-700">
                  Categoría
                </label>
                <select
                  value={form.categoria}
                  onChange={(e) => setForm({ ...form, categoria: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-purple-700 focus:outline-none"
                >
                  {CATEGORIAS.map((cat) => (
                    <option key={cat} value={cat}>
                      {cat}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-4 items-end">
              <div>
                <label className="block text-xs font-bold uppercase text-slate-700">
                  Esquema de Tarifa
                </label>
                <select
                  value={form.tipo_tarifa}
                  onChange={(e) => setForm({ ...form, tipo_tarifa: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-purple-700 focus:outline-none"
                >
                  <option value="FIJA">Tarifa Única (Fija)</option>
                  <option value="DIFERENCIADA">Diferenciada por Calidad (RN-01)</option>
                </select>
              </div>

              {form.tipo_tarifa === 'FIJA' ? (
                <div>
                  <label className="block text-xs font-bold uppercase text-slate-700">
                    Monto Tarifa ($)
                  </label>
                  <input
                    type="number"
                    step="0.01"
                    min="0"
                    value={form.monto_base}
                    onChange={(e) => setForm({ ...form, monto_base: e.target.value })}
                    placeholder="0.00"
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-bold focus:border-purple-700 focus:outline-none"
                  />
                </div>
              ) : (
                <>
                  <div>
                    <label className="block text-xs font-bold uppercase text-slate-700">
                      Tarifa Estudiante ($)
                    </label>
                    <input
                      type="number"
                      step="0.01"
                      min="0"
                      value={form.tarifa_estudiante}
                      onChange={(e) => setForm({ ...form, tarifa_estudiante: e.target.value })}
                      placeholder="3.00"
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-bold focus:border-purple-700 focus:outline-none"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold uppercase text-slate-700">
                      Docente / Emp / Aut ($)
                    </label>
                    <input
                      type="number"
                      step="0.01"
                      min="0"
                      value={form.tarifa_personal}
                      onChange={(e) => setForm({ ...form, tarifa_personal: e.target.value })}
                      placeholder="5.00"
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-bold focus:border-purple-700 focus:outline-none"
                    />
                  </div>
                </>
              )}

              <div>
                <label className="block text-xs font-bold uppercase text-slate-700">
                  Recargo Mora Diario ($)
                </label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  value={form.recargo_mora_diario}
                  onChange={(e) => setForm({ ...form, recargo_mora_diario: e.target.value })}
                  placeholder="0.00"
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-purple-700 focus:outline-none"
                />
              </div>
            </div>

            {/* Calidades institucionales habilitadas */}
            <div>
              <span className="block text-xs font-bold uppercase text-slate-700">
                Calidades Institucionales Habilitadas
              </span>
              <div className="mt-2 flex flex-wrap gap-2">
                {CALIDADES_DISPONIBLES.map((cal) => {
                  const marcada = form.aplica_a.includes(cal);
                  return (
                    <button
                      key={cal}
                      type="button"
                      onClick={() => toggleCalidad(cal)}
                      className={`rounded-lg px-3 py-1.5 text-xs font-bold ring-1 transition cursor-pointer ${
                        marcada
                          ? 'bg-purple-700 text-white ring-purple-700'
                          : 'bg-slate-50 text-slate-700 ring-slate-300 hover:bg-slate-100'
                      }`}
                    >
                      {marcada ? '✓ ' : '+ '}
                      {cal}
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
                onClick={() => setModalAbierto(false)}
                className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
              >
                Cancelar
              </button>
              <button
                type="submit"
                className="rounded-lg bg-purple-700 px-5 py-2 text-xs font-bold text-white shadow-xs hover:bg-purple-800 cursor-pointer"
              >
                {editandoId ? 'Guardar Cambios en Catálogo' : 'Registrar Arancel'}
              </button>
            </div>
          </form>
        </section>
      )}

      {/* Tabla principal del catálogo */}
      <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <div className="mb-3 flex items-center justify-between border-b border-slate-100 pb-3">
          <h2 className="text-base font-bold text-slate-900">
            Aranceles Parametrizados ({arancelesFiltrados.length})
          </h2>
          <span className="text-xs text-slate-500">
            Los cambios vigentes se reflejan de inmediato en ventanilla.
          </span>
        </div>

        <div className="overflow-x-auto rounded-lg border border-slate-200">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-[11px] font-bold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Código / Categoría</th>
                <th className="px-4 py-3">Concepto y Calidades</th>
                <th className="px-4 py-3">Tarifa Vigente</th>
                <th className="px-4 py-3">Estado</th>
                <th className="px-4 py-3 text-right">Acciones</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {arancelesFiltrados.map((item) => (
                <tr key={item.id} className="hover:bg-slate-50">
                  <td className="px-4 py-3">
                    <span className="font-mono text-xs font-bold text-slate-900">
                      {item.codigo}
                    </span>
                    <span className="mt-0.5 block text-[11px] font-semibold text-purple-700">
                      {item.categoria}
                    </span>
                  </td>

                  <td className="px-4 py-3">
                    <p className="font-semibold text-slate-900">{item.nombre}</p>
                    <div className="mt-1 flex flex-wrap gap-1">
                      {item.aplica_a.map((cal) => (
                        <span
                          key={cal}
                          className="rounded bg-slate-100 px-1.5 py-0.5 text-[10px] font-semibold text-slate-700"
                        >
                          {cal}
                        </span>
                      ))}
                    </div>
                    <span className="mt-1 block text-[11px] text-slate-400">
                      Actualizado: {item.ultima_modificacion}
                    </span>
                  </td>

                  <td className="px-4 py-3">
                    {item.tipo_tarifa === 'DIFERENCIADA' ? (
                      <div className="text-xs space-y-0.5">
                        <p className="font-bold text-slate-900">
                          Estudiante: ${item.tarifa_estudiante?.toFixed(2)}
                        </p>
                        <p className="font-bold text-indigo-800">
                          Docente/Emp/Aut: ${item.tarifa_personal?.toFixed(2)}
                        </p>
                      </div>
                    ) : (
                      <span className="text-base font-extrabold text-slate-900">
                        ${item.monto_base.toFixed(2)}
                      </span>
                    )}
                    {item.recargo_mora_diario > 0 && (
                      <span className="block text-[11px] font-medium text-rose-700">
                        +${item.recargo_mora_diario.toFixed(2)} / día mora
                      </span>
                    )}
                  </td>

                  <td className="px-4 py-3">
                    {item.activo ? (
                      <span className="rounded bg-emerald-100 px-2 py-0.5 text-[10px] font-bold text-emerald-800">
                        VIGENTE
                      </span>
                    ) : (
                      <span className="rounded bg-slate-200 px-2 py-0.5 text-[10px] font-bold text-slate-700">
                        INACTIVO
                      </span>
                    )}
                  </td>

                  <td className="px-4 py-3 text-right space-x-2">
                    <button
                      type="button"
                      onClick={() => abrirEdicion(item)}
                      className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-800 hover:bg-slate-50 cursor-pointer"
                    >
                      Editar
                    </button>
                    <button
                      type="button"
                      onClick={() => alternarVigencia(item)}
                      className={`rounded-lg px-3 py-1.5 text-xs font-semibold text-white cursor-pointer ${
                        item.activo
                          ? 'bg-slate-700 hover:bg-slate-800'
                          : 'bg-emerald-700 hover:bg-emerald-800'
                      }`}
                    >
                      {item.activo ? 'Desactivar' : 'Activar'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {/* Bitácora reciente de modificaciones */}
      {bitacoraCambios.length > 0 && (
        <section className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
          <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-500">
            Bitácora de Cambios en esta Sesión
          </h3>
          <div className="divide-y divide-slate-100 text-xs">
            {bitacoraCambios.map((log) => (
              <div key={log.id} className="flex flex-wrap justify-between gap-2 py-2">
                <div>
                  <strong className="text-slate-900">{log.accion}</strong> ·{' '}
                  <span className="text-slate-600">{log.detalle}</span>
                </div>
                <span className="font-mono text-slate-400">
                  {log.fecha} ({log.supervisor})
                </span>
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}