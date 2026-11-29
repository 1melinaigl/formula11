-- Feature 019 (mercado P2P): lo que comprometen las ofertas abiertas queda reservado en la misma fila.
-- Una oferta de compra reserva saldo; una de venta reserva tokens. Los datos existentes quedan sin reservas.
ALTER TABLE cuentas
    ADD COLUMN saldo_reservado NUMERIC(19,4) NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_cuentas_saldo_reservado CHECK (saldo_reservado >= 0 AND saldo_reservado <= saldo);

ALTER TABLE tenencias
    ADD COLUMN cantidad_reservada INTEGER NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_tenencias_cantidad_reservada CHECK (cantidad_reservada >= 0 AND cantidad_reservada <= cantidad);

-- Oferta que originó la transacción; null en las operaciones con el superusuario.
ALTER TABLE transacciones
    ADD COLUMN oferta_id BIGINT REFERENCES ofertas(id);

CREATE INDEX ix_transacciones_oferta ON transacciones (oferta_id) WHERE oferta_id IS NOT NULL;
