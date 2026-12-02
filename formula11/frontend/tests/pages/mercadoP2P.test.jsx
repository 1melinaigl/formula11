import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { beforeEach, describe, expect, it } from 'vitest'
import { server } from '../../src/test/server'
import { error, oferta, operacionVenta, renderRuta, usarMercado } from './mercadoP2PSoporte'

describe('mercado P2P: pestañas Comprar y Vender (009)', () => {
  beforeEach(() => window.sessionStorage.clear())

  it('abre en Comprar con las ofertas de venta, marca las propias y cambia de pestaña con el teclado', async () => {
    const user = userEvent.setup()
    usarMercado({
      ventas: [oferta(22, 'VENTA', { publicador: 'Ana Formula', propia: true }), oferta(23, 'VENTA', { publicador: 'Bruno', precio: 1.1 })],
      compras: [oferta(21, 'COMPRA', { publicador: 'Carla' })],
    })

    renderRuta('/mercado?jugadorId=7')

    const comprar = screen.getByRole('tab', { name: 'Comprar' })
    expect(comprar).toHaveAttribute('aria-selected', 'true')
    const panel = within(screen.getByRole('tabpanel', { name: 'Comprar' }))
    expect(await panel.findByText('Tuya')).toBeInTheDocument()
    expect(panel.getByRole('button', { name: /^Comprar a Bruno: 5 tokens a 1,10/ })).toBeInTheDocument()
    expect(panel.queryByRole('button', { name: /Ana Formula/ })).not.toBeInTheDocument()
    expect(await screen.findByRole('link', { name: 'Nicolò Barella' })).toHaveAttribute('href', '/jugadores/7')

    comprar.focus()
    await user.keyboard('{ArrowRight}')

    const vender = screen.getByRole('tab', { name: 'Vender' })
    expect(vender).toHaveAttribute('aria-selected', 'true')
    expect(vender).toHaveFocus()
    expect(await within(screen.getByRole('tabpanel', { name: 'Vender' })).findByRole('button', { name: /^Vender a Carla/ })).toBeInTheDocument()
  })

  it('acepta una parte de una oferta de compra desde la pestaña Vender y vuelve a pedir la lista', async () => {
    const user = userEvent.setup()
    const llamadas = usarMercado({ compras: [oferta(21, 'COMPRA', { publicador: 'Bruno' })] })
    let cuerpo
    server.use(http.post('/api/ofertas/:id/aceptar', async ({ params, request }) => {
      expect(params.id).toBe('21')
      cuerpo = await request.json()
      return HttpResponse.json(operacionVenta, { status: 201 })
    }))

    renderRuta('/mercado?jugadorId=7')
    await user.click(screen.getByRole('tab', { name: 'Vender' }))

    const panel = within(screen.getByRole('tabpanel', { name: 'Vender' }))
    await user.click(await panel.findByRole('button', { name: /^Vender a Bruno/ }))
    const campo = panel.getByLabelText('Tokens a vender de la oferta de Bruno')
    expect(campo).toHaveValue(5)
    await user.clear(campo)
    await user.type(campo, '2')
    await user.click(panel.getByRole('button', { name: 'Confirmar' }))

    expect(await screen.findByText(/Vendiste 2 tokens a 1,20 créditos\. Total: 2,40 créditos\. Saldo: 102,40 créditos\./)).toBeInTheDocument()
    expect(cuerpo).toEqual({ cantidad: 2 })
    expect(screen.getByRole('link', { name: 'Ver historial' })).toHaveAttribute('href', '/operaciones')
    await waitFor(() => expect(llamadas.compras).toBe(2))
    expect(llamadas.jugadorIds.every((id) => id === '7')).toBe(true)
  })

  it('no envía una aceptación por más tokens que los pendientes', async () => {
    const user = userEvent.setup()
    usarMercado({ ventas: [oferta(31, 'VENTA', { pendiente: 3 })] })

    renderRuta('/mercado?jugadorId=7')

    const panel = within(screen.getByRole('tabpanel', { name: 'Comprar' }))
    await user.click(await panel.findByRole('button', { name: /^Comprar a Bruno/ }))
    const campo = panel.getByLabelText('Tokens a comprar de la oferta de Bruno')
    await user.clear(campo)
    await user.type(campo, '4')
    await user.click(panel.getByRole('button', { name: 'Confirmar' }))

    expect(panel.getByText('La oferta tiene 3 tokens pendientes.')).toBeInTheDocument()
    expect(campo).toHaveAttribute('aria-invalid', 'true')
  })

  it('muestra el 409 sin mostrar el código técnico, no envía dos veces y vuelve a pedir las ofertas', async () => {
    const user = userEvent.setup()
    const llamadas = usarMercado({ ventas: (n) => (n === 1 ? [oferta(31, 'VENTA', { pendiente: 1 })] : []) })
    let envios = 0
    server.use(http.post('/api/ofertas/:id/aceptar', () => {
      envios++
      return error(409, 'La oferta ya no está abierta', 'corr-409')
    }))

    renderRuta('/mercado?jugadorId=7')

    const panel = within(screen.getByRole('tabpanel', { name: 'Comprar' }))
    await user.click(await panel.findByRole('button', { name: /^Comprar a Bruno/ }))
    await user.dblClick(panel.getByRole('button', { name: 'Confirmar' }))

    expect(await screen.findByText('La oferta ya no está abierta')).toBeInTheDocument()
    expect(screen.queryByText('correlationId: corr-409')).not.toBeInTheDocument()
    expect(envios).toBe(1)
    await waitFor(() => expect(llamadas.ventas).toBe(2))
    expect(await panel.findByText('No hay ofertas de venta abiertas.')).toBeInTheDocument()
  })

  it('sin jugador elegido lista las ofertas de todos y explica cómo publicar', async () => {
    const llamadas = usarMercado({ ventas: [oferta(41, 'VENTA')] })

    renderRuta('/mercado')

    expect(screen.getByRole('link', { name: 'catálogo' })).toHaveAttribute('href', '/catalogo')
    expect(screen.queryByRole('button', { name: 'Publicar oferta' })).not.toBeInTheDocument()
    const panel = within(screen.getByRole('tabpanel', { name: 'Comprar' }))
    expect(await panel.findByRole('link', { name: 'Nicolò Barella' })).toHaveAttribute('href', '/mercado?jugadorId=7')
    expect(llamadas.jugadorIds.every((id) => id === null)).toBe(true)
    expect(llamadas.portfolio).toBe(0)
  })
})

