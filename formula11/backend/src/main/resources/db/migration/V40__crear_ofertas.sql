-- Feature 019 (mercado P2P): ofertas de compra y de venta de tokens entre usuarios.
CREATE TABLE ofertas (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuarios(id),
    jugador_id BIGINT NOT NULL REFERENCES jugadores(id),
    tipo VARCHAR(10) NOT NULL CHECK (tipo IN ('COMPRA', 'VENTA')),
    cantidad_total INTEGER NOT NULL CHECK (cantidad_total BETWEEN 1 AND 100),
    cantidad_pendiente INTEGER NOT NULL CHECK (cantidad_pendiente >= 0),
    precio_unitario NUMERIC(19,4) NOT NULL CHECK (precio_unitario > 0),
    estado VARCHAR(12) NOT NULL CHECK (estado IN ('ABIERTA', 'COMPLETADA', 'CANCELADA')),
    fecha_creacion TIMESTAMPTZ NOT NULL,
    fecha_cierre TIMESTAMPTZ,
    CONSTRAINT ck_ofertas_pendiente_menor_total CHECK (cantidad_pendiente <= cantidad_total),
    CONSTRAINT ck_ofertas_abierta CHECK (estado <> 'ABIERTA' OR (cantidad_pendiente > 0 AND fecha_cierre IS NULL)),
    CONSTRAINT ck_ofertas_completada CHECK (estado <> 'COMPLETADA' OR cantidad_pendiente = 0),
    CONSTRAINT ck_ofertas_cerrada_con_fecha CHECK (estado = 'ABIERTA' OR fecha_cierre IS NOT NULL)
);

-- Listado del mercado: solo ofertas abiertas, por jugador, tipo y precio.
CREATE INDEX ix_ofertas_abiertas ON ofertas (jugador_id, tipo, precio_unitario, id) WHERE estado = 'ABIERTA';
-- "Mis ofertas": de la más nueva a la más vieja.
CREATE INDEX ix_ofertas_usuario ON ofertas (usuario_id, fecha_creacion DESC);
