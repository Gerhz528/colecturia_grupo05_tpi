import { Link } from 'react-router-dom';
import { Panel, RequiereOperador } from './components/OperacionUi';
import TurnoCajaPanel from './components/TurnoCajaPanel';

export default function Inicio() {
  return <><Panel titulo="Operaciones de Colecturía"><p className="text-sm text-slate-600">Selecciona un operador y una caja. Las consultas, cobros y comprobantes utilizan la API y la base PostgreSQL configurada en el backend.</p>
    <div className="mt-5 grid gap-3 sm:grid-cols-3">{[['/colector/consultar', 'Consultar una cuenta'], ['/caja/cobro', 'Registrar un cobro'], ['/caja/comprobantes', 'Consultar comprobantes']].map(([ruta, nombre]) => <Link key={ruta} to={ruta} className="rounded-lg border border-slate-200 p-4 font-semibold text-red-900 hover:bg-red-50">{nombre} →</Link>)}</div></Panel>
    <RequiereOperador><TurnoCajaPanel /></RequiereOperador></>;
}
