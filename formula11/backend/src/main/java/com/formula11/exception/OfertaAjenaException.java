package com.formula11.exception;

public class OfertaAjenaException extends RuntimeException {
    public OfertaAjenaException() {
        super("La oferta es de otro usuario");
    }
}
