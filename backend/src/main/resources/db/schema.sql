-- ============================================
-- 1. PERSONAS (antes de usuario, que referencia persona)
-- ============================================
CREATE TABLE IF NOT EXISTS persona (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    carnet          VARCHAR(20) UNIQUE NOT NULL,
    nombre          VARCHAR(150) NOT NULL,
    calidad         VARCHAR(30) NOT NULL,
    activo          BOOLEAN DEFAULT TRUE
);

-- ============================================
-- 2. USUARIOS Y ROLES
-- ============================================
CREATE TABLE IF NOT EXISTS usuario (
                                       id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username        VARCHAR(100) UNIQUE NOT NULL,
    email           VARCHAR(150) UNIQUE NOT NULL,
    activo          BOOLEAN DEFAULT TRUE,
    creado_en       TIMESTAMP DEFAULT NOW(),
    idp_subject     VARCHAR(200),
    idp_issuer      VARCHAR(255),
    persona_id      UUID REFERENCES persona(id)
    );

CREATE UNIQUE INDEX IF NOT EXISTS usuario_idp_identidad_unique
    ON usuario (idp_issuer, idp_subject);

CREATE TABLE IF NOT EXISTS rol (
    id              SERIAL PRIMARY KEY,
    nombre          VARCHAR(50) UNIQUE NOT NULL
);

CREATE TABLE IF NOT EXISTS usuario_rol (
    usuario_id      UUID REFERENCES usuario(id) ON DELETE CASCADE,
    rol_id          INT REFERENCES rol(id) ON DELETE CASCADE,
    PRIMARY KEY (usuario_id, rol_id)
);

