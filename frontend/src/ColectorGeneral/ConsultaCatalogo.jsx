import { useSearchParams } from 'react-router-dom';
import { useApiConsulta } from '../hooks/useApiConsulta';
import { Aviso, Panel, RequiereOperador } from '../components/OperacionUi';
import { dinero, fecha } from '../lib/formato';
import { useState } from 'react';
import { solicitar } from '../apis/colecturia';
import { useAuthStore } from '../store/authStore';

const clasesVigencia = {
  VIGENTE: 'bg-emerald-100 text-emerald-900',
  VENCIDA: 'bg-slate-100 text-slate-700',
  FUTURA: 'bg-blue-100 text-blue-900',
  INCONSISTENTE: 'bg-rose-100 text-rose-900',
};

function estadoArancel(activo) {
  if (activo === true) return 'Activo';
  if (activo === false) return 'Inactivo';
  return 'Sin estado definido';
}

function Paginacion({ datos, nombre, cargando, alCambiar }) {
  return (
    <div className="mt-5 flex flex-wrap items-center justify-between gap-3 text-sm">
      <button type="button" aria-label={`Página anterior de ${nombre}`}
        disabled={cargando || datos.pagina === 0}
        onClick={() => alCambiar(datos.pagina - 1)}
        className="rounded-lg border border-slate-300 px-3 py-2 disabled:opacity-30">
        Anterior
      </button>
      <span>{datos.totalElementos} {nombre} · Página {datos.pagina + 1} de {Math.max(1, datos.totalPaginas)}</span>
      <button type="button" aria-label={`Página siguiente de ${nombre}`}
        disabled={cargando || datos.pagina + 1 >= datos.totalPaginas}
        onClick={() => alCambiar(datos.pagina + 1)}
        className="rounded-lg border border-slate-300 px-3 py-2 disabled:opacity-30">
        Siguiente
      </button>
    </div>
  );
}

