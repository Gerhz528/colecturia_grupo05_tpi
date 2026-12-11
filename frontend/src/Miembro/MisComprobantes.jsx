
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { QRCodeSVG } from 'qrcode.react';

import { useApiConsulta } from '../hooks/useApiConsulta';
import { useAuthStore } from '../store/authStore';

import {
  Aviso,
  Panel,
  DescargarPdf
} from '../components/OperacionUi';

import { dinero, fecha } from '../lib/formato';

export default function MisComprobantes() {

  const usuario = useAuthStore(state => state.usuario);

  const [pagina, setPagina] = useState(0);
  const [filtro, setFiltro] = useState('');
  const [estado, setEstado] = useState('TODOS');
  const [seleccionado, setSeleccionado] = useState(null);

  const consulta = useApiConsulta(
      `/cobros?pagina=${pagina}&tamanio=20`
  );

  const comprobantes = consulta.datos?.items || [];

  const filtrados = comprobantes.filter(recibo => {

    const texto = filtro.trim().toLowerCase();

    const coincideEstado =
        estado === 'TODOS' || recibo.estado === estado;

    const contenido = [
      recibo.cobroId,
      recibo.codigoQr,
      ...(recibo.detalles || []).map(d => d.arancel)
    ].join(' ').toLowerCase();

    return coincideEstado && contenido.includes(texto);
  });

  const activo = comprobantes.find(
      recibo => recibo.cobroId === seleccionado
  );

  function cambiarPagina(nuevaPagina) {
    setSeleccionado(null);
    setPagina(nuevaPagina);
  }

  return (

      <div className="space-y-6">

        <Panel titulo="Mis comprobantes y códigos QR">

          <p className="text-sm text-slate-600">
            Titular: <strong>{usuario?.nombre}</strong>
          </p>

          <div className="mt-4 flex flex-wrap gap-3">

            <input
                value={filtro}
                onChange={e => setFiltro(e.target.value)}
                placeholder="Buscar comprobante o concepto"
                className="flex-1 rounded-lg border p-3"
            />

            <select
                value={estado}
                onChange={e => setEstado(e.target.value)}
                className="rounded-lg border p-3"
            >
              <option value="TODOS">Todos los estados</option>
              <option value="VALIDO">Válidos</option>
              <option value="ANULADO">Anulados</option>
            </select>

          </div>

          <p className="mt-2 text-xs text-slate-500">
            Los filtros se aplican a la página actual.
          </p>

        </Panel>

        {consulta.cargando && (
            <Aviso>Consultando comprobantes...</Aviso>
        )}

        <Aviso error>{consulta.error?.message}</Aviso>

        {activo && (

            <Panel titulo="Detalle del comprobante">

              <div className="flex flex-wrap justify-between gap-5">

                <div className="space-y-2">

                  <p className="font-bold">
                    {activo.nombrePersona}
                  </p>

                  <p>{activo.carnet}</p>

                  <p>{fecha(activo.fechaCobro)}</p>

                  <p>{activo.medioPago} · {activo.estado}</p>

                  <p className="text-xs break-all">
                    {activo.cobroId}
                  </p>

                </div>

                {activo.codigoQr && (

                    <QRCodeSVG
                        value={`${window.location.origin}/verificar-qr/${activo.codigoQr}`}
                        size={120}
                        level="M"
                    />

                )}

              </div>

              <div className="my-5 divide-y">

                {(activo.detalles || []).map((d, i) => (

                    <div key={i} className="flex justify-between p-3">

                      <span>{d.arancel}</span>
                      <strong>{dinero(d.monto)}</strong>

                    </div>

                ))}

              </div>

              <p className="text-right text-xl font-bold">
                Total: {dinero(activo.total)}
              </p>

              <div className="mt-5 flex flex-wrap gap-3">

                <DescargarPdf
                    id={activo.cobroId}
                    anulado={activo.estado === 'ANULADO'}
                />

                {activo.codigoQr && (
                    <Link
                        to={`/verificar-qr/${activo.codigoQr}`}
                        className="rounded-lg border px-3 py-2"
                    >
                      Verificar QR
                    </Link>
                )}

                <button
                    type="button"
                    onClick={() => setSeleccionado(null)}
                    className="rounded-lg border px-3 py-2"
                >
                  Cerrar
                </button>

              </div>

            </Panel>

        )}

        {consulta.datos && (

            <Panel titulo="Historial personal de pagos">

              {filtrados.length === 0 && (
                  <Aviso>No se encontraron comprobantes.</Aviso>
              )}

              {filtrados.map(recibo => (

                  <div
                      key={recibo.cobroId}
                      className="flex flex-wrap items-center justify-between gap-3 border-b p-4"
                  >

                    <div>

                      <p className="font-bold">
                        Recibo #{recibo.cobroId.slice(0, 8)}
                      </p>

                      <p className="text-sm text-slate-500">
                        {fecha(recibo.fechaCobro)}
                      </p>

                      <p className="text-sm">
                        {recibo.estado}
                      </p>

                    </div>

                    <strong>{dinero(recibo.total)}</strong>

                    <button
                        type="button"
                        onClick={() => setSeleccionado(recibo.cobroId)}
                        className="rounded-lg bg-red-900 px-4 py-2 text-white"
                    >
                      Ver comprobante
                    </button>

                  </div>

              ))}

              <div className="mt-5 flex items-center justify-between gap-3">

                <button
                    disabled={pagina === 0}
                    onClick={() => cambiarPagina(pagina - 1)}
                    className="rounded border px-3 py-2 disabled:opacity-30"
                >
                  Anterior
                </button>

                <span className="text-sm">
              Página {pagina + 1} de{' '}
                  {Math.max(1, consulta.datos.totalPaginas)}
            </span>

                <button
                    disabled={pagina + 1 >= consulta.datos.totalPaginas}
                    onClick={() => cambiarPagina(pagina + 1)}
                    className="rounded border px-3 py-2 disabled:opacity-30"
                >
                  Siguiente
                </button>

              </div>

            </Panel>

        )}

      </div>

  );
}
