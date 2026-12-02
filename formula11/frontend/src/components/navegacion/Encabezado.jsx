import { useEffect } from 'react'
import { Link, NavLink, useLocation } from 'react-router-dom'
import { useSesion } from '../../hooks/useSesion'

const breadcrumbs = {
  '/': 'Menú principal',
  '/ingresar': 'Acceso',
  '/registro': 'Crear cuenta',
  '/cuenta-creada': 'Cuenta creada',
  '/catalogo': 'Catálogo de jugadores',
  '/ranking': 'Ranking',
  '/portfolio': 'Mi portfolio',
  '/operaciones': 'Historial de operaciones',
  '/senales': 'Señales',
  '/mercado': 'Mercado',
  '/metricas': 'Métricas avanzadas',
}

function obtenerAccesos(usuario) {
  const esSuperusuario = usuario.rol === 'SUPERUSUARIO'
  return [
    ['/catalogo', 'Catálogo'],
    ['/ranking', 'Ranking'],
    ['/senales', 'Señales'],
    !esSuperusuario && ['/portfolio', 'Portfolio'],
    !esSuperusuario && ['/mercado', 'Mercado'],
    !esSuperusuario && ['/operaciones', 'Historial'],
    esSuperusuario && ['/metricas', 'Métricas'],
  ].filter(Boolean)
}

function obtenerBreadcrumb(pathname) {
  if (pathname.startsWith('/jugadores/')) return 'Detalle del jugador'
  return breadcrumbs[pathname] || 'Formula 11'
}

export default function Encabezado() {
  const { usuario } = useSesion()
  const { pathname } = useLocation()
  const titulo = obtenerBreadcrumb(pathname)

  useEffect(() => {
    document.title = titulo === 'Formula 11' ? titulo : `${titulo} | Formula 11`
  }, [titulo])

  return (
    <header className="site-header">
      <Link className="logo" to="/" aria-label="Formula 11, ir al menú principal">FORMULA <strong>11</strong></Link>
      <div className="breadcrumb">{titulo}</div>
      <div className={`session-chip ${usuario ? 'active' : ''}`}>
        <span>{usuario ? usuario.nombre : 'Sin sesión'}</span>
      </div>
      {usuario && pathname !== '/' && (
        <nav aria-label="Accesos rápidos" className="quick-nav">
          {obtenerAccesos(usuario).map(([ruta, nombre]) => <NavLink key={ruta} to={ruta}>{nombre}</NavLink>)}
        </nav>
      )}
    </header>
  )
}
