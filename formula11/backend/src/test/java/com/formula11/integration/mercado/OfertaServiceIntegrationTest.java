package com.formula11.integration.mercado;

import com.formula11.dto.mercado.OperacionResponse;
import com.formula11.exception.ConflictoMercadoException;
import com.formula11.exception.OperacionNoValidaException;
import com.formula11.exception.SuperusuarioNoOperaException;
import com.formula11.model.jugadores.Jugador;
import com.formula11.model.jugadores.Liga;
import com.formula11.model.mercado.Cuenta;
import com.formula11.model.mercado.Oferta;
import com.formula11.model.mercado.Tenencia;
import com.formula11.model.mercado.Transaccion;
import com.formula11.model.usuarios.Rol;
import com.formula11.model.usuarios.Usuario;
import com.formula11.persistence.jugadores.JugadorRepository;
import com.formula11.persistence.mercado.AuditoriaMercadoRepository;
import com.formula11.persistence.mercado.CuentaRepository;
import com.formula11.persistence.mercado.OfertaRepository;
import com.formula11.persistence.mercado.TenenciaRepository;
import com.formula11.persistence.mercado.TransaccionRepository;
import com.formula11.persistence.usuarios.UsuarioRepository;
import com.formula11.service.mercado.MercadoService;
import com.formula11.service.mercado.OfertaService;
import com.formula11.service.mercado.PaginaOfertas;
import com.formula11.service.portfolio.HistorialTransaccionesResultado;
import com.formula11.service.portfolio.PortfolioResultado;
import com.formula11.service.portfolio.PortfolioService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mercado P2P (feature 019) contra PostgreSQL real: flujos, consistencia, listados y convivencia con la 007. */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class OfertaServiceIntegrationTest {
    @Container static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired OfertaService ofertaService;
    @Autowired MercadoService mercadoService;
    @Autowired PortfolioService portfolioService;
    @Autowired UsuarioRepository usuarios;
    @Autowired JugadorRepository jugadores;
    @Autowired CuentaRepository cuentas;
    @Autowired TenenciaRepository tenencias;
    @Autowired TransaccionRepository transacciones;
    @Autowired AuditoriaMercadoRepository auditorias;
    @Autowired OfertaRepository ofertas;
    @Autowired JdbcTemplate jdbc;

    Usuario superusuario;
    Usuario ana;
    Usuario bruno;
    Jugador jugador;

    @BeforeEach
    void preparar() {
        limpiar();
        superusuario = new Usuario("Super", "super-p2p@example.com", "hash");
        superusuario.asignarRol(Rol.SUPERUSUARIO);
        usuarios.saveAndFlush(superusuario);
        jugador = jugadores.saveAndFlush(new Jugador("Barella", "Inter", Liga.SERIE_A, "MED"));
        ana = usuarios.saveAndFlush(new Usuario("Ana", "ana-p2p@example.com", "hash"));
        bruno = usuarios.saveAndFlush(new Usuario("Bruno", "bruno-p2p@example.com", "hash"));
        cuentas.saveAndFlush(new Cuenta(ana, new BigDecimal("100")));
        cuentas.saveAndFlush(new Cuenta(bruno, new BigDecimal("100")));
        // El superusuario ya vendió 10 tokens a Bruno: la suma de las tenencias del jugador es 100.
        tenencias.saveAndFlush(new Tenencia(superusuario, jugador, 90, BigDecimal.ONE));
        tenencias.saveAndFlush(new Tenencia(bruno, jugador, 10, BigDecimal.ONE));
    }

    @AfterEach
    void limpiar() {
        jdbc.update("DELETE FROM auditoria_mercado");
        jdbc.update("DELETE FROM transacciones");
        jdbc.update("DELETE FROM ofertas");
        tenencias.deleteAll();
        cuentas.deleteAll();
        usuarios.deleteAll();
        jugadores.deleteAll();
    }

    private Cuenta cuentaDe(Usuario usuario) {
        return cuentas.findByUsuarioId(usuario.getId()).orElseThrow();
    }

    private Tenencia tenenciaDe(Usuario usuario) {
        return tenencias.findByUsuarioIdAndJugadorId(usuario.getId(), jugador.getId()).orElseThrow();
    }

    private int tokensDelJugador() {
        return jdbc.queryForObject("SELECT COALESCE(SUM(cantidad), 0) FROM tenencias WHERE jugador_id = ?",
                Integer.class, jugador.getId());
    }

    private BigDecimal sumaDeSaldos() {
        return cuentas.findAll().stream().map(Cuenta::getSaldo).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Test
    void ofertaDeCompraAceptadaEnDosPartes() {
        Oferta oferta = ofertaService.publicar(ana.getId(), jugador.getId(), Oferta.Tipo.COMPRA, 5, new BigDecimal("1.2"));
        assertEquals(new BigDecimal("6.0000"), cuentaDe(ana).getSaldoReservado());

        ofertaService.aceptar(bruno.getId(), oferta.getId(), 2);
        ofertaService.aceptar(bruno.getId(), oferta.getId(), 3);

        Oferta guardada = ofertas.findById(oferta.getId()).orElseThrow();
        assertEquals(Oferta.Estado.COMPLETADA, guardada.getEstado());
        assertEquals(0, guardada.getCantidadPendiente());
        assertEquals(new BigDecimal("94.0000"), cuentaDe(ana).getSaldo());
        assertEquals(new BigDecimal("0.0000"), cuentaDe(ana).getSaldoReservado());
        assertEquals(new BigDecimal("106.0000"), cuentaDe(bruno).getSaldo());
        assertEquals(5, tenenciaDe(ana).getCantidad());
        assertEquals(new BigDecimal("1.2000"), tenenciaDe(ana).getPrecioPromedio());
        assertEquals(5, tenenciaDe(bruno).getCantidad());
        assertEquals(100, tokensDelJugador());
        assertEquals(new BigDecimal("200.0000"), sumaDeSaldos());

        List<Transaccion> todas = transacciones.findAll();
        assertEquals(4, todas.size());
        assertTrue(todas.stream().allMatch(t -> oferta.getId().equals(t.getOfertaId())));
        assertEquals(4, auditorias.count());
    }

    @Test
    void elHistorialMuestraLaContraparteYElSaldoDeCadaUsuario() {
        Oferta oferta = ofertaService.publicar(ana.getId(), jugador.getId(), Oferta.Tipo.COMPRA, 2, new BigDecimal("1.5"));
        ofertaService.aceptar(bruno.getId(), oferta.getId(), 2);

        HistorialTransaccionesResultado deAna = portfolioService.historial(ana.getId(), ana.getId(), null, null, 0, 20);
        HistorialTransaccionesResultado deBruno = portfolioService.historial(bruno.getId(), bruno.getId(), null, null, 0, 20);

        // El DTO se arma fuera de la transacción, como en el controller: la contraparte tiene que venir cargada.
        OperacionResponse compra = OperacionResponse.from(deAna.contenido().get(0).transaccion(), deAna.contenido().get(0).saldoPosterior());
        OperacionResponse venta = OperacionResponse.from(deBruno.contenido().get(0).transaccion(), deBruno.contenido().get(0).saldoPosterior());
        assertEquals("COMPRA", compra.tipo());
        assertEquals("Bruno", compra.contraparte());
        assertEquals(new BigDecimal("97.0000"), compra.saldoPosterior());
        assertEquals("VENTA", venta.tipo());
        assertEquals("Ana", venta.contraparte());
        assertEquals(new BigDecimal("103.0000"), venta.saldoPosterior());
    }

    @Test
    void loReservadoSigueEnElPortfolio() {
        ofertaService.publicar(bruno.getId(), jugador.getId(), Oferta.Tipo.VENTA, 4, new BigDecimal("1.1"));
        ofertaService.publicar(ana.getId(), jugador.getId(), Oferta.Tipo.COMPRA, 10, BigDecimal.ONE);

        PortfolioResultado deBruno = portfolioService.portfolio(bruno.getId(), bruno.getId());
        PortfolioResultado deAna = portfolioService.portfolio(ana.getId(), ana.getId());

        assertEquals(10, deBruno.posiciones().get(0).cantidad());
        assertEquals(new BigDecimal("100.0000"), deAna.saldo());
    }

    @Test
    void ofertaDeVentaConTokensReservados() {
        Oferta oferta = ofertaService.publicar(bruno.getId(), jugador.getId(), Oferta.Tipo.VENTA, 3, new BigDecimal("1.1"));

        assertThrows(OperacionNoValidaException.class, () -> mercadoService.vender(bruno.getId(), jugador.getId(), 8));
        assertThrows(OperacionNoValidaException.class,
                () -> ofertaService.publicar(bruno.getId(), jugador.getId(), Oferta.Tipo.VENTA, 8, BigDecimal.ONE));
        mercadoService.vender(bruno.getId(), jugador.getId(), 7);

        ofertaService.aceptar(ana.getId(), oferta.getId(), 3);

        assertEquals(Oferta.Estado.COMPLETADA, ofertas.findById(oferta.getId()).orElseThrow().getEstado());
        assertEquals(0, tenenciaDe(bruno).getCantidad());
        assertEquals(0, tenenciaDe(bruno).getCantidadReservada());
        assertEquals(3, tenenciaDe(ana).getCantidad());
        assertEquals(new BigDecimal("96.7000"), cuentaDe(ana).getSaldo());
        assertEquals(100, tokensDelJugador());
    }

    @Test
    void conSaldoReservadoNoSePuedeComprarAlSuperusuarioMasQueLoDisponible() {
        ofertaService.publicar(ana.getId(), jugador.getId(), Oferta.Tipo.COMPRA, 60, BigDecimal.ONE);

        assertThrows(OperacionNoValidaException.class, () -> mercadoService.comprar(ana.getId(), jugador.getId(), 41));
        mercadoService.comprar(ana.getId(), jugador.getId(), 40);

        assertEquals(new BigDecimal("60.0000"), cuentaDe(ana).getSaldo());
        assertEquals(new BigDecimal("60.0000"), cuentaDe(ana).getSaldoReservado());
    }

    @Test
    void cancelarDespuesDeUnaAceptacionParcialLiberaSoloLoPendiente() {
        Oferta oferta = ofertaService.publicar(ana.getId(), jugador.getId(), Oferta.Tipo.COMPRA, 5, BigDecimal.ONE);
        ofertaService.aceptar(bruno.getId(), oferta.getId(), 2);

        Oferta cancelada = ofertaService.cancelar(ana.getId(), oferta.getId());

        assertEquals(Oferta.Estado.CANCELADA, cancelada.getEstado());
        assertEquals(3, cancelada.getCantidadPendiente());
        assertEquals(new BigDecimal("98.0000"), cuentaDe(ana).getSaldo());
        assertEquals(new BigDecimal("0.0000"), cuentaDe(ana).getSaldoReservado());
        assertThrows(ConflictoMercadoException.class, () -> ofertaService.aceptar(bruno.getId(), oferta.getId(), 1));
    }

    @Test
    void listaLasAbiertasPorMejorPrecioYLasPropiasEnTodosLosEstados() {
        Oferta ventaCara = ofertaService.publicar(bruno.getId(), jugador.getId(), Oferta.Tipo.VENTA, 2, new BigDecimal("1.4"));
        Oferta ventaBarata = ofertaService.publicar(bruno.getId(), jugador.getId(), Oferta.Tipo.VENTA, 2, new BigDecimal("0.9"));
        Oferta compraAlta = ofertaService.publicar(ana.getId(), jugador.getId(), Oferta.Tipo.COMPRA, 1, new BigDecimal("1.3"));
        Oferta compraBaja = ofertaService.publicar(ana.getId(), jugador.getId(), Oferta.Tipo.COMPRA, 1, new BigDecimal("0.8"));
        Oferta cancelada = ofertaService.publicar(ana.getId(), jugador.getId(), Oferta.Tipo.COMPRA, 1, BigDecimal.ONE);
        ofertaService.cancelar(ana.getId(), cancelada.getId());

        PaginaOfertas ventas = ofertaService.listarAbiertas(jugador.getId(), Oferta.Tipo.VENTA, 0, 20);
        PaginaOfertas compras = ofertaService.listarAbiertas(jugador.getId(), Oferta.Tipo.COMPRA, 0, 20);
        PaginaOfertas todas = ofertaService.listarAbiertas(null, null, 0, 20);
        PaginaOfertas deAna = ofertaService.listarPropias(ana.getId(), null, 0, 20);
        PaginaOfertas canceladasDeAna = ofertaService.listarPropias(ana.getId(), Oferta.Estado.CANCELADA, 0, 20);

        assertEquals(List.of(ventaBarata.getId(), ventaCara.getId()), ids(ventas));
        assertEquals(List.of(compraAlta.getId(), compraBaja.getId()), ids(compras));
        assertEquals(4, todas.totalElements());
        assertEquals(3, deAna.totalElements());
        assertEquals(List.of(cancelada.getId()), ids(canceladasDeAna));
        assertThrows(SuperusuarioNoOperaException.class, () -> ofertaService.listarPropias(superusuario.getId(), null, 0, 20));
    }

    private static List<Long> ids(PaginaOfertas pagina) {
        return pagina.contenido().stream().map(Oferta::getId).toList();
    }
}
