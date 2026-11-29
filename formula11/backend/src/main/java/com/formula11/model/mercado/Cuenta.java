package com.formula11.model.mercado;

import com.formula11.model.excepciones.DatoInvalidoException;
import com.formula11.model.excepciones.CantidadInsuficienteException;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import com.formula11.model.usuarios.Usuario;

@Entity
@Table(name = "cuentas")
public class Cuenta {
    private static final int SCALE = 4;
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, unique = true) private Usuario usuario;
    @Column(nullable = false, precision = 19, scale = SCALE) private BigDecimal saldo;
    /** Parte del saldo comprometida en ofertas de compra P2P abiertas (feature 019). Sigue siendo del usuario. */
    @Column(name = "saldo_reservado", nullable = false, precision = 19, scale = SCALE)
    private BigDecimal saldoReservado = BigDecimal.ZERO.setScale(SCALE);
    protected Cuenta() { }
    public Cuenta(Usuario usuario, BigDecimal saldoInicial) {
        this.usuario = DatoInvalidoException.requerido(usuario, "El usuario es obligatorio");
        this.saldo = dineroNoNegativo(saldoInicial);
    }
    /** Debita del saldo disponible: lo reservado en ofertas no se puede gastar. */
    public void debitar(BigDecimal importe) {
        BigDecimal valor = dineroNoNegativo(importe);
        if (getSaldoDisponible().compareTo(valor) < 0) throw new CantidadInsuficienteException("El saldo es insuficiente");
        saldo = saldo.subtract(valor).setScale(SCALE, RoundingMode.HALF_UP);
    }
    public void acreditar(BigDecimal importe) { saldo = saldo.add(dineroNoNegativo(importe)).setScale(SCALE, RoundingMode.HALF_UP); }
    /** Compromete parte del saldo disponible en una oferta de compra. */
    public void reservar(BigDecimal importe) {
        BigDecimal valor = dineroNoNegativo(importe);
        if (getSaldoDisponible().compareTo(valor) < 0) throw new CantidadInsuficienteException("El saldo disponible es insuficiente");
        saldoReservado = saldoReservado.add(valor).setScale(SCALE, RoundingMode.HALF_UP);
    }
    /** Devuelve al disponible un importe reservado (al cancelar una oferta de compra). */
    public void liberar(BigDecimal importe) {
        BigDecimal valor = dineroNoNegativo(importe);
        if (saldoReservado.compareTo(valor) < 0) throw new DatoInvalidoException("No se puede liberar más saldo del reservado");
        saldoReservado = saldoReservado.subtract(valor).setScale(SCALE, RoundingMode.HALF_UP);
    }
    /** Paga con saldo reservado: baja el saldo y la reserva en el mismo importe (al aceptarse una oferta de compra). */
    public void debitarReservado(BigDecimal importe) {
        BigDecimal valor = dineroNoNegativo(importe);
        if (saldoReservado.compareTo(valor) < 0) throw new CantidadInsuficienteException("El saldo reservado es insuficiente");
        saldoReservado = saldoReservado.subtract(valor).setScale(SCALE, RoundingMode.HALF_UP);
        saldo = saldo.subtract(valor).setScale(SCALE, RoundingMode.HALF_UP);
    }
    public BigDecimal getSaldoDisponible() { return saldo.subtract(saldoReservado).setScale(SCALE, RoundingMode.HALF_UP); }
    public BigDecimal getSaldoReservado() { return saldoReservado; }
    private static BigDecimal dineroNoNegativo(BigDecimal valor) {
        if (valor == null || valor.signum() < 0) throw new DatoInvalidoException("El saldo no puede ser negativo");
        return valor.setScale(SCALE, RoundingMode.HALF_UP);
    }
    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public BigDecimal getSaldo() { return saldo; }
}
