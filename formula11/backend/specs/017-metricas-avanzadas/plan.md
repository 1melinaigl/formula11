# Implementation Plan: Métricas avanzadas

**Branch**: `entrega3-metricas-avanzadas` | **Date**: 2026-11-30 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/017-metricas-avanzadas/spec.md`

## Summary

`GET /api/metricas/avanzadas` (solo superusuario) devuelve un tablero del período con cinco
bloques: volumen por día o semana separado por canal, top 10 de jugadores negociados, top 10
de subas y de bajas de cotización, usuarios activos con el ranking de portfolios, y el
porcentaje de aciertos de las señales. Cada agregado sale de una consulta SQL de un
repositorio propio de solo lectura (`MetricasAvanzadasRepository`). `MetricasAvanzadasService`
valida el período con el `Clock`, junta los bloques y reutiliza `MedidorAciertos` a través de
un nuevo `SenalService.aciertos(desde, hasta)`. No hay migraciones ni cambios en endpoints
existentes.

## Technical Context

- **Language/Version**: Java 21, Spring Boot 3.5.5, PostgreSQL 16.
- **Primary Dependencies**: sin dependencias nuevas. `spring-boot-starter-jdbc` ya llega con
  `spring-boot-starter-data-jpa` (`NamedParameterJdbcTemplate`).
- **Storage**: lectura de `transacciones`, `ofertas`, `cotizacion`, `estrategia`, `tenencias`,
  `cuentas`, `usuarios`, `jugadores` y `senal`. Sin migraciones.
- **Testing**: JUnit 5 y Mockito (unit); Testcontainers con base propia (integración); MockMvc
  en `e2e`.
- **Target Platform**: el mismo backend.
- **Performance Goals**: una cantidad fija de consultas por pedido, una por bloque, que no
  crece con las filas (SC-002).
- **Constraints**: período de 366 días como máximo; agregados en la base (FR-010); no tocar
  tests existentes; respetar `ArquitecturaTest` (capas, nombres y sin ciclos entre áreas).
- **Scale/Scope**: 1 endpoint, 5 consultas agregadas y una consulta extra de señales.
- **Dependencias de otras ramas**: usa los datos del P2P (019): `transacciones.oferta_id`.
  Toca dos archivos ajenos con cambios aditivos: `SenalRepository` (método nuevo) y
  `SenalService` (sobrecarga de `aciertos`).
- **Migraciones**: ninguna.

## Constitution Check

| Principio | Cumplimiento |
|---|---|
| 1. Capas | Controller → `MetricasAvanzadasService` → `MetricasAvanzadasRepository` y `SenalService`. El controller no usa repositorios. Sin ciclos: `service/metricas` → `service/senales`, y `senales` no depende de otras áreas de service. |
| 2. Modelo rico | La única regla de dominio que interviene (aciertos) se reutiliza tal cual desde `MedidorAciertos`. El resto son agregados de lectura, sin reglas de negocio nuevas. |
| 3. Validaciones | Las fechas y la agrupación se validan en el service (necesitan el `Clock`). El formato de fecha lo valida el binding de Spring (400). |
| 4. Seguridad | Solo superusuario (`@PreAuthorize`), con 401 y 403 en el formato de la API. |
| 5. Observabilidad | Auditado por el aspecto de la 015; log `metricas_avanzadas` con el período y la duración. |
| 6. Tests | Unit, integración contra PostgreSQL y E2E, felices y borde. No se modifica ningún test existente. |
| 7. DoD | OpenAPI con `@Operation` y Postman con el pedido nuevo. No opera sobre tokens. |
| 8. Idioma | Nombres y mensajes en español (`MetricasAvanzadas`, `PeriodoMetricas`, `dia` y `semana`). |
| 9. Clock | "Hoy" sale del `Clock` inyectado, en la zona de negocio. Nada de `LocalDate.now()`. |
| 10. Tokens | No aplica. |

**Resultado**: pasa, sin violaciones. Se vuelve a chequear después del diseño: igual.

## Project Structure

### Documentation (this feature)

```text
specs/017-metricas-avanzadas/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/metricas-avanzadas.md
├── checklists/requirements.md
└── tasks.md              (lo crea /speckit-tasks)
```

### Source Code

```text
formula11/backend/src/main/java/com/formula11/
├── controller/metricas/MetricasAvanzadasController.java      (nuevo)
├── dto/metricas/MetricasAvanzadasResponse.java               (nuevo, records anidados)
├── service/metricas/
│   ├── PeriodoMetricas.java                                  (nuevo, record + validación)
│   ├── MetricasAvanzadasResultado.java                       (nuevo, records del resultado)
│   └── MetricasAvanzadasService.java                         (nuevo)
├── service/senales/SenalService.java                         (modificado: aciertos(desde, hasta))
├── persistence/metricas/MetricasAvanzadasRepository.java     (nuevo, SQL nativo)
└── persistence/senales/SenalRepository.java                  (modificado: findByFechaBetween)

