# Data Model: Métricas avanzadas

**Feature**: [spec.md](spec.md) | **Fecha**: 2026-11-30

No hay tablas ni migraciones nuevas. Todo es lectura y agregación.

## Tablas que se leen

| Tabla | Columnas usadas | Para qué |
|---|---|---|
| `transacciones` | `tipo`, `usuario_id`, `jugador_id`, `cantidad`, `total`, `fecha`, `oferta_id` | volumen, negociados, activos |
| `cotizacion` | `jugador_id`, `estrategia`, `fecha`, `precio` | variaciones y precio vigente del ranking |
| `estrategia` | `codigo`, `activa` | estrategia activa |
| `tenencias` | `usuario_id`, `jugador_id`, `cantidad` | valor de las tenencias |
| `cuentas` | `usuario_id`, `saldo` | saldo del ranking |
| `usuarios` | `id`, `nombre`, `email`, `rol` | excluir al superusuario, nombre y email |
| `jugadores` | `id`, `nombre`, `equipo` | nombre del jugador en los tops |
| `senal` | `fecha` (+ lo que ya usa `SenalService`) | aciertos del período |

Regla de operación: una fila de `transacciones` cuenta como operación si
`oferta_id IS NULL OR tipo = 'COMPRA'`. El canal es P2P si `oferta_id IS NOT NULL` y
superusuario si no.

## PeriodoMetricas (record, model/metricas)

| Campo | Tipo | Regla |
|---|---|---|
| `desde` | `LocalDate` | por defecto `hasta − 29 días` |
| `hasta` | `LocalDate` | por defecto hoy (zona Buenos Aires, desde el `Clock`) |
| `agrupacion` | `Agrupacion` (`DIA`, `SEMANA`) | por defecto `DIA`; texto `dia` o `semana` sin distinguir mayúsculas |

Validaciones (`IllegalArgumentException` → 400):

- `desde` posterior a `hasta`: "La fecha desde no puede ser posterior a hasta".
- Más de 366 días entre `desde` y `hasta` (los dos inclusive): "El período no puede superar los 366 días".
- Agrupación desconocida: "La agrupación debe ser dia o semana".

Derivados:

- `inicioInstante(zona)`: `desde 00:00` en la zona dada (el repositorio pasa la de negocio).
- `finInstanteExclusivo(zona)`: `hasta + 1 día, 00:00` en la zona dada.
- `unidad()`: `day` o `week`, para `date_trunc` y `generate_series`.

## Resultado (records, model/metricas)

```text
MetricasAvanzadasResultado
├── periodo: PeriodoMetricas
├── volumen: List<VolumenPeriodo>
│     VolumenPeriodo(inicio: LocalDate,
│                    operacionesSuperusuario: long, montoSuperusuario: BigDecimal,
│                    operacionesP2p: long, montoP2p: BigDecimal)
├── jugadoresMasNegociados: List<JugadorNegociado>          (≤ 10)
│     JugadorNegociado(jugadorId, nombre, equipo, tokens: long, operaciones: long, monto: BigDecimal)
├── mayoresSubas / mayoresBajas: List<VariacionCotizacion>  (≤ 10 cada una)
│     VariacionCotizacion(jugadorId, nombre, equipo, precioInicial, precioFinal, variacionPorcentual)
├── usuarios: UsuariosActivos(activos: long, registrados: long)
├── rankingPortfolios: List<PortfolioRanking>               (≤ 10)
│     PortfolioRanking(posicion: int, usuarioId, nombre, email, saldo, valorTenencias, valorTotal)
└── aciertosSenales: AciertosSenales(tasaAcierto, diferenciaPromedio, senalesEvaluadas: int)
```

- Montos y precios con escala 4 (como en la base); variación y tasa con escala 2.
- `senalesEvaluadas` = suma de `SemanaMedida.senales` de `MedidorAciertos.Resultado`.
- Orden de los tops: negociados por `tokens DESC, monto DESC, jugadorId`; subas por
  `variacion DESC, jugadorId`; bajas por `variacion ASC, jugadorId`; ranking por
  `valorTotal DESC, usuarioId`.

## Cambios aditivos en código ajeno

- `SenalRepository.findByFechaBetween(LocalDate desde, LocalDate hasta)`.
- `SenalService.aciertos(LocalDate desde, LocalDate hasta)`. Con los dos en `null` mide todas las
  señales; `aciertos()` delega así y su resultado no cambia.
