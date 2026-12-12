
import { Link } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';
import { useApiConsulta } from '../hooks/useApiConsulta';
import { Aviso, Panel } from '../components/OperacionUi';
import { dinero, fecha } from '../lib/formato';

export default function MiEstadoCuenta() {
  const usuario = useAuthStore(state => state.usuario);

  const consulta = useApiConsulta(
      usuario?.personaId
          ? `/estado-cuenta/${usuario.personaId}`
          : null
  );

  const cuenta = consulta.datos;

  if (consulta.cargando) {
    return <Aviso>Consultando estado de cuenta...</Aviso>;
  }

  if (consulta.error) {
    return <Aviso error>{consulta.error.message}</Aviso>;
  }

  if (!cuenta) {
    return <Aviso>No se pudo obtener el estado de cuenta.</Aviso>;
  }

  return (
      <div className="space-y-6">

        <Panel titulo="Estado de cuenta pendiente">

          <div className="flex flex-wrap items-center justify-between gap-4">

            <div>
              <h2 className="text-xl font-bold">
                {cuenta.nombre}
              </h2>
              <p className="text-sm text-slate-600">
                {cuenta.carnet} · {cuenta.calidad}
              </p>
            </div>

            <div className="text-right">

              <p className="text-sm text-slate-500">
                Saldo pendiente total
              </p>

              <strong className="text-2xl">
                {dinero(cuenta.totalDeuda)}
              </strong>

              <p className={
                cuenta.solvente
                    ? 'font-bold text-emerald-700'
                    : 'font-bold text-red-700'
              }>
                {cuenta.solvente
                    ? 'SOLVENTE'
                    : 'CON OBLIGACIONES PENDIENTES'}
              </p>

            </div>
          </div>

          <div className="mt-5 flex flex-wrap gap-3">

            <button
                type="button"
                onClick={consulta.refrescar}
                className="rounded-lg border px-4 py-2"
            >
              Actualizar
            </button>

            <Link
                to="/mis-comprobantes"
                className="rounded-lg bg-red-900 px-4 py-2 text-white"
            >
              Ver mis comprobantes
            </Link>

          </div>

        </Panel>

        <Panel titulo="Mis obligaciones pendientes">

          {cuenta.obligacionesPendientes.length === 0 ? (

              <Aviso>
                No tienes obligaciones pendientes registradas.
              </Aviso>

          ) : (

              <div className="overflow-x-auto">

                <table className="w-full text-left text-sm">

                  <thead>
                  <tr className="border-b text-slate-500">
                    <th className="p-3">Concepto</th>
                    <th className="p-3">Vencimiento</th>
                    <th className="p-3">Estado</th>
                    <th className="p-3 text-right">Monto</th>
                  </tr>
                  </thead>

                  <tbody>
                  {cuenta.obligacionesPendientes.map(item => (

                      <tr key={item.id} className="border-b">

                        <td className="p-3">{item.arancel}</td>

                        <td className="p-3">
                          {fecha(item.fechaVencimiento)}
                        </td>

                        <td className="p-3">{item.estado}</td>

                        <td className="p-3 text-right font-bold">
                          {dinero(item.monto)}
                        </td>

                      </tr>

                  ))}
                  </tbody>

                </table>

              </div>

          )}

        </Panel>

      </div>
  );
}
