package com.formula11.integration.metricas;

import com.formula11.config.ClockConfig;
import com.formula11.model.jugadores.Jugador;
import com.formula11.model.jugadores.Liga;
import com.formula11.model.mercado.Cuenta;
import com.formula11.model.mercado.Tenencia;
import com.formula11.model.metricas.MetricasAvanzadasResultado.PortfolioRanking;
import com.formula11.model.usuarios.Usuario;
import com.formula11.persistence.jugadores.JugadorRepository;
import com.formula11.persistence.mercado.CuentaRepository;
import com.formula11.persistence.mercado.TenenciaRepository;
import com.formula11.persistence.metricas.MetricasAvanzadasRepository;
import com.formula11.persistence.usuarios.UsuarioRepository;
import com.formula11.service.portfolio.PortfolioResultado;
import com.formula11.service.portfolio.PortfolioService;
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
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** El ranking del tablero valúa igual que la pantalla de portfolio, redondeo incluido. */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class RankingPortfolioIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private MetricasAvanzadasRepository repositorio;
    @Autowired private PortfolioService portfolios;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private CuentaRepository cuentas;
    @Autowired private JugadorRepository jugadores;
    @Autowired private TenenciaRepository tenencias;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Clock clock;

    @Test
    void elRankingCoincideConElPortfolioDeCadaUsuario() {
        LocalDate hoy = LocalDate.now(clock.withZone(ClockConfig.ZONA_NEGOCIO));
        String activa = jdbc.queryForObject("SELECT codigo FROM estrategia WHERE activa", String.class);
        Jugador conCotizacion = jugador("Con cotización");
        Jugador sinCotizacion = jugador("Sin cotización");
        cotizacion(conCotizacion, activa, hoy.minusDays(10), "1.3333");
        cotizacion(conCotizacion, activa, hoy.minusDays(3), "2.6667");

        Usuario ana = usuario("Ana", "12.3456");
        tenencias.saveAndFlush(new Tenencia(ana, conCotizacion, 7, BigDecimal.ONE));
        tenencias.saveAndFlush(new Tenencia(ana, sinCotizacion, 2, BigDecimal.ONE));
        Usuario beto = usuario("Beto", "3.5000");
        tenencias.saveAndFlush(new Tenencia(beto, conCotizacion, 3, BigDecimal.ONE));

        for (Usuario usuario : new Usuario[]{ana, beto}) {
            PortfolioResultado portfolio = portfolios.portfolio(usuario.getId(), usuario.getId());
            PortfolioRanking enRanking = repositorio.rankingPortfolios(hoy).stream()
                    .filter(fila -> fila.usuarioId().equals(usuario.getId())).findFirst().orElseThrow();

            assertEquals(portfolio.saldo(), enRanking.saldo(), usuario.getNombre());
            assertEquals(portfolio.valorTenencias(), enRanking.valorTenencias(), usuario.getNombre());
            assertEquals(portfolio.saldo().add(portfolio.valorTenencias()), enRanking.valorTotal(), usuario.getNombre());
        }
    }

    private Jugador jugador(String nombre) {
        return jugadores.saveAndFlush(new Jugador(nombre + " " + UUID.randomUUID(), "Equipo", Liga.BUNDESLIGA, "MED"));
    }

    private Usuario usuario(String nombre, String saldo) {
        Usuario usuario = usuarios.saveAndFlush(new Usuario(nombre, nombre.toLowerCase() + "-" + UUID.randomUUID()
                + "@example.com", "hash"));
        cuentas.saveAndFlush(new Cuenta(usuario, new BigDecimal(saldo)));
        return usuario;
    }

    private void cotizacion(Jugador jugador, String estrategia, LocalDate fecha, String precio) {
        jdbc.update("""
                INSERT INTO cotizacion (jugador_id, fecha, precio, score, estrategia, version, pesos)
                VALUES (?, ?, ?, 0.5, ?, 1, CAST('{}' AS jsonb))
                """, jugador.getId(), fecha, new BigDecimal(precio), estrategia);
    }
}
