package com.formula11.e2e.mercado;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.formula11.model.jugadores.Jugador;
import com.formula11.model.jugadores.Liga;
import com.formula11.model.mercado.Cuenta;
import com.formula11.model.mercado.Tenencia;
import com.formula11.model.usuarios.Rol;
import com.formula11.model.usuarios.Usuario;
import com.formula11.persistence.jugadores.JugadorRepository;
import com.formula11.persistence.mercado.CuentaRepository;
import com.formula11.persistence.mercado.TenenciaRepository;
import com.formula11.persistence.usuarios.UsuarioRepository;
import com.formula11.security.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Flujo HTTP completo del mercado P2P (feature 019), con seguridad, services y PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("e2e")
class OfertaE2ETest {
    @Container static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarios;
    @Autowired JugadorRepository jugadores;
    @Autowired CuentaRepository cuentas;
    @Autowired TenenciaRepository tenencias;
    @Autowired JwtService jwtService;
    @Autowired JdbcTemplate jdbc;

    Usuario superusuario;
    Usuario ana;
    Usuario bruno;
    Jugador jugador;
    String tokenSuper;
    String tokenAna;
    String tokenBruno;

    @BeforeEach
    void preparar() {
        limpiar();
        superusuario = new Usuario("Super", "super-p2p-e2e@example.com", "hash");
        superusuario.asignarRol(Rol.SUPERUSUARIO);
        usuarios.saveAndFlush(superusuario);
        jugador = jugadores.saveAndFlush(new Jugador("Barella", "Inter", Liga.SERIE_A, "MED"));
        ana = usuarios.saveAndFlush(new Usuario("Ana", "ana-p2p-e2e@example.com", "hash"));
        bruno = usuarios.saveAndFlush(new Usuario("Bruno", "bruno-p2p-e2e@example.com", "hash"));
        cuentas.saveAndFlush(new Cuenta(ana, new BigDecimal("100")));
        cuentas.saveAndFlush(new Cuenta(bruno, new BigDecimal("100")));
        tenencias.saveAndFlush(new Tenencia(superusuario, jugador, 90, BigDecimal.ONE));
        tenencias.saveAndFlush(new Tenencia(bruno, jugador, 10, BigDecimal.ONE));
        tokenSuper = jwtService.generarToken(superusuario.getId(), superusuario.getEmail(), Rol.SUPERUSUARIO);
        tokenAna = jwtService.generarToken(ana.getId(), ana.getEmail(), Rol.USUARIO);
        tokenBruno = jwtService.generarToken(bruno.getId(), bruno.getEmail(), Rol.USUARIO);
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

    private ResultActions publicar(String token, String tipo, int cantidad, String precio) throws Exception {
        return mockMvc.perform(post("/api/ofertas").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"jugadorId\":" + jugador.getId() + ",\"tipo\":\"" + tipo + "\",\"cantidad\":" + cantidad
                        + ",\"precioUnitario\":" + precio + "}"));
    }

