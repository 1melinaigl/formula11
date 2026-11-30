import { useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import PosicionJugador from '../catalogo/PosicionJugador'
import { TIPOS_OFERTA, formatearPrecioOferta, validarAceptacion } from './ofertas'

// Formulario chico, dentro de la fila, para elegir cuántos tokens aceptar (de 1 a la pendiente).
function AceptarEnFila({ oferta, verbo, enviando, aceptar, cerrar }) {
  const [cantidad, setCantidad] = useState(String(oferta.cantidadPendiente))
  const [tocado, setTocado] = useState(false)
  // `enviando` llega recién en el render siguiente: sin este freno, un doble click enviaría dos veces.
  const enCurso = useRef(false)
  const error = validarAceptacion({ oferta, cantidad })
  const idCampo = `aceptar-cantidad-${oferta.id}`

  const enviar = async (event) => {
    event.preventDefault()
    setTocado(true)
    if (error || enviando || enCurso.current) return
    enCurso.current = true
    try {
      await aceptar(oferta, Number(cantidad))
    } finally {
      enCurso.current = false
    }
    // Con o sin éxito, la fila se cierra: el resultado o el error se muestran arriba y la lista se vuelve a pedir.
    cerrar()
  }

  return (
    <form className="p2p-accept" noValidate onSubmit={enviar}>
      <label className="visually-hidden" htmlFor={idCampo}>Tokens a {verbo.toLowerCase()} de la oferta de {oferta.publicador}</label>
      <input
        aria-describedby={`${idCampo}-error`}
        aria-invalid={Boolean(tocado && error)}
        autoFocus
        disabled={enviando}
        id={idCampo}
        inputMode="numeric"
        max={oferta.cantidadPendiente}
        min="1"
        step="1"
        type="number"
        value={cantidad}
        onChange={(event) => setCantidad(event.target.value)}
        onKeyDown={(event) => { if (event.key === 'Escape') { event.stopPropagation(); cerrar() } }}
      />
      <button className="btn p2p-confirm" disabled={enviando} type="submit">{enviando ? 'Enviando...' : 'Confirmar'}</button>
      <button className="btn ghost p2p-close" disabled={enviando} type="button" onClick={cerrar}>Volver</button>
      <span className="market-error" id={`${idCampo}-error`}>{tocado && error}</span>
    </form>
  )
}

// Ofertas abiertas de un tipo. Las propias muestran "Tuya" en lugar del botón; mientras hay una operación en
// curso los botones quedan deshabilitados.
export default function TablaOfertas({ tipo, ofertas, mostrarJugador, puedeAceptar, enviando, aceptar }) {
  const [seleccionada, setSeleccionada] = useState(null)
  const { aceptar: verbo, tabla } = TIPOS_OFERTA[tipo]

  return (
    <div className="signals-table-wrap">
      <table className="ranking-table p2p-table">
        <caption className="visually-hidden">{tabla}</caption>
        <thead>
          <tr>
            {mostrarJugador && <th scope="col">Jugador</th>}
            <th scope="col">Publicó</th>
            <th className="ranking-number" scope="col">Tokens</th>
            <th className="ranking-number" scope="col">Precio</th>
            <th className="ranking-number history-optional" scope="col">Total</th>
            {puedeAceptar && <th scope="col"><span className="visually-hidden">Acciones</span></th>}
          </tr>
        </thead>
        <tbody>
          {ofertas.map((oferta) => (
            <tr key={oferta.id}>
              {mostrarJugador && (
                <td>
                  <span className="ranking-player">
                    <PosicionJugador jugador={oferta} />
                    <Link to={`/mercado?jugadorId=${oferta.jugadorId}`}>{oferta.nombre}</Link>
                  </span>
                </td>
              )}
              <td>{oferta.publicador}</td>
              <td className="ranking-number">{oferta.cantidadPendiente}</td>
              <td className="ranking-number">{formatearPrecioOferta(oferta.precioUnitario)}</td>
              <td className="ranking-number history-optional">{formatearPrecioOferta(oferta.importePendiente)}</td>
              {puedeAceptar && (
                <td className="p2p-actions">
                  {oferta.propia && <span className="p2p-own">Tuya</span>}
                  {!oferta.propia && seleccionada === oferta.id && (
                    <AceptarEnFila
                      aceptar={aceptar}
                      cerrar={() => setSeleccionada(null)}
                      enviando={enviando}
                      oferta={oferta}
                      verbo={verbo}
                    />
                  )}
                  {!oferta.propia && seleccionada !== oferta.id && (
                    <button
                      aria-label={`${verbo} a ${oferta.publicador}: ${oferta.cantidadPendiente} tokens a ${formatearPrecioOferta(oferta.precioUnitario)}`}
                      className="btn ghost p2p-open"
                      disabled={enviando}
                      type="button"
                      onClick={() => setSeleccionada(oferta.id)}
                    >
                      {verbo}
                    </button>
                  )}
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
