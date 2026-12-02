import { useCallback, useEffect, useRef, useState } from 'react'
import { endpoints } from '../api/endpoints'
import {
  INTERVALO_ALERTAS_MS,
  TAMANO_CONSULTA_ALERTAS,
  agregarVistas,
  borrarVistas,
  construirConsultaSenales,
  leerVistas,
  normalizarSenales,
  senalesNuevas,
} from '../components/senales/senales'
import { useSesion } from './useSesion'

const CONSULTA_VIGENTES = construirConsultaSenales({ vigentes: true, page: 0, size: TAMANO_CONSULTA_ALERTAS })

export function useAlertasSenales() {
  const { usuario, solicitarProtegida } = useSesion()
  const usuarioId = usuario?.id ?? null
  const [alerta, setAlerta] = useState({ usuarioId: null, nuevas: [] })
  const ultimoUsuario = useRef(null)

  useEffect(() => {
    if (usuarioId == null) {
      if (ultimoUsuario.current != null) borrarVistas(ultimoUsuario.current)
      ultimoUsuario.current = null
      return undefined
    }

    ultimoUsuario.current = usuarioId
    let activo = true
    let pendiente = false

    const consultar = () => {
      if (pendiente) return
      pendiente = true
      solicitarProtegida(`${endpoints.senales}?${CONSULTA_VIGENTES}`)
        .then((data) => {
          if (activo) setAlerta({ usuarioId, nuevas: senalesNuevas(normalizarSenales(data).senales, leerVistas(usuarioId)) })
        })
        .catch(() => {})
        .finally(() => { pendiente = false })
    }

    consultar()
    const intervalo = setInterval(consultar, INTERVALO_ALERTAS_MS)
    return () => {
      activo = false
      clearInterval(intervalo)
    }
  }, [solicitarProtegida, usuarioId])

  const nuevas = alerta.usuarioId === usuarioId && usuarioId != null ? senalesNuevas(alerta.nuevas, leerVistas(usuarioId)) : []

  const marcarVistas = useCallback(() => {
    if (usuarioId != null) agregarVistas(usuarioId, alerta.nuevas.map((senal) => senal.id))
    setAlerta({ usuarioId, nuevas: [] })
  }, [alerta.nuevas, usuarioId])

  return { nuevas, cerrar: marcarVistas, verSenales: marcarVistas }
}
