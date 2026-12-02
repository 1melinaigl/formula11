import { formatearPrecio } from '../cotizaciones/cotizaciones'
import { totalesPorCanal } from './metricas'

function Tile({ titulo, valor, detalle }) {
  return (
    <li className="quote-tile">
      <span className="quote-strategy">{titulo}</span>
      <strong className="quote-price">{valor}</strong>
      <span className="quote-date">{detalle}</span>
    </li>
  )
}

export default function ResumenMetricas({ volumen, usuarios }) {
  const { superusuario, p2p } = totalesPorCanal(volumen)
  return (
    <ul className="quote-summary metrics-summary" aria-label="Resumen del período">
      <Tile titulo="Contra el superusuario" valor={superusuario.operaciones} detalle={`${formatearPrecio(superusuario.monto)} créditos`} />
      <Tile titulo="Entre usuarios (P2P)" valor={p2p.operaciones} detalle={`${formatearPrecio(p2p.monto)} créditos`} />
      <Tile titulo="Usuarios activos" valor={`${usuarios.activos} de ${usuarios.registrados}`} detalle="Operaron en el período" />
    </ul>
  )
}
