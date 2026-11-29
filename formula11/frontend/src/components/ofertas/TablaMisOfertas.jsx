import { Link } from 'react-router-dom'
import PosicionJugador from '../catalogo/PosicionJugador'
import { formatearFechaHora } from '../historial/historial'
import { ESTADOS_OFERTA, TIPOS_OFERTA, formatearPrecioOferta } from './ofertas'

// Ofertas del usuario. Solo las abiertas se pueden cancelar.
export default function TablaMisOfertas({ ofertas, enviando, cancelar }) {
  return (
    <div className="signals-table-wrap">
      <table className="ranking-table p2p-table">
        <caption className="visually-hidden">Mis ofertas</caption>
        <thead>
          <tr>
            <th className="history-optional" scope="col">Fecha</th>
            <th scope="col">Jugador</th>
            <th scope="col">Tipo</th>
            <th className="ranking-number" scope="col">Pendientes</th>
            <th className="ranking-number" scope="col">Precio</th>
            <th scope="col">Estado</th>
            <th scope="col"><span className="visually-hidden">Acciones</span></th>
          </tr>
        </thead>
        <tbody>
          {ofertas.map((oferta) => (
            <tr key={oferta.id}>
              <td className="history-date history-optional">{formatearFechaHora(oferta.fechaCreacion)}</td>
              <td>
                <span className="ranking-player">
                  <PosicionJugador jugador={oferta} />
                  <Link to={`/mercado?jugadorId=${oferta.jugadorId}`}>{oferta.nombre}</Link>
                </span>
              </td>
              <td><span className={`history-type ${oferta.tipo.toLowerCase()}`}>{TIPOS_OFERTA[oferta.tipo].nombre}</span></td>
              <td className="ranking-number">{oferta.cantidadPendiente} de {oferta.cantidadTotal}</td>
              <td className="ranking-number">{formatearPrecioOferta(oferta.precioUnitario)}</td>
              <td><span className={`p2p-state ${oferta.estado.toLowerCase()}`}>{ESTADOS_OFERTA[oferta.estado] || oferta.estado}</span></td>
              <td className="p2p-actions">
                {oferta.estado === 'ABIERTA' && (
                  <button
                    aria-label={`Cancelar la oferta de ${TIPOS_OFERTA[oferta.tipo].nombre.toLowerCase()} de ${oferta.nombre}`}
                    className="btn ghost p2p-open"
                    disabled={enviando}
                    type="button"
                    onClick={() => cancelar(oferta)}
                  >
                    Cancelar
                  </button>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
