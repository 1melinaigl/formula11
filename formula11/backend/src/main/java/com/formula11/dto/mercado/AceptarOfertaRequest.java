package com.formula11.dto.mercado;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Cuerpo de POST /api/ofertas/{ofertaId}/aceptar (feature 019). Quien acepta es el usuario del JWT. */
public record AceptarOfertaRequest(
        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 1, message = "La cantidad debe ser al menos 1")
        @Max(value = 100, message = "La cantidad no puede superar 100") Integer cantidad
) { }
