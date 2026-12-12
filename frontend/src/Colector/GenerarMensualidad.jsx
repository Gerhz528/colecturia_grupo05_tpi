import { useState } from 'react';
import { solicitar } from '../apis/colecturia';

function fechaLocal() {
    const partes = new Intl.DateTimeFormat('en', {
        timeZone: 'America/El_Salvador',
        year: 'numeric',
        month: '2-digit',
        day: '2-digit'
    }).formatToParts(new Date());

    const obtener = tipo =>
        partes.find(p => p.type === tipo).value;

    return `${obtener('year')}-${obtener('month')}-${obtener('day')}`;
}

function formatearMonto(monto) {
    return new Intl.NumberFormat('es-SV', {
        style: 'currency',
        currency: 'USD'
    }).format(monto);
}

export default function GenerarMensualidad() {

    const [carnet, setCarnet] = useState('');
    const [periodo] = useState(
        () => fechaLocal().slice(0, 7)
    );

    const [vencimiento, setVencimiento] = useState(
        fechaLocal
    );

    const [cuota, setCuota] = useState(null);
    const [resultado, setResultado] = useState(null);

    const [consultando, setConsultando] = useState(false);
    const [generando, setGenerando] = useState(false);

    const [error, setError] = useState('');

    const ocupado = consultando || generando;

    function cambiarCarnet(valor) {
        setCarnet(valor.toUpperCase());
        setCuota(null);
        setResultado(null);
        setError('');
    }

    async function consultarCuota() {

        if (ocupado) return;

        setError('');
        setCuota(null);
        setResultado(null);

        const identificador = carnet.trim();

        if (!identificador) {
            setError('Ingresa el carnet del estudiante.');
            return;
        }

        setConsultando(true);

        try {

            const respuesta = await solicitar(
                `/mensualidades/cuota/${encodeURIComponent(identificador)}`
            );

            setCuota(respuesta);

        } catch (e) {

            setError(
                e.message ||
                'No fue posible consultar la mensualidad.'
            );

        } finally {

            setConsultando(false);
        }
    }

    async function generarMensualidad() {

        if (ocupado || !cuota || !cuota.requierePago || resultado) {
            return;
        }

        if (!vencimiento || vencimiento < fechaLocal()) {

            setError(
                'La fecha de vencimiento no es válida.'
            );

            return;
        }

        const confirmar = window.confirm(
            `¿Deseas generar la mensualidad de ${cuota.identificador} ` +
            `para el período ${periodo}? ` +
            `Cuota consultada: ${formatearMonto(cuota.cuotaMensual)}. ` +
            'El backend confirmará el monto vigente.'
        );

        if (!confirmar) return;

        setError('');
        setGenerando(true);

        try {

            const respuesta = await solicitar(
                '/mensualidades/generar',
                {
                    metodo: 'POST',
                    cuerpo: {
                        identificador: cuota.identificador,
                        periodo: periodo,
                        fechaVencimiento: vencimiento
                    }
                }
            );

            setResultado(respuesta);

        } catch (e) {

            setError(
                (e.message || 'No fue posible generar la mensualidad.') +
                ' Comprueba el estado de cuenta antes de reintentar.'
            );

        } finally {

            setGenerando(false);
        }
    }

    return (

        <section className="space-y-6">

            <div>
                <h1 className="text-2xl font-bold text-slate-800">
                    Generar mensualidad
                </h1>

                <p className="mt-1 text-sm text-slate-500">
                    Consulta la cuota asignada por Registro de Personas
                    y genera la obligación correspondiente.
                </p>
            </div>

            <div className="rounded-xl border bg-white p-6 shadow-sm">

                <h2 className="mb-4 text-lg font-semibold">
                    Datos del estudiante
                </h2>

                <label className="block text-sm font-medium">
                    Carnet institucional

                    <input
                        type="text"
                        value={carnet}
                        maxLength={20}
                        disabled={ocupado}
                        onChange={e =>
                            cambiarCarnet(e.target.value)
                        }
                        placeholder="Ejemplo: ST24001"
                        className="mt-2 w-full rounded-lg border p-3 uppercase"
                    />
                </label>

                <button
                    type="button"
                    disabled={ocupado || !carnet.trim()}
                    onClick={consultarCuota}
                    className="mt-4 rounded-lg bg-red-900 px-5 py-3
                               text-white hover:bg-red-800 disabled:opacity-50"
                >
                    {consultando
                        ? 'Consultando cuota...'
                        : 'Consultar mensualidad'}
                </button>

            </div>

            {error && (

                <div
                    role="alert"
                    className="rounded-lg border border-red-200
                               bg-red-50 p-4 text-red-800"
                >
                    {error}
                </div>
            )}

            {cuota && (

                <div className="space-y-5 rounded-xl border bg-white p-6 shadow-sm">

                    <h2 className="text-lg font-semibold">
                        Información de mensualidad
                    </h2>

                    <div className="rounded-lg bg-slate-100 p-5">

                        <p className="text-sm text-slate-500">
                            Carnet: {cuota.identificador}
                        </p>

                        <p className="mt-3 text-sm text-slate-500">
                            Cuota proporcionada por Registro de Personas
                        </p>

                        <p className="text-3xl font-bold text-slate-800">
                            {formatearMonto(cuota.cuotaMensual)}
                        </p>

                    </div>

                    {!cuota.requierePago ? (

                        <div className="rounded-lg bg-green-50 p-4 text-green-800">
                            El estudiante no tiene mensualidad que pagar.
                            No se generará ninguna obligación.
                        </div>

                    ) : (

                        <>

                            <div className="grid gap-4 md:grid-cols-2">

                                <label className="text-sm font-medium">
                                    Período

                                    <input
                                        type="month"
                                        value={periodo}
                                        readOnly
                                        className="mt-2 block w-full
                                                   rounded-lg border bg-slate-100 p-3"
                                    />
                                </label>

                                <label className="text-sm font-medium">
                                    Fecha de vencimiento

                                    <input
                                        type="date"
                                        value={vencimiento}
                                        min={fechaLocal()}
                                        disabled={ocupado || !!resultado}
                                        onChange={e =>
                                            setVencimiento(e.target.value)
                                        }
                                        className="mt-2 block w-full rounded-lg border p-3"
                                    />
                                </label>

                            </div>

                            <button
                                type="button"
                                onClick={generarMensualidad}
                                disabled={
                                    ocupado ||
                                    !!resultado ||
                                    !vencimiento ||
                                    vencimiento < fechaLocal()
                                }
                                className="rounded-lg bg-red-900 px-5 py-3
                                           text-white hover:bg-red-800
                                           disabled:opacity-50"
                            >
                                {generando
                                    ? 'Generando obligación...'
                                    : 'Generar mensualidad'}
                            </button>

                        </>
                    )}

                </div>
            )}

            {resultado && (

                <div
                    role="status"
                    className="space-y-2 rounded-xl border
                               border-green-200 bg-green-50 p-6 text-green-900"
                >

                    <h2 className="text-lg font-semibold">

                        {resultado.estado === 'SIN_CUOTA'
                            ? 'El estudiante no tiene cuota pendiente'
                            : resultado.creada
                                ? 'Mensualidad generada correctamente'
                                : 'La mensualidad ya estaba registrada'}

                    </h2>

                    <p>
                        Referencia: {resultado.referencia}
                    </p>

                    <p>
                        Monto definitivo:
                        {' '}{formatearMonto(resultado.monto)}
                    </p>

                    <p>
                        Estado: {resultado.estado}
                    </p>

                    {resultado.obligacionId && (

                        <p className="break-all text-xs">
                            ID: {resultado.obligacionId}
                        </p>
                    )}

                </div>
            )}

        </section>
    );
}