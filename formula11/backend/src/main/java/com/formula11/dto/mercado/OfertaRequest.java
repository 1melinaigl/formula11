package com.formula11.dto.mercado;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

/** Cuerpo de POST /api/ofertas (feature 019). El publicador es el usuario del JWT. */
public record OfertaRequest(
        @NotNull(message = "El jugador es obligatorio") Long jugadorId,
        @NotNull(message = "El tipo de oferta es obligatorio")
        @Pattern(regexp = "COMPRA|VENTA", message = "El tipo de oferta debe ser COMPRA o VENTA") String tipo,
        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 1, message = "La cantidad debe ser al menos 1")
        @Max(value = 100, message = "La cantidad no puede superar 100") Integer cantidad,
        @NotNull(message = "El precio unitario es obligatorio")
        @DecimalMin(value = "0.0001", message = "El precio unitario debe ser positivo")
        @Digits(integer = 15, fraction = 4, message = "El precio unitario admite hasta 4 decimales") BigDecimal precioUnitario
) { }
