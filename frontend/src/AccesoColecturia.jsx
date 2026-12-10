import { AuthProvider, useAuth } from 'react-oidc-context'
import { InMemoryWebStorage, WebStorageStateStore } from 'oidc-client-ts'
import { useEffect, useState } from 'react'

const authority = import.meta.env.VITE_OIDC_AUTHORITY
const clientId = import.meta.env.VITE_OIDC_CLIENT_ID
const userStore = new WebStorageStateStore({ store: new InMemoryWebStorage() })

function BotonDeAcceso() {
    const auth = useAuth()
    const token = auth.isAuthenticated ? auth.user?.access_token : null
    const [consulta, setConsulta] = useState(null)

    useEffect(() => {
        if (!token) return

        const controlador = new AbortController()

        async function cargarPerfil() {
            try {
                const respuesta = await fetch('/api/v1/sesion/me', {
                    headers: { Authorization: `Bearer ${token}` },
                    signal: controlador.signal,
                    cache: 'no-store',
                })

                if (!respuesta.ok) {
                    throw new Error(`No se pudo cargar el perfil (HTTP ${respuesta.status}).`)
                }

                const perfil = await respuesta.json()

                if (!Array.isArray(perfil.roles)) {
                    throw new Error('El perfil recibido no contiene la lista de roles.')
                }

                if (!controlador.signal.aborted) {
                    setConsulta({ token, perfil })
                }
            } catch (error) {
                if (!controlador.signal.aborted) {
                    setConsulta({ token, error: error.message })
                }
            }
        }

        cargarPerfil()
        return () => controlador.abort()
    }, [token])

    if (auth.isLoading) {
        return <p role="status">Comprobando sesión…</p>
    }

    if (auth.error) {
        return <p role="alert">Error al iniciar sesión: {auth.error.message}</p>
    }

    if (!token) {
        return (
            <button type="button" onClick={() => auth.signinRedirect()}>
                Iniciar sesión
            </button>
        )
    }

    if (consulta?.token !== token) {
        return <p role="status">Cargando tu menú…</p>
    }

    if (consulta.error) {
        return <p role="alert">{consulta.error}</p>
    }

    const { usuario, roles } = consulta.perfil
    const nombre = auth.user.profile.name || usuario
    const mostrarCaja = roles.includes('COLECTOR')
    const mostrarMisPagos = roles.includes('MIEMBRO')

    return (
        <section>
            <p>Sesión iniciada como <strong>{nombre}</strong></p>
            <h2>Menú de Colecturía</h2>

            {mostrarCaja || mostrarMisPagos ? (
                <ul>
                    {mostrarCaja && <li>Caja</li>}
                    {mostrarMisPagos && <li>Mis pagos y comprobantes</li>}
                </ul>
            ) : (
                <p>Tu cuenta aún no tiene opciones de menú disponibles.</p>
            )}
        </section>
    )
}

//-------------------------------------------------------------------
function BotonCerrarSesion() {
    const auth = useAuth()

    const [cerrando, setCerrando] = useState(false)
    const [error, setError] = useState(null)
    const [revocacion, setRevocacion] = useState(null)

    async function cerrarSesion() {
        if (cerrando) return

        setCerrando(true)
        setError(null)

        try {
            let confirmada = revocacion

            if (!confirmada) {
                const token = auth.user?.access_token

                if (!token) {
                    throw new Error('No hay un token disponible.')
                }

                const respuesta = await fetch(
                    '/api/v1/sesion/logout',
                    {
                        method: 'POST',
                        headers: {
                            Authorization: `Bearer ${token}`
                        }
                    }
                )

                if (respuesta.status !== 204) {
                    throw new Error(
                        `No se pudo revocar el token (HTTP ${respuesta.status}).`
                    )
                }

                confirmada = {
                    idToken: auth.user?.id_token
                }

                setRevocacion(confirmada)
            }

            const resultado = await auth.signoutRedirect({
                id_token_hint: confirmada.idToken
            })

            if (resultado === null) {
                throw new Error(
                    'El token fue revocado, pero no se pudo cerrar la sesión en Keycloak.'
                )
            }

        } catch (error) {
            setError(error.message)
        } finally {
            setCerrando(false)
        }
    }

    if (!auth.isAuthenticated && !revocacion) {
        return null
    }

    return (
        <div>
            <button
                type="button"
                disabled={cerrando}
                onClick={cerrarSesion}
            >
                {cerrando
                    ? 'Cerrando sesión…'
                    : revocacion
                        ? 'Reintentar cierre de sesión'
                        : 'Cerrar sesión'}
            </button>

            {error && <p role="alert">{error}</p>}
        </div>
    )
}

//-----------------------------------------------------------------

export default function AccesoColecturia() {
    if (!authority || !clientId) return null

    return (
        <AuthProvider
            authority={authority}
            client_id={clientId}
            redirect_uri={`${window.location.origin}/`}
            post_logout_redirect_uri={`${window.location.origin}/`}
            response_type="code"
            scope="openid profile"
            userStore={userStore}
            automaticSilentRenew={false}
            onSigninCallback={() => window.history.replaceState({}, '', '/')}
        >
            <BotonDeAcceso />
            <BotonCerrarSesion />
        </AuthProvider>
    )
}