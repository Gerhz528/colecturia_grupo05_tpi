-- Bloque 2: ejecutar TODO en pgAdmin sobre colecturia_db, con el backend detenido.
-- Aplicar primero 20261208_01_columnas_mel.sql si la base aun no tiene esas columnas.
-- Conserva los datos existentes. Los cierres historicos quedan sin arqueo inventado.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '60s';

DO $$
BEGIN
    IF current_database() <> 'colecturia_db' THEN
        RAISE EXCEPTION 'Selecciona colecturia_db antes de ejecutar esta actualizacion';
    END IF;
    IF to_regclass('public.turno_caja') IS NULL OR to_regclass('public.cobro') IS NULL
        OR to_regclass('public.usuario') IS NULL OR to_regclass('public.evento_auditoria') IS NULL THEN
        RAISE EXCEPTION 'Faltan tablas de la instalacion inicial en public';
    END IF;
    IF EXISTS (SELECT 1 FROM public.turno_caja WHERE estado = 'ABIERTO'
               GROUP BY upper(btrim(caja)) HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'Existen varios turnos abiertos para una caja. Revisarlos antes de aplicar la migracion';
    END IF;
END;
$$;

ALTER TABLE public.turno_caja
    ADD COLUMN IF NOT EXISTS efectivo_contado NUMERIC(14,2),
    ADD COLUMN IF NOT EXISTS observacion_cierre VARCHAR(1000);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_catalog.pg_constraint
                   WHERE conrelid = 'public.turno_caja'::regclass AND conname = 'ck_turno_efectivo_contado') THEN
        ALTER TABLE public.turno_caja ADD CONSTRAINT ck_turno_efectivo_contado CHECK (efectivo_contado >= 0);
    END IF;
END;
$$;

CREATE UNIQUE INDEX IF NOT EXISTS uq_turno_caja_abierto
    ON public.turno_caja (upper(btrim(caja))) WHERE estado = 'ABIERTO';

CREATE TABLE IF NOT EXISTS public.solicitud_cobro (
    usuario_id      UUID NOT NULL REFERENCES public.usuario(id),
    clave           UUID NOT NULL,
    huella          VARCHAR(64) NOT NULL CHECK (huella ~ '^[0-9a-f]{64}$'),
    cobro_id        UUID UNIQUE REFERENCES public.cobro(id),
    respuesta       JSONB,
    creado_en       TIMESTAMP NOT NULL DEFAULT NOW(),
    PRIMARY KEY (usuario_id, clave),
    CONSTRAINT ck_solicitud_cobro_completa CHECK (
        (cobro_id IS NULL AND respuesta IS NULL) OR (cobro_id IS NOT NULL AND respuesta IS NOT NULL)
    )
);
COMMIT;

-- Verificacion: dos columnas, una tabla y un indice abierto.
SELECT table_name, column_name, data_type FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'turno_caja'
    AND column_name IN ('efectivo_contado', 'observacion_cierre') ORDER BY column_name;
SELECT to_regclass('public.solicitud_cobro') AS tabla_idempotencia,
       to_regclass('public.uq_turno_caja_abierto') AS indice_turno_abierto;
