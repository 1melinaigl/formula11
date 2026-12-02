package com.formula11.service.cotizaciones;

import java.time.LocalDate;

public record RangoRecalculo(LocalDate desde, LocalDate hasta) {
    public boolean esValido() {
        return (desde == null && hasta == null) || (desde != null && hasta != null && !desde.isAfter(hasta));
    }
}
