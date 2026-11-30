package com.formula11.unit.model.mercado;

import com.formula11.model.excepciones.CantidadInsuficienteException;
import com.formula11.model.excepciones.DatoInvalidoException;
import com.formula11.model.excepciones.OfertaCerradaException;
import com.formula11.model.jugadores.Jugador;
import com.formula11.model.jugadores.Liga;
import com.formula11.model.mercado.Oferta;
import com.formula11.model.usuarios.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reglas de una oferta P2P (feature 019), sin framework ni base de datos. */
class OfertaTest {
    private static final Instant CREACION = Instant.parse("2026-11-28T12:00:00Z");
    private static final Instant CIERRE = Instant.parse("2026-11-28T13:00:00Z");
    private Usuario usuario;
    private Jugador jugador;

    @BeforeEach
    void preparar() {
        usuario = new Usuario("Ana", "ana-oferta@example.com", "hash");
        ReflectionTestUtils.setField(usuario, "id", 7L);
        jugador = new Jugador("Barella", "Inter", Liga.SERIE_A, "MED");
    }

    private Oferta oferta(int cantidad, String precio) {
        return new Oferta(usuario, jugador, Oferta.Tipo.COMPRA, cantidad, new BigDecimal(precio), CREACION);
    }

    @Test
    void nuevaOfertaQuedaAbiertaConTodoPendiente() {
        Oferta oferta = oferta(5, "1.2");

        assertEquals(Oferta.Estado.ABIERTA, oferta.getEstado());
        assertEquals(5, oferta.getCantidadTotal());
        assertEquals(5, oferta.getCantidadPendiente());
        assertEquals(new BigDecimal("1.2000"), oferta.getPrecioUnitario());
        assertEquals(CREACION, oferta.getFechaCreacion());
        assertNull(oferta.getFechaCierre());
        assertTrue(oferta.estaAbierta());
        assertTrue(oferta.esDe(7L));
        assertFalse(oferta.esDe(8L));
    }

    @Test
    void rechazaDatosInvalidos() {
        assertThrows(DatoInvalidoException.class, () -> oferta(0, "1"));
        assertThrows(DatoInvalidoException.class, () -> oferta(101, "1"));
        assertThrows(DatoInvalidoException.class, () -> oferta(1, "0"));
        assertThrows(DatoInvalidoException.class, () -> oferta(1, "-1"));
        assertThrows(DatoInvalidoException.class, () -> oferta(1, "1.00001"));
        assertThrows(DatoInvalidoException.class,
                () -> new Oferta(usuario, jugador, null, 1, BigDecimal.ONE, CREACION));
        assertThrows(DatoInvalidoException.class,
                () -> new Oferta(usuario, null, Oferta.Tipo.VENTA, 1, BigDecimal.ONE, CREACION));
    }

    @Test
    void bandaDePrecioIncluyeLosBordes() {
        BigDecimal referencia = new BigDecimal("1.2");

        assertTrue(Oferta.precioEnBanda(new BigDecimal("0.6"), referencia));
        assertTrue(Oferta.precioEnBanda(new BigDecimal("1.8"), referencia));
        assertTrue(Oferta.precioEnBanda(new BigDecimal("1.2"), referencia));
        assertFalse(Oferta.precioEnBanda(new BigDecimal("0.5999"), referencia));
        assertFalse(Oferta.precioEnBanda(new BigDecimal("1.8001"), referencia));
        assertFalse(Oferta.precioEnBanda(BigDecimal.ONE, null));
        assertEquals(new BigDecimal("0.6000"), Oferta.precioMinimo(referencia));
        assertEquals(new BigDecimal("1.8000"), Oferta.precioMaximo(referencia));
    }

    @Test
    void aceptarParcialDejaLaOfertaAbierta() {
        Oferta oferta = oferta(5, "1.2");

        oferta.aceptar(2, CIERRE);

        assertEquals(3, oferta.getCantidadPendiente());
        assertEquals(Oferta.Estado.ABIERTA, oferta.getEstado());
        assertNull(oferta.getFechaCierre());
    }

    @Test
    void aceptarElRestoLaCompleta() {
        Oferta oferta = oferta(5, "1.2");
        oferta.aceptar(2, CREACION);

        oferta.aceptar(3, CIERRE);

        assertEquals(0, oferta.getCantidadPendiente());
        assertEquals(Oferta.Estado.COMPLETADA, oferta.getEstado());
        assertEquals(CIERRE, oferta.getFechaCierre());
    }

    @Test
    void noSePuedeAceptarMasQueLaPendiente() {
        Oferta oferta = oferta(3, "1");

        CantidadInsuficienteException error = assertThrows(CantidadInsuficienteException.class, () -> oferta.aceptar(4, CIERRE));
        assertEquals("La oferta solo tiene 3 tokens pendientes", error.getMessage());
        assertThrows(DatoInvalidoException.class, () -> oferta.aceptar(0, CIERRE));
    }

    @Test
    void cancelarCierraLaOferta() {
        Oferta oferta = oferta(3, "1");

        oferta.cancelar(CIERRE);

        assertEquals(Oferta.Estado.CANCELADA, oferta.getEstado());
        assertEquals(CIERRE, oferta.getFechaCierre());
        assertEquals(3, oferta.getCantidadPendiente());
    }

    @Test
    void unaOfertaCerradaNoSeAceptaNiSeCancela() {
        Oferta cancelada = oferta(3, "1");
        cancelada.cancelar(CIERRE);
        Oferta completada = oferta(1, "1");
        completada.aceptar(1, CIERRE);

        assertThrows(OfertaCerradaException.class, () -> cancelada.aceptar(1, CIERRE));
        assertThrows(OfertaCerradaException.class, () -> cancelada.cancelar(CIERRE));
        assertThrows(OfertaCerradaException.class, () -> completada.aceptar(1, CIERRE));
        assertThrows(OfertaCerradaException.class, () -> completada.cancelar(CIERRE));
    }

    @Test
    void importesConCuatroDecimales() {
        Oferta oferta = oferta(7, "1.3333");

        assertEquals(new BigDecimal("9.3331"), oferta.importe(7));
        assertEquals(new BigDecimal("9.3331"), oferta.importePendiente());
        oferta.aceptar(3, CIERRE);
        assertEquals(new BigDecimal("5.3332"), oferta.importePendiente());
        assertEquals(new BigDecimal("3.9999"), oferta.importe(3));
    }
}
