import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import AvisoError from '../components/comun/AvisoError'
import EstadoCarga from '../components/comun/EstadoCarga'
import { formatearFecha } from '../components/cotizaciones/cotizaciones'
import FiltrosMetricas from '../components/metricas/FiltrosMetricas'
import GraficoVolumen from '../components/metricas/GraficoVolumen'
import ResumenAciertos from '../components/metricas/ResumenAciertos'
import ResumenMetricas from '../components/metricas/ResumenMetricas'
import TablaNegociados from '../components/metricas/TablaNegociados'
import TablaRanking from '../components/metricas/TablaRanking'
import TablaVariaciones from '../components/metricas/TablaVariaciones'
import { useMetricasAvanzadas } from '../hooks/useMetricasAvanzadas'
import { useSesion } from '../hooks/useSesion'
import AccesoDenegadoPage from './AccesoDenegadoPage'

const FILTROS_INICIALES = { desde: '', hasta: '', agrupacion: 'dia' }

function Seccion({ titulo, children }) {
  return (
    <section className="metrics-section" aria-label={titulo}>
      <h2 className="portfolio-subtitle">{titulo}</h2>
      {children}
    </section>
  )
}

function Tablero({ metricas }) {
  return (
    <>
      <ResumenMetricas usuarios={metricas.usuarios} volumen={metricas.volumen} />
      <GraficoVolumen semanal={metricas.periodo?.agrupacion === 'SEMANA'} volumen={metricas.volumen} />
      <div className="metrics-grid">
        <Seccion titulo="Más negociados"><TablaNegociados jugadores={metricas.jugadoresMasNegociados} /></Seccion>
        <Seccion titulo="Ranking de portfolios"><TablaRanking usuarios={metricas.rankingPortfolios} /></Seccion>
        <Seccion titulo="Mayores subas">
          <TablaVariaciones titulo="Mayores subas" vacio="Sin subas" variaciones={metricas.mayoresSubas} />
        </Seccion>
        <Seccion titulo="Mayores bajas">
          <TablaVariaciones titulo="Mayores bajas" vacio="Sin bajas" variaciones={metricas.mayoresBajas} />
        </Seccion>
      </div>
      <Seccion titulo="Aciertos de las señales"><ResumenAciertos aciertos={metricas.aciertosSenales} /></Seccion>
    </>
  )
}

export default function MetricasAvanzadasPage() {
  const { usuario } = useSesion()
  const navigate = useNavigate()
  const esSuperusuario = usuario?.rol === 'SUPERUSUARIO'
  const metricas = useMetricasAvanzadas({ habilitado: esSuperusuario })
  const [filtros, setFiltros] = useState(FILTROS_INICIALES)
  const [periodoVisto, setPeriodoVisto] = useState(null)
  const periodo = metricas.metricas.periodo

  // Cuando llega un período nuevo, los campos muestran lo que respondió el backend.
  if (periodo && periodo !== periodoVisto) {
    setPeriodoVisto(periodo)
    setFiltros({ desde: periodo.desde, hasta: periodo.hasta, agrupacion: periodo.agrupacion.toLowerCase() })
  }

  useEffect(() => {
    const volver = (event) => { if (event.key === 'Escape') navigate('/') }
    window.addEventListener('keydown', volver)
    return () => window.removeEventListener('keydown', volver)
  }, [navigate])

  if (!usuario) return <AccesoDenegadoPage error={metricas.error} />

  return (
    <section className="screen catalog-screen">
      <div className="catalog-content">
        <div className="catalog-title-row">
          <div>
            <p className="eyebrow">{periodo ? `Del ${formatearFecha(periodo.desde)} al ${formatearFecha(periodo.hasta)}` : 'Tablero del mercado'}</p>
            <h1 className="panel-heading">Métricas avanzadas</h1>
          </div>
          <button className="btn ghost" type="button" onClick={() => navigate('/')}>Menú</button>
        </div>
        {!esSuperusuario && (
          <div className="empty-state" role="status">
            <h2>Solo para el superusuario</h2>
            <p>Solo el superusuario puede ver las métricas avanzadas.</p>
          </div>
        )}
        {esSuperusuario && (
          <>
            <FiltrosMetricas
              aplicar={metricas.aplicar}
              cambiar={(cambio) => setFiltros((actual) => ({ ...actual, ...cambio }))}
              cargando={metricas.cargando}
              filtros={filtros}
            />
            {metricas.error && (
              <div className="metrics-error">
                <AvisoError error={metricas.error} />
                {!periodo && <button className="btn ghost" type="button" onClick={metricas.reintentar}>Reintentar</button>}
              </div>
            )}
            {metricas.cargando && <EstadoCarga mensaje="Cargando métricas..." />}
            {periodo && <Tablero metricas={metricas.metricas} />}
          </>
        )}
      </div>
    </section>
  )
}
