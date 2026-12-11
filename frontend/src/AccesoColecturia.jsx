import { useEffect, useState } from 'react'

const menusPorRol = {
    COLECTOR: [
        'Caja',
        'Registrar cobros',
        'Comprobantes',
        'Turnos de caja'
    ],

    COLECTOR_GENERAL: [
        'Aranceles',
        'Tarifas',
        'Reportes',
        'Anulaciones'
    ],

    ESTUDIANTE: [
        'Mis matrículas',
        'Mis cuotas',
        'Mis multas',
        'Mis pagos y comprobantes',
        'Consultar solvencia'
    ],

    DOCENTE: [
        'Mis multas',
        'Renovación',
        'Historial de pagos'
    ]
}

export default function AccesoColecturia() {

    const [sesion, setSesion] = useState(null)
    const [cargando, setCargando] = useState(true)
    const [cerrando, setCerrando] = useState(false)
    const [error, setError] = useState(null)

    // CONSULTAR LA SESION AL CARGAR REACT

    useEffect(() => {

        const controlador = new AbortController()

        async function consultarSesion() {

            try {

                const respuesta = await fetch(
                    '/api/v1/sesion/me',
                    {
                        method: 'GET',
                        credentials: 'same-origin',
                        cache: 'no-store',
                        signal: controlador.signal
                    }
                )

                if (respuesta.status === 401) {
                    setSesion(null)
                    return
                }

                if (respuesta.status === 403) {
                    throw new Error(
                        'Tu cuenta no tiene autorización para acceder a Colecturía.'
                    )
                }

                if (!respuesta.ok) {
                    throw new Error(
                        `No se pudo consultar la sesión (HTTP ${respuesta.status}).`
                    )
                }

                const perfil = await respuesta.json()

                if (!Array.isArray(perfil.roles)) {
                    throw new Error(
                        'La respuesta no contiene roles válidos.'
                    )
                }

                if (!controlador.signal.aborted) {
                    setSesion(perfil)
                }

            } catch (error) {

                if (!controlador.signal.aborted) {
                    setError(error.message)
                }

            } finally {

                if (!controlador.signal.aborted) {
                    setCargando(false)
                }
            }
        }

        consultarSesion()

        return () => controlador.abort()

    }, [])

    // INICIAR SESION CON CAMPUS

    function iniciarSesion() {

        window.location.assign(
            '/oauth2/authorization/campus'
        )
    }

    // CERRAR SESION CON PROTECCION CSRF

    async function cerrarSesion() {

        if (cerrando) return

        setCerrando(true)
        setError(null)

        try {

            const respuestaCsrf = await fetch(
                '/api/v1/sesion/csrf',
                {
                    method: 'GET',
                    credentials: 'same-origin',
                    cache: 'no-store'
                }
            )

            if (respuestaCsrf.status === 401) {
                setSesion(null)
                return
            }

            if (!respuestaCsrf.ok) {
                throw new Error(
                    `No se pudo obtener el token CSRF (HTTP ${respuestaCsrf.status}).`
                )
            }

            const csrf = await respuestaCsrf.json()

            if (!csrf.headerName || !csrf.token) {
                throw new Error(
                    'El token CSRF recibido no es válido.'
                )
            }

            const respuesta = await fetch(
                '/api/v1/sesion/logout',
                {
                    method: 'POST',
                    credentials: 'same-origin',
                    cache: 'no-store',
                    headers: {
                        [csrf.headerName]: csrf.token
                    }
                }
            )

            if (respuesta.status !== 204) {
                throw new Error(
                    `No se pudo cerrar la sesión (HTTP ${respuesta.status}).`
                )
            }

            setSesion(null)

        } catch (error) {

            setError(error.message)

        } finally {

            setCerrando(false)
        }
    }

    // ESTADO DE CARGA

    if (cargando) {

        return (
            <p role="status">
                Comprobando sesión...
            </p>
        )
    }

    // USUARIO SIN SESION

    if (!sesion) {

        return (
            <section>

                <h2>Acceso a Colecturía</h2>

                <p>
                    Inicia sesión utilizando tu cuenta
                    institucional.
                </p>

                <button
                    type="button"
                    onClick={iniciarSesion}
                >
                    Iniciar sesión con Campus
                </button>

                {error && (
                    <p role="alert">{error}</p>
                )}

            </section>
        )
    }

    // OBTENER MENU SEGUN LOS ROLES

    const opciones = [
        ...new Set(
            sesion.roles.flatMap(
                rol => menusPorRol[rol] || []
            )
        )
    ]

    // USUARIO AUTENTICADO

    return (

        <section>

            <p>
                Sesión iniciada como{' '}
                <strong>{sesion.usuario}</strong>
            </p>

            <p>
                Roles: {sesion.roles.join(', ')}
            </p>

            <hr />

            <h2>Menú de Colecturía</h2>

            {opciones.length > 0 ? (

                <ul>

                    {opciones.map(opcion => (

                        <li key={opcion}>
                            {opcion}
                        </li>

                    ))}

                </ul>

            ) : (

                <p>
                    No tienes opciones disponibles.
                </p>

            )}

            <hr />

            <button
                type="button"
                onClick={cerrarSesion}
                disabled={cerrando}
            >
                {cerrando
                    ? 'Cerrando sesión...'
                    : 'Cerrar sesión'}
            </button>

            {error && (
                <p role="alert">{error}</p>
            )}

        </section>
    )
}