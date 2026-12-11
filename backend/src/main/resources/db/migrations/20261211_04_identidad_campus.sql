BEGIN;

-- Incorporar el identificador del proveedor
ALTER TABLE usuario
    ADD COLUMN IF NOT EXISTS idp_issuer VARCHAR(255);

-- Garantizar una identidad institucional unica
CREATE UNIQUE INDEX IF NOT EXISTS usuario_idp_identidad_unique
    ON usuario (idp_issuer, idp_subject);

-- Incorporar los cuatro roles oficiales
INSERT INTO rol (nombre) VALUES
        ('COLECTOR'),
        ('COLECTOR_GENERAL'),
        ('ESTUDIANTE'),
        ('DOCENTE')
    ON CONFLICT (nombre) DO NOTHING;

COMMIT;