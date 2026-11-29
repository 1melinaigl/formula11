import { useState } from 'react'
import AvisoError from '../comun/AvisoError'
import EstadoCarga from '../comun/EstadoCarga'
import { formatearFecha, formatearPrecio } from '../cotizaciones/cotizaciones'
import {
  MAXIMO_TOKENS_POR_OFERTA,
  TIPOS_OFERTA,
  formatearPrecioOferta,
  precioParaEnviar,
  rangoPrecio,
  validarOferta,
} from './ofertas'

// mercado: lo que devuelve useMercado (precio vigente, saldo y tokens del usuario de ese jugador).
export default function FormularioOferta({ jugadorId, mercado, enviando, publicar, limpiar }) {
  const [tipo, setTipo] = useState('COMPRA')
  const [cantidad, setCantidad] = useState('1')
  const [precio, setPrecio] = useState(() => (mercado.precio == null ? '' : String(mercado.precio)))
  const [tocado, setTocado] = useState(false)

  if (mercado.cargando) return <EstadoCarga mensaje="Cargando tu saldo..." />
  if (mercado.error || mercado.precio == null) {
    return (
      <>
        <AvisoError error={mercado.error} />
        <p className="market-note">No se pudo obtener el precio de referencia del jugador, por ahora no se puede publicar.</p>
      </>
    )
  }

  const tenencia = mercado.tenencia?.cantidad ?? 0
  const rango = rangoPrecio(mercado.precio)
  const error = validarOferta({ tipo, cantidad, precio, referencia: mercado.precio, saldo: mercado.saldo, tenencia })
  const total = Number(cantidad) * precioParaEnviar(precio)

  const cambiar = (setter) => (event) => {
    setter(event.target.value)
    limpiar()
  }

  const enviar = async (event) => {
    event.preventDefault()
    setTocado(true)
    if (error || enviando) return
    const ok = await publicar({
      jugadorId: Number(jugadorId),
      tipo,
      cantidad: Number(cantidad),
      precioUnitario: precioParaEnviar(precio),
    })
    if (ok) {
      setCantidad('1')
      setTocado(false)
    }
  }

  return (
    <form className="market-form" noValidate onSubmit={enviar}>
      <div className="market-type" role="group" aria-label="Tipo de oferta">
        {Object.entries(TIPOS_OFERTA).map(([clave, { publicar: texto }]) => (
          <button
            aria-pressed={tipo === clave}
            className="filter-chip"
            disabled={enviando}
            key={clave}
            type="button"
            onClick={() => { setTipo(clave); limpiar() }}
          >
            {texto}
          </button>
        ))}
      </div>
      <dl className="player-details market-balance">
        <dt>Referencia</dt>
        <dd>{formatearPrecio(mercado.precio)} ({mercado.fechaCotizacion ? `al ${formatearFecha(mercado.fechaCotizacion)}` : 'precio inicial'})</dd>
        <dt>Rango</dt><dd>{formatearPrecioOferta(rango.minimo)} a {formatearPrecioOferta(rango.maximo)}</dd>
        <dt>Saldo</dt><dd>{formatearPrecio(mercado.saldo)} créditos</dd>
        <dt>Tus tokens</dt><dd>{tenencia}</dd>
      </dl>
      <label htmlFor="oferta-cantidad">Cantidad de tokens</label>
      <input
        aria-describedby="oferta-total oferta-error"
        aria-invalid={Boolean(tocado && error)}
        disabled={enviando}
        id="oferta-cantidad"
        inputMode="numeric"
        max={MAXIMO_TOKENS_POR_OFERTA}
        min="1"
        step="1"
        type="number"
        value={cantidad}
        onBlur={() => setTocado(true)}
        onChange={cambiar(setCantidad)}
      />
      <label htmlFor="oferta-precio">Precio por token</label>
      <input
        aria-describedby="oferta-total oferta-error"
        aria-invalid={Boolean(tocado && error)}
        disabled={enviando}
        id="oferta-precio"
        inputMode="decimal"
        type="text"
        value={precio}
        onBlur={() => setTocado(true)}
        onChange={cambiar(setPrecio)}
      />
      <p className="market-total" id="oferta-total" aria-live="polite">
        Total de la oferta <strong>{Number.isFinite(total) ? formatearPrecioOferta(total) : '—'} créditos</strong>
        {tipo === 'COMPRA' ? ' (queda reservado hasta que se acepte o la canceles)' : ' (los tokens quedan reservados)'}
      </p>
      <p className="market-error" id="oferta-error">{tocado && error}</p>
      <button className="btn market-submit" disabled={enviando} type="submit">
        {enviando ? 'Enviando...' : 'Publicar oferta'}
      </button>
    </form>
  )
}
