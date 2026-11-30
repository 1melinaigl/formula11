import { useCallback, useEffect, useState } from 'react'
import { endpoints } from '../api/endpoints'
import { consultaMetricas, normalizarMetricas } from '../components/metricas/metricas'
import { useSesion } from './useSesion'

// Con habilitado=false (usuario que no es superusuario) no se consulta nada.
// Si un pedido falla, se conservan las métricas anteriores y se guarda el error.
export function useMetricasAvanzadas({ habilitado = true } = {}) {
  const { usuario, solicitarProtegida } = useSesion()
  const [pedido, setPedido] = useState({ consulta: '', intento: 0 })
  const [estado, setEstado] = useState({ metricas: normalizarMetricas(null), cargando: Boolean(usuario && habilitado), error: null })

  useEffect(() => {
    if (!usuario || !habilitado) return undefined

    let activo = true

    solicitarProtegida(endpoints.metricasAvanzadas(pedido.consulta))
      .then((data) => {
        if (activo) setEstado({ metricas: normalizarMetricas(data), cargando: false, error: null })
      })
      .catch((error) => {
        if (activo) setEstado((actual) => ({ ...actual, cargando: false, error }))
      })

    return () => { activo = false }
  }, [habilitado, pedido, solicitarProtegida, usuario])

  const aplicar = useCallback((filtros) => {
    setEstado((actual) => ({ ...actual, cargando: true, error: null }))
    setPedido((actual) => ({ consulta: consultaMetricas(filtros), intento: actual.intento + 1 }))
  }, [])

  const reintentar = useCallback(() => {
    setEstado((actual) => ({ ...actual, cargando: true, error: null }))
    setPedido((actual) => ({ ...actual, intento: actual.intento + 1 }))
  }, [])

  return { ...estado, cargando: Boolean(usuario && habilitado && estado.cargando), aplicar, reintentar }
}
