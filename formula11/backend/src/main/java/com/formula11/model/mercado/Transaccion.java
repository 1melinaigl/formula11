package com.formula11.model.mercado;

import com.formula11.model.excepciones.DatoInvalidoException;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import com.formula11.model.jugadores.Jugador;
import com.formula11.model.usuarios.Usuario;

@Entity
@Table(name = "transacciones")
public class Transaccion {
    public enum Tipo { COMPRA, VENTA }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private Tipo tipo;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "usuario_id") private Usuario usuario;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "jugador_id") private Jugador jugador;
    @Column(nullable = false) private int cantidad;
    @Column(name = "precio_unitario", nullable = false, precision = 19, scale = 4) private BigDecimal precioUnitario;
    @Column(nullable = false, precision = 19, scale = 4) private BigDecimal total;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "contraparte_id") private Usuario contraparte;
    @Column(nullable = false) private Instant fecha;
    private String estrategia;
    @Column(name = "version_cotizacion") private Integer versionCotizacion;
    /** Oferta P2P que originó la operación (feature 019); null en las operaciones con el superusuario. */
    @Column(name = "oferta_id") private Long ofertaId;
    protected Transaccion() { }
    public Transaccion(Tipo tipo, Usuario usuario, Jugador jugador, int cantidad, BigDecimal precioUnitario,
                       Usuario contraparte, Instant fecha, String estrategia, Integer versionCotizacion) {
        this(tipo, usuario, jugador, cantidad, precioUnitario, contraparte, fecha, estrategia, versionCotizacion, null);
    }
    /** Operación P2P: al precio de la oferta, sin estrategia ni versión de cotización. */
    public static Transaccion deOferta(Tipo tipo, Usuario usuario, Jugador jugador, int cantidad, BigDecimal precioUnitario,
                                       Usuario contraparte, Instant fecha, Long ofertaId) {
        DatoInvalidoException.requerido(ofertaId, "La oferta de la transacción es obligatoria");
        return new Transaccion(tipo, usuario, jugador, cantidad, precioUnitario, contraparte, fecha, null, null, ofertaId);
    }
    private Transaccion(Tipo tipo, Usuario usuario, Jugador jugador, int cantidad, BigDecimal precioUnitario,
                        Usuario contraparte, Instant fecha, String estrategia, Integer versionCotizacion, Long ofertaId) {
        if (tipo == null || usuario == null || jugador == null || contraparte == null || fecha == null) throw new DatoInvalidoException("La transacción está incompleta");
        if (cantidad <= 0) throw new DatoInvalidoException("La cantidad debe ser positiva");
        this.tipo = tipo; this.usuario = usuario; this.jugador = jugador; this.cantidad = cantidad;
        this.precioUnitario = dinero(precioUnitario); this.total = dinero(this.precioUnitario.multiply(BigDecimal.valueOf(cantidad)));
        this.contraparte = contraparte; this.fecha = fecha; this.estrategia = estrategia; this.versionCotizacion = versionCotizacion;
        this.ofertaId = ofertaId;
    }
    private static BigDecimal dinero(BigDecimal valor) {
        if (valor == null || valor.signum() < 0) throw new DatoInvalidoException("El importe no puede ser negativo");
        return valor.setScale(4, RoundingMode.HALF_UP);
    }
    public Long getId() { return id; }
    public Tipo getTipo() { return tipo; }
    public Usuario getUsuario() { return usuario; }
    public Jugador getJugador() { return jugador; }
    public int getCantidad() { return cantidad; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public BigDecimal getTotal() { return total; }
    public Instant getFecha() { return fecha; }
    public Usuario getContraparte() { return contraparte; }
    public String getEstrategia() { return estrategia; }
    public Integer getVersionCotizacion() { return versionCotizacion; }
    public Long getOfertaId() { return ofertaId; }
}
