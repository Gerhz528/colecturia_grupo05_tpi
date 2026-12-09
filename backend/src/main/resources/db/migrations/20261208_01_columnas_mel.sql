-- Actualizacion manual de colecturia_db tras integrar Mel (0832b34).
-- Ejecutar TODO el archivo en Query Tool de pgAdmin, sobre colecturia_db.
-- Requiere las tablas de la instalacion anterior en el esquema public.
-- Conserva las filas existentes y se puede ejecutar nuevamente.

BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '60s';

DO $$
BEGIN
    IF current_database() <> 'colecturia_db' THEN
        RAISE EXCEPTION 'Selecciona la base colecturia_db antes de ejecutar esta actualizacion';
    END IF;

    IF to_regclass('public.usuario') IS NULL
        OR to_regclass('public.persona') IS NULL
        OR to_regclass('public.obligacion') IS NULL
        OR to_regclass('public.tarifa') IS NULL
        OR to_regclass('public.ciclo_academico') IS NULL
        OR to_regclass('public.cobro') IS NULL THEN
        RAISE EXCEPTION 'Faltan tablas de la instalacion inicial en public';
    END IF;
END;
$$;

ALTER TABLE public.usuario
    ADD COLUMN IF NOT EXISTS idp_subject VARCHAR(200),
    ADD COLUMN IF NOT EXISTS persona_id UUID;

ALTER TABLE public.obligacion
    ADD COLUMN IF NOT EXISTS tarifa_id UUID,
    ADD COLUMN IF NOT EXISTS ciclo_id UUID,
    ADD COLUMN IF NOT EXISTS referencia_origen VARCHAR(200),
    ADD COLUMN IF NOT EXISTS unidades INT DEFAULT 1;

ALTER TABLE public.obligacion ALTER COLUMN unidades SET DEFAULT 1;

ALTER TABLE public.cobro
    ADD COLUMN IF NOT EXISTS referencia_pago VARCHAR(200);

-- Garantiza las relaciones, incluso si una columna se agrego antes sin su FK.
-- La comprobacion usa las columnas y tablas, no solo el nombre de la FK.
DO $$
DECLARE
    relacion RECORD;
BEGIN
    FOR relacion IN
        SELECT * FROM (VALUES
            ('usuario', 'persona_id', 'persona', 'usuario_persona_id_fkey'),
            ('obligacion', 'tarifa_id', 'tarifa', 'obligacion_tarifa_id_fkey'),
            ('obligacion', 'ciclo_id', 'ciclo_academico', 'obligacion_ciclo_id_fkey')
        ) AS relaciones(tabla, columna, tabla_destino, nombre_fk)
    LOOP
        IF NOT EXISTS (
            SELECT 1
            FROM pg_catalog.pg_constraint c
            JOIN pg_catalog.pg_attribute a
                ON a.attrelid = c.conrelid AND a.attnum = ANY(c.conkey)
            WHERE c.contype = 'f'
                AND c.conrelid = format('public.%I', relacion.tabla)::regclass
                AND c.confrelid = format('public.%I', relacion.tabla_destino)::regclass
                AND cardinality(c.conkey) = 1
                AND a.attname = relacion.columna
        ) THEN
            EXECUTE format(
                'ALTER TABLE public.%I ADD CONSTRAINT %I FOREIGN KEY (%I) REFERENCES public.%I(id)',
                relacion.tabla, relacion.nombre_fk, relacion.columna, relacion.tabla_destino
            );
        END IF;
    END LOOP;
END;
$$;

-- No se infieren tarifas, ciclos ni vinculaciones historicas: quedan NULL.
-- Al agregar unidades por primera vez, PostgreSQL aplica su DEFAULT 1.
COMMIT;

-- Verificacion: deben aparecer las siete columnas (7 filas).
SELECT table_name, column_name, data_type, column_default
FROM information_schema.columns
WHERE table_schema = 'public'
    AND (table_name, column_name) IN (
        ('usuario', 'idp_subject'),
        ('usuario', 'persona_id'),
        ('obligacion', 'tarifa_id'),
        ('obligacion', 'ciclo_id'),
        ('obligacion', 'referencia_origen'),
        ('obligacion', 'unidades'),
        ('cobro', 'referencia_pago')
    )
ORDER BY table_name, ordinal_position;
