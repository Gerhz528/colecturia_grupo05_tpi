
import { create } from 'zustand';

function leer(clave, defecto = '') {
  try {
    return localStorage.getItem(clave) || defecto;
  } catch {
    return defecto;
  }
}

function guardar(clave, valor) {
  try {
    localStorage.setItem(clave, valor);
  } catch {
    // La informacion de negocio se guarda en la API.
  }
}

export const useAuthStore = create((set) => ({

  usuario: null,

  caja: leer('colecturia.caja', 'CAJA-01'),

  turnoCaja: null,

  establecerSesion: (perfil) => set({
    usuario: {
      id: perfil.usuarioId,
      usuarioId: perfil.usuarioId,
      personaId: perfil.personaId,
      identificador: perfil.identificador,
      nombre: perfil.usuario,
      roles: perfil.roles
    },
    turnoCaja: null
  }),

  limpiarSesion: () => set({
    usuario: null,
    turnoCaja: null
  }),

  establecerCaja: (caja) => {
    const valor = caja.trim().toUpperCase();

    guardar('colecturia.caja', valor);

    set({
      caja: valor,
      turnoCaja: null
    });
  },

  establecerTurnoCaja: (turnoCaja) => set({
    turnoCaja
  })

}));

