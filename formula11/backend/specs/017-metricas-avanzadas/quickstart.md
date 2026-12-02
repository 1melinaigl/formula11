# Quickstart: Métricas avanzadas

Guía para comprobar la feature de punta a punta. La forma de la respuesta está en
[contracts/metricas-avanzadas.md](contracts/metricas-avanzadas.md).

## Requisitos

- Docker corriendo (Testcontainers y un Postgres descartable).
- Backend con perfil `local` en `http://localhost:8080`, contra un Postgres descartable. El
  perfil `local` ya crea usuarios demo con compras (`DemoPortfolioInitializer`).

## 1. Tests

```powershell
mvn verify
```

Esperado: todo en verde, incluidos `PeriodoMetricasTest`, `MetricasAvanzadasServiceTest`,
`MetricasAvanzadasRepositoryIntegrationTest`, `SenalAciertosFiltradosIntegrationTest` y
`MetricasAvanzadasE2ETest`, sin cambios en los tests existentes.

## 2. Datos

1. Login como `demo1@formula11.com` y `demo2@formula11.com` (contraseña en `application-local.yml`).
2. Una compra contra el superusuario con demo1: `POST /api/ordenes/compra`.
3. Una operación P2P: demo1 publica una venta (`POST /api/ofertas`, `tipo: VENTA`) y demo2 la
   acepta (`POST /api/ofertas/{id}/aceptar`).

## 3. Tablero

```powershell
Invoke-RestMethod "http://localhost:8080/api/metricas/avanzadas" -Headers @{Authorization="Bearer $super"} | ConvertTo-Json -Depth 5
```

Esperado:

- en `volumen`, el día de hoy tiene `p2p.operaciones` en 1 (no 2) y las compras contra el
  superusuario en `superusuario`;
- el jugador de la operación P2P aparece en `jugadoresMasNegociados`;
- demo1 y demo2 cuentan como activos;
- `rankingPortfolios` coincide con el `valorTenencias + saldo` del portfolio de cada demo.

```powershell
Invoke-RestMethod "http://localhost:8080/api/metricas/avanzadas?agrupacion=semana" -Headers @{Authorization="Bearer $super"}
```

Esperado: filas por semana, cada una con su lunes en `inicio`.

## 4. Errores

- Con el token de demo1: 403.
- `?desde=2026-12-01&hasta=2026-11-01`: 400 con "La fecha desde no puede ser posterior a hasta".
- `?agrupacion=mes`: 400 con "La agrupación debe ser dia o semana".