-- ============================================
-- 3. ARANCELES Y TARIFAS
-- ============================================
CREATE TABLE IF NOT EXISTS arancel (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nombre          VARCHAR(100) NOT NULL,
    descripcion     TEXT,
    activo          BOOLEAN DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS tarifa (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    arancel_id      UUID REFERENCES arancel(id),
    monto           NUMERIC(10,2) NOT NULL,
    vigente_desde   DATE NOT NULL,
    vigente_hasta   DATE,
    calidad         VARCHAR(30)
);

-- ============================================
-- 4. CICLO ACADÉMICO Y OBLIGACIONES
-- ============================================
CREATE TABLE IF NOT EXISTS ciclo_academico (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nombre          VARCHAR(50) NOT NULL,
    fecha_inicio    DATE NOT NULL,
    fecha_fin       DATE NOT NULL,
    activo          BOOLEAN DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS obligacion (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    persona_id      UUID REFERENCES persona(id),
    arancel_id      UUID REFERENCES arancel(id),
    monto           NUMERIC(10,2) NOT NULL,
    estado          VARCHAR(20) DEFAULT 'PENDIENTE',
    fecha_emision   TIMESTAMP DEFAULT NOW(),
    fecha_vencimiento DATE,
    tarifa_id       UUID REFERENCES tarifa(id),
    ciclo_id        UUID REFERENCES ciclo_academico(id),
    referencia_origen VARCHAR(200),
    unidades        INT DEFAULT 1
);

-- ============================================
-- 5. CAJA Y TURNOS
-- ============================================
CREATE TABLE IF NOT EXISTS turno_caja (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    caja            VARCHAR(20) NOT NULL,
    fecha           DATE NOT NULL,
    estado          VARCHAR(20) DEFAULT 'ABIERTO',
    abierto_por     UUID REFERENCES usuario(id),
    cerrado_en      TIMESTAMP,
    efectivo_contado NUMERIC(14,2) CONSTRAINT ck_turno_efectivo_contado CHECK (efectivo_contado >= 0),
    observacion_cierre VARCHAR(1000),
    UNIQUE (caja, fecha)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_turno_caja_abierto
    ON turno_caja (upper(btrim(caja))) WHERE estado = 'ABIERTO';

-- ============================================
-- 6. COBROS Y DETALLES
-- ============================================
CREATE TABLE IF NOT EXISTS cobro (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    codigo_qr       UUID UNIQUE DEFAULT gen_random_uuid(),
    persona_id      UUID REFERENCES persona(id),
    turno_caja_id   UUID REFERENCES turno_caja(id),
    medio_pago      VARCHAR(20) NOT NULL,
    total           NUMERIC(10,2) NOT NULL,
    fecha_cobro     TIMESTAMP DEFAULT NOW(),
    referencia_pago VARCHAR(200),
    anulado         TIMESTAMP
);

CREATE TABLE IF NOT EXISTS detalle_cobro (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    cobro_id        UUID REFERENCES cobro(id) ON DELETE CASCADE,
    obligacion_id   UUID REFERENCES obligacion(id),
    monto           NUMERIC(10,2) NOT NULL,
    vigente         BOOLEAN DEFAULT TRUE
);

-- Índice único parcial
CREATE UNIQUE INDEX IF NOT EXISTS uq_detalle_activo
    ON detalle_cobro (obligacion_id)
    WHERE vigente = TRUE;

-- Reserva y comprobante del cobro en la misma transaccion; la clave pertenece al usuario.
CREATE TABLE IF NOT EXISTS solicitud_cobro (
    usuario_id      UUID NOT NULL REFERENCES usuario(id),
    clave           UUID NOT NULL,
    huella          VARCHAR(64) NOT NULL CHECK (huella ~ '^[0-9a-f]{64}$'),
    cobro_id        UUID UNIQUE REFERENCES cobro(id),
    respuesta       JSONB,
    creado_en       TIMESTAMP NOT NULL DEFAULT NOW(),
    PRIMARY KEY (usuario_id, clave),
    CONSTRAINT ck_solicitud_cobro_completa CHECK (
        (cobro_id IS NULL AND respuesta IS NULL) OR (cobro_id IS NOT NULL AND respuesta IS NOT NULL)
    )
);

-- ============================================
-- 7. NOTIFICACIONES Y AUDITORÍA
-- ============================================
CREATE TABLE IF NOT EXISTS notificacion (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    persona_id      UUID REFERENCES persona(id),
    tipo            VARCHAR(50) NOT NULL,
    mensaje         TEXT,
    enviada_en      TIMESTAMP,
    cobro_id                UUID REFERENCES cobro(id),
    origen                  VARCHAR(100),
    asunto                  VARCHAR(200),
    destinatario            VARCHAR(150),
    clave_idempotencia      VARCHAR(100),
    estado                  VARCHAR(20) NOT NULL DEFAULT 'HISTORICA',
    intentos                INTEGER NOT NULL DEFAULT 0,
    creada_en               TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    proximo_intento_en      TIMESTAMPTZ,
    reserva_id              UUID,
    reservada_hasta         TIMESTAMPTZ,
    id_mensaje              VARCHAR(255),
    ultimo_http             SMALLINT,
    ultimo_error            VARCHAR(300),
    CONSTRAINT ck_notificacion_estado CHECK (estado IN ('HISTORICA','PENDIENTE','EN_PROCESO','REINTENTO','ACEPTADA','BLOQUEADA','AGOTADA','CANCELADA')),
    CONSTRAINT ck_notificacion_intentos CHECK (intentos >= 0),
    CONSTRAINT ck_notificacion_reserva CHECK ((estado = 'EN_PROCESO') = (reserva_id IS NOT NULL AND reservada_hasta IS NOT NULL) AND ((reserva_id IS NULL) = (reservada_hasta IS NULL))),
    CONSTRAINT ck_notificacion_payload CHECK (estado = 'HISTORICA' OR (cobro_id IS NOT NULL AND tipo = 'CONFIRMACION_PAGO' AND origen IS NOT NULL AND asunto IS NOT NULL AND mensaje IS NOT NULL AND clave_idempotencia IS NOT NULL AND (estado = 'BLOQUEADA' OR destinatario IS NOT NULL)))
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_notificacion_cobro_tipo ON public.notificacion (cobro_id, tipo);
CREATE UNIQUE INDEX IF NOT EXISTS uq_notificacion_clave ON public.notificacion (clave_idempotencia);
CREATE INDEX IF NOT EXISTS ix_notificacion_pendiente ON public.notificacion (proximo_intento_en, creada_en)
    WHERE estado IN ('PENDIENTE','REINTENTO','EN_PROCESO');

CREATE TABLE IF NOT EXISTS evento_auditoria (
    id              BIGSERIAL PRIMARY KEY,
    usuario_id      UUID REFERENCES usuario(id),
    accion          VARCHAR(100) NOT NULL,
    entidad         VARCHAR(50),
    entidad_id      UUID,
    detalle         JSONB,
    creado_en       TIMESTAMP DEFAULT NOW()
);

-- ============================================
-- 8. DATOS INICIALES (ROLES)
-- ============================================
INSERT INTO rol (nombre) VALUES
        ('COLECTOR'),
        ('COLECTOR_GENERAL'),
        ('ESTUDIANTE'),
        ('DOCENTE')
    ON CONFLICT (nombre) DO NOTHING;
