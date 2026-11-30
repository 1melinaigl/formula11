package com.formula11.unit.service.jugadores;

import com.formula11.adapter.footballdata.FootballDataPort;
import com.formula11.model.jugadores.Jugador;
import com.formula11.model.jugadores.Liga;
import com.formula11.persistence.jugadores.JugadorRepository;
import com.formula11.persistence.mercado.TenenciaRepository;
import com.formula11.persistence.mercado.TransaccionRepository;
import com.formula11.persistence.usuarios.UsuarioRepository;
import com.formula11.service.jugadores.SincronizacionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Feature 019 (FR-012a): la sincronización conserva los jugadores legacy que tienen ofertas P2P. */
@ExtendWith(MockitoExtension.class)
class SincronizacionLegacyOfertasTest {
    @Mock
    private FootballDataPort footballDataPort;
    @Mock
    private JugadorRepository jugadorRepository;
    @Mock
    private TenenciaRepository tenenciaRepository;
    @Mock
    private TransaccionRepository transaccionRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @InjectMocks
    private SincronizacionService sincronizacionService;

    private static Jugador legacy(Long id, String nombre) {
        Jugador jugador = new Jugador(nombre, "Equipo", Liga.SERIE_A, "MED");
        ReflectionTestUtils.setField(jugador, "id", id);
        return jugador;
    }

    @Test
    void conservaElLegacyConOfertasYBorraElQueNoTieneNada() {
        Jugador conOfertas = legacy(1L, "Con ofertas");
        Jugador sinNada = legacy(2L, "Sin nada");
        when(footballDataPort.estaConfigurado()).thenReturn(true);
        when(footballDataPort.obtenerEquipos(any(Liga.class))).thenReturn(List.of());
        when(jugadorRepository.findAllByOrigen("LEGACY")).thenReturn(List.of(conOfertas, sinNada));
        when(transaccionRepository.existsByJugadorId(1L)).thenReturn(false);
        when(transaccionRepository.existsByJugadorId(2L)).thenReturn(false);
        when(jugadorRepository.tieneOfertas(1L)).thenReturn(true);
        when(jugadorRepository.tieneOfertas(2L)).thenReturn(false);

        sincronizacionService.sincronizar();

        verify(jugadorRepository, never()).delete(conOfertas);
        verify(jugadorRepository).delete(sinNada);
    }
}
