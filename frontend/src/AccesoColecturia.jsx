import { AuthProvider, useAuth } from 'react-oidc-context'
import { InMemoryWebStorage, WebStorageStateStore } from 'oidc-client-ts'
import { useState } from 'react'

const authority = import.meta.env.VITE_OIDC_AUTHORITY
const clientId = import.meta.env.VITE_OIDC_CLIENT_ID
const userStore = new WebStorageStateStore({ store: new InMemoryWebStorage() })

function BotonDeAcceso() {
    const auth = useAuth()

    /*
    * /////////////////////////////////////////////////////////////////////
    * SE HIZO UN CAMBIO PARA AUNTENTICAR EL TOKEN HACIA EL BACKEND
    * //////////////////////////////////////////////////////////////////////
    * */
    const [resultadoApi, setResultadoApi] = useState('')



    /*
    * /////////////////////////////////////////////////////////////////////
    * SE HIZO UN CAMBIO PARA VALIDAR QUE USUARIO ENTRA Y CUAL NO
    * //////////////////////////////////////////////////////////////////////
    * */
    async function comprobarApi() {
        setResultadoApi('Consultando los permisos…')

        const headers = {
            Authorization: `Bearer ${auth.user.access_token}`,
        }

        try {
            const perfil = await fetch('/api/v1/pruebas/perfil', { headers })

            if (!perfil.ok) {
                setResultadoApi(`No se pudo consultar el perfil. HTTP ${perfil.status}`)
                return
            }

            const { rol } = await perfil.json()
            const caja = await fetch('/api/v1/pruebas/caja', { headers })

            if (caja.status === 403) {
                setResultadoApi(`Tu rol es ${rol}. Acceso a caja denegado (403).`)
                return
            }

            if (!caja.ok) {
                setResultadoApi(`Tu rol es ${rol}. La consulta de caja devolvió HTTP ${caja.status}.`)
                return
            }

            const { mensaje } = await caja.json()
            setResultadoApi(`Tu rol es ${rol}. ${mensaje} (${caja.status}).`)
        } catch {
            setResultadoApi('No se pudo conectar con la API.')
        }
    }
    /*
    * /////////////////////////////////////////////////////////////////////
    * SE HIZO UN CAMBIO PARA VALIDAR QUE USUARIO ENTRA Y CUAL NO HASTA ACÁ
    * //////////////////////////////////////////////////////////////////////
    * */




    /*
    * /////////////////////////////////////////////////////////////////////
    * SE HIZO UN CAMBIO PARA AUNTENTICAR EL TOKEN HACIA EL BACKEND HASTA ACA
    * //////////////////////////////////////////////////////////////////////
    * */

    if (auth.isLoading) {
        return <p>Comprobando sesión…</p>
    }

    if (auth.error) {
        return <p role="alert">Error al iniciar sesión: {auth.error.message}</p>
    }

    /*
    * /////////////////////////////////////////////////////////////////////
    * SE HIZO UN CAMBIO PARA AUNTENTICAR EL TOKEN HACIA EL BACKEND
    * //////////////////////////////////////////////////////////////////////
    * */
    if (auth.isAuthenticated) {
        const perfil = auth.user.profile

        return (
            <div>
                <p>Sesión iniciada como <strong>{perfil.name || perfil.preferred_username}</strong></p>
                <button type="button" onClick={comprobarApi}>
                    Comprobar acceso a la API
                </button>
                <p role="status">{resultadoApi}</p>
            </div>
        )
    }
    /*
    * /////////////////////////////////////////////////////////////////////
    * SE HIZO UN CAMBIO PARA AUNTENTICAR EL TOKEN HACIA EL BACKEND HASTA ACA
    * //////////////////////////////////////////////////////////////////////
    * */

    return (
        <button type="button" onClick={() => auth.signinRedirect()}>
            Iniciar sesión
        </button>
    )
}

export default function AccesoColecturia() {
    if (!authority || !clientId) return null

    return (
        <AuthProvider
            authority={authority}
            client_id={clientId}
            redirect_uri={`${window.location.origin}/`}
            response_type="code"
            scope="openid profile"
            userStore={userStore}
            automaticSilentRenew={false}
            onSigninCallback={() => window.history.replaceState({}, '', '/')}
        >
            <BotonDeAcceso />
        </AuthProvider>
    )
}