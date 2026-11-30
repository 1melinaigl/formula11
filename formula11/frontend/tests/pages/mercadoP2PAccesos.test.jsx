import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { beforeEach, describe, expect, it } from 'vitest'
import { server } from '../../src/test/server'
import { operacionVenta, pagina, renderRuta, usarMercado } from './mercadoP2PSoporte'

describe('mercado P2P: accesos (009)', () => {
  beforeEach(() => window.sessionStorage.clear())

  it('el usuario entra desde el menú y el encabezado muestra la sección', async () => {
    const user = userEvent.setup()
    usarMercado()

    renderRuta('/')
    await user.click(await screen.findByRole('button', { name: /Mercado P2P/ }))

    expect(await screen.findByRole('heading', { name: 'Mercado P2P' })).toBeInTheDocument()
    expect(document.querySelector('.breadcrumb')).toHaveTextContent('Mercado P2P')
  })

  it('el superusuario no ve el acceso y /mercado le muestra un aviso sin consultar ofertas', async () => {
    renderRuta('/', { id: 1, nombre: 'Super', rol: 'SUPERUSUARIO' })
    await screen.findByRole('button', { name: /Catálogo de jugadores/ })
    expect(screen.queryByRole('button', { name: /Mercado P2P/ })).not.toBeInTheDocument()

    window.history.pushState({}, '', '/mercado')
    window.dispatchEvent(new PopStateEvent('popstate'))

    expect(await screen.findByText('El superusuario no opera en el mercado P2P.')).toBeInTheDocument()
    expect(screen.queryByRole('tablist')).not.toBeInTheDocument()
  })

  it('sin sesión muestra el acceso denegado', async () => {
    renderRuta('/mercado', null)

    expect(await screen.findByRole('heading', { name: 'Acceso denegado' })).toBeInTheDocument()
  })

  it('el detalle del jugador lleva a sus ofertas P2P', async () => {
    usarMercado()

    renderRuta('/jugadores/7')

    expect(await screen.findByRole('link', { name: 'Ofertas P2P' })).toHaveAttribute('href', '/mercado?jugadorId=7')
  })

  it('el historial marca las operaciones P2P', async () => {
    server.use(http.get('/api/usuarios/:id/transacciones', () => HttpResponse.json(pagina([
      { ...operacionVenta, id: 91, tipo: 'COMPRA', contraparte: 'Bruno' },
    ]))))

    renderRuta('/operaciones')

    const tabla = await screen.findByRole('table', { name: 'Historial de operaciones' })
    expect(within(tabla).getByText('Bruno')).toBeInTheDocument()
    expect(within(tabla).getByText('(P2P)')).toBeInTheDocument()
    expect(within(tabla).queryByText('(precio inicial)')).not.toBeInTheDocument()
  })
})
