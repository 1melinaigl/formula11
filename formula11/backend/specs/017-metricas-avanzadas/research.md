# Research: Métricas avanzadas

**Feature**: [spec.md](spec.md) | **Fecha**: 2026-11-30

## R1. Dónde van las consultas agregadas

- **Decision**: Un repositorio de solo lectura propio, `MetricasAvanzadasRepository`
  (`@Repository`, en `persistence/metricas`), con SQL nativo de PostgreSQL ejecutado con
  `NamedParameterJdbcTemplate`. Cada métrica es una sola consulta con `GROUP BY`, `FILTER`,
  `DISTINCT ON` o `generate_series`, y devuelve filas ya agregadas como records.
- **Rationale**: La consigna pide "consultas agregadas en el repositorio (nada de traer todo
  y sumar en Java)". Las consultas cruzan cinco tablas (`transacciones`, `cotizacion`,
  `estrategia`, `tenencias`, `cuentas`, `usuarios`) y devuelven proyecciones, no entidades.
  Un repositorio propio evita tocar `TransaccionRepository`, `CotizacionRepository` y
  `CuentaRepository`, que son de A y de C (el PDF pide "C solo lee"), y no choca con nadie.
  Respeta las capas de `ArquitecturaTest`: solo lo usa un service, y su nombre termina en
  `Repository`.
- **Alternatives considered**: `@Query(nativeQuery = true)` con proyecciones en los
  repositorios de cada tabla (reparte la feature en archivos ajenos); JPQL (no tiene
  `generate_series`, `FILTER` ni `DISTINCT ON`, y el volumen con días en cero sería en Java);
  Criteria API (más código para lo mismo).

## R2. Canal y deduplicación de P2P

- **Decision**: Canal P2P = `oferta_id IS NOT NULL`; canal superusuario = `oferta_id IS NULL`.
  Para que una operación P2P cuente una vez, todas las consultas de operaciones filtran
  `(t.oferta_id IS NULL OR t.tipo = 'COMPRA')`.
- **Rationale**: Una operación contra el superusuario deja una fila (con el usuario como
  `usuario_id`). Una P2P deja dos, COMPRA y VENTA, con el mismo `oferta_id`, cantidad y
  total (019). Tomar la COMPRA da una fila por operación. Una oferta aceptada en partes deja
  un par por aceptación, que es una operación cada una.
- **Alternatives considered**: `count(DISTINCT oferta_id)` (cuenta ofertas, no aceptaciones)
  o dividir por dos (frágil si alguna vez cambia el registro).

## R3. Período, zona horaria y agrupación

- **Decision**: Un record `PeriodoMetricas(desde, hasta, agrupacion)` en `model/metricas`,
  con la validación: valores por defecto (hasta = hoy y desde = hasta − 29 días, así son 30
  días con los dos extremos), `desde ≤ hasta` y un máximo de 366 días. Si algo falla,
  `IllegalArgumentException`, que `GlobalExceptionHandler` ya responde con 400. "Hoy" sale
  del `Clock` en `ClockConfig.ZONA_NEGOCIO`. Las transacciones se filtran por instantes
  `[desde 00:00, hasta + 1 00:00)` en esa zona, y se agrupan con
  `date_trunc(:unidad, t.fecha AT TIME ZONE 'America/Argentina/Buenos_Aires')`.
  `agrupacion` llega como texto y se parsea sin distinguir mayúsculas (`dia` o `semana`).
  El período y los records de las filas viven en `model/metricas` porque los usan
  `persistence` (como parámetro y resultado de las consultas), `service` y `dto`, y
  `ArquitecturaTest` no deja que `persistence` dependa de `service`. Los instantes reciben
  la zona como parámetro, así el modelo no depende de `ClockConfig`.
- **Rationale**: Las fechas de negocio del proyecto están en Buenos Aires (constitución,
  punto 9, y `ClockConfig`). Comparar por instantes usa el índice de `fecha`. `date_trunc('week')`
  de PostgreSQL empieza la semana el lunes. Parsear el texto en el service da un mensaje 400
  claro, en vez del error genérico de conversión de enums.
- **Alternatives considered**: Bean Validation en el controller (la regla de 366 días y los
  valores por defecto necesitan el `Clock`, que está en el service); un enum en el parámetro
  (error poco claro y sensible a mayúsculas).

## R4. Volumen con períodos en cero

- **Decision**: `generate_series(date_trunc(:unidad, :desde), date_trunc(:unidad, :hasta), :paso)`
  como lista de períodos, `LEFT JOIN` a las operaciones agrupadas y `count(*) FILTER (WHERE ...)`
  y `coalesce(sum(total) FILTER (WHERE ...), 0)` por canal.
- **Rationale**: Una consulta devuelve todos los períodos, incluso los vacíos (escenario 3 de
  la US1), sin completar huecos en Java. Con la agrupación semanal, la primera semana empieza el
  lunes anterior o igual a `desde`, pero solo suma operaciones del período.

## R5. Variación de cotización

