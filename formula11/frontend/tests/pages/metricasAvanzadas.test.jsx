import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { beforeEach, describe, expect, it } from 'vitest'
import App from '../../src/App'
import { SesionProvider } from '../../src/context/SesionContext'
import { server } from '../../src/test/server'

const SUPERUSUARIO = { id: 1, nombre: 'Super', rol: 'SUPERUSUARIO' }
const USUARIO = { id: 11, nombre: 'Ana Formula', rol: 'USUARIO' }

function dia(inicio, superusuario = [0, 0], p2p = [0, 0]) {
  return {
    inicio,
    superusuario: { operaciones: superusuario[0], monto: superusuario[1] },
    p2p: { operaciones: p2p[0], monto: p2p[1] },
  }
}

const TABLERO = {
  periodo: { desde: '2026-11-01', hasta: '2026-11-03', agrupacion: 'DIA' },
  volumen: [dia('2026-11-01', [2, 3.5], [1, 1.2]), dia('2026-11-02'), dia('2026-11-03', [1, 2])],
  jugadoresMasNegociados: [{ jugadorId: 7, nombre: 'Nicolò Barella', equipo: 'Inter', tokens: 4, operaciones: 2, monto: 2.7 }],
  mayoresSubas: [{ jugadorId: 7, nombre: 'Nicolò Barella', equipo: 'Inter', precioInicial: 1, precioFinal: 1.25, variacionPorcentual: 25 }],
  mayoresBajas: [{ jugadorId: 8, nombre: 'Pedri', equipo: 'Barcelona', precioInicial: 2, precioFinal: 1.8, variacionPorcentual: -10 }],
  usuarios: { activos: 3, registrados: 5 },
  rankingPortfolios: [{ posicion: 1, usuarioId: 11, nombre: 'Ana Formula', email: 'ana@example.com', saldo: 80, valorTenencias: 26.5, valorTotal: 106.5 }],
  aciertosSenales: { tasaAcierto: 62.5, diferenciaPromedio: 1.37, senalesEvaluadas: 8 },
}

const VACIO = {
  periodo: { desde: '2026-10-01', hasta: '2026-10-02', agrupacion: 'DIA' },
  volumen: [dia('2026-10-01'), dia('2026-10-02')],
  jugadoresMasNegociados: [],
  mayoresSubas: [],
  mayoresBajas: [],
  usuarios: { activos: 0, registrados: 5 },
  rankingPortfolios: [],
  aciertosSenales: { tasaAcierto: 0, diferenciaPromedio: 0, senalesEvaluadas: 0 },
}

function renderRuta(ruta, usuario = SUPERUSUARIO) {
  window.history.pushState({}, '', ruta)
  if (usuario) window.sessionStorage.setItem('formula11.session', JSON.stringify({ token: 'metricas-token', usuario }))
  return render(<SesionProvider><App /></SesionProvider>)
}

function usarMetricas(responder) {
  const pedidos = []
  server.use(http.get('/api/metricas/avanzadas', ({ request }) => {
    const url = new URL(request.url)
    pedidos.push(url)
    return responder(url, pedidos.length)
  }))
  return pedidos
}

function error(status, mensaje, correlationId) {
  return HttpResponse.json({ mensaje, timestamp: '2026-11-30T12:00:00Z', correlationId }, { status })
}

