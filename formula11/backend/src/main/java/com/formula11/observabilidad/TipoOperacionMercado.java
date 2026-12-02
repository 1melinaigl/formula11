package com.formula11.observabilidad;

import java.util.Locale;

public enum TipoOperacionMercado {
    COMPRA, VENTA, P2P;

    public String etiqueta() {
        return name().toLowerCase(Locale.ROOT);
    }
}
