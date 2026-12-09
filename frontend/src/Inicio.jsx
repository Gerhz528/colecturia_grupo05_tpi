import { useAuthStore } from './store/authStore';
import InicioCobro from './Colector/inicioColector';
import InicioMiembro from './Miembro/inicioMiembro';

export default function Inicio() {
  const { usuario } = useAuthStore();
  const roles = usuario?.roles || [];

  const esColector =
    roles.includes('COLECTOR') || roles.includes('COLECTOR_GENERAL');

  if (esColector) {
    return <InicioCobro />;
  }

  return <InicioMiembro />;
}