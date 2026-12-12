
import { Link } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';
import { useApiConsulta } from '../hooks/useApiConsulta';
import { Aviso, Panel } from '../components/OperacionUi';
import { dinero, fecha } from '../lib/formato';

export default function InicioMiembro() {

  const usuario = useAuthStore(state => state.usuario);

  const cuenta = useApiConsulta(
      usuario?.personaId
          ? `/estado-cuenta/${usuario.personaId}`
          : null
  );

  const pagos = useApiConsulta(
      '/cobros?pagina=0&tamanio=1'
  );

  const datos = cuenta.datos;
  const ultimo = pagos.datos?.items?.[0];

  return (

      <div className="space-y-6">

        <section className="rounded-xl bg-gradient-to-r from-red-950 to-red-800 p-6 text-white">

          <p className="text-sm text-red-200">
            PORTAL UNIVERSITARIO
          </p>

          <h1 className="mt-2 text-2xl font-bold">
            Bienvenido/a, {usuario?.nombre}
          </h1>

          <p className="mt-2 text-sm">
            {usuario?.roles?.join(' · ')}
          </p>

        </section>

        {cuenta.cargando && (
            <Aviso>Consultando estado de cuenta...</Aviso>
        )}

        <Aviso error>{cuenta.error?.message}</Aviso>

        {datos && (

            <section className="grid gap-4 sm:grid-cols-3">

              <Panel titulo="Saldo pendiente">
                <p className="text-2xl font-bold">
                  {dinero(datos.totalDeuda)}
                </p>
              </Panel>

              <Panel titulo="Obligaciones pendientes">
                <p className="text-2xl font-bold">
                  {datos.obligacionesPendientes.length}
                </p>
              </Panel>

              <Panel titulo="Estado de solvencia">
                <p className={
                  datos.solvente
                      ? 'font-bold text-emerald-700'
                      : 'font-bold text-red-700'
                }>
                  {datos.solvente ? 'SOLVENTE' : 'CON ADEUDO'}
                </p>
              </Panel>

            </section>

        )}

        <section className="grid gap-3 sm:grid-cols-3">

          {[
            ['/mi-cuenta', 'Estado de cuentas pendientes'],
            ['/mis-comprobantes', 'Mis comprobantes'],
            ['/verificar-qr/consulta', 'Verificar QR']
          ].map(([ruta, nombre]) => (

              <Link
                  key={ruta}
                  to={ruta}
                  className="rounded-xl border bg-white p-5 font-semibold text-red-900 hover:bg-red-50"
              >
                {nombre} →
              </Link>

          ))}

        </section>

        <Panel titulo="Último pago registrado">

          {pagos.cargando && (
              <Aviso>Consultando pagos...</Aviso>
          )}

          <Aviso error>{pagos.error?.message}</Aviso>

          {pagos.datos && (

              ultimo ? (

                  <div className="space-y-2">

                    <p className="font-bold">
                      {dinero(ultimo.total)}
                    </p>

                    <p>{fecha(ultimo.fechaCobro)}</p>

                    <p>{ultimo.estado}</p>

                  </div>

              ) : (

                  <Aviso>No tienes pagos registrados.</Aviso>

              )

          )}

        </Panel>

      </div>

  );
}
