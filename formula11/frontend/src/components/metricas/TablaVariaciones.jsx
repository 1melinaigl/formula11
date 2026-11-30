import { Link } from 'react-router-dom'
import EstadoVacio from '../comun/EstadoVacio'
import { formatearPrecio } from '../cotizaciones/cotizaciones'
import { formatearPorcentaje } from '../senales/senales'

export default function TablaVariaciones({ variaciones, titulo, vacio }) {
  if (variaciones.length === 0) {
    return <EstadoVacio titulo={vacio} detalle="Hacen falta dos cotizaciones semanales de la estrategia activa dentro del período." />
  }
  return (
    <table className="ranking-table metrics-table">
      <caption className="visually-hidden">{titulo}</caption>
      <thead>
        <tr>
          <th scope="col">Jugador</th>
          <th className="ranking-number metrics-optional" scope="col">Inicial</th>
          <th className="ranking-number" scope="col">Final</th>
          <th className="ranking-number" scope="col">Variación</th>
        </tr>
      </thead>
      <tbody>
        {variaciones.map((fila) => (
          <tr key={fila.jugadorId}>
            <td>
              <div className="metrics-player">
                <Link to={`/jugadores/${fila.jugadorId}`}>{fila.nombre}</Link>
                <small className="metrics-sub metrics-optional">{fila.equipo}</small>
              </div>
            </td>
            <td className="ranking-number metrics-optional">{formatearPrecio(fila.precioInicial)}</td>
            <td className="ranking-number">{formatearPrecio(fila.precioFinal)}</td>
            <td className="ranking-number">
              <span className={`quote-change ${fila.variacionPorcentual > 0 ? 'up' : 'down'}`}>{formatearPorcentaje(fila.variacionPorcentual)}</span>
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}
