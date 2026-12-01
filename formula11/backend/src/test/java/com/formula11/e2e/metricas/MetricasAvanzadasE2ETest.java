package com.formula11.e2e.metricas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.formula11.config.ClockConfig;
import com.formula11.model.jugadores.Jugador;
import com.formula11.model.jugadores.Liga;
import com.formula11.model.mercado.Tenencia;
import com.formula11.model.usuarios.Rol;
import com.formula11.model.usuarios.Usuario;
import com.formula11.persistence.jugadores.JugadorRepository;
import com.formula11.persistence.mercado.TenenciaRepository;
import com.formula11.persistence.usuarios.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("e2e")
class MetricasAvanzadasE2ETest {
    static {
        System.setProperty("api.version", "1.40");
    }

    private static final String URL = "/api/metricas/avanzadas";
    private static final String SUPERUSUARIO_EMAIL = "superusuario@test.com";
    private static final String SUPERUSUARIO_PASSWORD = "Superusuario123!";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private Clock clock;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private JugadorRepository jugadores;
    @Autowired private TenenciaRepository tenencias;

    private String tokenUsuario;
    private String tokenSuperusuario;

    @BeforeEach
    void iniciarSesiones() throws Exception {
        tokenUsuario = tokenDeUsuarioNuevo();
        tokenSuperusuario = login(SUPERUSUARIO_EMAIL, SUPERUSUARIO_PASSWORD);
    }

    @Test
    void sinSesionResponde401() throws Exception {
        JsonNode error = leer(mockMvc.perform(get(URL)).andExpect(status().isUnauthorized()));

        assertEquals("La autenticación es requerida", error.path("mensaje").asText());
    }

    @Test
    void unUsuarioComunRecibe403() throws Exception {
        mockMvc.perform(get(URL).header("Authorization", "Bearer " + tokenUsuario))
                .andExpect(status().isForbidden());
    }

    @Test
    void elSuperusuarioVeElTableroCompleto() throws Exception {
        JsonNode tablero = leer(mockMvc.perform(get(URL).header("Authorization", "Bearer " + tokenSuperusuario))
                .andExpect(status().isOk()));

        for (String bloque : new String[]{"periodo", "volumen", "jugadoresMasNegociados", "mayoresSubas",
                "mayoresBajas", "usuarios", "rankingPortfolios", "aciertosSenales"}) {
            assertTrue(tablero.has(bloque), "Falta el bloque " + bloque + " en " + tablero);
        }
        assertEquals("DIA", tablero.path("periodo").path("agrupacion").asText());
        assertEquals(30, tablero.path("volumen").size(), "Una fila por cada uno de los 30 días por defecto");
    }

    @Test
    void unaCompraQuedaEnElVolumenDeHoyDelCanalSuperusuario() throws Exception {
        Usuario superusuario = usuarios.findByRol(Rol.SUPERUSUARIO).orElseThrow();
        Jugador jugador = jugadores.saveAndFlush(new Jugador("Metricas " + UUID.randomUUID(), "Equipo", Liga.LA_LIGA, "DEL"));
        tenencias.saveAndFlush(new Tenencia(superusuario, jugador, 100, BigDecimal.ONE));
        String hoy = LocalDate.now(clock.withZone(ClockConfig.ZONA_NEGOCIO)).toString();
        long antes = operacionesSuperusuarioDe(hoy);

        mockMvc.perform(post("/api/ordenes/compra")
                        .header("Authorization", "Bearer " + tokenUsuario)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorId\":" + jugador.getId() + ",\"cantidad\":1}"))
                .andExpect(status().isCreated());

        assertEquals(antes + 1, operacionesSuperusuarioDe(hoy));
    }

    @Test
    void unPeriodoInvertidoResponde400() throws Exception {
        JsonNode error = leer(mockMvc.perform(get(URL + "?desde=2026-12-01&hasta=2026-11-01")
                        .header("Authorization", "Bearer " + tokenSuperusuario))
                .andExpect(status().isBadRequest()));

        assertEquals("La fecha desde no puede ser posterior a hasta", error.path("mensaje").asText());
    }

    @Test
    void unaAgrupacionDesconocidaResponde400() throws Exception {
        JsonNode error = leer(mockMvc.perform(get(URL + "?agrupacion=mes")
                        .header("Authorization", "Bearer " + tokenSuperusuario))
                .andExpect(status().isBadRequest()));

        assertEquals("La agrupación debe ser dia o semana", error.path("mensaje").asText());
    }

    @Test
    void unaFechaMalEscritaResponde400() throws Exception {
        mockMvc.perform(get(URL + "?desde=2026-13-01").header("Authorization", "Bearer " + tokenSuperusuario))
                .andExpect(status().isBadRequest());
    }

    private long operacionesSuperusuarioDe(String dia) throws Exception {
        JsonNode tablero = leer(mockMvc.perform(get(URL + "?desde=" + dia + "&hasta=" + dia)
                        .header("Authorization", "Bearer " + tokenSuperusuario))
                .andExpect(status().isOk()));
        JsonNode fila = tablero.path("volumen").get(0);
        assertEquals(dia, fila.path("inicio").asText(), tablero.toString());
        return fila.path("superusuario").path("operaciones").asLong();
    }

    private JsonNode leer(ResultActions resultado) throws Exception {
        return objectMapper.readTree(resultado.andReturn().getResponse().getContentAsString());
    }

    private String tokenDeUsuarioNuevo() throws Exception {
        String sufijo = UUID.randomUUID().toString().substring(0, 8);
        String email = "avanzadas-" + sufijo + "@example.com";
        String contrasena = "Clave-" + sufijo;
        mockMvc.perform(post("/api/usuarios/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ana\",\"email\":\"" + email + "\",\"password\":\"" + contrasena + "\"}"))
                .andExpect(status().isCreated());
        return login(email, contrasena);
    }

    private String login(String email, String contrasena) throws Exception {
        String respuesta = mockMvc.perform(post("/api/usuarios/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + contrasena + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(respuesta).get("token").asText();
    }
}
