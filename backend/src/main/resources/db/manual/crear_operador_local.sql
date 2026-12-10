-- Carga manual y opcional para la operacion local sin inicio de sesion.
-- Revisar y autorizar antes de ejecutar sobre la base de trabajo.
-- No se ejecuta al arrancar Spring y no crea ni modifica tablas.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '15s';

DO $$
BEGIN
    IF current_database() <> 'colecturia_db' THEN
        RAISE EXCEPTION 'Selecciona colecturia_db antes de ejecutar este archivo.';
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.usuario WHERE username = 'alejandro.local'
          AND (email <> 'alejandro.local@colecturia.invalid' OR activo IS NOT TRUE)
    ) THEN
        RAISE EXCEPTION 'Ya existe alejandro.local con otros datos o inactivo. Revisarlo antes de continuar.';
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.usuario WHERE email = 'alejandro.local@colecturia.invalid'
          AND username <> 'alejandro.local'
    ) THEN
        RAISE EXCEPTION 'El correo tecnico local ya pertenece a otro usuario.';
    END IF;
END $$;

INSERT INTO public.rol(nombre) VALUES ('COLECTOR')
ON CONFLICT (nombre) DO NOTHING;

-- El correo .invalid es tecnico: no recibe mensajes y no se usa para iniciar sesion.
-- Vincula la persona de Alejandro solamente si ya existe en los datos del grupo.
INSERT INTO public.usuario(username, email, activo, persona_id)
SELECT 'alejandro.local', 'alejandro.local@colecturia.invalid', TRUE,
       (SELECT id FROM public.persona WHERE carnet = 'MP22009')
WHERE NOT EXISTS (SELECT 1 FROM public.usuario WHERE username = 'alejandro.local');

INSERT INTO public.usuario_rol(usuario_id, rol_id)
SELECT u.id, r.id FROM public.usuario u CROSS JOIN public.rol r
WHERE u.username = 'alejandro.local' AND r.nombre = 'COLECTOR'
ON CONFLICT (usuario_id, rol_id) DO NOTHING;
COMMIT;

SELECT u.id, u.username, u.activo, r.nombre AS rol
FROM public.usuario u
JOIN public.usuario_rol ur ON ur.usuario_id = u.id
JOIN public.rol r ON r.id = ur.rol_id
WHERE u.username = 'alejandro.local';

-- Permite saber que datos del equipo faltan para la primera consulta y el cobro.
SELECT (SELECT count(*) FROM public.persona) AS personas,
       (SELECT count(*) FROM public.arancel) AS aranceles,
       (SELECT count(*) FROM public.obligacion WHERE estado = 'PENDIENTE') AS obligaciones_pendientes;
