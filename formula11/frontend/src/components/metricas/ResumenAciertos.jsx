import EstadoVacio from '../comun/EstadoVacio'
import { formatearPorcentaje } from '../senales/senales'

export default function ResumenAciertos({ aciertos }) {
  if (aciertos.senalesEvaluadas === 0) {
    return <EstadoVacio titulo="Sin señales evaluadas" detalle="Las señales se evalúan una semana después de generarse." />
  }
  const signo = aciertos.diferenciaPromedio > 0 ? 'up' : 'down'
  return (
    <ul className="quote-summary metrics-hits" aria-label="Aciertos de las señales">
      <li className="quote-tile">
        <span className="quote-strategy">Tasa de acierto</span>
        <strong className="quote-price">{formatearPorcentaje(aciertos.tasaAcierto, { signo: false })}</strong>
        <span className="quote-date">De {aciertos.senalesEvaluadas} señales evaluadas</span>
      </li>
      <li className="quote-tile">
        <span className="quote-strategy">Contra el mercado</span>
        <strong className="quote-price"><span className={`quote-change ${aciertos.diferenciaPromedio ? signo : 'flat'}`}>{formatearPorcentaje(aciertos.diferenciaPromedio)}</span></strong>
        <span className="quote-date">Diferencia promedio, en puntos</span>
      </li>
    </ul>
  )
}
