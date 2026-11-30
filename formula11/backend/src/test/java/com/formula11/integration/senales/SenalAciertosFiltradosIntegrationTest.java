package com.formula11.integration.senales;

import com.formula11.model.jugadores.Jugador;
import com.formula11.model.jugadores.Liga;
import com.formula11.model.senales.MedidorAciertos;
import com.formula11.model.senales.Senal;
import com.formula11.persistence.jugadores.JugadorRepository;
import com.formula11.persistence.senales.SenalRepository;
import com.formula11.service.senales.SenalService;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Aciertos de señales filtrados por fecha (017). Semana del 4/10: se señala a A, que sube 20 % contra un mercado
 * que sube 3,33 % (acierto). Semana del 11/10: se señala a B, que baja 20 % contra un mercado que baja 3,33 %
 * (fallo).
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class SenalAciertosFiltradosIntegrationTest {
    private static final String ESTRATEGIA = "CONSISTENCIA";
    private static final LocalDate SEMANA_1 = LocalDate.of(2026, 10, 4);
    private static final LocalDate SEMANA_2 = LocalDate.of(2026, 10, 11);
    private static final LocalDate SEMANA_3 = LocalDate.of(2026, 10, 18);

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private SenalService service;
    @Autowired private SenalRepository senales;
    @Autowired private JugadorRepository jugadores;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void cargarDosSemanasDeSenales() {
        jdbc.update("DELETE FROM senal");
        jdbc.update("DELETE FROM cotizacion");
        Jugador a = jugador("A");
        Jugador b = jugador("B");
        Jugador c = jugador("C");
        precios(a, "1.0", "1.2", "1.2");
        precios(b, "1.0", "1.0", "0.8");
        precios(c, "1.0", "0.9", "0.99");
        senal(a, SEMANA_1);
        senal(b, SEMANA_2);
    }

    @Test
    void conUnPeriodoSoloMideLasSenalesDeEsasFechas() {
        MedidorAciertos.Resultado primera = service.aciertos(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 7));
        MedidorAciertos.Resultado segunda = service.aciertos(LocalDate.of(2026, 10, 8), LocalDate.of(2026, 10, 14));

        assertEquals(1, primera.semanas().size());
        assertEquals(new BigDecimal("100.00"), primera.tasaAcierto());
        assertEquals(1, segunda.semanas().size());
        assertEquals(new BigDecimal("0.00"), segunda.tasaAcierto());
    }

    @Test
    void sinPeriodoEsIgualAlPanelDeAciertos() {
        MedidorAciertos.Resultado todas = service.aciertos(null, null);

        assertEquals(service.aciertos(), todas);
        assertEquals(new BigDecimal("50.00"), todas.tasaAcierto());
        assertEquals(2, todas.semanas().size());
    }

    private Jugador jugador(String nombre) {
        return jugadores.saveAndFlush(new Jugador(nombre + " " + UUID.randomUUID(), "Equipo", Liga.LIGUE_1, "DEL"));
    }

    private void precios(Jugador jugador, String semana1, String semana2, String semana3) {
        cotizacion(jugador, SEMANA_1, semana1);
        cotizacion(jugador, SEMANA_2, semana2);
        cotizacion(jugador, SEMANA_3, semana3);
    }

    private void cotizacion(Jugador jugador, LocalDate fecha, String precio) {
        jdbc.update("""
                INSERT INTO cotizacion (jugador_id, fecha, precio, score, estrategia, version, pesos)
                VALUES (?, ?, ?, 0.5, ?, 1, CAST('{}' AS jsonb))
                """, jugador.getId(), fecha, new BigDecimal(precio), ESTRATEGIA);
    }

    private void senal(Jugador jugador, LocalDate fecha) {
        senales.saveAndFlush(new Senal(jugador, fecha, Senal.Tipo.PRECIO_ATRASADO, ESTRATEGIA, BigDecimal.TEN,
                BigDecimal.ONE, new BigDecimal("1.1"), Instant.parse("2026-10-01T00:00:00Z")));
    }
}
