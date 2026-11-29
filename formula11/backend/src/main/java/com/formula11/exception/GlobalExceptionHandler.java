package com.formula11.exception;

import com.formula11.adapter.footballdata.FootballDataException;
import com.formula11.model.excepciones.CantidadInsuficienteException;
import com.formula11.model.excepciones.DatoInvalidoException;
import com.formula11.model.excepciones.OfertaCerradaException;
import com.formula11.service.usuarios.UsuarioService;
import com.formula11.config.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import jakarta.validation.ConstraintViolationException;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.NoSuchElementException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> accesoDenegado(AccessDeniedException exception, HttpServletRequest request) {
        return responder(HttpStatus.FORBIDDEN, "No tiene permisos para realizar esta operación", request);
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<ErrorResponse> noEncontrado(NoSuchElementException exception, HttpServletRequest request) {
        return responder(HttpStatus.NOT_FOUND, exception.getMessage(), request);
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> validacion(MethodArgumentNotValidException exception, HttpServletRequest request) {
        String mensaje = exception.getBindingResult().getFieldErrors().stream().findFirst()
                .map(error -> error.getDefaultMessage()).orElse("La solicitud no es válida");
        return responder(HttpStatus.BAD_REQUEST, mensaje, request);
    }

    @ExceptionHandler({IllegalArgumentException.class})
    public ResponseEntity<ErrorResponse> argumento(IllegalArgumentException exception, HttpServletRequest request) {
        return responder(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
    }

    /** Invariante del dominio violada por un dato (excepción propia del modelo). */
    @ExceptionHandler(DatoInvalidoException.class)
    public ResponseEntity<ErrorResponse> datoInvalido(DatoInvalidoException exception, HttpServletRequest request) {
        return responder(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
    }

    /** El modelo rechaza una operación por falta de créditos o de tokens. */
    @ExceptionHandler(CantidadInsuficienteException.class)
    public ResponseEntity<ErrorResponse> cantidadInsuficiente(CantidadInsuficienteException exception, HttpServletRequest request) {
        return responder(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> conflicto(IllegalStateException exception, HttpServletRequest request) {
        return responder(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> tipoDeArgumento(MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        return responder(HttpStatus.BAD_REQUEST, "El parámetro " + exception.getName() + " no es válido", request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> restriccion(ConstraintViolationException exception,
                                                       HttpServletRequest request) {
        return responder(HttpStatus.BAD_REQUEST, "La solicitud no es válida", request);
    }

    @ExceptionHandler(UsuarioService.EmailDuplicadoException.class)
    public ResponseEntity<ErrorResponse> duplicado(UsuarioService.EmailDuplicadoException exception, HttpServletRequest request) {
        return responder(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    @ExceptionHandler(SuperusuarioNoOperaException.class)
    public ResponseEntity<ErrorResponse> superusuario(SuperusuarioNoOperaException exception, HttpServletRequest request) {
        return responder(HttpStatus.FORBIDDEN, exception.getMessage(), request);
    }

    @ExceptionHandler(SoloSuperusuarioException.class)
    public ResponseEntity<ErrorResponse> soloSuperusuario(SoloSuperusuarioException exception, HttpServletRequest request) {
        return responder(HttpStatus.FORBIDDEN, exception.getMessage(), request);
    }

    @ExceptionHandler(AccesoPortfolioDenegadoException.class)
    public ResponseEntity<ErrorResponse> accesoPortfolio(AccesoPortfolioDenegadoException exception, HttpServletRequest request) {
        return responder(HttpStatus.FORBIDDEN, exception.getMessage(), request);
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorResponse> noEncontrado(RecursoNoEncontradoException exception, HttpServletRequest request) {
        return responder(HttpStatus.NOT_FOUND, exception.getMessage(), request);
    }

    @ExceptionHandler(ConflictoMercadoException.class)
    public ResponseEntity<ErrorResponse> conflicto(ConflictoMercadoException exception, HttpServletRequest request) {
        return responder(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    @ExceptionHandler(OfertaCerradaException.class)
    public ResponseEntity<ErrorResponse> ofertaCerrada(OfertaCerradaException exception, HttpServletRequest request) {
        return responder(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    @ExceptionHandler(OfertaAjenaException.class)
    public ResponseEntity<ErrorResponse> ofertaAjena(OfertaAjenaException exception, HttpServletRequest request) {
        return responder(HttpStatus.FORBIDDEN, exception.getMessage(), request);
    }

    @ExceptionHandler(OperacionNoValidaException.class)
    public ResponseEntity<ErrorResponse> operacionNoValida(OperacionNoValidaException exception, HttpServletRequest request) {
        return responder(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage(), request);
    }

    @ExceptionHandler(CredencialesInvalidasException.class)
    public ResponseEntity<ErrorResponse> credencialesInvalidas(CredencialesInvalidasException exception, HttpServletRequest request) {
        return responder(HttpStatus.UNAUTHORIZED, exception.getMessage(), request);
    }

    @ExceptionHandler(FootballDataException.class)
    public ResponseEntity<ErrorResponse> proveedor(FootballDataException exception, HttpServletRequest request) {
        HttpStatus status = switch (exception.getTipo()) {
            case NO_CONFIGURADO, TIMEOUT -> HttpStatus.SERVICE_UNAVAILABLE;
            case LIMITE -> HttpStatus.TOO_MANY_REQUESTS;
            case NO_AUTORIZADO, PROVEEDOR, RESPUESTA_INVALIDA -> HttpStatus.BAD_GATEWAY;
        };
        return responder(status, exception.getMessage(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> inesperado(Exception exception, HttpServletRequest request) {
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error interno", request);
    }

    private ResponseEntity<ErrorResponse> responder(HttpStatus status, String mensaje, HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ErrorResponse(mensaje, Instant.now(), MDC.get(CorrelationIdFilter.MDC_KEY)));
    }
}
