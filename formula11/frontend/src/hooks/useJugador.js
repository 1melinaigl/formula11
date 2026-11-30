import { useEffect, useState } from 'react'
import { endpoints } from '../api/endpoints'
import { useSesion } from './useSesion'

// Datos básicos de un jugador (nombre, equipo, posición) para encabezar el mercado P2P de ese jugador.
// Con id null no consulta nada.
export function useJugador(id) {
  const { usuario, solicitarProtegida } = useSesion()
  const activo = Boolean(usuario && id)
  const [estado, setEstado] = useState({ jugador: null, cargando: activo, error: null })

  useEffect(() => {
    if (!activo) return undefined
    let vigente = true
    solicitarProtegida(endpoints.jugador(id))
      .then((jugador) => { if (vigente) setEstado({ jugador, cargando: false, error: null }) })
      .catch((error) => { if (vigente) setEstado({ jugador: null, cargando: false, error }) })
    return () => { vigente = false }
  }, [activo, id, solicitarProtegida])

  return { ...estado, cargando: activo && estado.cargando }
}
