import { useCallback } from 'react'
import { endpoints } from '../api/endpoints'
import { construirConsultaAbiertas, normalizarPaginaOfertas } from '../components/ofertas/ofertas'
import { useConsultaPaginada } from './useConsultaPaginada'

const construirUrl = (consulta) => `${endpoints.ofertas}?${construirConsultaAbiertas(consulta)}`

// Ofertas abiertas de un tipo (y de un jugador, si se eligió). El backend las ordena por mejor precio.
// refrescar() vuelve a pedir la página actual: se usa después de publicar, aceptar o cancelar.
export function useOfertasAbiertas({ tipo, jugadorId = null, habilitado = true }) {
  const { consulta, respuesta, cargando, error, actualizarConsulta } = useConsultaPaginada({
    consultaInicial: { page: 0, tipo, jugadorId },
    construirUrl,
    normalizar: normalizarPaginaOfertas,
    habilitado,
  })

  const cambiarPagina = useCallback((page) => {
    if (page === consulta.page) return
    actualizarConsulta((actual) => ({ ...actual, page }))
  }, [actualizarConsulta, consulta.page])

  // Un objeto de consulta nuevo vuelve a disparar el pedido, aunque tenga los mismos valores.
  const refrescar = useCallback(() => actualizarConsulta((actual) => ({ ...actual })), [actualizarConsulta])

  return { ...respuesta, cargando, error, cambiarPagina, refrescar }
}
