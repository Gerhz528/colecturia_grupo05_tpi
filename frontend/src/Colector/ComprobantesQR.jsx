import { Link, useSearchParams } from 'react-router-dom';
import { useApiConsulta } from '../hooks/useApiConsulta';
import { Aviso, Panel, RequiereOperador, Comprobante, TablaComprobantes } from '../components/OperacionUi';

export default function ComprobantesQR() {
  const [parametros, cambiarParametros] = useSearchParams();
  const id = parametros.get('id'); const carnet = parametros.get('carnet') || '';
  const pagina = Math.max(0, Number.parseInt(parametros.get('pagina'), 10) || 0);
  const consulta = useApiConsulta(id ? `/cobros/${encodeURIComponent(id)}` : `/cobros?pagina=${pagina}&tamanio=20${carnet ? `&carnet=${encodeURIComponent(carnet)}` : ''}`);
  function buscar(e) {
    e.preventDefault(); const valor = new FormData(e.currentTarget).get('busqueda').trim();
    if (/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(valor)) cambiarParametros({ id: valor });
    else cambiarParametros(valor ? { carnet: valor } : {});
    consulta.refrescar();
  }
  function ir(p) { const nuevos = new URLSearchParams(parametros); nuevos.set('pagina', String(p)); cambiarParametros(nuevos); }
  return <RequiereOperador><Panel titulo="Consulta de comprobantes"><form onSubmit={buscar} className="flex flex-wrap items-end gap-3">
    <label className="flex-1 text-sm">Carné o UUID del cobro<input key={id || carnet} name="busqueda" defaultValue={id || carnet} className="mt-1 block w-full rounded-lg border border-slate-300 p-3" placeholder="Vacío para ver los últimos comprobantes" /></label><button className="rounded-lg bg-red-900 px-5 py-3 font-semibold text-white">Buscar comprobantes</button>
    <button type="button" onClick={consulta.refrescar} className="px-3 py-3 text-sm underline">Actualizar</button></form>
    {consulta.cargando && <Aviso>Consultando comprobantes…</Aviso>}<Aviso error>{consulta.error?.message}</Aviso></Panel>
    {id && consulta.datos && <><Comprobante datos={consulta.datos} /><Link className="inline-block text-red-900 underline" to="/caja/comprobantes">Ver historial de comprobantes</Link></>}
    {!id && consulta.datos && <Panel titulo="Pagos guardados en PostgreSQL"><TablaComprobantes items={consulta.datos.items} /><div className="mt-5 flex items-center justify-between gap-3 text-sm"><button disabled={pagina === 0} onClick={() => ir(pagina - 1)} className="rounded border px-3 py-2 disabled:opacity-30">Anterior</button>
      <span>{consulta.datos.totalElementos} comprobantes · Página {pagina + 1} de {Math.max(1, consulta.datos.totalPaginas)}</span><button disabled={pagina + 1 >= consulta.datos.totalPaginas} onClick={() => ir(pagina + 1)} className="rounded border px-3 py-2 disabled:opacity-30">Siguiente</button></div></Panel>}
  </RequiereOperador>;
}
