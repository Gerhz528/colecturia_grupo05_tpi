-- Notificaciones de pagos: ejecutar completo en colecturia_db con el backend detenido.
-- Conserva avisos historicos y no genera notificaciones de cobros anteriores.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '60s';
DO $$
BEGIN
    IF current_database() NOT IN ('colecturia', 'colecturia_db') THEN
        RAISE EXCEPTION 'Selecciona una base de datos autorizada de Colecturia';
    END IF;
    IF to_regclass('public.notificacion') IS NULL OR to_regclass('public.cobro') IS NULL THEN
        RAISE EXCEPTION 'Aplica primero el esquema y las migraciones anteriores';
    END IF;
END;
$$;
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS cobro_id                UUID REFERENCES cobro(id);
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS origen                  VARCHAR(100);
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS asunto                  VARCHAR(200);
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS destinatario            VARCHAR(150);
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS clave_idempotencia      VARCHAR(100);
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS estado                  VARCHAR(20) NOT NULL DEFAULT 'HISTORICA';
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS intentos                INTEGER NOT NULL DEFAULT 0;
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS creada_en               TIMESTAMPTZ NOT NULL DEFAULT NOW();
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS proximo_intento_en      TIMESTAMPTZ;
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS reserva_id              UUID;
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS reservada_hasta         TIMESTAMPTZ;
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS id_mensaje              VARCHAR(255);
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS ultimo_http             SMALLINT;
ALTER TABLE public.notificacion ADD COLUMN IF NOT EXISTS ultimo_error            VARCHAR(300);
-- Una fecha de envio solo se asigna al confirmar una respuesta valida de Mensajeria.
ALTER TABLE public.notificacion ALTER COLUMN enviada_en DROP DEFAULT;
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='public.notificacion'::regclass AND conname='ck_notificacion_estado') THEN
        ALTER TABLE public.notificacion ADD CONSTRAINT ck_notificacion_estado CHECK (estado IN ('HISTORICA','PENDIENTE','EN_PROCESO','REINTENTO','ACEPTADA','BLOQUEADA','AGOTADA','CANCELADA'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='public.notificacion'::regclass AND conname='ck_notificacion_intentos') THEN
        ALTER TABLE public.notificacion ADD CONSTRAINT ck_notificacion_intentos CHECK (intentos >= 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='public.notificacion'::regclass AND conname='ck_notificacion_reserva') THEN
        ALTER TABLE public.notificacion ADD CONSTRAINT ck_notificacion_reserva CHECK ((estado = 'EN_PROCESO') = (reserva_id IS NOT NULL AND reservada_hasta IS NOT NULL) AND ((reserva_id IS NULL) = (reservada_hasta IS NULL)));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='public.notificacion'::regclass AND conname='ck_notificacion_payload') THEN
        ALTER TABLE public.notificacion ADD CONSTRAINT ck_notificacion_payload CHECK (estado = 'HISTORICA' OR (cobro_id IS NOT NULL AND tipo = 'CONFIRMACION_PAGO' AND origen IS NOT NULL AND asunto IS NOT NULL AND mensaje IS NOT NULL AND clave_idempotencia IS NOT NULL AND (estado = 'BLOQUEADA' OR destinatario IS NOT NULL)));
    END IF;
END;
$$;
CREATE UNIQUE INDEX IF NOT EXISTS uq_notificacion_cobro_tipo ON public.notificacion (cobro_id, tipo);
CREATE UNIQUE INDEX IF NOT EXISTS uq_notificacion_clave ON public.notificacion (clave_idempotencia);
CREATE INDEX IF NOT EXISTS ix_notificacion_pendiente ON public.notificacion (proximo_intento_en, creada_en)
    WHERE estado IN ('PENDIENTE','REINTENTO','EN_PROCESO');
COMMIT;
SELECT column_name, data_type, column_default
FROM information_schema.columns
WHERE table_schema='public' AND table_name='notificacion'
ORDER BY ordinal_position;
