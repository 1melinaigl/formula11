import { useCallback, useRef, useState } from 'react'
import { endpoints } from '../api/endpoints'
import { describirResultado } from '../components/mercado/mercado'
import { MENSAJE_CANCELACION, describirOfertaPublicada } from '../components/ofertas/ofertas'
import { useSesion } from './useSesion'

const SIN_OPERACION = { enviando: null, resultado: null, error: null }

// Estos códigos significan que los datos en pantalla quedaron viejos (otro usuario tomó la oferta, cambió el
// saldo reservado...): además de mostrar el error, se vuelven a pedir.
const DATOS_DESACTUALIZADOS = new Set([409, 422])

// Publicar, aceptar y cancelar. Una sola operación a la vez: mientras hay una en curso, las demás se ignoran
// (evita el doble envío aunque se toque dos veces o se presione Enter). Nunca se reenvía una operación sola.
// alTerminar() se llama después de una operación exitosa, para volver a pedir las listas y el saldo.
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
