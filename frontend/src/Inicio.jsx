import { useAuthStore } from './store/authStore';
import InicioCobro from './Colector/inicioColector';
import InicioColectorGeneral from './ColectorGeneral/inicioColectorGeneral';
import InicioMiembro from './Miembro/inicioMiembro';
import InicioAdmin from './Admin/inicioAdmin';

export default function Inicio() {
  const { usuario } = useAuthStore();
  const roles = usuario?.roles || [];

  if (roles.includes('ADMIN_TECNICO')) {
    return <InicioAdmin />;
  }

  if (roles.includes('COLECTOR_GENERAL')) {
    return <InicioColectorGeneral />;
  }

  if (roles.includes('COLECTOR')) {
    return <InicioCobro />;
  }

  return <InicioMiembro />;
}