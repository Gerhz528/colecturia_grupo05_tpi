-- Bloque 3: ejecutar completo sobre colecturia_db, con el backend detenido.
-- No anula cobros ni modifica importes, claves o comprobantes existentes.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '60s';
DO $$
BEGIN
    IF current_database() <> 'colecturia_db' THEN
        RAISE EXCEPTION 'Selecciona colecturia_db antes de ejecutar esta actualizacion';
    END IF;
    IF to_regclass('public.cobro') IS NULL OR to_regclass('public.solicitud_cobro') IS NULL THEN
        RAISE EXCEPTION 'Aplica primero las migraciones de los bloques anteriores';
    END IF;
END;
$$;
ALTER TABLE public.cobro ADD COLUMN IF NOT EXISTS anulado TIMESTAMP;
COMMIT;
SELECT table_name, column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'cobro' AND column_name = 'anulado';
