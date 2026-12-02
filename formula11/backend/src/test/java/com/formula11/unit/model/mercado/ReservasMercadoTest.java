package com.formula11.unit.model.mercado;

import com.formula11.model.excepciones.CantidadInsuficienteException;
import com.formula11.model.excepciones.DatoInvalidoException;
import com.formula11.model.jugadores.Jugador;
import com.formula11.model.jugadores.Liga;
import com.formula11.model.mercado.Cuenta;
import com.formula11.model.mercado.Tenencia;
import com.formula11.model.usuarios.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReservasMercadoTest {
    private Cuenta cuenta;
    private Tenencia tenencia;

    @BeforeEach
    void preparar() {
        Usuario usuario = new Usuario("Ana", "ana-reservas@example.com", "hash");
        Jugador jugador = new Jugador("Barella", "Inter", Liga.SERIE_A, "MED");
        cuenta = new Cuenta(usuario, new BigDecimal("100"));
        tenencia = new Tenencia(usuario, jugador, 10, new BigDecimal("1.5"));
    }

    @Test
    void sinReservasLoDisponibleEsElTotal() {
        assertEquals(new BigDecimal("100.0000"), cuenta.getSaldoDisponible());
        assertEquals(new BigDecimal("0.0000"), cuenta.getSaldoReservado());
        assertEquals(10, tenencia.getDisponible());
        assertEquals(0, tenencia.getCantidadReservada());
    }

    @Test
    void reservarSaldoBajaElDisponibleSinTocarElSaldo() {
        cuenta.reservar(new BigDecimal("30.5"));

        assertEquals(new BigDecimal("100.0000"), cuenta.getSaldo());
        assertEquals(new BigDecimal("30.5000"), cuenta.getSaldoReservado());
        assertEquals(new BigDecimal("69.5000"), cuenta.getSaldoDisponible());
    }

    @Test
    void noSePuedeReservarNiDebitarMasQueElDisponible() {
        cuenta.reservar(new BigDecimal("80"));

        BigDecimal reservaExcesiva = new BigDecimal("20.0001");
        assertThrows(CantidadInsuficienteException.class, () -> cuenta.reservar(reservaExcesiva));
        BigDecimal debitoExcesivo = new BigDecimal("21");
        assertThrows(CantidadInsuficienteException.class, () -> cuenta.debitar(debitoExcesivo));
        cuenta.debitar(new BigDecimal("20"));
        assertEquals(new BigDecimal("80.0000"), cuenta.getSaldo());
        assertEquals(new BigDecimal("0.0000"), cuenta.getSaldoDisponible());
    }

    @Test
    void liberarDevuelveAlDisponibleYNoPuedeSuperarLoReservado() {
        cuenta.reservar(new BigDecimal("10"));
        cuenta.liberar(new BigDecimal("4"));

        assertEquals(new BigDecimal("6.0000"), cuenta.getSaldoReservado());
        BigDecimal importeExcesivo = new BigDecimal("6.0001");
        assertThrows(DatoInvalidoException.class, () -> cuenta.liberar(importeExcesivo));
    }

    @Test
    void debitarReservadoBajaSaldoYReservaEnElMismoImporte() {
        cuenta.reservar(new BigDecimal("12"));
        cuenta.debitarReservado(new BigDecimal("5"));

        assertEquals(new BigDecimal("95.0000"), cuenta.getSaldo());
        assertEquals(new BigDecimal("7.0000"), cuenta.getSaldoReservado());
        assertEquals(new BigDecimal("88.0000"), cuenta.getSaldoDisponible());
        BigDecimal importeExcesivo = new BigDecimal("7.0001");
        assertThrows(CantidadInsuficienteException.class, () -> cuenta.debitarReservado(importeExcesivo));
    }

    @Test
    void reservarTokensBajaElDisponibleSinTocarLaCantidad() {
        tenencia.reservar(4);

        assertEquals(10, tenencia.getCantidad());
        assertEquals(4, tenencia.getCantidadReservada());
        assertEquals(6, tenencia.getDisponible());
    }

    @Test
    void noSePuedeReservarNiVenderTokensReservados() {
        tenencia.reservar(7);

        assertThrows(CantidadInsuficienteException.class, () -> tenencia.reservar(4));
        assertThrows(CantidadInsuficienteException.class, () -> tenencia.vender(4));
        tenencia.vender(3);
        assertEquals(7, tenencia.getCantidad());
        assertEquals(0, tenencia.getDisponible());
    }

    @Test
    void liberarYEntregarTokensReservados() {
        tenencia.reservar(5);
        tenencia.liberar(1);
        tenencia.entregarReservados(3);

        assertEquals(7, tenencia.getCantidad());
        assertEquals(1, tenencia.getCantidadReservada());
        assertThrows(DatoInvalidoException.class, () -> tenencia.liberar(2));
        assertThrows(CantidadInsuficienteException.class, () -> tenencia.entregarReservados(2));
    }

    @Test
    void entregarReservadosNoCambiaElPrecioPromedio() {
        tenencia.reservar(2);
        tenencia.entregarReservados(2);

        assertEquals(new BigDecimal("1.5000"), tenencia.getPrecioPromedio());
    }

    @Test
    void cantidadesNoPositivasSonInvalidas() {
        assertThrows(DatoInvalidoException.class, () -> tenencia.reservar(0));
        assertThrows(DatoInvalidoException.class, () -> tenencia.liberar(-1));
        assertThrows(DatoInvalidoException.class, () -> tenencia.entregarReservados(0));
        BigDecimal importeNegativo = new BigDecimal("-1");
        assertThrows(DatoInvalidoException.class, () -> cuenta.reservar(importeNegativo));
    }
}
