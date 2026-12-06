import { AuthProvider, useAuth } from 'react-oidc-context'
import { InMemoryWebStorage, WebStorageStateStore } from 'oidc-client-ts'

const authority = import.meta.env.VITE_OIDC_AUTHORITY
const clientId = import.meta.env.VITE_OIDC_CLIENT_ID
const userStore = new WebStorageStateStore({ store: new InMemoryWebStorage() })

function BotonDeAcceso() {
    const auth = useAuth()

    if (auth.isLoading) {
        return <p>Comprobando sesión…</p>
    }

    if (auth.error) {
        return <p role="alert">Error al iniciar sesión: {auth.error.message}</p>
    }

    if (auth.isAuthenticated) {
        const perfil = auth.user.profile
        return <p>Sesión iniciada como <strong>{perfil.name || perfil.preferred_username || perfil.sub}</strong></p>
    }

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