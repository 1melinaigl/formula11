import { porcentajeAFraccion } from '../cotizaciones/cotizaciones'

export const COLORES = {
  valor: '#e07210',
  invertido: '#2690b0',
  ganancia: '#1c9c8c',
  perdida: '#e2414f',
}

const MAXIMO_COMPOSICION = 7

export function enriquecerTenencias(posiciones) {
  return posiciones.map(({ jugador = {}, ...posicion }) => ({
    ...jugador,
    jugadorId: jugador.id,
    cantidad: Number(posicion.cantidad),
    precioPromedio: Number(posicion.precioPromedio),
    precioActual: Number(posicion.precioActual),
    invertido: Number(posicion.invertido),
    valorActual: Number(posicion.valorActual),
    ganancia: Number(posicion.ganancia),
    rendimiento: porcentajeAFraccion(posicion.gananciaPorcentaje),
  }))
}

export function resumenPortfolio(data) {
  const saldo = Number(data?.saldo ?? 0)
  const invertido = Number(data?.invertido ?? 0)
  const valorActual = Number(data?.valorTenencias ?? 0)
  return {
    saldo,
    invertido,
    valorActual,
    ganancia: Number(data?.ganancia ?? 0),
    rendimiento: invertido > 0 ? porcentajeAFraccion(data.gananciaPorcentaje) : null,
    total: saldo + valorActual,
    fechaValuacion: data?.fechaValuacion ?? null,
  }
}

export function normalizarEvolucion(data) {
  return (data?.puntos || [])
    .filter((punto) => punto?.fecha && Number.isFinite(Number(punto.valor)))
    .map((punto) => ({ fecha: punto.fecha, valor: Number(punto.valor), invertido: Number(punto.invertido ?? 0) }))
    .sort((a, b) => a.fecha.localeCompare(b.fecha))
}

export function ordenarTenencias(tenencias) {
  return [...tenencias].sort((a, b) => b.valorActual - a.valorActual || a.nombre.localeCompare(b.nombre, 'es'))
}

export function composicion(tenencias) {
  const conValor = tenencias.filter((tenencia) => tenencia.valorActual > 0)
  const total = conValor.reduce((suma, tenencia) => suma + tenencia.valorActual, 0)
  if (!total) return []
  const ordenadas = ordenarTenencias(conValor)
  const principales = ordenadas.slice(0, MAXIMO_COMPOSICION).map((tenencia) => ({ nombre: tenencia.nombre, valor: tenencia.valorActual }))
  const resto = ordenadas.slice(MAXIMO_COMPOSICION)
  if (resto.length) principales.push({ nombre: `Otros (${resto.length})`, valor: resto.reduce((suma, tenencia) => suma + tenencia.valorActual, 0) })
  return principales.map((fila) => ({ ...fila, porcentaje: fila.valor / total }))
}

export function gananciasPorJugador(tenencias) {
  return tenencias
    .filter((tenencia) => tenencia.ganancia != null)
    .map((tenencia) => ({ nombre: tenencia.nombre, ganancia: tenencia.ganancia }))
    .sort((a, b) => b.ganancia - a.ganancia)
}