describe('mercado P2P: publicar (009)', () => {
  beforeEach(() => window.sessionStorage.clear())

  it('abre el panel, valida el rango de precio, publica y muestra Mis ofertas', async () => {
    const user = userEvent.setup()
    const llamadas = usarMercado({ saldo: 100, precio: 1.2, mias: (n) => (n === 1 ? [oferta(30, 'COMPRA', { publicador: 'Ana Formula', precio: 1.25, propia: true })] : []) })
    let cuerpo
    server.use(http.post('/api/ofertas', async ({ request }) => {
      cuerpo = await request.json()
      return HttpResponse.json(oferta(30, 'COMPRA', { publicador: 'Ana Formula', pendiente: 5, precio: 1.25, propia: true }), { status: 201 })
    }))

    renderRuta('/mercado?jugadorId=7')
    expect(llamadas.portfolio).toBe(0)
    await user.click(screen.getByRole('button', { name: 'Publicar oferta' }))

    const panel = within(await screen.findByRole('region', { name: 'Publicar oferta' }))
    expect(await panel.findByText('0,60 a 1,80')).toBeInTheDocument()
    const cantidad = panel.getByLabelText('Cantidad de tokens')
    const precio = panel.getByLabelText('Precio por token')
    expect(precio).toHaveValue('1.2')
    await user.clear(cantidad)
    await user.type(cantidad, '5')
    await user.clear(precio)
    await user.type(precio, '2')
    await user.click(panel.getByRole('button', { name: 'Publicar oferta' }))

    expect(panel.getByText('El precio tiene que estar entre 0,60 y 1,80 créditos.')).toBeInTheDocument()
    expect(cuerpo).toBeUndefined()

    await user.clear(precio)
    await user.type(precio, '1,25')
    await user.click(panel.getByRole('button', { name: 'Publicar oferta' }))

    expect(await screen.findByText('Publicaste una oferta de compra de 5 tokens a 1,25 créditos.')).toBeInTheDocument()
    expect(cuerpo).toEqual({ jugadorId: 7, tipo: 'COMPRA', cantidad: 5, precioUnitario: 1.25 })
    expect(screen.queryByRole('region', { name: 'Publicar oferta' })).not.toBeInTheDocument()
    expect(screen.getByRole('tab', { name: 'Mis ofertas' })).toHaveAttribute('aria-selected', 'true')
    await waitFor(() => expect(llamadas.mias).toBeGreaterThan(0))
  })

  it('no deja ofrecer en venta tokens que no tiene y muestra el 422 del backend', async () => {
    const user = userEvent.setup()
    usarMercado({ tokens: 2 })
    server.use(http.post('/api/ofertas', () => error(422, 'El usuario no tiene esa cantidad de tokens disponibles del jugador', 'corr-422')))

    renderRuta('/mercado?jugadorId=7')
    await user.click(screen.getByRole('button', { name: 'Publicar oferta' }))

    const panel = within(await screen.findByRole('region', { name: 'Publicar oferta' }))
    await user.click(await panel.findByRole('button', { name: 'Quiero vender' }))
    const cantidad = panel.getByLabelText('Cantidad de tokens')
    await user.clear(cantidad)
    await user.type(cantidad, '3')
    await user.click(panel.getByRole('button', { name: 'Publicar oferta' }))
    expect(panel.getByText('Solo tenés 2 tokens para ofrecer.')).toBeInTheDocument()

    await user.clear(cantidad)
    await user.type(cantidad, '2')
    await user.click(panel.getByRole('button', { name: 'Publicar oferta' }))

    expect(await screen.findByText('El usuario no tiene esa cantidad de tokens disponibles del jugador')).toBeInTheDocument()
    expect(screen.queryByText('correlationId: corr-422')).not.toBeInTheDocument()
    expect(screen.getByRole('region', { name: 'Publicar oferta' })).toBeInTheDocument()
  })

  it('el panel se cierra con el botón Cerrar', async () => {
    const user = userEvent.setup()
    usarMercado()

    renderRuta('/mercado?jugadorId=7')
    await user.click(screen.getByRole('button', { name: 'Publicar oferta' }))
    const panel = within(await screen.findByRole('region', { name: 'Publicar oferta' }))
    await user.click(panel.getByRole('button', { name: 'Cerrar' }))

    expect(screen.queryByRole('region', { name: 'Publicar oferta' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Publicar oferta' })).toBeInTheDocument()
  })
})

describe('mercado P2P: Mis ofertas (009)', () => {
  beforeEach(() => window.sessionStorage.clear())

  it('cancela una oferta abierta, no ofrece cancelar las cerradas y filtra por estado', async () => {
    const user = userEvent.setup()
    const llamadas = usarMercado({
      mias: (n) => (n === 1
        ? [oferta(40, 'VENTA', { propia: true, publicador: 'Ana Formula', pendiente: 3 }), oferta(41, 'COMPRA', { propia: true, estado: 'COMPLETADA', pendiente: 0, total: 2 })]
        : [oferta(40, 'VENTA', { propia: true, publicador: 'Ana Formula', pendiente: 3, estado: 'CANCELADA' })]),
    })
    server.use(http.delete('/api/ofertas/:id', ({ params }) => {
      expect(params.id).toBe('40')
      return HttpResponse.json(oferta(40, 'VENTA', { propia: true, estado: 'CANCELADA', pendiente: 3 }))
    }))

    renderRuta('/mercado')
    await user.click(screen.getByRole('tab', { name: 'Mis ofertas' }))

    const panel = within(screen.getByRole('tabpanel', { name: 'Mis ofertas' }))
    const tabla = await panel.findByRole('table', { name: 'Mis ofertas' })
    const [, abierta, completada] = within(tabla).getAllByRole('row')
    expect(within(abierta).getByText('3 de 3')).toBeInTheDocument()
    expect(within(completada).getByText('Completada')).toBeInTheDocument()
    expect(within(completada).queryByRole('button', { name: /Cancelar/ })).not.toBeInTheDocument()

    await user.click(within(abierta).getByRole('button', { name: 'Cancelar la oferta de venta de Nicolò Barella' }))

    expect(await screen.findByText('Cancelaste la oferta. Se liberó lo reservado.')).toBeInTheDocument()
    expect(await panel.findByText('Cancelada')).toBeInTheDocument()

    await user.click(panel.getByRole('button', { name: 'Abiertas' }))
    await waitFor(() => expect(llamadas.estados).toContain('ABIERTA'))
  })
})
