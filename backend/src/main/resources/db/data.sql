-- Insertar roles iniciales
-- Roles oficiales de Colecturia
INSERT INTO rol (nombre) VALUES
        ('COLECTOR'),
        ('COLECTOR_GENERAL'),
        ('ESTUDIANTE'),
        ('DOCENTE')
    ON CONFLICT (nombre) DO NOTHING;

-- Insertar personas de prueba (ejemplo)
INSERT INTO persona (carnet, nombre, calidad) VALUES
    ('HC21011', 'Gerson André Hernández Carballo', 'ESTUDIANTE'),
    ('LL21013', 'Malissa Margarita López López', 'ESTUDIANTE'),
    ('MP22009', 'César Alejandro Morales Parada', 'ESTUDIANTE'),
    ('RP21022', 'Katya Raquel Raymundo Pérez', 'DOCENTE')
ON CONFLICT (carnet) DO NOTHING;