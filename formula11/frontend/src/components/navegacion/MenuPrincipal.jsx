import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useSesion } from '../../hooks/useSesion'

export default function MenuPrincipal() {
  const navigate = useNavigate()
  const { usuario, cerrarSesion } = useSesion()
  const [selected, setSelected] = useState(0)
  const itemRefs = useRef([])
  const items = [
    !usuario && { label: 'Ingresar / Crear cuenta', subtitle: 'Acceder a Formula 11', action: 'access' },
    { label: 'Catálogo de jugadores', subtitle: 'Consultar el plantel', action: 'catalog' },
    { label: 'Ranking', subtitle: 'Comparar rendimiento', action: 'ranking' },
    usuario && { label: 'Señales', subtitle: 'Jugadores subvaluados', action: 'senales' },
    { label: 'Mi portfolio', subtitle: 'Tus tokens, valor y ganancias', action: 'portfolio' },
    usuario && { label: 'Mercado', subtitle: 'Comprá y vendé tokens entre usuarios', action: 'mercado' },
    usuario?.rol === 'SUPERUSUARIO' && { label: 'Métricas avanzadas', subtitle: 'Tablero del mercado', action: 'metricas' },
    usuario && { label: 'Cerrar sesión', subtitle: 'Salir de la cuenta activa', action: 'logout' },
  ].filter((item) => item && !(['portfolio', 'mercado'].includes(item.action) && usuario?.rol === 'SUPERUSUARIO'))

  useEffect(() => {
    itemRefs.current[selected]?.focus()
  }, [selected])

  function activate(item) {
    if (item.locked) return
    if (item.action === 'logout') {
      setSelected(0)
      cerrarSesion()
      return
    }
    if (item.action === 'access') navigate('/ingresar')
    if (item.action === 'catalog') navigate('/catalogo')
    if (item.action === 'ranking') navigate('/ranking')
    if (item.action === 'senales') navigate('/senales')
    if (item.action === 'portfolio') navigate('/portfolio')
    if (item.action === 'mercado') navigate('/mercado')
    if (item.action === 'metricas') navigate('/metricas')
  }

  function handleKeyDown(event) {
    if (event.key === 'ArrowDown') {
      event.preventDefault()
      setSelected((current) => (current + 1) % items.length)
    }
    if (event.key === 'ArrowUp') {
      event.preventDefault()
      setSelected((current) => (current - 1 + items.length) % items.length)
    }
    if (event.key === 'Enter') {
      event.preventDefault()
      activate(items[selected])
    }
    if (event.key === 'Escape') {
      event.preventDefault()
      navigate('/')
    }
  }

  return (
    <nav className="menu" aria-label="Menú principal" onKeyDown={handleKeyDown}>
      {items.map((item, index) => (
        <button
          className={`menu-item ${index === selected ? 'selected' : ''} ${item.locked ? 'locked' : ''}`.trim()}
          disabled={item.locked}
          key={item.label}
          onClick={() => {
            setSelected(index)
            activate(item)
          }}
          onFocus={() => setSelected(index)}
          ref={(element) => { itemRefs.current[index] = element }}
          type="button"
        >
          <span>
            <span className="menu-title">{item.label}</span>
            <span className="menu-subtitle">{item.subtitle}</span>
          </span>
          {item.locked && <span className="menu-tag">PRÓXIMAMENTE</span>}
        </button>
      ))}
    </nav>
  )
}
