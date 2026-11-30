import { Bar, BarChart, CartesianGrid, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import EstadoVacio from '../comun/EstadoVacio'
import { COLOR_EJE, COLOR_GRILLA, EJE, ESTILO_TOOLTIP } from '../comun/estiloGraficos'
import { formatearFecha, formatearPrecio } from '../cotizaciones/cotizaciones'
import { filasGrafico, hayOperaciones } from './metricas'

const SERIES = { superusuario: 'Contra el superusuario', p2p: 'Entre usuarios (P2P)' }
const COLORES = { superusuario: '#2690b0', p2p: '#e07210' }

function TablaVolumen({ volumen, semanal }) {
  return (
    <table className="visually-hidden">
      <caption>Operaciones por {semanal ? 'semana' : 'día'}</caption>
      <thead>
        <tr>
          <th scope="col">{semanal ? 'Semana del' : 'Día'}</th>
          <th scope="col">{SERIES.superusuario}</th>
          <th scope="col">{SERIES.p2p}</th>
        </tr>
      </thead>
      <tbody>
        {volumen.map((fila) => (
          <tr key={fila.inicio}>
            <td>{formatearFecha(fila.inicio)}</td>
            <td>{fila.superusuario.operaciones} ({formatearPrecio(fila.superusuario.monto)} créditos)</td>
            <td>{fila.p2p.operaciones} ({formatearPrecio(fila.p2p.monto)} créditos)</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}

export default function GraficoVolumen({ volumen, semanal }) {
  const titulo = `Operaciones por ${semanal ? 'semana' : 'día'}`
  return (
    <figure className="player-card portfolio-chart metrics-chart">
      <figcaption className="player-card-heading"><span>{titulo}</span></figcaption>
      {hayOperaciones(volumen)
        ? (
          <>
            <TablaVolumen semanal={semanal} volumen={volumen} />
            <ResponsiveContainer width="100%" height={280}>
              <BarChart data={filasGrafico(volumen)} margin={{ top: 16, right: 16, bottom: 4, left: 0 }}>
                <CartesianGrid stroke={COLOR_GRILLA} strokeDasharray="3 3" vertical={false} />
                <XAxis dataKey="etiqueta" tick={EJE} stroke={COLOR_EJE} minTickGap={12} />
                <YAxis allowDecimals={false} tick={EJE} stroke={COLOR_EJE} width={40} />
                <Tooltip
                  contentStyle={ESTILO_TOOLTIP}
                  cursor={{ fill: 'rgba(240, 212, 106, .12)' }}
                  formatter={(valor, serie) => [valor, SERIES[serie]]}
                />
                <Legend formatter={(serie) => SERIES[serie]} />
                <Bar dataKey="superusuario" fill={COLORES.superusuario} stackId="canal" />
                <Bar dataKey="p2p" fill={COLORES.p2p} stackId="canal" />
              </BarChart>
            </ResponsiveContainer>
          </>
          )
        : <EstadoVacio titulo="Sin operaciones en el período" detalle="Probá con otras fechas: las operaciones aparecen el día en que se confirman." />}
    </figure>
  )
}
