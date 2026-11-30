package com.formula11.persistence.mercado;

import com.formula11.model.mercado.Oferta;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface OfertaRepository extends JpaRepository<Oferta, Long> {
    /** Bloquea la fila de la oferta: aceptar y cancelar la misma oferta se hacen de a una (research R4). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Oferta o where o.id = :id")
    Optional<Oferta> findByIdForUpdate(@Param("id") Long id);

    @Query(value = """
            select o from Oferta o
            join fetch o.jugador
            join fetch o.usuario
            where o.estado = :estado
              and (:jugadorId is null or o.jugador.id = :jugadorId)
              and (:tipo is null or o.tipo = :tipo)
            """,
            countQuery = """
            select count(o) from Oferta o
            where o.estado = :estado
              and (:jugadorId is null or o.jugador.id = :jugadorId)
              and (:tipo is null or o.tipo = :tipo)
            """)
    Page<Oferta> buscarPorEstado(@Param("estado") Oferta.Estado estado,
                                 @Param("jugadorId") Long jugadorId,
                                 @Param("tipo") Oferta.Tipo tipo,
                                 Pageable pageable);

    /** Ofertas abiertas, con filtros opcionales por jugador y tipo. */
    default Page<Oferta> buscarAbiertas(Long jugadorId, Oferta.Tipo tipo, Pageable pageable) {
        return buscarPorEstado(Oferta.Estado.ABIERTA, jugadorId, tipo, pageable);
    }

    @Query(value = """
            select o from Oferta o
            join fetch o.jugador
            join fetch o.usuario
            where o.usuario.id = :usuarioId
              and (:estado is null or o.estado = :estado)
            """,
            countQuery = """
            select count(o) from Oferta o
            where o.usuario.id = :usuarioId
              and (:estado is null or o.estado = :estado)
            """)
    Page<Oferta> buscarDeUsuario(@Param("usuarioId") Long usuarioId,
                                 @Param("estado") Oferta.Estado estado,
                                 Pageable pageable);
}
