import { Link } from 'react-router-dom'
import EstadoVacio from '../comun/EstadoVacio'
import { formatearPrecio } from '../cotizaciones/cotizaciones'

export default function TablaNegociados({ jugadores }) {
  if (jugadores.length === 0) {
    return <EstadoVacio titulo="Sin operaciones" detalle="Ningún jugador se negoció en el período." />
  }
  return (
    <table className="ranking-table metrics-table">
      <caption className="visually-hidden">Jugadores más negociados</caption>
      <thead>
        <tr>
          <th scope="col">Jugador</th>
          <th className="ranking-number" scope="col">Tokens</th>
          <th className="ranking-number metrics-optional" scope="col">Operaciones</th>
          <th className="ranking-number" scope="col">Monto</th>
        </tr>
      </thead>
      <tbody>
        {jugadores.map((jugador) => (
          <tr key={jugador.jugadorId}>
            <td>
              <div className="metrics-player">
                <Link to={`/jugadores/${jugador.jugadorId}`}>{jugador.nombre}</Link>
                <small className="metrics-sub metrics-optional">{jugador.equipo}</small>
              </div>
            </td>
            <td className="ranking-number">{jugador.tokens}</td>
            <td className="ranking-number metrics-optional">{jugador.operaciones}</td>
            <td className="ranking-number">{formatearPrecio(jugador.monto)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}
