package com.formula11.model.mercado;

import com.formula11.model.excepciones.CantidadInsuficienteException;
import com.formula11.model.excepciones.DatoInvalidoException;
import com.formula11.model.excepciones.OfertaCerradaException;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import com.formula11.model.jugadores.Jugador;
import com.formula11.model.usuarios.Usuario;

/**
 * Oferta del mercado P2P (feature 019): un usuario publica que compra o vende tokens de un jugador a un precio.
 * Otro usuario la acepta, entera o en partes, hasta que la cantidad pendiente llega a cero o el publicador la cancela.
 */
@Entity
@Table(name = "ofertas")
public class Oferta {
    public enum Tipo { COMPRA, VENTA }
    public enum Estado { ABIERTA, COMPLETADA, CANCELADA }

    /** El precio de una oferta puede apartarse hasta un 50% de la cotización vigente al publicarla. */
    public static final BigDecimal MARGEN_PRECIO = new BigDecimal("0.50");
    public static final int CANTIDAD_MAXIMA = 100;
    private static final int SCALE = 4;

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    // EAGER: la consulta con lock trae la oferta sola y Hibernate carga publicador y jugador con selects aparte, así el
    // lock queda en la fila de la oferta (no en el jugador) y la respuesta se arma fuera de la transacción sin proxies.
    // Los listados los traen con join fetch.
    @ManyToOne(fetch = FetchType.EAGER, optional = false) @JoinColumn(name = "usuario_id", nullable = false) private Usuario usuario;
    @ManyToOne(fetch = FetchType.EAGER, optional = false) @JoinColumn(name = "jugador_id", nullable = false) private Jugador jugador;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private Tipo tipo;
    @Column(name = "cantidad_total", nullable = false) private int cantidadTotal;
    @Column(name = "cantidad_pendiente", nullable = false) private int cantidadPendiente;
    @Column(name = "precio_unitario", nullable = false, precision = 19, scale = SCALE) private BigDecimal precioUnitario;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12) private Estado estado;
    @Column(name = "fecha_creacion", nullable = false) private Instant fechaCreacion;
    @Column(name = "fecha_cierre") private Instant fechaCierre;

    protected Oferta() { }

    public Oferta(Usuario usuario, Jugador jugador, Tipo tipo, int cantidad, BigDecimal precioUnitario, Instant fecha) {
        this.usuario = DatoInvalidoException.requerido(usuario, "El usuario es obligatorio");
        this.jugador = DatoInvalidoException.requerido(jugador, "El jugador es obligatorio");
        this.tipo = DatoInvalidoException.requerido(tipo, "El tipo de oferta es obligatorio");
        this.fechaCreacion = DatoInvalidoException.requerido(fecha, "La fecha de la oferta es obligatoria");
        if (cantidad < 1 || cantidad > CANTIDAD_MAXIMA) {
            throw new DatoInvalidoException("La cantidad debe estar entre 1 y " + CANTIDAD_MAXIMA);
        }
        if (precioUnitario == null || precioUnitario.signum() <= 0) {
            throw new DatoInvalidoException("El precio unitario debe ser positivo");
        }
        if (precioUnitario.stripTrailingZeros().scale() > SCALE) {
            throw new DatoInvalidoException("El precio unitario admite hasta " + SCALE + " decimales");
        }
        this.cantidadTotal = cantidad;
        this.cantidadPendiente = cantidad;
        this.precioUnitario = precioUnitario.setScale(SCALE, RoundingMode.HALF_UP);
        this.estado = Estado.ABIERTA;
    }

    /** true si el precio está entre el 50% y el 150% de la cotización de referencia (bordes incluidos). */
    public static boolean precioEnBanda(BigDecimal precio, BigDecimal referencia) {
        if (precio == null || referencia == null || referencia.signum() <= 0) {
            return false;
        }
        return precio.compareTo(precioMinimo(referencia)) >= 0 && precio.compareTo(precioMaximo(referencia)) <= 0;
    }

    public static BigDecimal precioMinimo(BigDecimal referencia) {
        return referencia.multiply(BigDecimal.ONE.subtract(MARGEN_PRECIO)).setScale(SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal precioMaximo(BigDecimal referencia) {
        return referencia.multiply(BigDecimal.ONE.add(MARGEN_PRECIO)).setScale(SCALE, RoundingMode.HALF_UP);
    }

    /** Descuenta tokens de la cantidad pendiente; al llegar a cero la oferta queda completada. */
    public void aceptar(int cantidad, Instant fecha) {
        verificarAbierta();
        if (cantidad <= 0) throw new DatoInvalidoException("La cantidad debe ser positiva");
        if (cantidad > cantidadPendiente) {
            throw new CantidadInsuficienteException("La oferta solo tiene " + cantidadPendiente + " tokens pendientes");
        }
        cantidadPendiente -= cantidad;
        if (cantidadPendiente == 0) {
            cerrar(Estado.COMPLETADA, fecha);
        }
    }

    public void cancelar(Instant fecha) {
        verificarAbierta();
        cerrar(Estado.CANCELADA, fecha);
    }

    /** Importe de una cantidad de tokens al precio de la oferta. */
    public BigDecimal importe(int cantidad) {
        return precioUnitario.multiply(BigDecimal.valueOf(cantidad)).setScale(SCALE, RoundingMode.HALF_UP);
    }

    public BigDecimal importePendiente() {
        return importe(cantidadPendiente);
    }

    public boolean estaAbierta() {
        return estado == Estado.ABIERTA;
    }

    public boolean esDe(Long usuarioId) {
        return usuario.getId() != null && usuario.getId().equals(usuarioId);
    }

    private void verificarAbierta() {
        if (!estaAbierta()) {
            throw new OfertaCerradaException("La oferta ya no está abierta");
        }
    }

    private void cerrar(Estado nuevo, Instant fecha) {
        this.estado = nuevo;
        this.fechaCierre = DatoInvalidoException.requerido(fecha, "La fecha de cierre es obligatoria");
    }

    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public Jugador getJugador() { return jugador; }
    public Tipo getTipo() { return tipo; }
    public int getCantidadTotal() { return cantidadTotal; }
    public int getCantidadPendiente() { return cantidadPendiente; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public Estado getEstado() { return estado; }
    public Instant getFechaCreacion() { return fechaCreacion; }
    public Instant getFechaCierre() { return fechaCierre; }
}
