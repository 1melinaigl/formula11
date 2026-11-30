import { AGRUPACIONES } from './metricas'

export default function FiltrosMetricas({ filtros, cambiar, aplicar, cargando }) {
  function enviar(event) {
    event.preventDefault()
    aplicar(filtros)
  }

  return (
    <form className="metrics-filters" aria-label="Período de las métricas" onSubmit={enviar}>
      <div className="metrics-field">
        <label htmlFor="metricas-desde">Desde</label>
        <input id="metricas-desde" type="date" value={filtros.desde} onChange={(event) => cambiar({ desde: event.target.value })} />
      </div>
      <div className="metrics-field">
        <label htmlFor="metricas-hasta">Hasta</label>
        <input id="metricas-hasta" type="date" value={filtros.hasta} onChange={(event) => cambiar({ hasta: event.target.value })} />
      </div>
      <div className="ranking-filters metrics-grouping" role="group" aria-label="Agrupar por">
        {AGRUPACIONES.map(([valor, nombre]) => (
          <button aria-pressed={filtros.agrupacion === valor} className="filter-chip" key={valor} type="button" onClick={() => cambiar({ agrupacion: valor })}>
            {nombre}
          </button>
        ))}
      </div>
      <button className="btn" disabled={cargando} type="submit">Aplicar</button>
    </form>
  )
}
