package com.formula11.model.excepciones;

/**
 * Se quiso aceptar o cancelar una oferta P2P que ya no está abierta (completada o cancelada).
 * Excepción propia del modelo; el handler web la responde con 409.
 */
public class OfertaCerradaException extends RuntimeException {
    public OfertaCerradaException(String mensaje) {
        super(mensaje);
    }
}
