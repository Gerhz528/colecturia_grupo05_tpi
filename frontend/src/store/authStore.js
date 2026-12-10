import { create } from 'zustand';

function leer(clave, defecto = '') {
  try { return localStorage.getItem(clave) || defecto; } catch { return defecto; }
}
function guardar(clave, valor) {
  try { localStorage.setItem(clave, valor); } catch { /* Los registros se guardan en la API. */ }
}
export const useAuthStore = create((set) => ({
  usuario: null, operadores: [], operadorId: leer('colecturia.operadorLocal'),
  caja: leer('colecturia.caja', 'CAJA-01'), turnoCaja: null,
  cargarOperadores: (operadores) => set((actual) => ({
    operadores, usuario: operadores.find((op) => op.id === actual.operadorId) || null,
  })),
  seleccionarOperador: (id) => set((actual) => {
    guardar('colecturia.operadorLocal', id);
    return { operadorId: id, usuario: actual.operadores.find((op) => op.id === id) || null, turnoCaja: null };
  }),
  establecerCaja: (caja) => {
    const valor = caja.trim().toUpperCase(); guardar('colecturia.caja', valor); set({ caja: valor, turnoCaja: null });
  },
}));
