import { describe, expect, it } from 'vitest'
import { consultaMetricas, filasGrafico, hayOperaciones, normalizarMetricas, totalesPorCanal } from '../../src/components/metricas/metricas'

const volumen = [
  { inicio: '2026-11-02', superusuario: { operaciones: 2, monto: '3.5000' }, p2p: { operaciones: 1, monto: '1.2000' } },
  { inicio: '2026-11-03', superusuario: { operaciones: 0, monto: 0 }, p2p: { operaciones: 0, monto: 0 } },
  { inicio: '2026-11-04', superusuario: { operaciones: 1, monto: 2 }, p2p: { operaciones: 0, monto: 0 } },
]

describe('métricas avanzadas', () => {
  it('sin datos arma un tablero vacío', () => {
    const vacio = normalizarMetricas(null)

    expect(vacio.periodo).toBeNull()
    expect(vacio.volumen).toEqual([])
    expect(vacio.rankingPortfolios).toEqual([])
    expect(vacio.usuarios).toEqual({ activos: 0, registrados: 0 })
    expect(vacio.aciertosSenales).toEqual({ tasaAcierto: 0, diferenciaPromedio: 0, senalesEvaluadas: 0 })
  })

  it('convierte montos y precios a número y completa listas ausentes', () => {
    const metricas = normalizarMetricas({
      periodo: { desde: '2026-11-01', hasta: '2026-11-30', agrupacion: 'DIA' },
      volumen,
      mayoresSubas: [{ jugadorId: 1, nombre: 'Messi', precioInicial: '1.0000', precioFinal: '1.2500', variacionPorcentual: '25.00' }],
      aciertosSenales: { tasaAcierto: '62.50', diferenciaPromedio: '1.37', senalesEvaluadas: 8 },
    })

    expect(metricas.volumen[0].superusuario.monto).toBe(3.5)
    expect(metricas.mayoresSubas[0].variacionPorcentual).toBe(25)
    expect(metricas.mayoresBajas).toEqual([])
    expect(metricas.jugadoresMasNegociados).toEqual([])
    expect(metricas.aciertosSenales.tasaAcierto).toBe(62.5)
  })

  it('suma los totales de cada canal', () => {
    const totales = totalesPorCanal(normalizarMetricas({ volumen }).volumen)

    expect(totales.superusuario).toEqual({ operaciones: 3, monto: 5.5 })
    expect(totales.p2p).toEqual({ operaciones: 1, monto: 1.2 })
  })

  it('arma las filas del gráfico con la fecha corta', () => {
    expect(filasGrafico(normalizarMetricas({ volumen }).volumen)[0])
      .toEqual({ inicio: '2026-11-02', etiqueta: '02/11', superusuario: 2, p2p: 1 })
  })

  it('detecta si hubo operaciones en el período', () => {
    const datos = normalizarMetricas({ volumen }).volumen

    expect(hayOperaciones(datos)).toBe(true)
    expect(hayOperaciones([datos[1]])).toBe(false)
    expect(hayOperaciones([])).toBe(false)
  })

  it('la consulta lleva solo los filtros completos', () => {
    expect(consultaMetricas({})).toBe('')
    expect(consultaMetricas({ desde: '2026-08-01', hasta: '', agrupacion: 'semana' })).toBe('desde=2026-08-01&agrupacion=semana')
  })
})
