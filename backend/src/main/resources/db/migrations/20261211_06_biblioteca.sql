-- Migracion independiente para integracion con Biblioteca (Grupo 4).
-- Ejecutar completa sobre colecturia_db. Conserva los datos existentes y es idempotente.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '60s';

DO $$
BEGIN
    IF current_database() <> 'colecturia_db' THEN
        RAISE EXCEPTION 'Selecciona la base colecturia_db antes de ejecutar esta migracion';
    END IF;

    IF to_regclass('public.obligacion') IS NULL OR to_regclass('public.arancel') IS NULL THEN
        RAISE EXCEPTION 'Faltan tablas de la instalacion inicial en public';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.obligacion
        WHERE referencia_origen IS NOT NULL
        GROUP BY referencia_origen
        HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'Existen obligaciones duplicadas por referencia_origen; revisar antes de crear el indice unico';
    END IF;
END;
$$;

ALTER TABLE public.obligacion
    ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128),
    ADD COLUMN IF NOT EXISTS huella_solicitud VARCHAR(64);

CREATE UNIQUE INDEX IF NOT EXISTS uq_obligacion_referencia_origen
    ON public.obligacion (referencia_origen)
    WHERE referencia_origen IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_obligacion_idempotency_key
    ON public.obligacion (idempotency_key)
    WHERE idempotency_key IS NOT NULL;

INSERT INTO public.arancel (nombre, descripcion, activo)
SELECT 'Multa de biblioteca', 'Multa por devolucion tardia de material bibliografico', TRUE
WHERE NOT EXISTS (
    SELECT 1 FROM public.arancel WHERE lower(btrim(nombre)) = 'multa de biblioteca'
);

COMMIT;

-- Verificacion: columnas nuevas, indices unicos y arancel Multa de biblioteca.
SELECT table_name, column_name, data_type
FROM information_schema.columns
WHERE table_schema = 'public'
  AND table_name = 'obligacion'
  AND column_name IN ('idempotency_key', 'huella_solicitud')
ORDER BY column_name;

SELECT to_regclass('public.uq_obligacion_referencia_origen') AS indice_referencia_origen,
       to_regclass('public.uq_obligacion_idempotency_key') AS indice_idempotency_key;

SELECT id, nombre, activo
FROM public.arancel
WHERE lower(btrim(nombre)) = 'multa de biblioteca';
