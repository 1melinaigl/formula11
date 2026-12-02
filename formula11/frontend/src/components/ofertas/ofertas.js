export const TAMANO_PAGINA_OFERTAS = 10

export const MAXIMO_TOKENS_POR_OFERTA = 100
export const MARGEN_PRECIO = 0.5

export const TIPOS_OFERTA = {
  COMPRA: { nombre: 'Compra', publicar: 'Quiero comprar', aceptar: 'Vender', tabla: 'Ofertas de compra', vacio: 'No hay ofertas de compra abiertas.' },
  VENTA: { nombre: 'Venta', publicar: 'Quiero vender', aceptar: 'Comprar', tabla: 'Ofertas de venta', vacio: 'No hay ofertas de venta abiertas.' },
}

export const ESTADOS_OFERTA = {
  ABIERTA: 'Abierta',
  COMPLETADA: 'Completada',
  CANCELADA: 'Cancelada',
}

export const FILTROS_MIS_OFERTAS = [['', 'Todas'], ['ABIERTA', 'Abiertas'], ['COMPLETADA', 'Completadas'], ['CANCELADA', 'Canceladas']]

const formatoPrecioP2P = new Intl.NumberFormat('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 4 })

export function formatearPrecioOferta(precio) {
  return formatoPrecioP2P.format(precio)
}

const aNumero = (valor) => (valor == null ? null : Number(valor))

export function normalizarOferta({ jugador = {}, ...oferta } = {}) {
  return {
    ...oferta,
    jugadorId: jugador.id,
    nombre: jugador.nombre,
    equipo: jugador.equipo,
    posicion: jugador.posicion,
    cantidadTotal: Number(oferta.cantidadTotal ?? 0),
    cantidadPendiente: Number(oferta.cantidadPendiente ?? 0),
    precioUnitario: aNumero(oferta.precioUnitario),
    importePendiente: aNumero(oferta.importePendiente),
    propia: Boolean(oferta.propia),
  }
}

export function normalizarPaginaOfertas(data) {
  return {
    ofertas: (data?.content || []).filter((oferta) => TIPOS_OFERTA[oferta?.tipo]).map(normalizarOferta),
    page: Number(data?.page ?? 0),
    totalPages: Number(data?.totalPages ?? 0),
    totalElements: Number(data?.totalElements ?? 0),
  }
}

export function construirConsultaAbiertas({ page, jugadorId, tipo }) {
  const params = new URLSearchParams()
  if (jugadorId != null && jugadorId !== '') params.set('jugadorId', String(jugadorId))
  if (tipo) params.set('tipo', tipo)
  params.set('page', String(page))
  params.set('size', String(TAMANO_PAGINA_OFERTAS))
  return params.toString()
}

export function construirConsultaMias({ page, estado }) {
  const params = new URLSearchParams()
  if (estado) params.set('estado', estado)
  params.set('page', String(page))
  params.set('size', String(TAMANO_PAGINA_OFERTAS))
  return params.toString()
}

const redondear4 = (valor) => Math.round(valor * 10000) / 10000

export function rangoPrecio(referencia) {
  if (referencia == null || !(referencia > 0)) return null
  return { minimo: redondear4(referencia * (1 - MARGEN_PRECIO)), maximo: redondear4(referencia * (1 + MARGEN_PRECIO)) }
}

function errorDeCantidad(cantidad) {
  if (cantidad === '' || cantidad == null) return 'Ingresá una cantidad de tokens.'
  const numero = Number(cantidad)
  if (!Number.isInteger(numero) || numero < 1) return 'La cantidad debe ser un número entero mayor a 0.'
  return null
}

export function validarOferta({ tipo, cantidad, precio, referencia, saldo, tenencia = 0 }) {
  const errorCantidad = errorDeCantidad(cantidad)
  if (errorCantidad) return errorCantidad
  const numero = Number(cantidad)
  if (numero > MAXIMO_TOKENS_POR_OFERTA) return `Podés ofrecer hasta ${MAXIMO_TOKENS_POR_OFERTA} tokens por oferta.`

  const textoPrecio = String(precio ?? '').trim().replace(',', '.')
  if (textoPrecio === '') return 'Ingresá un precio por token.'
  const valor = Number(textoPrecio)
  if (!Number.isFinite(valor) || valor <= 0) return 'El precio debe ser un número mayor a 0.'
  if (!/^\d+(\.\d{1,4})?$/.test(textoPrecio)) return 'El precio admite hasta 4 decimales.'

  const rango = rangoPrecio(referencia)
  if (rango && (valor < rango.minimo || valor > rango.maximo)) {
    return `El precio tiene que estar entre ${formatearPrecioOferta(rango.minimo)} y ${formatearPrecioOferta(rango.maximo)} créditos.`
  }
  if (tipo === 'COMPRA' && saldo != null && redondear4(numero * valor) > saldo) {
    return `Saldo insuficiente: la oferta reserva ${formatearPrecioOferta(redondear4(numero * valor))} créditos.`
  }
  if (tipo === 'VENTA' && numero > tenencia) {
    return tenencia === 0 ? 'No tenés tokens de este jugador para vender.' : `Solo tenés ${tenencia} tokens para ofrecer.`
  }
  return null
}

export function validarAceptacion({ oferta, cantidad }) {
  const errorCantidad = errorDeCantidad(cantidad)
  if (errorCantidad) return errorCantidad
  if (Number(cantidad) > oferta.cantidadPendiente) return `La oferta tiene ${oferta.cantidadPendiente} tokens pendientes.`
  return null
}

export function precioParaEnviar(precio) {
  return Number(String(precio).trim().replace(',', '.'))
}

const tokens = (cantidad) => `${cantidad} ${cantidad === 1 ? 'token' : 'tokens'}`

export function describirOfertaPublicada(oferta) {
  const tipo = oferta.tipo === 'COMPRA' ? 'compra' : 'venta'
  return `Publicaste una oferta de ${tipo} de ${tokens(Number(oferta.cantidadTotal))} a ${formatearPrecioOferta(Number(oferta.precioUnitario))} créditos.`
}

export const MENSAJE_CANCELACION = 'Cancelaste la oferta. Se liberó lo reservado.'

export const PESTANAS_MERCADO = [
  { id: 'comprar', etiqueta: 'Comprar', tipo: 'VENTA', ayuda: 'Tokens que otros usuarios venden. Elegí una oferta y comprá la cantidad que quieras.' },
  { id: 'vender', etiqueta: 'Vender', tipo: 'COMPRA', ayuda: 'Tokens que otros usuarios quieren comprar. Elegí una oferta y vendeles la cantidad que quieras.' },
  { id: 'mias', etiqueta: 'Mis ofertas', ayuda: 'Las ofertas que publicaste. Las abiertas se pueden cancelar y se libera lo reservado.' },
]
