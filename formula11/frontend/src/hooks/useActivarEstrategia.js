import { useCallback, useState } from 'react'
import { endpoints } from '../api/endpoints'
import { useSesion } from './useSesion'

const SIN_ENVIO = { enviando: false, error: null }

export function useActivarEstrategia(alActivar) {
  const { solicitarProtegida } = useSesion()
  const [estado, setEstado] = useState(SIN_ENVIO)

  const activar = useCallback(async (codigo) => {
    setEstado({ enviando: true, error: null })
    try {
      await solicitarProtegida(endpoints.activarEstrategia(codigo), { method: 'POST' })
      setEstado(SIN_ENVIO)
      alActivar()
    } catch (error) {
      setEstado({ enviando: false, error })
    }
  }, [alActivar, solicitarProtegida])

  return { ...estado, activar }
}