describe('pantalla de métricas avanzadas (010)', () => {
  beforeEach(() => window.sessionStorage.clear())

  it('el superusuario llega desde el menú y ve el tablero del período devuelto', async () => {
    const user = userEvent.setup()
    const pedidos = usarMetricas(() => HttpResponse.json(TABLERO))
    renderRuta('/')

    await user.click(screen.getByRole('button', { name: /Métricas avanzadas/ }))

    expect(window.location.pathname).toBe('/metricas')
    expect(await screen.findByText('Del 01/11/2026 al 03/11/2026')).toBeInTheDocument()
    expect(pedidos[0].search).toBe('')
    const resumen = within(screen.getByRole('list', { name: 'Resumen del período' }))
    expect(resumen.getByText('Contra el superusuario').parentElement).toHaveTextContent('3')
    expect(resumen.getByText('Entre usuarios (P2P)').parentElement).toHaveTextContent('1')
    expect(resumen.getByText('3 de 5')).toBeInTheDocument()
    const grafico = screen.getByRole('table', { name: 'Operaciones por día' })
    expect(within(grafico).getAllByRole('row')).toHaveLength(4)
  })

  it('muestra las tablas de negociados, variaciones, ranking y aciertos', async () => {
    usarMetricas(() => HttpResponse.json(TABLERO))
    renderRuta('/metricas')

    const negociados = await screen.findByRole('table', { name: 'Jugadores más negociados' })
    expect(within(negociados).getByRole('link', { name: 'Nicolò Barella' })).toHaveAttribute('href', '/jugadores/7')
    expect(within(screen.getByRole('table', { name: 'Mayores subas' })).getByText(/%/)).toHaveClass('quote-change', 'up')
    expect(within(screen.getByRole('table', { name: 'Mayores bajas' })).getByText(/%/)).toHaveClass('quote-change', 'down')
    const ranking = within(screen.getByRole('table', { name: 'Ranking de portfolios' }))
    expect(ranking.getByText('Ana Formula')).toBeInTheDocument()
    expect(ranking.getByText('ana@example.com')).toBeInTheDocument()
    const aciertos = within(screen.getByRole('list', { name: 'Aciertos de las señales' }))
    expect(aciertos.getByText('De 8 señales evaluadas')).toBeInTheDocument()
  })

  it('con un período vacío cada bloque muestra su estado vacío', async () => {
    usarMetricas(() => HttpResponse.json(VACIO))
    renderRuta('/metricas')

    expect(await screen.findByText('Sin operaciones en el período')).toBeInTheDocument()
    expect(screen.getByText('Sin operaciones')).toBeInTheDocument()
    expect(screen.getByText('Sin subas')).toBeInTheDocument()
    expect(screen.getByText('Sin bajas')).toBeInTheDocument()
    expect(screen.getByText('Sin usuarios')).toBeInTheDocument()
    expect(screen.getByText('Sin señales evaluadas')).toBeInTheDocument()
    expect(screen.getByText('0 de 5')).toBeInTheDocument()
  })

  it('aplica el período y la agrupación, y los campos muestran lo que devolvió el backend', async () => {
    const user = userEvent.setup()
    const semanal = { ...TABLERO, periodo: { desde: '2026-08-01', hasta: '2026-11-30', agrupacion: 'SEMANA' } }
    const pedidos = usarMetricas((url, n) => HttpResponse.json(n === 1 ? TABLERO : semanal))
    renderRuta('/metricas')

    const desde = await screen.findByLabelText('Desde')
    await waitFor(() => expect(desde).toHaveValue('2026-11-01'))
    expect(screen.getByLabelText('Hasta')).toHaveValue('2026-11-03')
    await user.clear(desde)
    await user.type(desde, '2026-08-01')
    await user.clear(screen.getByLabelText('Hasta'))
    await user.type(screen.getByLabelText('Hasta'), '2026-11-30')
    await user.click(screen.getByRole('button', { name: 'Semana' }))
    await user.click(screen.getByRole('button', { name: 'Aplicar' }))

    expect(await screen.findByText('Del 01/08/2026 al 30/11/2026')).toBeInTheDocument()
    expect(pedidos[1].searchParams.get('desde')).toBe('2026-08-01')
    expect(pedidos[1].searchParams.get('hasta')).toBe('2026-11-30')
    expect(pedidos[1].searchParams.get('agrupacion')).toBe('semana')
    expect(screen.getByRole('button', { name: 'Semana' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByRole('table', { name: 'Operaciones por semana' })).toBeInTheDocument()
  })

  it('un 400 muestra el mensaje sin mostrar el código técnico y conserva el tablero anterior', async () => {
    const user = userEvent.setup()
    usarMetricas((url, n) => (n === 1
      ? HttpResponse.json(TABLERO)
      : error(400, 'La fecha desde no puede ser posterior a hasta', 'corr-400')))
    renderRuta('/metricas')

    await screen.findByText('Del 01/11/2026 al 03/11/2026')
    await user.click(screen.getByRole('button', { name: 'Aplicar' }))

    expect(await screen.findByText('La fecha desde no puede ser posterior a hasta')).toBeInTheDocument()
    expect(screen.queryByText('correlationId: corr-400')).not.toBeInTheDocument()
    expect(screen.getByRole('list', { name: 'Resumen del período' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Reintentar' })).not.toBeInTheDocument()
  })

  it('mientras carga, Aplicar queda deshabilitado', async () => {
    let liberar
    usarMetricas(() => new Promise((resolver) => { liberar = () => resolver(HttpResponse.json(TABLERO)) }))
    renderRuta('/metricas')

    expect(await screen.findByRole('button', { name: 'Aplicar' })).toBeDisabled()
    expect(screen.getByText('Cargando métricas...')).toBeInTheDocument()
    await waitFor(() => expect(liberar).toBeTypeOf('function'))
    liberar()
    await waitFor(() => expect(screen.getByRole('button', { name: 'Aplicar' })).toBeEnabled())
  })

  it('el usuario común no ve el ítem y en la ruta ve un aviso sin consultar', async () => {
    const pedidos = usarMetricas(() => HttpResponse.json(TABLERO))
    const { unmount } = renderRuta('/', USUARIO)
    expect(screen.queryByRole('button', { name: /Métricas avanzadas/ })).not.toBeInTheDocument()
    unmount()

    renderRuta('/metricas', USUARIO)
    expect(await screen.findByText('Solo el superusuario puede ver las métricas avanzadas.')).toBeInTheDocument()
    expect(screen.queryByRole('form', { name: 'Período de las métricas' })).not.toBeInTheDocument()
    expect(pedidos).toHaveLength(0)
  })

  it('sin sesión no ve el ítem y la ruta muestra el acceso denegado', async () => {
    const pedidos = usarMetricas(() => HttpResponse.json(TABLERO))
    const { unmount } = renderRuta('/', null)
    expect(screen.queryByRole('button', { name: /Métricas avanzadas/ })).not.toBeInTheDocument()
    unmount()

    renderRuta('/metricas', null)
    expect(await screen.findByRole('heading', { name: 'Acceso denegado' })).toBeInTheDocument()
    expect(pedidos).toHaveLength(0)
  })

  it('un 401 limpia la sesión y muestra el acceso denegado', async () => {
    usarMetricas(() => error(401, 'La sesión venció.', 'corr-401'))
    renderRuta('/metricas')

    expect(await screen.findByRole('heading', { name: 'Acceso denegado' })).toBeInTheDocument()
    expect(window.sessionStorage.getItem('formula11.session')).toBeNull()
    expect(document.body).not.toHaveTextContent('metricas-token')
  })

  it('un 403 muestra su mensaje sin mostrar el código técnico', async () => {
    usarMetricas(() => error(403, 'No tiene permisos para realizar esta operación', 'corr-403'))
    renderRuta('/metricas')

    expect(await screen.findByText('No tiene permisos para realizar esta operación')).toBeInTheDocument()
    expect(screen.queryByText('correlationId: corr-403')).not.toBeInTheDocument()
  })

  it('un 500 muestra el error y Reintentar vuelve a pedir', async () => {
    const user = userEvent.setup()
    const pedidos = usarMetricas((url, n) => (n === 1 ? error(500, 'Ocurrió un error interno', 'corr-500') : HttpResponse.json(TABLERO)))
    renderRuta('/metricas')

    expect(await screen.findByText('Ocurrió un error interno')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByText('Del 01/11/2026 al 03/11/2026')).toBeInTheDocument()
    expect(pedidos).toHaveLength(2)
    expect(screen.queryByText('Ocurrió un error interno')).not.toBeInTheDocument()
  })
})
