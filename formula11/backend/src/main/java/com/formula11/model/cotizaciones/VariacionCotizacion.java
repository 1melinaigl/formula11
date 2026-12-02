package com.formula11.model.cotizaciones;

import com.formula11.model.excepciones.DatoInvalidoException;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

public final class VariacionCotizacion {
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final int DECIMALES = 2;

    private VariacionCotizacion() {
    }

    public static BigDecimal porcentaje(BigDecimal anterior, BigDecimal actual) {
        if (anterior == null) {
            return null;
        }
        if (actual == null) {
            throw new DatoInvalidoException("El precio actual es obligatorio");
        }
        if (anterior.signum() <= 0) {
            throw new DatoInvalidoException("El precio anterior debe ser positivo");
        }
        return actual.divide(anterior, MathContext.DECIMAL64)
                .subtract(BigDecimal.ONE)
                .multiply(CIEN)
                .setScale(DECIMALES, RoundingMode.HALF_UP);
    }
}
