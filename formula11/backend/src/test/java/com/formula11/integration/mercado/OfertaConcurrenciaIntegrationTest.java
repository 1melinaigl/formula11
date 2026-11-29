package com.formula11.integration.mercado;

import com.formula11.model.jugadores.Jugador;
import com.formula11.model.jugadores.Liga;
import com.formula11.model.mercado.Cuenta;
import com.formula11.model.mercado.Oferta;
import com.formula11.model.mercado.Tenencia;
import com.formula11.model.usuarios.Rol;
import com.formula11.model.usuarios.Usuario;
import com.formula11.persistence.jugadores.JugadorRepository;
import com.formula11.persistence.mercado.AuditoriaMercadoRepository;
import com.formula11.persistence.mercado.CuentaRepository;
import com.formula11.persistence.mercado.OfertaRepository;
import com.formula11.persistence.mercado.TenenciaRepository;
import com.formula11.persistence.mercado.TransaccionRepository;
import com.formula11.persistence.usuarios.UsuarioRepository;
import com.formula11.service.mercado.OfertaService;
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
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SC-005 de la feature 019: dos aceptaciones simultáneas de la misma oferta no venden dos veces lo mismo. */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class OfertaConcurrenciaIntegrationTest {
    @Container static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired OfertaService ofertaService;
    @Autowired UsuarioRepository usuarios;
    @Autowired JugadorRepository jugadores;
    @Autowired CuentaRepository cuentas;
    @Autowired TenenciaRepository tenencias;
    @Autowired TransaccionRepository transacciones;
    @Autowired AuditoriaMercadoRepository auditorias;
    @Autowired OfertaRepository ofertas;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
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

    @Test
    void dosUsuariosAceptanALaVezElUltimoTokenDeUnaOferta() throws Exception {
        Usuario superusuario = new Usuario("Super", "super-p2p-concurrencia@example.com", "hash");
        superusuario.asignarRol(Rol.SUPERUSUARIO);
        usuarios.saveAndFlush(superusuario);
        Jugador jugador = jugadores.saveAndFlush(new Jugador("Concurrente", "Equipo", Liga.LA_LIGA, "DEL"));
        Usuario vendedor = usuarios.saveAndFlush(new Usuario("Vendedor", "vendedor-p2p@example.com", "hash"));
        Usuario primero = usuarios.saveAndFlush(new Usuario("Primero", "primero-p2p@example.com", "hash"));
        Usuario segundo = usuarios.saveAndFlush(new Usuario("Segundo", "segundo-p2p@example.com", "hash"));
        cuentas.saveAndFlush(new Cuenta(vendedor, new BigDecimal("100")));
        cuentas.saveAndFlush(new Cuenta(primero, new BigDecimal("100")));
        cuentas.saveAndFlush(new Cuenta(segundo, new BigDecimal("100")));
        tenencias.saveAndFlush(new Tenencia(superusuario, jugador, 99, BigDecimal.ONE));
        tenencias.saveAndFlush(new Tenencia(vendedor, jugador, 1, BigDecimal.ONE));
        Oferta oferta = ofertaService.publicar(vendedor.getId(), jugador.getId(), Oferta.Tipo.VENTA, 1, BigDecimal.ONE);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CyclicBarrier barrier = new CyclicBarrier(2);
        Future<Boolean> unaAceptacion = executor.submit(aceptar(barrier, primero.getId(), oferta.getId()));
        Future<Boolean> otraAceptacion = executor.submit(aceptar(barrier, segundo.getId(), oferta.getId()));
        boolean unaExitosa = unaAceptacion.get(30, TimeUnit.SECONDS);
        boolean otraExitosa = otraAceptacion.get(30, TimeUnit.SECONDS);
        executor.shutdownNow();

        assertEquals(1, (unaExitosa ? 1 : 0) + (otraExitosa ? 1 : 0));
        Integer tokens = jdbc.queryForObject("SELECT SUM(cantidad) FROM tenencias WHERE jugador_id = ?", Integer.class, jugador.getId());
        assertEquals(100, tokens);
        Integer reservasNegativas = jdbc.queryForObject(
                "SELECT COUNT(*) FROM tenencias WHERE cantidad < 0 OR cantidad_reservada < 0", Integer.class);
        assertEquals(0, reservasNegativas);
        BigDecimal saldos = jdbc.queryForObject("SELECT SUM(saldo) FROM cuentas", BigDecimal.class);
        assertEquals(0, new BigDecimal("300").compareTo(saldos));
        assertTrue(cuentas.findAll().stream().allMatch(c -> c.getSaldo().signum() >= 0 && c.getSaldoReservado().signum() >= 0));
        assertEquals(Oferta.Estado.COMPLETADA, ofertas.findById(oferta.getId()).orElseThrow().getEstado());
        assertEquals(2, transacciones.count());
        assertEquals(2, auditorias.count());
    }

    private Callable<Boolean> aceptar(CyclicBarrier barrier, Long usuarioId, Long ofertaId) {
        return () -> {
            barrier.await(10, TimeUnit.SECONDS);
            try {
                ofertaService.aceptar(usuarioId, ofertaId, 1);
                return true;
            } catch (RuntimeException exception) {
                return false;
            }
        };
    }
}
