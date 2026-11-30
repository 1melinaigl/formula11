import EstadoVacio from '../comun/EstadoVacio'
import { formatearPrecio } from '../cotizaciones/cotizaciones'

export default function TablaRanking({ usuarios }) {
  if (usuarios.length === 0) {
    return <EstadoVacio titulo="Sin usuarios" detalle="Todavía no hay usuarios con cuenta." />
  }
  return (
    <table className="ranking-table metrics-table">
      <caption className="visually-hidden">Ranking de portfolios</caption>
      <thead>
        <tr>
          <th className="ranking-number" scope="col">#</th>
          <th scope="col">Usuario</th>
          <th className="ranking-number metrics-optional" scope="col">Saldo</th>
          <th className="ranking-number metrics-optional" scope="col">Tokens</th>
          <th className="ranking-number" scope="col">Total</th>
        </tr>
      </thead>
      <tbody>
        {usuarios.map((usuario) => (
          <tr key={usuario.usuarioId}>
            <td className="ranking-position">{usuario.posicion}</td>
            <td>
              <div className="metrics-player">
                <strong>{usuario.nombre}</strong>
                <small className="metrics-sub metrics-optional">{usuario.email}</small>
              </div>
            </td>
            <td className="ranking-number metrics-optional">{formatearPrecio(usuario.saldo)}</td>
            <td className="ranking-number metrics-optional">{formatearPrecio(usuario.valorTenencias)}</td>
            <td className="ranking-number">{formatearPrecio(usuario.valorTotal)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}
