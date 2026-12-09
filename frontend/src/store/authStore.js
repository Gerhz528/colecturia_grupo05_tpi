import { create } from 'zustand';

// Usuarios de prueba listos para simular distintos perfiles reales (luego vienen de Keycloak / INT-01)
export const USUARIOS_PRUEBA = {
  ESTUDIANTE: {
    codigo: 'HC21011',
    nombre: 'Hector Alejandro Castro',
    calidad: 'ESTUDIANTE',
    roles: ['MIEMBRO'], // ← Solo MIEMBRO
  },
  DOCENTE: {
    codigo: 'P-00004',
    nombre: 'Ing. Carlos Alberto Mendoza',
    calidad: 'DOCENTE',
    roles: ['MIEMBRO'], // ← Solo MIEMBRO
  },
  COLECTOR: {
    codigo: 'C-0102',
    nombre: 'María Elena Vásquez',
    calidad: 'EMPLEADO',
    roles: ['COLECTOR'], // ← Solo COLECTOR
  },
  COLECTOR_GENERAL: {
    codigo: 'CG-01',
    nombre: 'Lic. Roberto Sandoval',
    calidad: 'AUTORIDAD',
    roles: ['COLECTOR_GENERAL'],
  },
  ADMIN_TECNICO: {
    codigo: 'ADM-01',
    nombre: 'Ing. Sofía Morales',
    calidad: 'EMPLEADO',
    roles: ['ADMIN_TECNICO'],
  },
  SUPERUSUARIO_DEV: {
    codigo: 'DEV-001',
    nombre: 'María Elena Vásquez',
    calidad: 'EMPLEADO',
    roles: ['MIEMBRO', 'COLECTOR', 'COLECTOR_GENERAL', 'ADMIN_TECNICO'],
  },
};

export const useAuthStore = create((set) => ({
  // Cambia aquí el usuario inicial o usa el selector en el menú lateral para probar cada perfil
  usuario: USUARIOS_PRUEBA.SUPERUSUARIO_DEV,

  turnoCaja: {
    id: 14,
    caja: 'CAJA-01',
    abierto: true,
    recaudadoHoy: 148.50,
  },

  causasMora: [
    {
      referencia: 'MAT-2026-2-RP21022',
      concepto: 'Matrícula Ciclo II-2026',
      monto: 10.00,
      vence: '2026-09-15',
    },
    {
      referencia: 'LIB-8842',
      concepto: 'Multa Biblioteca (4 días)',
      monto: 1.00,
      vence: '2026-11-28',
    },
  ],

  // Cambia el usuario activo completo (calidad + roles)
  seleccionarUsuarioPrueba: (claveUsuario) =>
    set({ usuario: USUARIOS_PRUEBA[claveUsuario] || USUARIOS_PRUEBA.ESTUDIANTE }),

  // Para conectar luego con el token/perfil real de Keycloak
  establecerUsuario: (datosUsuario) => set({ usuario: datosUsuario }),

  cerrarSesion: () => set({ usuario: null }),
}));