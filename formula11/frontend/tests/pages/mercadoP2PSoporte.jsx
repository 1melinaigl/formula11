import { render } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { expect } from 'vitest'
import App from '../../src/App'
import { SesionProvider } from '../../src/context/SesionContext'
import { server } from '../../src/test/server'

export const barella = { id: 7, nombre: 'Nicolò Barella', equipo: 'FC Internazionale Milano', liga: 'Serie A', posicion: 'MED' }

// Formas de backend/specs/019-mercado-p2p/contracts/openapi-p2p.yaml.
export function oferta(id, tipo, { publicador = 'Bruno', pendiente = 5, total = pendiente, precio = 1.2, estado = 'ABIERTA', propia = false } = {}) {
  return {
    id, tipo, jugador: barella, publicador, cantidadTotal: total, cantidadPendiente: pendiente,
    precioUnitario: precio, importePendiente: pendiente * precio, estado,
    fechaCreacion: '2026-11-28T12:00:00Z', fechaCierre: estado === 'ABIERTA' ? null : '2026-11-28T13:00:00Z', propia,
  }
}

export function pagina(content) {
  return { content, page: 0, size: 10, totalElements: content.length, totalPages: content.length ? 1 : 0 }
}

export function error(status, mensaje, correlationId) {
  return HttpResponse.json({ mensaje, timestamp: '2026-11-28T15:00:00Z', correlationId }, { status })
}

export function renderRuta(ruta, usuario = { id: 11, nombre: 'Ana Formula', rol: 'USUARIO' }) {
  window.history.pushState({}, '', ruta)
  if (usuario) window.sessionStorage.setItem('formula11.session', JSON.stringify({ token: 'p2p-token', usuario }))
  return render(<SesionProvider><App /></SesionProvider>)
}

// Cada lista puede ser un arreglo fijo o una función del número de pedido (para ver el refresco).
export function usarMercado({ ventas = [], compras = [], mias = [], saldo = 100, tokens = 0, precio = 1.2 } = {}) {
  const llamadas = { ventas: 0, compras: 0, mias: 0, portfolio: 0, estados: [], jugadorIds: [] }
  const resolver = (lista, n) => (typeof lista === 'function' ? lista(n) : lista)
  server.use(
    http.get('/api/ofertas', ({ request }) => {
      expect(request.headers.get('Authorization')).toBe('Bearer p2p-token')
      const url = new URL(request.url)
      llamadas.jugadorIds.push(url.searchParams.get('jugadorId'))
      if (url.searchParams.get('tipo') === 'VENTA') return HttpResponse.json(pagina(resolver(ventas, ++llamadas.ventas)))
      return HttpResponse.json(pagina(resolver(compras, ++llamadas.compras)))
    }),
    http.get('/api/ofertas/mias', ({ request }) => {
      llamadas.estados.push(new URL(request.url).searchParams.get('estado'))
      return HttpResponse.json(pagina(resolver(mias, ++llamadas.mias)))
    }),
    http.get('/api/jugadores/:id/mercado', () => HttpResponse.json({ jugadorId: 7, tokensEmitidos: 100, tokensDisponibles: 0, precioVigente: precio, fechaCotizacion: '2026-11-23' })),
    http.get('/api/usuarios/:id/portfolio', () => {
      llamadas.portfolio++
      const posiciones = tokens ? [{ jugador: barella, cantidad: tokens, precioPromedio: 1, precioActual: precio, invertido: tokens, valorActual: tokens * precio, ganancia: 0, gananciaPorcentaje: 0 }] : []
      return HttpResponse.json({ usuarioId: 11, fechaValuacion: '2026-11-23', saldo, invertido: 0, valorTenencias: 0, ganancia: 0, gananciaPorcentaje: 0, posiciones })
    }),
    http.get('/api/jugadores/:id', () => HttpResponse.json(barella)),
  )
  return llamadas
}

export const operacionVenta = {
  id: 90, tipo: 'VENTA', jugador: barella, cantidad: 2, precioUnitario: 1.2, total: 2.4, saldoPosterior: 102.4,
  contraparte: 'Bruno', fecha: '2026-11-28T15:00:00Z', estrategia: null, version: null,
}
