# Data Model: Pantalla de métricas avanzadas

**Feature**: [spec.md](spec.md) | **Fecha**: 2026-11-30

## Respuesta normalizada (`normalizarMetricas`)

```text
metricas
├── periodo: { desde: 'yyyy-MM-dd', hasta: 'yyyy-MM-dd', agrupacion: 'DIA' | 'SEMANA' }
├── volumen: [{ inicio, superusuario: { operaciones, monto }, p2p: { operaciones, monto } }]
├── jugadoresMasNegociados: [{ jugadorId, nombre, equipo, tokens, operaciones, monto }]
├── mayoresSubas / mayoresBajas: [{ jugadorId, nombre, equipo, precioInicial, precioFinal, variacionPorcentual }]
├── usuarios: { activos, registrados }
├── rankingPortfolios: [{ posicion, usuarioId, nombre, email, saldo, valorTenencias, valorTotal }]
└── aciertosSenales: { tasaAcierto, diferenciaPromedio, senalesEvaluadas }
```

- Montos, precios y porcentajes pasan a `Number`; una lista ausente es `[]` y un objeto ausente
  queda en ceros.
- `normalizarMetricas(null)` devuelve un tablero vacío (periodo `null`), que se usa como estado
  inicial.

## Derivados

- `totalesPorCanal(volumen)` → `{ superusuario: { operaciones, monto }, p2p: { operaciones, monto } }`.
- `filasGrafico(volumen)` → `[{ inicio, etiqueta, superusuario, p2p }]`, con la cantidad de
  operaciones de cada canal. La etiqueta es la fecha corta de `inicio`.
- `hayOperaciones(volumen)` → `true` si algún período tiene operaciones de algún canal.

## Filtros (estado de la página)

| Campo | Valor inicial | Después de cada respuesta |
|---|---|---|
| `desde` | `''` | `periodo.desde` |
| `hasta` | `''` | `periodo.hasta` |
| `agrupacion` | `'dia'` | `periodo.agrupacion` en minúsculas |

Query del pedido: solo los parámetros que no están vacíos, en el orden `desde`, `hasta`, `agrupacion`.
