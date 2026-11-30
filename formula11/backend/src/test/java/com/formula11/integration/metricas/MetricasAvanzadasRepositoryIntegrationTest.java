package com.formula11.integration.metricas;

import com.formula11.model.jugadores.Jugador;
import com.formula11.model.jugadores.Liga;
import com.formula11.model.mercado.Cuenta;
import com.formula11.model.metricas.MetricasAvanzadasResultado.VolumenPeriodo;
import com.formula11.model.metricas.PeriodoMetricas;
import com.formula11.model.usuarios.Rol;
import com.formula11.model.usuarios.Usuario;
import com.formula11.persistence.jugadores.JugadorRepository;
import com.formula11.persistence.mercado.CuentaRepository;
import com.formula11.persistence.metricas.MetricasAvanzadasRepository;
import com.formula11.persistence.usuarios.UsuarioRepository;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Consultas agregadas del tablero contra PostgreSQL. Base propia: el {@code @BeforeEach} borra las
 * operaciones y los usuarios de prueba y carga un escenario con fechas controladas.
 *
 * <p>Escenario: el 2026-11-02, dos compras al superusuario (1 token a 1.5 y 2 tokens a 1.0) y una operación
 * P2P de 3 tokens a 0.4 (compra más venta con la misma oferta); el 2026-11-04 a las 23:30 de Buenos Aires
 * (02:30 UTC del 5), una venta al superusuario de 1 token a 2.0.
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class MetricasAvanzadasRepositoryIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private MetricasAvanzadasRepository repositorio;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private CuentaRepository cuentas;
    @Autowired private JugadorRepository jugadores;

    private Usuario superusuario;
    private Usuario ana;
    private Usuario beto;
    private Usuario carla;
    private Jugador messi;
    private Jugador pedri;

    @BeforeEach
    void cargarEscenario() {
        jdbc.update("DELETE FROM auditoria_mercado");
        jdbc.update("DELETE FROM transacciones");
        jdbc.update("DELETE FROM ofertas");
        jdbc.update("DELETE FROM tenencias WHERE usuario_id IN (SELECT id FROM usuarios WHERE rol = 'USUARIO')");
        jdbc.update("DELETE FROM cuentas");
        jdbc.update("DELETE FROM usuarios WHERE rol = 'USUARIO'");

        superusuario = usuarios.findByRol(Rol.SUPERUSUARIO).orElseThrow();
        ana = usuario("Ana", "100");
        beto = usuario("Beto", "100");
        carla = usuario("Carla", "100");
        messi = jugadores.saveAndFlush(new Jugador("Messi " + UUID.randomUUID(), "Inter Miami", Liga.LA_LIGA, "DEL"));
        pedri = jugadores.saveAndFlush(new Jugador("Pedri " + UUID.randomUUID(), "Barcelona", Liga.LA_LIGA, "MED"));

        Instant dos = Instant.parse("2026-11-02T15:00:00Z");
        transaccion("COMPRA", ana, messi, 1, "1.5", superusuario, dos, null);
        transaccion("COMPRA", beto, pedri, 2, "1.0", superusuario, dos, null);
        long oferta = oferta(ana, messi);
        transaccion("COMPRA", beto, messi, 3, "0.4", ana, dos, oferta);
        transaccion("VENTA", ana, messi, 3, "0.4", beto, dos, oferta);
        transaccion("VENTA", carla, pedri, 1, "2.0", superusuario, Instant.parse("2026-11-05T02:30:00Z"), null);
    }

    @Test
    void elVolumenDiarioSeparaLosCanalesYCuentaUnaVezCadaOperacionP2p() {
        List<VolumenPeriodo> volumen = repositorio.volumen(periodo("2026-11-01", "2026-11-05", "dia"));

        assertEquals(5, volumen.size());
        assertEquals(cero("2026-11-01"), volumen.get(0));
        assertEquals(new VolumenPeriodo(LocalDate.parse("2026-11-02"), 2, dinero("3.5"), 1, dinero("1.2")),
                volumen.get(1));
        assertEquals(cero("2026-11-03"), volumen.get(2));
        assertEquals(new VolumenPeriodo(LocalDate.parse("2026-11-04"), 1, dinero("2.0"), 0, dinero("0")),
                volumen.get(3), "Las 23:30 de Buenos Aires del 4 son del 4, aunque en UTC sean del 5");
        assertEquals(cero("2026-11-05"), volumen.get(4));
    }

    @Test
    void elVolumenSemanalAgrupaDeLunesADomingo() {
        List<VolumenPeriodo> volumen = repositorio.volumen(periodo("2026-11-02", "2026-11-15", "semana"));

        assertEquals(List.of(
                new VolumenPeriodo(LocalDate.parse("2026-11-02"), 3, dinero("5.5"), 1, dinero("1.2")),
                cero("2026-11-09")), volumen);
    }

    @Test
    void unPeriodoSinOperacionesDevuelveTodosLosDiasEnCero() {
        List<VolumenPeriodo> volumen = repositorio.volumen(periodo("2026-10-01", "2026-10-03", "dia"));

        assertEquals(List.of(cero("2026-10-01"), cero("2026-10-02"), cero("2026-10-03")), volumen);
    }

    private static PeriodoMetricas periodo(String desde, String hasta, String agrupacion) {
        return PeriodoMetricas.de(LocalDate.parse(desde), LocalDate.parse(hasta), agrupacion, LocalDate.parse(hasta));
    }

    private static VolumenPeriodo cero(String dia) {
        return new VolumenPeriodo(LocalDate.parse(dia), 0, dinero("0"), 0, dinero("0"));
    }

    private static BigDecimal dinero(String valor) {
        return new BigDecimal(valor).setScale(4);
    }

    private Usuario usuario(String nombre, String saldo) {
        Usuario usuario = usuarios.saveAndFlush(new Usuario(nombre, nombre.toLowerCase() + "-" + UUID.randomUUID()
                + "@example.com", "hash"));
        cuentas.saveAndFlush(new Cuenta(usuario, new BigDecimal(saldo)));
        return usuario;
    }

    private long oferta(Usuario vendedor, Jugador jugador) {
        return jdbc.queryForObject("""
                INSERT INTO ofertas (usuario_id, jugador_id, tipo, cantidad_total, cantidad_pendiente, precio_unitario,
                                     estado, fecha_creacion, fecha_cierre)
                VALUES (?, ?, 'VENTA', 3, 0, 0.4, 'COMPLETADA', now(), now()) RETURNING id
                """, Long.class, vendedor.getId(), jugador.getId());
    }

    private void transaccion(String tipo, Usuario usuario, Jugador jugador, int cantidad, String precio,
                             Usuario contraparte, Instant fecha, Long ofertaId) {
        BigDecimal unitario = new BigDecimal(precio);
        jdbc.update("""
                INSERT INTO transacciones (tipo, usuario_id, jugador_id, cantidad, precio_unitario, total,
                                           contraparte_id, fecha, oferta_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, tipo, usuario.getId(), jugador.getId(), cantidad, unitario,
                unitario.multiply(BigDecimal.valueOf(cantidad)), contraparte.getId(), fecha.atOffset(ZoneOffset.UTC), ofertaId);
    }
}
