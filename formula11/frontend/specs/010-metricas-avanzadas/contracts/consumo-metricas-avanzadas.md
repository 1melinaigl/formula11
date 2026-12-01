# Contrato consumido: GET /api/metricas/avanzadas

Fuente autorizada: `backend/specs/017-metricas-avanzadas/contracts/metricas-avanzadas.md`.
Este archivo resume lo que usa la pantalla; ante una diferencia, manda el del backend.

| Uso en la pantalla | Pedido |
|---|---|
| Carga inicial | `GET /api/metricas/avanzadas` |
| Aplicar filtros | `GET /api/metricas/avanzadas?desde=2026-08-01&hasta=2026-11-30&agrupacion=semana` |

Respuestas que maneja:

| Código | Qué muestra |
|---|---|
| 200 | El tablero (forma en [data-model.md](../data-model.md)) |
| 400 | `AvisoError` con `mensaje` y `correlationId`; los datos anteriores siguen visibles |
| 401 | Limpia la sesión → acceso denegado |
| 403 | `AvisoError` con `mensaje` y `correlationId` |
| 5xx o red | `AvisoError` y botón "Reintentar" |

El front nunca pide el endpoint con una sesión que no es de superusuario.
