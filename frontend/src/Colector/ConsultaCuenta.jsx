import { Link, useSearchParams } from 'react-router-dom';
import { useApiConsulta } from '../hooks/useApiConsulta';
import { Aviso, Panel, RequiereOperador, TablaComprobantes } from '../components/OperacionUi';
import { dinero, fecha } from '../lib/formato';

export default function ConsultaCuenta() {
  const [parametros, cambiarParametros] = useSearchParams();
  const codigo = (parametros.get('codigo') || '').trim();
  const consulta = useApiConsulta(codigo ? `/estado-cuenta?carnet=${encodeURIComponent(codigo)}` : null);
  const cuenta = consulta.datos;
  const pagos = useApiConsulta(cuenta ? `/cobros?carnet=${encodeURIComponent(cuenta.carnet)}&tamanio=5` : null);
  function buscar(e) {
    e.preventDefault(); const valor = new FormData(e.currentTarget).get('carnet').trim();
    if (valor === codigo) { consulta.refrescar(); pagos.refrescar(); } else cambiarParametros({ codigo: valor });
  }
  return <RequiereOperador><Panel titulo="Consulta de estado de cuenta del titular">
    <form onSubmit={buscar} className="flex flex-wrap gap-3"><label className="flex-1 text-sm">Carné o código institucional<input key={codigo} name="carnet" required maxLength={20} defaultValue={codigo} placeholder="Código existente en PostgreSQL" className="mt-1 block w-full rounded-lg border border-slate-300 p-3" /></label>
      <button className="self-end rounded-lg bg-red-900 px-5 py-3 font-semibold text-white">Buscar titular</button></form>
    {consulta.cargando && <Aviso>Consultando la cuenta…</Aviso>}<Aviso error>{consulta.error?.message}</Aviso>
  </Panel>{cuenta && <><Panel titulo={cuenta.nombre}><div className="flex flex-wrap items-center justify-between gap-4"><div><p>{cuenta.carnet} · {cuenta.calidad}</p><p className="text-sm">{cuenta.activo === true ? 'Titular activo' : 'Titular inactivo'}</p></div><div className="text-right"><p className="text-sm">Deuda pendiente</p><strong className="text-2xl">{dinero(cuenta.totalDeuda)}</strong><p className="text-sm">{cuenta.solvente ? 'SOLVENTE' : 'Con obligaciones pendientes'}</p></div></div>
    {!!cuenta.obligacionesPendientes.length && cuenta.activo === true && <Link className="mt-4 inline-block rounded-lg bg-emerald-700 px-4 py-2 font-semibold text-white" to={`/caja/cobro?codigo=${encodeURIComponent(cuenta.carnet)}`}>Ir a cobrar →</Link>}</Panel>
    <Panel titulo="Obligaciones pendientes">{cuenta.obligacionesPendientes.length ? <div className="overflow-x-auto"><table className="w-full text-left text-sm"><thead><tr className="border-b text-slate-500"><th className="p-2">Concepto</th><th className="p-2">Vencimiento</th><th className="p-2">Estado</th><th className="p-2 text-right">Monto</th></tr></thead><tbody>{cuenta.obligacionesPendientes.map((o) => <tr key={o.id} className="border-b border-slate-100"><td className="p-2">{o.arancel}</td><td className="p-2">{fecha(o.fechaVencimiento)}</td><td className="p-2">{o.estado}</td><td className="p-2 text-right font-semibold">{dinero(o.monto)}</td></tr>)}</tbody></table></div> : <Aviso>La persona no tiene obligaciones pendientes.</Aviso>}</Panel>
    <Panel titulo="Últimos pagos registrados">{pagos.cargando && <Aviso>Consultando comprobantes…</Aviso>}<Aviso error>{pagos.error?.message}</Aviso>{pagos.datos && <TablaComprobantes items={pagos.datos.items} />}</Panel></>}</RequiereOperador>;
}
