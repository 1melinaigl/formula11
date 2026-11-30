package com.formula11.model.mercado;

import com.formula11.model.excepciones.DatoInvalidoException;
import com.formula11.model.excepciones.CantidadInsuficienteException;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import com.formula11.model.jugadores.Jugador;
import com.formula11.model.usuarios.Usuario;

@Entity
@Table(name = "tenencias", uniqueConstraints = @UniqueConstraint(columnNames = {"usuario_id", "jugador_id"}))
public class Tenencia {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "usuario_id", nullable = false) private Usuario usuario;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "jugador_id", nullable = false) private Jugador jugador;
    @Column(nullable = false) private int cantidad;
    @Column(name = "precio_promedio", nullable = false, precision = 19, scale = 4) private BigDecimal precioPromedio;
    /** Tokens comprometidos en ofertas de venta P2P abiertas (feature 019). Siguen siendo del usuario. */
    @Column(name = "cantidad_reservada", nullable = false) private int cantidadReservada;
    protected Tenencia() { }
    public Tenencia(Usuario usuario, Jugador jugador, int cantidad, BigDecimal precioPromedio) {
        this.usuario = DatoInvalidoException.requerido(usuario, "El usuario es obligatorio");
        this.jugador = DatoInvalidoException.requerido(jugador, "El jugador es obligatorio");
        if (cantidad < 0) throw new DatoInvalidoException("La cantidad no puede ser negativa");
        this.cantidad = cantidad; this.precioPromedio = dineroNoNegativo(precioPromedio);
    }
    public void comprar(int cantidad, BigDecimal precio) {
        if (cantidad <= 0) throw new DatoInvalidoException("La cantidad debe ser positiva");
        BigDecimal p = dineroNoNegativo(precio);
        BigDecimal anterior = precioPromedio.multiply(BigDecimal.valueOf(this.cantidad));
        this.cantidad += cantidad;
        this.precioPromedio = anterior.add(p.multiply(BigDecimal.valueOf(cantidad)))
                .divide(BigDecimal.valueOf(this.cantidad), 4, RoundingMode.HALF_UP);
    }
    /** Vende tokens disponibles: los reservados en ofertas de venta no se pueden vender por otro lado. */
    public void vender(int cantidad) {
        if (cantidad <= 0) throw new DatoInvalidoException("La cantidad debe ser positiva");
        if (getDisponible() < cantidad) throw new CantidadInsuficienteException("La tenencia es insuficiente");
        this.cantidad -= cantidad;
    }
    /** Compromete tokens disponibles en una oferta de venta. */
    public void reservar(int cantidad) {
        if (cantidad <= 0) throw new DatoInvalidoException("La cantidad debe ser positiva");
        if (getDisponible() < cantidad) throw new CantidadInsuficienteException("Los tokens disponibles son insuficientes");
        this.cantidadReservada += cantidad;
    }
    /** Devuelve al disponible tokens reservados (al cancelar una oferta de venta). */
    public void liberar(int cantidad) {
        if (cantidad <= 0) throw new DatoInvalidoException("La cantidad debe ser positiva");
        if (cantidadReservada < cantidad) throw new DatoInvalidoException("No se pueden liberar más tokens de los reservados");
        this.cantidadReservada -= cantidad;
    }
    /** Entrega tokens reservados al comprador de una oferta de venta: baja la cantidad y la reserva. */
    public void entregarReservados(int cantidad) {
        if (cantidad <= 0) throw new DatoInvalidoException("La cantidad debe ser positiva");
        if (cantidadReservada < cantidad) throw new CantidadInsuficienteException("Los tokens reservados son insuficientes");
        this.cantidadReservada -= cantidad;
        this.cantidad -= cantidad;
    }
    public int getDisponible() { return cantidad - cantidadReservada; }
    public int getCantidadReservada() { return cantidadReservada; }
    private static BigDecimal dineroNoNegativo(BigDecimal valor) {
        if (valor == null || valor.signum() < 0) throw new DatoInvalidoException("El precio promedio no puede ser negativo");
        return valor.setScale(4, RoundingMode.HALF_UP);
    }
    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public Jugador getJugador() { return jugador; }
    public int getCantidad() { return cantidad; }
    public BigDecimal getPrecioPromedio() { return precioPromedio; }
}
