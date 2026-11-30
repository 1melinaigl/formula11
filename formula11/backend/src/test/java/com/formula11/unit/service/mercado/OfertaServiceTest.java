package com.formula11.unit.service.mercado;

import com.formula11.exception.ConflictoMercadoException;
import com.formula11.exception.OfertaAjenaException;
import com.formula11.exception.OperacionNoValidaException;
import com.formula11.exception.RecursoNoEncontradoException;
import com.formula11.exception.SuperusuarioNoOperaException;
import com.formula11.model.jugadores.Jugador;
import com.formula11.model.jugadores.Liga;
import com.formula11.model.mercado.AuditoriaMercado;
import com.formula11.model.mercado.Cuenta;
import com.formula11.model.mercado.Oferta;
import com.formula11.model.mercado.Tenencia;
import com.formula11.model.mercado.Transaccion;
import com.formula11.model.usuarios.Rol;
import com.formula11.model.usuarios.Usuario;
import com.formula11.observabilidad.MetricasNegocio;
import com.formula11.observabilidad.TipoOperacionMercado;
import com.formula11.persistence.jugadores.JugadorRepository;
import com.formula11.persistence.mercado.AuditoriaMercadoRepository;
import com.formula11.persistence.mercado.CuentaRepository;
import com.formula11.persistence.mercado.OfertaRepository;
import com.formula11.persistence.mercado.TenenciaRepository;
import com.formula11.persistence.mercado.TransaccionRepository;
import com.formula11.persistence.usuarios.UsuarioRepository;
import com.formula11.service.cotizaciones.CotizacionVigentePort;
import com.formula11.service.mercado.OfertaService;
import com.formula11.service.mercado.ResultadoOperacion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
// El @BeforeEach arma el escenario completo (dos usuarios, superusuario y jugador); cada caso usa una parte.
@MockitoSettings(strictness = Strictness.LENIENT)
class OfertaServiceTest {
    private static final Instant AHORA = Instant.parse("2026-11-28T15:00:00Z");

    @Mock UsuarioRepository usuarios;
    @Mock JugadorRepository jugadores;
    @Mock CuentaRepository cuentas;
    @Mock TenenciaRepository tenencias;
    @Mock TransaccionRepository transacciones;
    @Mock AuditoriaMercadoRepository auditorias;
    @Mock OfertaRepository ofertas;
    @Mock CotizacionVigentePort cotizaciones;
    @Mock MetricasNegocio metricas;

    OfertaService service;
    Usuario ana;
    Usuario bruno;
    Usuario superusuario;
    Jugador jugador;
    Cuenta cuentaAna;
    Cuenta cuentaBruno;
    Tenencia tenenciaBruno;

