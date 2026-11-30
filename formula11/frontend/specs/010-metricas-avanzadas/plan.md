# Implementation Plan: Pantalla de métricas avanzadas

**Branch**: `entrega3-metricas-front` | **Date**: 2026-11-30 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/010-metricas-avanzadas/spec.md`

## Summary

Pantalla `/metricas` solo para el superusuario. Consume `GET /api/metricas/avanzadas` del backend
017 con un hook nuevo (`useMetricasAvanzadas`). Muestra:

- filtros Desde, Hasta y Día/Semana;
- tiles con los totales por canal y los usuarios activos;
- un gráfico de barras apiladas de operaciones por canal;
- las tablas de negociados, subas, bajas y ranking de portfolios, y el resumen de aciertos.

El menú suma el ítem "Métricas avanzadas" solo para el superusuario.

## Technical Context

- **Language/Version**: JavaScript, React 19, Vite 8.
- **Primary Dependencies**: react-router-dom 7, recharts 3 (ya instalados). Sin dependencias nuevas.
- **Storage**: ninguno; los filtros viven en el estado de la página.
- **Testing**: Vitest, React Testing Library, user-event y MSW.
- **Target Platform**: navegador; corte responsive en 760px.
- **Constraints**: no modificar tests existentes; sin `fetch` en componentes; JWT nunca en pantalla.
- **Scale/Scope**: 1 página, 1 hook, 6 componentes, 1 módulo de funciones puras y 1 ítem de menú.
- **Contrato**: `backend/specs/017-metricas-avanzadas/contracts/metricas-avanzadas.md` (R1).

## Constitution Check

| Principio | Cumplimiento |
|---|---|
| I. Fidelidad visual | Se reutilizan los paneles, `quote-summary`, `ranking-table`, `filter-chip`, los colores de suba y baja y el estilo de gráficos del portfolio. Única adición: la grilla de la página y la barra de filtros, con las mismas variables. |
| II. Contratos | PASS con excepción documentada: el contrato es el Markdown del backend 017 (sin OpenAPI), como el 019 en la feature 009. |
| III. Capas | Página → `useMetricasAvanzadas` → `solicitarProtegida`. Los componentes solo reciben datos. |
| IV. Validación, seguridad y trazabilidad | Validación de fechas en el backend (400 con mensaje); errores con `correlationId`; `401` limpia la sesión; el token no se muestra. |
| V. Calidad | Tests con MSW de felices y bordes (400, 401, 403, 5xx, vacíos); navegación por teclado (Esc, Tab, Enter en el form); labels asociados. |

**Resultado**: pasa con la excepción del principio II, igual que la feature 009.

## Project Structure

### Documentation (this feature)

```text
specs/010-metricas-avanzadas/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/consumo-metricas-avanzadas.md
├── checklists/requirements.md
└── tasks.md              (lo crea /speckit-tasks)
```

### Source Code

```text
formula11/frontend/
├── src/api/endpoints.js                                 (modificado: metricasAvanzadas)
├── src/hooks/useMetricasAvanzadas.js                    (nuevo)
├── src/components/metricas/
│   ├── metricas.js                                      (nuevo, funciones puras)
│   ├── FiltrosMetricas.jsx                              (nuevo)
│   ├── ResumenMetricas.jsx                              (nuevo)
│   ├── GraficoVolumen.jsx                               (nuevo, recharts + tabla accesible)
│   ├── TablaNegociados.jsx                              (nuevo)
│   ├── TablaVariaciones.jsx                             (nuevo)
│   ├── TablaRanking.jsx                                 (nuevo)
│   └── ResumenAciertos.jsx                              (nuevo)
├── src/pages/MetricasAvanzadasPage.jsx                  (nuevo, carga diferida)
├── src/router/AppRouter.jsx                             (modificado: ruta /metricas)
├── src/components/navegacion/MenuPrincipal.jsx          (modificado: ítem del superusuario)
├── src/index.css                                        (modificado: grilla y filtros de métricas)
└── tests/
    ├── components/metricas.test.js                      (nuevo)
    └── pages/metricasAvanzadas.test.jsx                 (nuevo)
```

## Architecture and Design

```text
MenuPrincipal (rol SUPERUSUARIO) → /metricas → MetricasAvanzadasPage
  sin sesión          → AccesoDenegadoPage
  rol USUARIO         → empty-state "Solo el superusuario..." (no consulta)
  SUPERUSUARIO        → useMetricasAvanzadas({ habilitado: true })
                          GET /api/metricas/avanzadas[?desde&hasta&agrupacion]
                          ← normalizarMetricas(data)
     FiltrosMetricas (form: Desde, Hasta, Día|Semana, Aplicar) → aplicar(filtros)
     ResumenMetricas (totalesPorCanal + usuarios)
     GraficoVolumen (filasGrafico, barras apiladas + tabla oculta)
     grilla: TablaNegociados · TablaVariaciones(subas) · TablaVariaciones(bajas) · TablaRanking · ResumenAciertos
```

Decisiones en [research.md](research.md); forma de los datos en [data-model.md](data-model.md).

## Riesgos

| Riesgo | Mitigación |
|---|---|
| `MenuPrincipal.jsx` también lo toca A | Cambio de una línea en la lista de ítems; avisar en el grupo antes de mergear. |
| La 017 todavía no está en `dev` | La rama sale de `entrega3-metricas-avanzadas`; el PR va después del de la 017. |
| recharts en jsdom no dibuja barras | Los tests verifican la tabla accesible del gráfico, no el SVG. |

## Release notes (para el PR)

- Pantalla de métricas avanzadas (`/metricas`, solo superusuario): filtros por período y
  agrupación, totales por canal, gráfico de operaciones superusuario contra P2P, tops de jugadores,
  ranking de portfolios y aciertos de las señales. Para probarlo: entrar como superusuario y elegir
  "Métricas avanzadas" en el menú.

## Complexity Tracking

| Violación | Por qué | Alternativa descartada |
|---|---|---|
| Contrato fuera del 005 (principio II) | La feature es de la entrega 3 y su contrato lo define el backend 017 | Agregar la ruta al contrato 005, que es de la Entrega 2 |
