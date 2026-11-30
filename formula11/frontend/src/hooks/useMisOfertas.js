import { useCallback } from 'react'
import { endpoints } from '../api/endpoints'
import { construirConsultaMias, normalizarPaginaOfertas } from '../components/ofertas/ofertas'
import { useConsultaPaginada } from './useConsultaPaginada'

const construirUrl = (consulta) => `${endpoints.misOfertas}?${construirConsultaMias(consulta)}`

// Ofertas del usuario de la sesión, de la más nueva a la más vieja, con filtro opcional por estado.
export function useMisOfertas({ habilitado = true } = {}) {
  const { consulta, respuesta, cargando, error, actualizarConsulta } = useConsultaPaginada({
    consultaInicial: { page: 0, estado: '' },
    construirUrl,
    normalizar: normalizarPaginaOfertas,
    habilitado,
  })

  const cambiarPagina = useCallback((page) => {
    if (page === consulta.page) return
    actualizarConsulta((actual) => ({ ...actual, page }))
  }, [actualizarConsulta, consulta.page])

  const cambiarEstado = useCallback((estado) => {
    if (estado === consulta.estado) return
    actualizarConsulta({ estado, page: 0 })
  }, [actualizarConsulta, consulta.estado])

  const refrescar = useCallback(() => actualizarConsulta((actual) => ({ ...actual })), [actualizarConsulta])

  return { ...respuesta, estado: consulta.estado, cargando, error, cambiarPagina, cambiarEstado, refrescar }
}
