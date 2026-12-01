import { formatearFecha } from '../cotizaciones/cotizaciones'

export const AGRUPACIONES = [['dia', 'Día'], ['semana', 'Semana']]

const numero = (valor) => Number(valor ?? 0)

function canal(data) {
  return { operaciones: numero(data?.operaciones), monto: numero(data?.monto) }
}

function lista(data, convertir) {
  return Array.isArray(data) ? data.map(convertir) : []
}

const variacion = (fila) => ({
  ...fila,
  precioInicial: numero(fila.precioInicial),
  precioFinal: numero(fila.precioFinal),
  variacionPorcentual: numero(fila.variacionPorcentual),
})

export function normalizarMetricas(data) {
  return {
    periodo: data?.periodo ?? null,
    volumen: lista(data?.volumen, (fila) => ({ inicio: fila.inicio, superusuario: canal(fila.superusuario), p2p: canal(fila.p2p) })),
    jugadoresMasNegociados: lista(data?.jugadoresMasNegociados, (fila) => ({
      ...fila, tokens: numero(fila.tokens), operaciones: numero(fila.operaciones), monto: numero(fila.monto),
    })),
    mayoresSubas: lista(data?.mayoresSubas, variacion),
    mayoresBajas: lista(data?.mayoresBajas, variacion),
    usuarios: { activos: numero(data?.usuarios?.activos), registrados: numero(data?.usuarios?.registrados) },
    rankingPortfolios: lista(data?.rankingPortfolios, (fila) => ({
      ...fila, saldo: numero(fila.saldo), valorTenencias: numero(fila.valorTenencias), valorTotal: numero(fila.valorTotal),
    })),
    aciertosSenales: {
      tasaAcierto: numero(data?.aciertosSenales?.tasaAcierto),
      diferenciaPromedio: numero(data?.aciertosSenales?.diferenciaPromedio),
      senalesEvaluadas: numero(data?.aciertosSenales?.senalesEvaluadas),
    },
  }
}

export function totalesPorCanal(volumen) {
  const sumar = (nombre) => volumen.reduce((total, fila) => ({
    operaciones: total.operaciones + fila[nombre].operaciones,
    monto: total.monto + fila[nombre].monto,
  }), { operaciones: 0, monto: 0 })
  return { superusuario: sumar('superusuario'), p2p: sumar('p2p') }
}

export function filasGrafico(volumen) {
  return volumen.map((fila) => ({
    inicio: fila.inicio,
    etiqueta: formatearFecha(fila.inicio, { corta: true }),
    superusuario: fila.superusuario.operaciones,
    p2p: fila.p2p.operaciones,
  }))
}

export function hayOperaciones(volumen) {
  return volumen.some((fila) => fila.superusuario.operaciones > 0 || fila.p2p.operaciones > 0)
}

export function consultaMetricas({ desde, hasta, agrupacion } = {}) {
  const params = new URLSearchParams()
  if (desde) params.set('desde', desde)
  if (hasta) params.set('hasta', hasta)
  if (agrupacion) params.set('agrupacion', agrupacion)
  return params.toString()
}
