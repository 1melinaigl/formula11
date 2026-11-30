import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import PaginacionCatalogo from '../components/catalogo/PaginacionCatalogo'
import AvisoError from '../components/comun/AvisoError'
import EstadoCarga from '../components/comun/EstadoCarga'
import EstadoVacio from '../components/comun/EstadoVacio'
import FormularioOferta from '../components/ofertas/FormularioOferta'
import TablaMisOfertas from '../components/ofertas/TablaMisOfertas'
import TablaOfertas from '../components/ofertas/TablaOfertas'
import { FILTROS_MIS_OFERTAS, PESTANAS_MERCADO, TIPOS_OFERTA } from '../components/ofertas/ofertas'
import { useJugador } from '../hooks/useJugador'
import { useMercado } from '../hooks/useMercado'
import { useMisOfertas } from '../hooks/useMisOfertas'
import { useOfertasAbiertas } from '../hooks/useOfertasAbiertas'
import { useOperacionesP2P } from '../hooks/useOperacionesP2P'
import { useSesion } from '../hooks/useSesion'
import AccesoDenegadoPage from './AccesoDenegadoPage'

// Vuelve a pedir los datos cuando la página avisa que hubo una operación (cambia version), sin repetir el pedido
// inicial: una pestaña que se abre después de una operación ya pide los datos nuevos al montarse.
function useRefrescarAlCambiar(version, refrescar) {
  const ultima = useRef(version)
  useEffect(() => {
    if (ultima.current === version) return
    ultima.current = version
    refrescar()
  }, [version, refrescar])
}

function ContenidoLista({ lista, vacio, children, etiquetaPaginacion }) {
  if (lista.cargando) return <EstadoCarga mensaje="Cargando ofertas..." />
  if (lista.error) return <AvisoError error={lista.error} />
  return (
    <>
      {lista.ofertas.length === 0 ? <p className="market-note p2p-empty">{vacio}</p> : children}
      {lista.totalPages > 1 && (
        <PaginacionCatalogo cambiarPagina={lista.cambiarPagina} etiqueta={etiquetaPaginacion} page={lista.page} totalPages={lista.totalPages} />
      )}
    </>
  )
}

// Pestañas "Comprar" y "Vender": ofertas abiertas de un tipo, con la aceptación en la fila.
function PestanaOfertas({ tipo, jugadorId, version, operaciones }) {
  const lista = useOfertasAbiertas({ tipo, jugadorId })
  useRefrescarAlCambiar(version, lista.refrescar)
  const { tabla, vacio } = TIPOS_OFERTA[tipo]
  return (
    <ContenidoLista etiquetaPaginacion={`Paginación de ${tabla.toLowerCase()}`} lista={lista} vacio={vacio}>
      <TablaOfertas
        aceptar={operaciones.aceptar}
        enviando={operaciones.enviando != null}
        mostrarJugador={!jugadorId}
        ofertas={lista.ofertas}
        puedeAceptar
        tipo={tipo}
      />
    </ContenidoLista>
  )
}

function PestanaMisOfertas({ version, operaciones }) {
  const mias = useMisOfertas()
  useRefrescarAlCambiar(version, mias.refrescar)
  return (
    <>
      <div className="ranking-filters" role="group" aria-label="Filtrar mis ofertas por estado">
        {FILTROS_MIS_OFERTAS.map(([codigo, nombre]) => (
          <button aria-pressed={mias.estado === codigo} className="filter-chip" key={codigo || 'todas'} type="button" onClick={() => mias.cambiarEstado(codigo)}>{nombre}</button>
        ))}
      </div>
      <ContenidoLista
        etiquetaPaginacion="Paginación de mis ofertas"
        lista={mias}
        vacio={`No tenés ofertas${mias.estado ? ' en ese estado' : ''}.`}
      >
        <TablaMisOfertas cancelar={operaciones.cancelar} enviando={operaciones.enviando != null} ofertas={mias.ofertas} />
      </ContenidoLista>
    </>
  )
}

// Se monta al abrir el panel: así useMercado arranca cargando y el formulario nace con el precio de referencia.
function PanelPublicar({ jugadorId, version, operaciones, publicar, cerrar }) {
  const mercado = useMercado(jugadorId)
  useRefrescarAlCambiar(version, mercado.reintentar)
  return (
    <section className="player-card market-panel p2p-publish" aria-labelledby="titulo-publicar">
      <div className="player-card-heading p2p-publish-heading">
        <span id="titulo-publicar">Publicar oferta</span>
        <button className="btn ghost p2p-close" type="button" onClick={cerrar}>Cerrar</button>
      </div>
      {mercado.cargando
        ? <EstadoCarga mensaje="Cargando tu saldo..." />
        : <FormularioOferta enviando={operaciones.enviando === 'publicar'} jugadorId={jugadorId} limpiar={operaciones.limpiar} mercado={mercado} publicar={publicar} />}
    </section>
  )
}