formula11/backend/src/test/java/com/formula11/
├── unit/service/metricas/
│   ├── PeriodoMetricasTest.java                              (nuevo)
│   └── MetricasAvanzadasServiceTest.java                     (nuevo)
├── integration/metricas/MetricasAvanzadasRepositoryIntegrationTest.java (nuevo)
├── integration/metricas/RankingPortfolioIntegrationTest.java (nuevo, ranking vs PortfolioService)
├── integration/senales/SenalAciertosFiltradosIntegrationTest.java      (nuevo)
└── e2e/metricas/MetricasAvanzadasE2ETest.java                (nuevo)
```

Además: `postman/formula11-registro-catalogo.json` (pedido nuevo) y `README.md` (una línea en
"Observabilidad").

**Structure Decision**: área `metricas`, junto a la carga de métricas y bajo la misma ruta
`/api/metricas`. El repositorio propio evita tocar los repositorios de mercado y cotizaciones
(R1).

## Architecture and Design

```text
GET /api/metricas/avanzadas?desde&hasta&agrupacion        (@PreAuthorize SUPERUSUARIO)
  → MetricasAvanzadasController
      → MetricasAvanzadasService.calcular(desde, hasta, agrupacion)
          PeriodoMetricas.de(desde, hasta, agrupacion, hoy(clock))   → 400 si es inválido
          repo.volumen(periodo)                → List<VolumenPeriodo>     (generate_series + FILTER)
          repo.jugadoresNegociados(periodo)    → List<JugadorNegociado>   (GROUP BY, LIMIT 10)
          repo.variaciones(periodo, SUBAS)     → List<VariacionCotizacion>
          repo.variaciones(periodo, BAJAS)     → List<VariacionCotizacion>
          repo.usuariosActivos(periodo)        → UsuariosActivos           (count DISTINCT)
          repo.rankingPortfolios(hoy)          → List<PortfolioRanking>    (DISTINCT ON + GROUP BY)
          senalService.aciertos(desde, hasta)  → MedidorAciertos.Resultado
      ← MetricasAvanzadasResponse.from(resultado)
```

### Decisiones clave (detalle en [research.md](research.md))

- Repositorio de solo lectura con `NamedParameterJdbcTemplate` y SQL de PostgreSQL (R1).
- P2P = `oferta_id` no nulo; para contar una vez cada operación, solo la COMPRA (R2).
- Período en la zona de Buenos Aires, 30 días por defecto y 366 como máximo (R3).
- Períodos en cero con `generate_series` (R4).
- Variación entre la cotización activa al inicio y al final del período (R5).
- Ranking con la regla del portfolio: estrategia activa, 1 si no hay cotización, redondeo a 4 decimales (R6).
- Aciertos filtrados por fecha y reutilizando `MedidorAciertos` (R7).

## Riesgos

| Riesgo | Mitigación |
|---|---|
| SQL de PostgreSQL (`FILTER`, `DISTINCT ON`, `generate_series`, `AT TIME ZONE`) | La base del proyecto y de los tests es PostgreSQL; los tests de integración corren cada consulta. |
| El ranking difiere del portfolio por redondeo | Mismo redondeo (4 decimales, HALF_UP por posición) y un test que compara contra `PortfolioService`. |
| A cambia cómo registra el P2P | El criterio (`oferta_id`, COMPRA) queda en el contrato; el test de integración lo cubre. |
| Tocar `SenalService` y `SenalRepository` | Cambios aditivos; `aciertos()` delega en el nuevo método con el mismo resultado (test de SC-004). |

## Release notes (para el PR)

- Métricas avanzadas: `GET /api/metricas/avanzadas?desde=&hasta=&agrupacion=dia|semana` (solo
  superusuario). Muestra el volumen por canal (superusuario y P2P), los jugadores más
  negociados, las subas y bajas de cotización, los usuarios activos con el ranking de
  portfolios y el porcentaje de aciertos de las señales. Para probarlo: una compra y una
  operación P2P, y después el pedido con el token del superusuario.

## Complexity Tracking

Sin violaciones de la constitución.
