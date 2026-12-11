--Como tendremos varios backends ejecutándose simultáneamente,
-- necesitamos garantizar desde PostgreSQL que dos instancias no puedan generar la misma mensualidad.
--La referencia será única por persona y mes.
CREATE UNIQUE INDEX IF NOT EXISTS uq_obligacion_mensualidad
    ON obligacion (persona_id, referencia_origen)
    WHERE referencia_origen LIKE 'MENSUALIDAD:%';