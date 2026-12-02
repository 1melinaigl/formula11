package com.formula11.model.excepciones;

public class DatoInvalidoException extends RuntimeException {
    public DatoInvalidoException(String mensaje) {
        super(mensaje);
    }

    public DatoInvalidoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }

    public static <T> T requerido(T valor, String mensaje) {
        if (valor == null) {
            throw new DatoInvalidoException(mensaje);
        }
        return valor;
    }
}
