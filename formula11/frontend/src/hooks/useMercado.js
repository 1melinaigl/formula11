import { useCallback, useEffect, useState } from 'react'
import { endpoints } from '../api/endpoints'
import { describirResultado, normalizarMercado, normalizarPortfolio, tenenciaDe } from '../components/mercado/mercado'
import { useSesion } from './useSesion'

export function useMercado(jugadorId, { habilitado = true } = {}) {
  const { usuario, solicitarProtegida } = useSesion()
  const [datos, setDatos] = useState({ portfolio: null, mercado: normalizarMercado(null), cargando: Boolean(usuario && habilitado), error: null })
  const [operacion, setOperacion] = useState({ enviando: false, resultado: null, error: null })
  const [version, setVersion] = useState(0)

  useEffect(() => {
    if (!usuario || !habilitado) return undefined

    let activo = true

    Promise.all([
      solicitarProtegida(endpoints.portfolio(usuario.id)),
      solicitarProtegida(endpoints.mercadoJugador(jugadorId)),
    ])
      .then(([portfolio, mercado]) => {
        if (activo) setDatos({ portfolio: normalizarPortfolio(portfolio), mercado: normalizarMercado(mercado), cargando: false, error: null })
      })
      .catch((error) => {
        if (activo) setDatos((actual) => ({ ...actual, cargando: false, error }))
      })

    return () => { activo = false }
  }, [habilitado, jugadorId, solicitarProtegida, usuario, version])

  const operar = useCallback(async (tipo, cantidad) => {
    setOperacion({ enviando: true, resultado: null, error: null })
    try {
      const url = tipo === 'COMPRA' ? endpoints.comprar : endpoints.vender
      const orden = await solicitarProtegida(url, { method: 'POST', body: { jugadorId: Number(jugadorId), cantidad } })
      setOperacion({ enviando: false, resultado: describirResultado(orden), error: null })
      setVersion((actual) => actual + 1)
      return true
    } catch (error) {
      setOperacion({ enviando: false, resultado: null, error })
      return false
    }
  }, [jugadorId, solicitarProtegida])

  const limpiarOperacion = useCallback(() => setOperacion((actual) => (actual.enviando ? actual : { enviando: false, resultado: null, error: null })), [])

  const reintentar = useCallback(() => setVersion((actual) => actual + 1), [])

  return {
    cargando: Boolean(usuario && habilitado && datos.cargando),
    error: datos.error,
    saldo: datos.portfolio?.saldo ?? 0,
    tenencia: datos.portfolio ? tenenciaDe(datos.portfolio, jugadorId) : null,
    ...datos.mercado,
    enviando: operacion.enviando,
    resultado: operacion.resultado,
    errorOperacion: operacion.error,
    operar,
    limpiarOperacion,
    reintentar,
  }
}