    @BeforeEach
    void preparar() {
        service = new OfertaService(usuarios, jugadores, cuentas, tenencias, transacciones, auditorias, ofertas,
                cotizaciones, metricas, Clock.fixed(AHORA, ZoneOffset.UTC));
        ana = usuario(1L, "Ana");
        bruno = usuario(2L, "Bruno");
        superusuario = usuario(9L, "Super");
        superusuario.asignarRol(Rol.SUPERUSUARIO);
        jugador = new Jugador("Barella", "Inter", Liga.SERIE_A, "MED");
        ReflectionTestUtils.setField(jugador, "id", 3L);
        cuentaAna = new Cuenta(ana, new BigDecimal("100"));
        cuentaBruno = new Cuenta(bruno, new BigDecimal("100"));
        tenenciaBruno = new Tenencia(bruno, jugador, 10, BigDecimal.ONE);

        when(usuarios.findById(1L)).thenReturn(Optional.of(ana));
        when(usuarios.findById(2L)).thenReturn(Optional.of(bruno));
        when(usuarios.findById(9L)).thenReturn(Optional.of(superusuario));
        when(jugadores.findById(3L)).thenReturn(Optional.of(jugador));
        when(cuentas.findByUsuarioIdForUpdate(1L)).thenReturn(Optional.of(cuentaAna));
        when(cuentas.findByUsuarioIdForUpdate(2L)).thenReturn(Optional.of(cuentaBruno));
        when(tenencias.findByUsuarioIdAndJugadorIdForUpdate(1L, 3L)).thenReturn(Optional.empty());
        when(tenencias.findByUsuarioIdAndJugadorIdForUpdate(2L, 3L)).thenReturn(Optional.of(tenenciaBruno));
        when(cotizaciones.vigente(jugador, AHORA))
                .thenReturn(new CotizacionVigentePort.CotizacionVigente(new BigDecimal("1.2"), null, null, null));
        when(ofertas.save(any())).thenAnswer(invocation -> conId(invocation.getArgument(0), 50L));
        when(transacciones.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(tenencias.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static Usuario usuario(Long id, String nombre) {
        Usuario usuario = new Usuario(nombre, nombre.toLowerCase() + "-p2p@example.com", "hash");
        ReflectionTestUtils.setField(usuario, "id", id);
        return usuario;
    }

    private static Oferta conId(Oferta oferta, Long id) {
        ReflectionTestUtils.setField(oferta, "id", id);
        return oferta;
    }

    private Oferta ofertaGuardada(Usuario publicador, Oferta.Tipo tipo, int cantidad, String precio) {
        Oferta oferta = conId(new Oferta(publicador, jugador, tipo, cantidad, new BigDecimal(precio), AHORA), 50L);
        when(ofertas.findByIdForUpdate(50L)).thenReturn(Optional.of(oferta));
        return oferta;
    }

    // ---------- publicar

    @Test
    void publicarCompraReservaElImporte() {
        Oferta oferta = service.publicar(1L, 3L, Oferta.Tipo.COMPRA, 5, new BigDecimal("1.2"));

        assertEquals(Oferta.Estado.ABIERTA, oferta.getEstado());
        assertEquals(AHORA, oferta.getFechaCreacion());
        assertEquals(new BigDecimal("6.0000"), cuentaAna.getSaldoReservado());
        assertEquals(new BigDecimal("100.0000"), cuentaAna.getSaldo());
        verify(ofertas).save(any(Oferta.class));
    }

    @Test
    void publicarCompraSinSaldoDisponibleNoGuarda() {
        cuentaAna.reservar(new BigDecimal("95"));

        assertThrows(OperacionNoValidaException.class,
                () -> service.publicar(1L, 3L, Oferta.Tipo.COMPRA, 5, new BigDecimal("1.2")));
        verify(ofertas, never()).save(any());
        assertEquals(new BigDecimal("95.0000"), cuentaAna.getSaldoReservado());
    }

    @Test
    void publicarVentaReservaTokens() {
        service.publicar(2L, 3L, Oferta.Tipo.VENTA, 4, new BigDecimal("1.1"));

        assertEquals(4, tenenciaBruno.getCantidadReservada());
        assertEquals(10, tenenciaBruno.getCantidad());
        verify(tenencias).save(tenenciaBruno);
    }

    @Test
    void publicarVentaSinTokensDisponiblesNoGuarda() {
        tenenciaBruno.reservar(8);

        assertThrows(OperacionNoValidaException.class,
                () -> service.publicar(2L, 3L, Oferta.Tipo.VENTA, 3, new BigDecimal("1.1")));
        assertThrows(OperacionNoValidaException.class,
                () -> service.publicar(1L, 3L, Oferta.Tipo.VENTA, 1, new BigDecimal("1.1")));
        verify(ofertas, never()).save(any());
    }

    @Test
    void publicarFueraDeLaBandaDePrecio() {
        OperacionNoValidaException error = assertThrows(OperacionNoValidaException.class,
                () -> service.publicar(1L, 3L, Oferta.Tipo.COMPRA, 1, new BigDecimal("1.8001")));

        assertTrue(error.getMessage().contains("0.6000") && error.getMessage().contains("1.8000"));
        assertThrows(OperacionNoValidaException.class,
                () -> service.publicar(1L, 3L, Oferta.Tipo.COMPRA, 1, new BigDecimal("0.5999")));
        verify(ofertas, never()).save(any());
    }

    @Test
    void publicarValidaUsuarioJugadorYDatos() {
        assertThrows(SuperusuarioNoOperaException.class,
                () -> service.publicar(9L, 3L, Oferta.Tipo.COMPRA, 1, BigDecimal.ONE));
        assertThrows(RecursoNoEncontradoException.class,
                () -> service.publicar(1L, 99L, Oferta.Tipo.COMPRA, 1, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class,
                () -> service.publicar(1L, 3L, Oferta.Tipo.COMPRA, 0, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class,
                () -> service.publicar(1L, 3L, null, 1, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class,
                () -> service.publicar(1L, 3L, Oferta.Tipo.COMPRA, 1, BigDecimal.ZERO));
    }

    // ---------- aceptar una oferta de compra (quien acepta vende)

    @Test
    void aceptarCompraMueveCreditosYTokensYRegistraDosOperaciones() {
        cuentaAna.reservar(new BigDecimal("6"));
        Oferta oferta = ofertaGuardada(ana, Oferta.Tipo.COMPRA, 5, "1.2");

        ResultadoOperacion resultado = service.aceptar(2L, 50L, 2);

        assertEquals(Transaccion.Tipo.VENTA, resultado.transaccion().getTipo());
        assertEquals(bruno, resultado.transaccion().getUsuario());
        assertEquals(ana, resultado.transaccion().getContraparte());
        assertEquals(new BigDecimal("102.4000"), resultado.saldoPosterior());
        assertEquals(new BigDecimal("97.6000"), cuentaAna.getSaldo());
        assertEquals(new BigDecimal("3.6000"), cuentaAna.getSaldoReservado());
        assertEquals(8, tenenciaBruno.getCantidad());
        assertEquals(3, oferta.getCantidadPendiente());

        ArgumentCaptor<Transaccion> guardadas = ArgumentCaptor.forClass(Transaccion.class);
        verify(transacciones, times(2)).save(guardadas.capture());
        Transaccion compra = guardadas.getAllValues().get(0);
        assertEquals(Transaccion.Tipo.COMPRA, compra.getTipo());
        assertEquals(ana, compra.getUsuario());
        assertEquals(bruno, compra.getContraparte());
        assertEquals(50L, compra.getOfertaId());
        assertNull(compra.getEstrategia());
        assertEquals(new BigDecimal("2.4000"), compra.getTotal());

        ArgumentCaptor<Tenencia> tenenciasGuardadas = ArgumentCaptor.forClass(Tenencia.class);
        verify(tenencias, times(2)).save(tenenciasGuardadas.capture());
        Tenencia deAna = tenenciasGuardadas.getAllValues().stream().filter(t -> t.getUsuario() == ana).findFirst().orElseThrow();
        assertEquals(2, deAna.getCantidad());
        assertEquals(new BigDecimal("1.2000"), deAna.getPrecioPromedio());

        ArgumentCaptor<AuditoriaMercado> auditoriasGuardadas = ArgumentCaptor.forClass(AuditoriaMercado.class);
        verify(auditorias, times(2)).save(auditoriasGuardadas.capture());
        String despuesAna = auditoriasGuardadas.getAllValues().get(0).getDespues();
        assertTrue(despuesAna.contains("\"saldoUsuario\":97.6000"), despuesAna);
        assertTrue(despuesAna.contains("\"saldoReservadoUsuario\":3.6000"), despuesAna);
        assertTrue(despuesAna.contains("\"pendienteOferta\":3"), despuesAna);
        verify(metricas).registrarOperacionMercado(TipoOperacionMercado.P2P);
    }

    @Test
    void aceptarElRestoCompletaLaOferta() {
        cuentaAna.reservar(new BigDecimal("6"));
        Oferta oferta = ofertaGuardada(ana, Oferta.Tipo.COMPRA, 5, "1.2");

        service.aceptar(2L, 50L, 5);

        assertEquals(Oferta.Estado.COMPLETADA, oferta.getEstado());
        assertEquals(AHORA, oferta.getFechaCierre());
        assertEquals(new BigDecimal("0.0000"), cuentaAna.getSaldoReservado());
    }

    @Test
    void quienAceptaUnaCompraNecesitaTokensDisponibles() {
        cuentaAna.reservar(new BigDecimal("6"));
        ofertaGuardada(ana, Oferta.Tipo.COMPRA, 5, "1.2");
        tenenciaBruno.reservar(9);

        assertThrows(OperacionNoValidaException.class, () -> service.aceptar(2L, 50L, 2));
        verify(transacciones, never()).save(any());
        verify(metricas, never()).registrarOperacionMercado(any());
    }

    // ---------- aceptar una oferta de venta (quien acepta compra)

    @Test
    void aceptarVentaDebitaAlCompradorYEntregaLosReservados() {
        tenenciaBruno.reservar(4);
        Oferta oferta = ofertaGuardada(bruno, Oferta.Tipo.VENTA, 4, "1.1");

        ResultadoOperacion resultado = service.aceptar(1L, 50L, 4);

        assertEquals(Transaccion.Tipo.COMPRA, resultado.transaccion().getTipo());
        assertEquals(ana, resultado.transaccion().getUsuario());
        assertEquals(new BigDecimal("95.6000"), resultado.saldoPosterior());
        assertEquals(new BigDecimal("104.4000"), cuentaBruno.getSaldo());
        assertEquals(6, tenenciaBruno.getCantidad());
        assertEquals(0, tenenciaBruno.getCantidadReservada());
        assertEquals(Oferta.Estado.COMPLETADA, oferta.getEstado());
    }

    @Test
    void quienAceptaUnaVentaNecesitaSaldoDisponible() {
        tenenciaBruno.reservar(4);
        ofertaGuardada(bruno, Oferta.Tipo.VENTA, 4, "1.1");
        cuentaAna.reservar(new BigDecimal("98"));

        assertThrows(OperacionNoValidaException.class, () -> service.aceptar(1L, 50L, 2));
        verify(transacciones, never()).save(any());
    }

    // ---------- reglas de aceptación

    @Test
    void noSeAceptaLaPropiaOfertaNiUnaCerradaNiMasQueLaPendiente() {
        cuentaAna.reservar(new BigDecimal("6"));
        Oferta oferta = ofertaGuardada(ana, Oferta.Tipo.COMPRA, 5, "1.2");

        assertThrows(OperacionNoValidaException.class, () -> service.aceptar(1L, 50L, 1));
        ConflictoMercadoException demasiado = assertThrows(ConflictoMercadoException.class, () -> service.aceptar(2L, 50L, 6));
        assertEquals("La oferta solo tiene 5 tokens pendientes", demasiado.getMessage());
        oferta.cancelar(AHORA);
        assertThrows(ConflictoMercadoException.class, () -> service.aceptar(2L, 50L, 1));
        assertThrows(SuperusuarioNoOperaException.class, () -> service.aceptar(9L, 50L, 1));
        assertThrows(RecursoNoEncontradoException.class, () -> service.aceptar(2L, 77L, 1));
        verify(transacciones, never()).save(any());
    }

    // ---------- cancelar

    @Test
    void cancelarCompraLiberaElImportePendiente() {
        cuentaAna.reservar(new BigDecimal("6"));
        Oferta oferta = ofertaGuardada(ana, Oferta.Tipo.COMPRA, 5, "1.2");
        oferta.aceptar(2, AHORA);
        cuentaAna.debitarReservado(new BigDecimal("2.4"));

        service.cancelar(1L, 50L);

        assertEquals(Oferta.Estado.CANCELADA, oferta.getEstado());
        assertEquals(AHORA, oferta.getFechaCierre());
        assertEquals(new BigDecimal("0.0000"), cuentaAna.getSaldoReservado());
    }

    @Test
    void cancelarVentaLiberaLosTokensPendientes() {
        tenenciaBruno.reservar(4);
        ofertaGuardada(bruno, Oferta.Tipo.VENTA, 4, "1.1");

        service.cancelar(2L, 50L);

        assertEquals(0, tenenciaBruno.getCantidadReservada());
        assertEquals(10, tenenciaBruno.getDisponible());
    }

    @Test
    void soloElPublicadorCancelaUnaOfertaAbierta() {
        tenenciaBruno.reservar(4);
        Oferta oferta = ofertaGuardada(bruno, Oferta.Tipo.VENTA, 4, "1.1");

        assertThrows(OfertaAjenaException.class, () -> service.cancelar(1L, 50L));
        assertThrows(SuperusuarioNoOperaException.class, () -> service.cancelar(9L, 50L));
        service.cancelar(2L, 50L);
        assertThrows(ConflictoMercadoException.class, () -> service.cancelar(2L, 50L));
        assertEquals(Oferta.Estado.CANCELADA, oferta.getEstado());
    }

    // ---------- listados

    @Test
    void elSuperusuarioNoTieneOfertasPropias() {
        assertThrows(SuperusuarioNoOperaException.class, () -> service.listarPropias(9L, null, 0, 20));
    }

    @Test
    void lasFechasSalenDelClock() {
        tenenciaBruno.reservar(1);
        Oferta oferta = ofertaGuardada(bruno, Oferta.Tipo.VENTA, 1, "1.2");

        ResultadoOperacion resultado = service.aceptar(1L, 50L, 1);

        assertEquals(AHORA, resultado.transaccion().getFecha());
        assertEquals(AHORA, oferta.getFechaCierre());
        ArgumentCaptor<AuditoriaMercado> auditoriasGuardadas = ArgumentCaptor.forClass(AuditoriaMercado.class);
        verify(auditorias, times(2)).save(auditoriasGuardadas.capture());
        List<AuditoriaMercado> guardadas = auditoriasGuardadas.getAllValues();
        assertEquals(2, guardadas.size());
    }
}