function Pestanas({ activa, cambiar }) {
  const botones = useRef([])
  const moverCon = (event, indice) => {
    const ultimo = PESTANAS_MERCADO.length - 1
    const destinos = { ArrowRight: indice === ultimo ? 0 : indice + 1, ArrowLeft: indice === 0 ? ultimo : indice - 1, Home: 0, End: ultimo }
    if (!(event.key in destinos)) return
    event.preventDefault()
    const destino = destinos[event.key]
    cambiar(PESTANAS_MERCADO[destino].id)
    botones.current[destino]?.focus()
  }
  return (
    <div className="p2p-tabs" role="tablist" aria-label="Secciones del mercado P2P">
      {PESTANAS_MERCADO.map((pestana, indice) => (
        <button
          aria-controls={`panel-${pestana.id}`}
          aria-selected={activa === pestana.id}
          className="p2p-tab"
          id={`pestana-${pestana.id}`}
          key={pestana.id}
          ref={(boton) => { botones.current[indice] = boton }}
          role="tab"
          tabIndex={activa === pestana.id ? 0 : -1}
          type="button"
          onClick={() => cambiar(pestana.id)}
          onKeyDown={(event) => moverCon(event, indice)}
        >
          {pestana.etiqueta}
        </button>
      ))}
    </div>
  )
}

// Se monta con key={jugadorId}: al cambiar de jugador arranca de cero.
function ContenidoMercado({ jugadorId }) {
  const navigate = useNavigate()
  const [pestana, setPestana] = useState('comprar')
  const [publicando, setPublicando] = useState(false)
  const [version, setVersion] = useState(0)
  const { jugador, error: errorJugador } = useJugador(jugadorId)

  // Después de cada operación (o de un 409/422) se vuelven a pedir la pestaña abierta y, si está abierto, el saldo.
  const refrescar = useCallback(() => setVersion((actual) => actual + 1), [])
  const operaciones = useOperacionesP2P({ alTerminar: refrescar })
  const { publicar: publicarOferta, limpiar } = operaciones

  const publicar = useCallback(async (oferta) => {
    const ok = await publicarOferta(oferta)
    if (ok) {
      setPublicando(false)
      setPestana('mias')
    }
    return ok
  }, [publicarOferta])

  const cambiarPestana = (id) => {
    setPestana(id)
    limpiar()
  }

  const activa = PESTANAS_MERCADO.find((item) => item.id === pestana)

  return (
    <>
      <div className="p2p-toolbar">
        {jugadorId
          ? (
            <p className="p2p-filter">
              Jugador: <strong>{jugador ? <Link to={`/jugadores/${jugadorId}`}>{jugador.nombre}</Link> : '...'}</strong>
              <button className="btn ghost p2p-close" type="button" onClick={() => navigate('/mercado')}>Ver todos los jugadores</button>
            </p>
          )
          : <p className="market-note">Para publicar una oferta, elegí un jugador desde el <Link to="/catalogo">catálogo</Link> y tocá "Ofertas P2P".</p>}
        {jugadorId && !publicando && (
          <button className="btn p2p-publish-open" type="button" onClick={() => { setPublicando(true); limpiar() }}>Publicar oferta</button>
        )}
      </div>
      <AvisoError error={errorJugador} />
      {operaciones.resultado && (
        <p className="market-success" role="status">{operaciones.resultado} <Link to="/operaciones">Ver historial</Link></p>
      )}
      <AvisoError error={operaciones.error} />
      {publicando && (
        <PanelPublicar
          cerrar={() => setPublicando(false)}
          jugadorId={jugadorId}
          operaciones={operaciones}
          publicar={publicar}
          version={version}
        />
      )}
      <Pestanas activa={pestana} cambiar={cambiarPestana} />
      <section aria-labelledby={`pestana-${activa.id}`} className="player-card p2p-panel" id={`panel-${activa.id}`} role="tabpanel">
        <p className="market-note p2p-help">{activa.ayuda}</p>
        {activa.tipo
          ? <PestanaOfertas jugadorId={jugadorId} key={activa.id} operaciones={operaciones} tipo={activa.tipo} version={version} />
          : <PestanaMisOfertas operaciones={operaciones} version={version} />}
      </section>
    </>
  )
}

export default function MercadoP2PPage() {
  const { usuario } = useSesion()
  const navigate = useNavigate()
  const [parametros] = useSearchParams()
  const jugadorId = parametros.get('jugadorId') || null

  useEffect(() => {
    const volver = (event) => { if (event.key === 'Escape') navigate('/') }
    window.addEventListener('keydown', volver)
    return () => window.removeEventListener('keydown', volver)
  }, [navigate])

  if (!usuario) return <AccesoDenegadoPage />

  return (
    <section className="screen catalog-screen">
      <div className="catalog-content">
        <div className="catalog-title-row">
          <div><p className="eyebrow">Ofertas entre usuarios</p><h1 className="panel-heading">Mercado P2P</h1></div>
          <div className="title-actions">
            <button className="btn ghost" type="button" onClick={() => navigate('/')}>Menú</button>
          </div>
        </div>
        {usuario.rol === 'SUPERUSUARIO'
          ? <EstadoVacio titulo="Sin mercado P2P" detalle="El superusuario no opera en el mercado P2P." />
          : <ContenidoMercado jugadorId={jugadorId} key={jugadorId ?? 'todos'} />}
      </div>
    </section>
  )
}
