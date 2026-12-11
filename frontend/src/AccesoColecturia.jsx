
import { useEffect, useState } from 'react';
import { Outlet, Link } from 'react-router-dom';
import { solicitar } from './apis/colecturia';
import { useAuthStore } from './store/authStore';

const ROLES_PERMITIDOS = [
    'COLECTOR',
    'COLECTOR_GENERAL',
    'ESTUDIANTE',
    'DOCENTE'
];

export default function AccesoColecturia() {

    const usuario = useAuthStore(state => state.usuario);

    const establecerSesion = useAuthStore(
        state => state.establecerSesion
    );

    const limpiarSesion = useAuthStore(
        state => state.limpiarSesion
    );

    const [cargando, setCargando] = useState(true);
    const [error, setError] = useState('');

    useEffect(() => {

        const controlador = new AbortController();

        async function consultarSesion() {

            setCargando(true);
            setError('');

            try {

                const perfil = await solicitar('/sesion/me', {
                    signal: controlador.signal
                });

                if (controlador.signal.aborted) return;

                if (
                    !perfil?.usuarioId ||
                    !perfil?.personaId ||
                    !Array.isArray(perfil.roles) ||
                    !perfil.roles.some(
                        rol => ROLES_PERMITIDOS.includes(rol)
                    )
                ) {
                    throw new Error(
                        'La identidad institucional recibida no es valida.'
                    );
                }

                establecerSesion(perfil);

            } catch (e) {

                if (controlador.signal.aborted) return;

                limpiarSesion();

                if (e.estado === 401) {
                    return;
                }

                if (e.estado === 403) {
                    setError(
                        'Tu cuenta no tiene permisos para acceder a Colecturia.'
                    );
                } else {
                    setError(e.message);
                }

            } finally {

                if (!controlador.signal.aborted) {
                    setCargando(false);
                }

            }
        }

        consultarSesion();

        return () => controlador.abort();

    }, [establecerSesion, limpiarSesion]);

    function iniciarSesion() {
        window.location.assign(
            '/oauth2/authorization/campus'
        );
    }

    if (cargando) {
        return (
            <div className="min-h-screen grid place-items-center bg-slate-100">
                <p role="status">
                    Comprobando sesion institucional...
                </p>
            </div>
        );
    }

    if (usuario) {
        return <Outlet />;
    }

    return (
        <div className="min-h-screen flex items-center justify-center bg-slate-100 p-5">

            <section className="w-full max-w-md rounded-xl bg-white shadow-lg overflow-hidden">

                <header className="bg-red-950 p-6 text-white">
                    <p className="text-sm text-red-200">
                        Universidad de El Salvador
                    </p>
                    <h1 className="text-2xl font-bold">
                        Sistema de Colecturia
                    </h1>
                </header>

                <div className="space-y-5 p-6">

                    <h2 className="text-xl font-semibold">
                        Inicio de sesion
                    </h2>

                    <p className="text-sm text-slate-600">
                        Utiliza tu cuenta institucional para
                        acceder al sistema.
                    </p>

                    {error && (
                        <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-800">
                            {error}
                        </p>
                    )}

                    <button
                        type="button"
                        onClick={iniciarSesion}
                        className="w-full rounded-lg bg-red-900 p-3 font-semibold text-white hover:bg-red-800"
                    >
                        Iniciar sesion con Campus
                    </button>

                    <Link
                        to="/verificar-qr/consulta"
                        className="block text-center text-sm text-slate-600 underline"
                    >
                        Verificar un comprobante QR
                    </Link>

                </div>

            </section>

        </div>
    );
}
