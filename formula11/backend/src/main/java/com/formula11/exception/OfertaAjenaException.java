package com.formula11.exception;

/** Un usuario quiso cancelar una oferta P2P publicada por otro usuario (feature 019). Se responde 403. */
public class OfertaAjenaException extends RuntimeException {
    public OfertaAjenaException() {
        super("La oferta es de otro usuario");
    }
}
