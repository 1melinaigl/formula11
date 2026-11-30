package com.formula11.observabilidad;

import java.util.Locale;

/**
 * Compra y venta las cuenta {@link MetricasNegocioAspect}; P2P lo registra el mercado P2P con
 * {@link MetricasNegocio#registrarOperacionMercado}.
 */
public enum TipoOperacionMercado {
    COMPRA, VENTA, P2P;

    public String etiqueta() {
        return name().toLowerCase(Locale.ROOT);
    }
}
