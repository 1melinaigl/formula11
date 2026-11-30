import { describe, expect, it } from 'vitest'
import {
  construirConsultaAbiertas,
  construirConsultaMias,
  describirOfertaPublicada,
  formatearPrecioOferta,
  normalizarPaginaOfertas,
  precioParaEnviar,
  rangoPrecio,
  validarAceptacion,
  validarOferta,
} from '../../src/components/ofertas/ofertas'

const barella = { id: 7, nombre: 'Nicolò Barella', equipo: 'Inter', liga: 'Serie A', posicion: 'MED' }

describe('helpers del mercado P2P (009)', () => {
  it('normaliza OfertasPageResponse y descarta tipos desconocidos', () => {
    const pagina = normalizarPaginaOfertas({
      content: [
        { id: 1, tipo: 'COMPRA', jugador: barella, publicador: 'Bruno', cantidadTotal: 5, cantidadPendiente: '3', precioUnitario: '1.2000', importePendiente: '3.6000', estado: 'ABIERTA', fechaCreacion: '2026-11-28T12:00:00Z', fechaCierre: null, propia: false },
        { id: 2, tipo: 'TRUEQUE' },
      ],
      page: 1,
      size: 10,
      totalElements: 11,
      totalPages: 2,
    })

    expect(pagina.page).toBe(1)
    expect(pagina.totalPages).toBe(2)
    expect(pagina.totalElements).toBe(11)
    expect(pagina.ofertas).toHaveLength(1)
    expect(pagina.ofertas[0]).toMatchObject({ id: 1, jugadorId: 7, nombre: 'Nicolò Barella', posicion: 'MED', cantidadPendiente: 3, precioUnitario: 1.2, importePendiente: 3.6, propia: false })
    expect(normalizarPaginaOfertas(null)).toEqual({ ofertas: [], page: 0, totalPages: 0, totalElements: 0 })
  })

  it('arma las consultas de los listados', () => {
    expect(construirConsultaAbiertas({ page: 0, jugadorId: '7', tipo: 'VENTA' })).toBe('jugadorId=7&tipo=VENTA&page=0&size=10')
    expect(construirConsultaAbiertas({ page: 2, jugadorId: null, tipo: 'COMPRA' })).toBe('tipo=COMPRA&page=2&size=10')
    expect(construirConsultaMias({ page: 0, estado: '' })).toBe('page=0&size=10')
    expect(construirConsultaMias({ page: 1, estado: 'ABIERTA' })).toBe('estado=ABIERTA&page=1&size=10')
  })

  it('calcula el rango de precio y formatea hasta 4 decimales', () => {
    expect(rangoPrecio(1.2)).toEqual({ minimo: 0.6, maximo: 1.8 })
    expect(rangoPrecio(1.184)).toEqual({ minimo: 0.592, maximo: 1.776 })
    expect(rangoPrecio(null)).toBeNull()
    expect(formatearPrecioOferta(1.2)).toBe('1,20')
    expect(formatearPrecioOferta(1.2345)).toBe('1,2345')
    expect(precioParaEnviar(' 1,25 ')).toBe(1.25)
  })

  it('valida la oferta en el orden de la spec', () => {
    const base = { tipo: 'COMPRA', cantidad: '5', precio: '1.2', referencia: 1.2, saldo: 10, tenencia: 3 }
    expect(validarOferta(base)).toBeNull()
    expect(validarOferta({ ...base, cantidad: '' })).toBe('Ingresá una cantidad de tokens.')
    expect(validarOferta({ ...base, cantidad: '1.5' })).toMatch(/entero/)
    expect(validarOferta({ ...base, cantidad: '101' })).toBe('Podés ofrecer hasta 100 tokens por oferta.')
    expect(validarOferta({ ...base, precio: '' })).toBe('Ingresá un precio por token.')
    expect(validarOferta({ ...base, precio: '0' })).toBe('El precio debe ser un número mayor a 0.')
    expect(validarOferta({ ...base, precio: '1.23456' })).toBe('El precio admite hasta 4 decimales.')
    expect(validarOferta({ ...base, precio: '1,8001' })).toBe('El precio tiene que estar entre 0,60 y 1,80 créditos.')
    expect(validarOferta({ ...base, precio: '1,8' })).toBeNull()
    expect(validarOferta({ ...base, cantidad: '9' })).toBe('Saldo insuficiente: la oferta reserva 10,80 créditos.')
    expect(validarOferta({ ...base, tipo: 'VENTA', cantidad: '3' })).toBeNull()
    expect(validarOferta({ ...base, tipo: 'VENTA', cantidad: '4' })).toBe('Solo tenés 3 tokens para ofrecer.')
    expect(validarOferta({ ...base, tipo: 'VENTA', tenencia: 0, cantidad: '1' })).toBe('No tenés tokens de este jugador para vender.')
  })

  it('valida la cantidad al aceptar contra la pendiente', () => {
    const oferta = { cantidadPendiente: 3 }
    expect(validarAceptacion({ oferta, cantidad: '3' })).toBeNull()
    expect(validarAceptacion({ oferta, cantidad: '4' })).toBe('La oferta tiene 3 tokens pendientes.')
    expect(validarAceptacion({ oferta, cantidad: '0' })).toMatch(/entero/)
    expect(validarAceptacion({ oferta, cantidad: '' })).toBe('Ingresá una cantidad de tokens.')
  })

  it('describe la oferta publicada', () => {
    expect(describirOfertaPublicada({ tipo: 'COMPRA', cantidadTotal: 5, precioUnitario: '1.2500' }))
      .toBe('Publicaste una oferta de compra de 5 tokens a 1,25 créditos.')
    expect(describirOfertaPublicada({ tipo: 'VENTA', cantidadTotal: 1, precioUnitario: 1.1 }))
      .toBe('Publicaste una oferta de venta de 1 token a 1,10 créditos.')
  })
})