- **Decision**: En SQL, la estrategia activa (`estrategia.activa`, índice único), la fecha
  inicial (última cotización en o antes de `desde`; si no hay, la primera dentro del período)
  y la final (última en o antes de `hasta`). Se unen las dos cotizaciones de cada jugador y se
  calcula `round((fin − inicio) * 100 / inicio, 2)`. Subas: `variacion > 0 ORDER BY variacion
  DESC LIMIT 10`. Bajas: `variacion < 0 ORDER BY variacion ASC LIMIT 10`. Si `inicio = fin`,
  no hay filas.
- **Rationale**: La cotización es semanal (una por jugador, estrategia y fecha:
  `ux_cotizacion_jugador_estrategia_fecha`), así que alcanza con comparar dos fechas. Usar la
  estrategia activa es lo mismo que muestra el resto de la app.

## R6. Usuarios activos y ranking de portfolio

- **Decision**:
  - Activos: `count(DISTINCT t.usuario_id)` sobre las transacciones del período, unidas a
    `usuarios` con `rol = 'USUARIO'`, sin deduplicar P2P (cada lado tiene su fila, y los dos
    usuarios están activos). Registrados: `count(*)` de usuarios con `rol = 'USUARIO'`.
  - Ranking: el precio vigente por jugador con
    `DISTINCT ON (jugador_id) ... WHERE estrategia = activa AND fecha <= hoy ORDER BY jugador_id, fecha DESC`.
    Por usuario, `sum(round(cantidad * coalesce(precio, 1), 4))` de sus tenencias, más
    `cuentas.saldo`. Se ordena por total descendente y después por id, con `LIMIT 10`.
- **Rationale**: Es la misma regla que `PortfolioService` y `CotizacionVigenteService`: la
  estrategia activa, la última cotización en o antes de hoy, 1 crédito si no hay cotización y
  redondeo a 4 decimales por posición. Así el ranking coincide con lo que cada usuario ve en su
  portfolio. `saldo` y `cantidad` ya incluyen lo reservado por ofertas abiertas (019).
- **Alternatives considered**: llamar a `PortfolioService.portfolio()` para cada usuario (N
  consultas y suma en Java, justo lo que la consigna pide evitar).

## R7. Aciertos de señales con filtro

- **Decision**: Se agrega `SenalRepository.findByFechaBetween(desde, hasta)` y
  `SenalService.aciertos(LocalDate desde, LocalDate hasta)`. El `aciertos()` actual pasa a
  delegar en el nuevo con el rango completo de señales, sin cambiar su resultado. El
  `MetricasAvanzadasService` llama a `SenalService` y devuelve la tasa, la diferencia
  promedio y la suma de señales evaluadas de las semanas medidas.
- **Rationale**: La consigna pide reutilizar `MedidorAciertos`, una regla de dominio que
  recibe semanas con precios. El filtro por fecha va en la consulta. Que `service/metricas`
  dependa de `service/senales` no arma un ciclo: `service/senales` no depende de otras áreas
  de service.
- **Alternatives considered**: recalcular desde `MetricasAvanzadasService` con los
  repositorios de señales y cotizaciones (duplica la lógica de `SenalService.aciertos`).

## R8. Endpoint y seguridad

- **Decision**: `MetricasAvanzadasController` en `controller/metricas`, con
  `@RequestMapping("/api/metricas/avanzadas")` y `@PreAuthorize("hasRole('SUPERUSUARIO')")`,
  como `MetricasController`. Parámetros opcionales `desde`, `hasta` (ISO `yyyy-MM-dd`) y
  `agrupacion`. Respuesta `MetricasAvanzadasResponse` en `dto/metricas`, con anotaciones de
  OpenAPI.
- **Rationale**: `@PreAuthorize` responde 403 por `GlobalExceptionHandler`, y sin sesión
  responde 401 el entry point. No hace falta tocar `SecurityConfig` (el PDF le asignaba un
  bloque a C, pero alcanza con la anotación). Una fecha mal escrita da
  `MethodArgumentTypeMismatchException`, que ya responde 400. El aspecto de auditoría (015)
  lo audita solo.

## R9. Tests

- **Decision**:
  - Unit: `PeriodoMetricasTest` (valores por defecto, límites, 366 días, agrupación
    inválida) y `MetricasAvanzadasServiceTest` (arma la respuesta con el repositorio y
    `SenalService` mockeados, y pasa el período y la zona correctos).
  - Integración (`MetricasAvanzadasRepositoryIntegrationTest`, Testcontainers con base
    propia): se cargan con `JdbcTemplate` usuarios, jugadores, estrategia, cotizaciones,
    tenencias, cuentas, ofertas y transacciones con fechas controladas. Se verifica cada
    consulta, incluido un borde de zona horaria (23:30 en Buenos Aires = 02:30 UTC del día
    siguiente).
  - Integración `SenalAciertosFiltradosIntegrationTest`: el filtro por fechas y que el
    resultado sin filtro sea igual al de `aciertos()` (SC-004).
  - E2E (`MetricasAvanzadasE2ETest`): 401, 403, 200 con la forma del JSON, y 400 por un
    período inválido y por una agrupación desconocida.
- **Rationale**: Las consultas son el corazón de la feature y solo se pueden probar contra
  PostgreSQL. Cargar con `JdbcTemplate` deja elegir `fecha` y `oferta_id` sin pasar por los
  services del mercado.
