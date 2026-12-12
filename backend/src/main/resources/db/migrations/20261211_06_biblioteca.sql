-- Integracion con Biblioteca (Grupo 4).
-- Compatible con Registro de Personas y mensualidades.

BEGIN;

SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '60s';

DO $$
BEGIN
    IF current_database() NOT IN (
        'colecturia',
        'colecturia_db'
    ) THEN
        RAISE EXCEPTION
            'Selecciona la base colecturia o colecturia_db';
END IF;

    IF to_regclass('public.obligacion') IS NULL
       OR to_regclass('public.arancel') IS NULL THEN

        RAISE EXCEPTION
            'Faltan las tablas necesarias';
END IF;

    IF to_regclass(
        'public.uq_obligacion_referencia_origen'
    ) IS NOT NULL THEN

        RAISE EXCEPTION
            'Existe el indice global anterior. Revisar antes de continuar';
END IF;

    IF EXISTS (
        SELECT 1
        FROM public.obligacion
        WHERE referencia_origen LIKE 'BIBLIOTECA:%'
        GROUP BY referencia_origen
        HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION
            'Existen multas duplicadas por referencia';
END IF;
END;
$$;

-- Columnas para controlar la idempotencia.

ALTER TABLE public.obligacion
    ADD COLUMN IF NOT EXISTS
    idempotency_key VARCHAR(128),

    ADD COLUMN IF NOT EXISTS
    huella_solicitud VARCHAR(64);

-- Una multa por referencia de prestamo.
-- No afecta a las mensualidades.

CREATE UNIQUE INDEX IF NOT EXISTS
    uq_obligacion_referencia_biblioteca

    ON public.obligacion (referencia_origen)

    WHERE referencia_origen LIKE 'BIBLIOTECA:%';

-- Evitar solicitudes duplicadas.

CREATE UNIQUE INDEX IF NOT EXISTS
    uq_obligacion_idempotency_key

    ON public.obligacion (idempotency_key)

    WHERE idempotency_key IS NOT NULL;

-- Registrar el arancel de Biblioteca.

INSERT INTO public.arancel (
    nombre,
    descripcion,
    activo
)
SELECT
    'Multa de biblioteca',
    'Multa por devolucion tardia de material bibliografico',
    TRUE

    WHERE NOT EXISTS (
    SELECT 1
    FROM public.arancel
    WHERE lower(btrim(nombre)) = 'multa de biblioteca'
);

COMMIT;