package com.formula11.persistence.jugadores;

import com.formula11.model.jugadores.Jugador;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.List;
import com.formula11.model.jugadores.Liga;

public interface JugadorRepository extends JpaRepository<Jugador, Long>, JpaSpecificationExecutor<Jugador> {
    List<Jugador> findAllByOrderByNombreAsc();
    Optional<Jugador> findByExternalProviderAndExternalId(String externalProvider, String externalId);
    void deleteAllByOrigen(String origen);
    List<Jugador> findAllByOrigen(String origen);
    Optional<Jugador> findByWhoscoredId(String whoscoredId);
    List<Jugador> findByLigaAndNombreIgnoreCase(Liga liga, String nombre);
    List<Jugador> findByLiga(Liga liga);

    /** true si el jugador tiene ofertas P2P (feature 019): la sincronización no borra esos jugadores legacy. */
    @Query("select case when count(o) > 0 then true else false end from Oferta o where o.jugador.id = :jugadorId")
    boolean tieneOfertas(@Param("jugadorId") Long jugadorId);
}