export default function ConsultaCatalogo() {

  /*AGREGADO, FUNCION*/

  const [cambiandoEstadoId, setCambiandoEstadoId] = useState(null);
  const [errorEstado, setErrorEstado] = useState('');

  async function cambiarEstadoArancel(arancel) {
    if (!puedeCrear || cambiandoEstadoId !== null) return;

    setCambiandoEstadoId(arancel.arancelId);
    setErrorEstado('');

    try {
      await solicitar(`/catalogo/aranceles/${arancel.arancelId}/estado`, {
        metodo: 'PATCH',
        cuerpo: { activo: !arancel.activo },
      });

      aranceles.refrescar();
      tarifas.refrescar();
    } catch (error) {
      setErrorEstado(error.message);
    } finally {
      setCambiandoEstadoId(null);
    }
  }


  const [parametros, cambiarParametros] = useSearchParams();
  const busqueda = parametros.get('busqueda') || '';
  const estado = parametros.get('estado') || 'TODOS';
  const pagina = Math.max(0, Number.parseInt(parametros.get('pagina'), 10) || 0);
  const arancelId = parametros.get('arancel');
  const fechaElegida = parametros.get('fecha') || '';
  const paginaTarifas = Math.max(0, Number.parseInt(parametros.get('paginaTarifas'), 10) || 0);

  const filtros = new URLSearchParams({ busqueda, estado, pagina: String(pagina), tamanio: '20' });
  const filtrosTarifas = new URLSearchParams({ pagina: String(paginaTarifas), tamanio: '20' });
  if (fechaElegida) filtrosTarifas.set('fecha', fechaElegida);
  const aranceles = useApiConsulta(`/catalogo/aranceles?${filtros}`);
  const tarifas = useApiConsulta(arancelId
    ? `/catalogo/aranceles/${encodeURIComponent(arancelId)}/tarifas?${filtrosTarifas}` : null);

  /*
  * AGREGADO NUEVO PARA LA FUNCION DE CREAR ARANCEL
  *
  * */
  const puedeCrear = useAuthStore(
      (state) => state.usuario?.roles?.includes('COLECTOR_GENERAL') === true
  );
  const [guardando, setGuardando] = useState(false);
  const [mensajeAlta, setMensajeAlta] = useState('');
  const [errorAlta, setErrorAlta] = useState('');

  async function crearArancel(e) {
    e.preventDefault();
    if (guardando) return;

    const formulario = e.currentTarget;
    const datos = new FormData(formulario);
    const nombre = datos.get('nombre').trim();
    const descripcion = datos.get('descripcion').trim();

    setMensajeAlta('');
    setErrorAlta('');

    if (!nombre) {
      setErrorAlta('Escribe el nombre del arancel.');
      return;
    }

    setGuardando(true);
    try {
      const creado = await solicitar('/catalogo/aranceles', {
        metodo: 'POST',
        cuerpo: { nombre, descripcion },
      });

      formulario.reset();
      setMensajeAlta(`Se creó el arancel «${creado.nombre}».`);

      // Muestra el nuevo arancel aunque antes hubiera otro filtro activo.
      cambiarParametros({ busqueda: creado.nombre, estado: 'ACTIVOS' });
      aranceles.refrescar();
    } catch (error) {
      setErrorAlta(error.message);
    } finally {
      setGuardando(false);
    }
  }


  function buscar(e) {
    e.preventDefault();
    const formulario = new FormData(e.currentTarget);
    const nuevos = new URLSearchParams({
      busqueda: formulario.get('busqueda').trim(), estado: formulario.get('estado'),
    });
    if (fechaElegida) nuevos.set('fecha', fechaElegida);
    cambiarParametros(nuevos);
    aranceles.refrescar();
  }

  function seleccionar(id) {
    if (arancelId === id) { tarifas.refrescar(); return; }
    const nuevos = new URLSearchParams(parametros);
    nuevos.set('arancel', id);
    nuevos.delete('paginaTarifas');
    cambiarParametros(nuevos);
  }

  function cambiarPagina(campo, valor) {
    const nuevos = new URLSearchParams(parametros);
    nuevos.set(campo, String(valor));
    cambiarParametros(nuevos);
  }

  function consultarFecha(e) {
    e.preventDefault();
    const valor = new FormData(e.currentTarget).get('fecha');
    const nuevos = new URLSearchParams(parametros);
    if (valor) nuevos.set('fecha', valor); else nuevos.delete('fecha');
    nuevos.delete('paginaTarifas');
    cambiarParametros(nuevos);
    tarifas.refrescar();
  }

  return (
    <RequiereOperador>
      <Panel titulo="Catálogo de aranceles y tarifas">
        {puedeCrear && (
            <form onSubmit={crearArancel} className="mb-6 space-y-3 border-b pb-5">
              <h3 className="font-semibold">Crear arancel</h3>

              <label className="block text-sm">
                Nombre del nuevo arancel
                <input
                    name="nombre"
                    required
                    maxLength={100}
                    className="mt-1 block w-full rounded-lg border p-2"
                />
              </label>

              <label className="block text-sm">
                Descripción (opcional)
                <textarea
                    name="descripcion"
                    rows={2}
                    className="mt-1 block w-full rounded-lg border p-2"
                />
              </label>

              <button
                  type="submit"
                  disabled={guardando}
                  className="rounded-lg bg-red-900 px-4 py-2 text-white disabled:opacity-50"
              >
                {guardando ? 'Guardando…' : 'Crear arancel'}
              </button>

              {errorAlta && <p role="alert" className="text-red-700">{errorAlta}</p>}
              {mensajeAlta && <p role="status">{mensajeAlta}</p>}
            </form>
        )}



        <form onSubmit={buscar} className="flex flex-wrap items-end gap-3">
          <label className="min-w-48 flex-1 text-sm">Nombre del arancel
            <input key={busqueda} name="busqueda" maxLength={100} defaultValue={busqueda}
              placeholder="Buscar por nombre" className="mt-1 block w-full rounded-lg border border-slate-300 p-3" />
          </label>
          <label className="text-sm">Estado
            <select key={estado} name="estado" defaultValue={estado}
              className="mt-1 block rounded-lg border border-slate-300 p-3">
              <option value="TODOS">Todos</option>
              <option value="ACTIVOS">Activos</option>
              <option value="INACTIVOS">Inactivos</option>
            </select>
          </label>
          <button className="rounded-lg bg-red-900 px-5 py-3 font-semibold text-white">Buscar aranceles</button>
          <button type="button" onClick={() => { aranceles.refrescar(); tarifas.refrescar(); }}
            className="px-3 py-3 text-sm underline">Actualizar</button>
        </form>
        {aranceles.cargando && <Aviso>Consultando aranceles…</Aviso>}
        <Aviso error>{aranceles.error?.message}</Aviso>
        {errorEstado && <Aviso error>{errorEstado}</Aviso>}
        {aranceles.datos && (
          <>
            {!aranceles.datos.items.length ? <Aviso>No hay aranceles que coincidan con la consulta.</Aviso> : (
              <div className="mt-5 overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead><tr className="border-b text-xs uppercase text-slate-500">
                    <th className="p-3">Concepto</th><th className="p-3">Descripción</th>
                    <th className="p-3">Estado</th><th className="p-3">Tarifas</th>
                  </tr></thead>
                  <tbody>{aranceles.datos.items.map((arancel) => (
                    <tr key={arancel.arancelId} className={`border-b border-slate-100 ${arancelId === arancel.arancelId ? 'bg-red-50' : ''}`}>
                      <td className="p-3 font-semibold">{arancel.nombre}</td>
                      <td className="max-w-sm whitespace-pre-wrap p-3 text-slate-600">{arancel.descripcion || 'Sin descripción'}</td>

                      <td className="p-3">
                        <span>{estadoArancel(arancel.activo)}</span>

                        {puedeCrear && (
                            <button
                                type="button"
                                disabled={cambiandoEstadoId !== null}
                                onClick={() => cambiarEstadoArancel(arancel)}
                                className="ml-3 rounded border border-slate-300 px-2 py-1 text-sm disabled:opacity-50"
                            >
                              {cambiandoEstadoId === arancel.arancelId
                                  ? 'Guardando…'
                                  : (arancel.activo ? 'Desactivar' : 'Activar')}
                            </button>
                        )}
                      </td>





                      <td className="p-3"><button type="button" onClick={() => seleccionar(arancel.arancelId)}
                        aria-label={`Ver tarifas de ${arancel.nombre}`}
                        className="whitespace-nowrap rounded-lg border border-red-200 px-3 py-2 font-semibold text-red-900 hover:bg-red-50">Ver tarifas</button></td>
                    </tr>
                  ))}</tbody>
                </table>
              </div>
            )}
            <Paginacion datos={aranceles.datos} nombre="aranceles" cargando={aranceles.cargando}
              alCambiar={(valor) => cambiarPagina('pagina', valor)} />
          </>
        )}
      </Panel>

      {arancelId && (
        <Panel titulo="Tarifas del arancel">
          {tarifas.cargando && <Aviso>Consultando tarifas…</Aviso>}
          <Aviso error>{tarifas.error?.message}</Aviso>
          {tarifas.datos && (
            <>
              <p className="font-bold">{tarifas.datos.arancel.nombre}</p>
              <p className="mb-4 text-sm text-slate-600">Arancel: {estadoArancel(tarifas.datos.arancel.activo)}</p>
              <form onSubmit={consultarFecha} className="flex flex-wrap items-end gap-3">
                <label className="text-sm">Fecha para evaluar la vigencia
                  <input key={`${arancelId}|${tarifas.datos.fechaConsulta}`} name="fecha" type="date"
                    defaultValue={fechaElegida || tarifas.datos.fechaConsulta}
                    className="mt-1 block rounded-lg border border-slate-300 p-3" />
                </label>
                <button className="rounded-lg border border-slate-300 px-4 py-3 text-sm font-semibold">Consultar vigencia</button>
              </form>
              <p className="my-4 text-sm text-slate-600">Vigencia por fecha evaluada al {fecha(tarifas.datos.fechaConsulta)}.</p>
              {!tarifas.datos.items.length ? <Aviso>Este arancel no tiene tarifas registradas.</Aviso> : (
                <div className="overflow-x-auto"><table className="w-full text-left text-sm">
                  <thead><tr className="border-b text-xs uppercase text-slate-500">
                    <th className="p-3">Calidad institucional</th><th className="p-3">Monto</th>
                    <th className="p-3">Vigente desde</th><th className="p-3">Vigente hasta</th><th className="p-3">Vigencia por fecha</th>
                  </tr></thead>
                  <tbody>{tarifas.datos.items.map((tarifa) => (
                    <tr key={tarifa.tarifaId} className="border-b border-slate-100">
                      <td className="p-3">{tarifa.calidad || 'Sin calidad asignada'}</td>
                      <td className="p-3 font-semibold">{dinero(tarifa.monto)}</td>
                      <td className="p-3">{fecha(tarifa.vigenteDesde)}</td>
                      <td className="p-3">{tarifa.vigenteHasta ? fecha(tarifa.vigenteHasta) : 'Sin fecha final'}</td>
                      <td className="p-3"><span className={`rounded px-2 py-1 text-xs font-semibold ${clasesVigencia[tarifa.vigencia] || clasesVigencia.INCONSISTENTE}`}>{tarifa.vigencia}</span></td>
                    </tr>
                  ))}</tbody>
                </table></div>
              )}
              <Paginacion datos={tarifas.datos} nombre="tarifas" cargando={tarifas.cargando}
                alCambiar={(valor) => cambiarPagina('paginaTarifas', valor)} />
            </>
          )}
        </Panel>
      )}
    </RequiereOperador>
  );
}
