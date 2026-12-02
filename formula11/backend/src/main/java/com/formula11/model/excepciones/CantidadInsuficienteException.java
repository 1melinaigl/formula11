package com.formula11.model.excepciones;

public class CantidadInsuficienteException extends RuntimeException {
    public CantidadInsuficienteException(String mensaje) {
        super(mensaje);
    }
}
