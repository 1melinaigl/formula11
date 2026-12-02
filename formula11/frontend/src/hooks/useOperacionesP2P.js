import { useCallback, useRef, useState } from 'react'
import { endpoints } from '../api/endpoints'
import { describirResultado } from '../components/mercado/mercado'
import { MENSAJE_CANCELACION, describirOfertaPublicada } from '../components/ofertas/ofertas'
import { useSesion } from './useSesion'

const SIN_OPERACION = { enviando: null, resultado: null, error: null }

const DATOS_DESACTUALIZADOS = new Set([409, 422])

export function useOperacionesP2P({ alTerminar } = {}) {
  const { solicitarProtegida } = useSesion()
  const [estado, setEstado] = useState(SIN_OPERACION)
  const enCurso = useRef(false)

  const ejecutar = useCallback(async (clave, pedido, describir) => {
    if (enCurso.current) return false
    enCurso.current = true
    setEstado({ enviando: clave, resultado: null, error: null })
    try {
      const data = await pedido()
      setEstado({ enviando: null, resultado: describir(data), error: null })
      alTerminar?.()
      return true
    } catch (error) {
      setEstado({ enviando: null, resultado: null, error })
      if (DATOS_DESACTUALIZADOS.has(error?.api?.status)) alTerminar?.()
      return false
    } finally {
      enCurso.current = false
    }
  }, [alTerminar])

  const publicar = useCallback((oferta) => ejecutar(
    'publicar',
    () => solicitarProtegida(endpoints.ofertas, { method: 'POST', body: oferta }),
    describirOfertaPublicada,
  ), [ejecutar, solicitarProtegida])

  const aceptar = useCallback((oferta, cantidad) => ejecutar(
    `aceptar-${oferta.id}`,
    () => solicitarProtegida(endpoints.aceptarOferta(oferta.id), { method: 'POST', body: { cantidad } }),
    describirResultado,
  ), [ejecutar, solicitarProtegida])

  const cancelar = useCallback((oferta) => ejecutar(
    `cancelar-${oferta.id}`,
    () => solicitarProtegida(endpoints.oferta(oferta.id), { method: 'DELETE' }),
    () => MENSAJE_CANCELACION,
  ), [ejecutar, solicitarProtegida])

  const limpiar = useCallback(() => setEstado((actual) => (actual.enviando ? actual : SIN_OPERACION)), [])

  return { ...estado, publicar, aceptar, cancelar, limpiar }
}
