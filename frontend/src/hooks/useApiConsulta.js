import { useEffect, useState } from 'react';
import { solicitar } from '../apis/colecturia';
import { useAuthStore } from '../store/authStore';

export function useApiConsulta(ruta, publica = false) {
  const operador = useAuthStore((estado) => estado.usuario?.id);
  const [revision, actualizar] = useState(0);
  const [resultado, guardar] = useState(null);
  const habilitada = Boolean(ruta && (publica || operador));
  const clave = `${ruta}|${publica ? '' : operador}|${revision}`;
  useEffect(() => {
    if (!habilitada) return;
    const controlador = new AbortController();
    solicitar(ruta, { publica, signal: controlador.signal }).then((datos) => guardar({ clave, datos }))
      .catch((error) => { if (error.name !== 'AbortError') guardar({ clave, error }); });
    return () => controlador.abort();
  }, [ruta, publica, habilitada, clave]);
  const vigente = habilitada && resultado?.clave === clave ? resultado : null;
  return { datos: vigente?.datos, error: vigente?.error, cargando: habilitada && !vigente,
    refrescar: () => actualizar((valor) => valor + 1) };
}