    private ResultActions aceptar(String token, long ofertaId, int cantidad) throws Exception {
        return mockMvc.perform(post("/api/ofertas/" + ofertaId + "/aceptar").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cantidad\":" + cantidad + "}"));
    }

    private long idDe(ResultActions resultado) throws Exception {
        return objectMapper.readTree(resultado.andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void publicarListarAceptarYCancelar() throws Exception {
        long ofertaId = idDe(publicar(tokenAna, "COMPRA", 5, "1.2")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("COMPRA"))
                .andExpect(jsonPath("$.publicador").value("Ana"))
                .andExpect(jsonPath("$.estado").value("ABIERTA"))
                .andExpect(jsonPath("$.cantidadPendiente").value(5))
                .andExpect(jsonPath("$.importePendiente").value(6.0))
                .andExpect(jsonPath("$.propia").value(true))
                .andExpect(jsonPath("$.jugador.nombre").value("Barella")));

        mockMvc.perform(get("/api/ofertas").param("jugadorId", String.valueOf(jugador.getId())).param("tipo", "COMPRA")
                        .header("Authorization", "Bearer " + tokenBruno))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(ofertaId))
                .andExpect(jsonPath("$.content[0].propia").value(false))
                .andExpect(jsonPath("$.totalElements").value(1));

        aceptar(tokenBruno, ofertaId, 2)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("VENTA"))
                .andExpect(jsonPath("$.cantidad").value(2))
                .andExpect(jsonPath("$.precioUnitario").value(1.2))
                .andExpect(jsonPath("$.total").value(2.4))
                .andExpect(jsonPath("$.saldoPosterior").value(102.4))
                .andExpect(jsonPath("$.contraparte").value("Ana"))
                .andExpect(jsonPath("$.estrategia").isEmpty());

        mockMvc.perform(get("/api/usuarios/" + ana.getId() + "/transacciones").header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].tipo").value("COMPRA"))
                .andExpect(jsonPath("$.content[0].contraparte").value("Bruno"))
                .andExpect(jsonPath("$.content[0].saldoPosterior").value(97.6));

        mockMvc.perform(delete("/api/ofertas/" + ofertaId).header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADA"))
                .andExpect(jsonPath("$.cantidadPendiente").value(3))
                .andExpect(jsonPath("$.fechaCierre", notNullValue()));

        mockMvc.perform(get("/api/ofertas/mias").header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].estado").value("CANCELADA"));
    }

    @Test
    void ofertaDeVentaCompradaPorOtroUsuario() throws Exception {
        long ofertaId = idDe(publicar(tokenBruno, "VENTA", 3, "1.1").andExpect(status().isCreated()));

        mockMvc.perform(post("/api/ordenes/venta").header("Authorization", "Bearer " + tokenBruno)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jugadorId\":" + jugador.getId() + ",\"cantidad\":8}"))
                .andExpect(status().isUnprocessableEntity());

        aceptar(tokenAna, ofertaId, 3)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("COMPRA"))
                .andExpect(jsonPath("$.contraparte").value("Bruno"))
                .andExpect(jsonPath("$.saldoPosterior").value(96.7));

        aceptar(tokenAna, ofertaId, 1)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("La oferta ya no está abierta"))
                .andExpect(jsonPath("$.correlationId", notNullValue()));
    }

    @Test
    void erroresConElEsquemaDeLaApi() throws Exception {
        publicar(tokenAna, "COMPRA", 0, "1").andExpect(status().isBadRequest());
        publicar(tokenAna, "TRUEQUE", 1, "1").andExpect(status().isBadRequest());
        publicar(tokenAna, "COMPRA", 1, "1.00001").andExpect(status().isBadRequest());
        publicar(tokenAna, "COMPRA", 1, "2").andExpect(status().isUnprocessableEntity());
        publicar(tokenAna, "VENTA", 1, "1").andExpect(status().isUnprocessableEntity());
        publicar(tokenSuper, "COMPRA", 1, "1")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("El superusuario no puede operar en el mercado"));
        mockMvc.perform(post("/api/ofertas").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/ofertas").param("size", "101").header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/ofertas/mias").header("Authorization", "Bearer " + tokenSuper))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/ofertas").header("Authorization", "Bearer " + tokenSuper))
                .andExpect(status().isOk());

        long ofertaId = idDe(publicar(tokenAna, "COMPRA", 2, "1").andExpect(status().isCreated()));
        aceptar(tokenAna, ofertaId, 1).andExpect(status().isUnprocessableEntity());
        aceptar(tokenBruno, ofertaId, 3)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("La oferta solo tiene 2 tokens pendientes"));
        aceptar(tokenBruno, 999_999L, 1).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/ofertas/" + ofertaId).header("Authorization", "Bearer " + tokenBruno))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("La oferta es de otro usuario"));
        mockMvc.perform(delete("/api/ofertas/" + ofertaId).header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/ofertas/" + ofertaId).header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isConflict());
    }
}
