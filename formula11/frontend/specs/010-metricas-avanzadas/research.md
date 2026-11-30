# Research: Pantalla de métricas avanzadas

**Feature**: [spec.md](spec.md) | **Fecha**: 2026-11-30

## R1. Contrato

- **Decision**: La fuente es `backend/specs/017-metricas-avanzadas/contracts/metricas-avanzadas.md`.
  La ruta va en `endpoints.metricasAvanzadas({ desde, hasta, agrupacion })`, que arma la query
  solo con los parámetros presentes.
- **Rationale**: La 017 no tiene OpenAPI propio. Sigue las convenciones del 005 (fechas ISO,
  `ErrorResponse` con `mensaje` y `correlationId`), igual que el 019 que usó el P2P (009).
- **Alternatives considered**: esperar un OpenAPI de la 017 (no está previsto en la entrega).

## R2. Estado y carga

- **Decision**: Un hook `useMetricasAvanzadas({ habilitado })` pide al montar sin parámetros y
  expone `metricas`, `cargando`, `error`, `filtros` y `aplicar(filtros)`, siguiendo el patrón de
  `useAciertos` y `usePortfolio`: `solicitarProtegida`, una bandera `activo` para descartar
  respuestas viejas y `habilitado: false` para no consultar si la sesión no es de superusuario.
  Si `aplicar` falla, el hook conserva las métricas anteriores y guarda el error.
- **Rationale**: Mantiene las capas de la constitución (página → hook → cliente) y cumple
  SC-004 (un usuario común no dispara pedidos).

## R3. Normalización y cálculos del front

- **Decision**: `components/metricas/metricas.js` con funciones puras:
  - `normalizarMetricas(data)`: convierte montos y precios a número y completa listas vacías;
  - `totalesPorCanal(volumen)`: suma cantidad y monto de cada canal;
  - `filasGrafico(volumen)`: arma las filas `{ etiqueta, superusuario, p2p }` para el gráfico.
- **Rationale**: Son puras y se prueban sin render (como `senales.js` y `portfolio.js`). Sumar
  hasta 366 filas ya agregadas no contradice la regla del backend de agregar en la base.

## R4. Gráfico

- **Decision**: `BarChart` de recharts con dos `Bar` apiladas (`stackId`), una por canal, con
  `Legend`, `Tooltip` y el estilo compartido de `estiloGraficos.js`. El eje X usa
  `formatearFecha(..., { corta: true })`. Va dentro de una `figure` con `figcaption`
  (`player-card portfolio-chart`), y lo acompaña una tabla `visually-hidden` con los mismos datos.
  Si no hay operaciones en el período, se muestra un `EstadoVacio`.
- **Rationale**: Las barras apiladas muestran a la vez el total y la parte de cada canal. recharts
  ya está y la página se carga en diferido como el portfolio. La tabla oculta resuelve la
  accesibilidad del gráfico.
- **Alternatives considered**: dos líneas (pierden el total) o dos gráficos (ocupan el doble).

## R5. Filtros

- **Decision**: Un `form` con dos `input type="date"` con label ("Desde", "Hasta"), un grupo de
  `filter-chip` con `aria-pressed` para Día y Semana (como el ranking y las señales), y un botón
  "Aplicar" de tipo submit. Al recibir datos, los campos toman las fechas y la agrupación del
  `periodo` devuelto. No se valida en el front: el backend responde 400 con el mensaje y se
  muestra con `AvisoError`.
- **Rationale**: El backend es la autoridad (constitución IV) y sus mensajes ya están en español.
  `input type="date"` da el teclado y el formato ISO sin librerías.

## R6. Acceso y menú

- **Decision**: En `MenuPrincipal.jsx`, un ítem `{ label: 'Métricas avanzadas', subtitle: 'Tablero del mercado', action: 'metricas' }`
  visible solo con `usuario?.rol === 'SUPERUSUARIO'`, que navega a `/metricas`. En la página:
  - sin sesión: `AccesoDenegadoPage`;
  - con usuario común: un `empty-state` "Solo el superusuario puede ver las métricas avanzadas"
    y un botón "Menú", sin consultar (como el aviso del P2P y del portfolio para el superusuario);
  - un `401` lo maneja `solicitarProtegida`, que limpia la sesión y lleva al acceso denegado.
- **Rationale**: Es el mismo patrón por rol que ya usan el menú y las páginas.

## R7. Tablas

- **Decision**: Componentes en `components/metricas/`:
  - `TablaNegociados`;
  - `TablaVariaciones` (sirve para subas y bajas, con `quote-change up/down`);
  - `TablaRanking`;
  - `ResumenAciertos`;
  - `ResumenMetricas` (los tiles de totales y usuarios).

  Usan las clases `ranking-table`, `ranking-number`, `quote-summary` y `quote-tile`, más
  columnas con una clase para ocultarlas por debajo de 760px. Los nombres de jugador son `Link`
  a `/jugadores/:id`. Cada tabla tiene un `caption` (oculto) y un `EstadoVacio` propio.
- **Rationale**: Se reutiliza el sistema visual existente (principio I) sin estilos nuevos salvo
  la grilla de la página.

## R8. Tests

- **Decision**:
  - `tests/components/metricas.test.js`: funciones puras.
  - `tests/pages/metricasAvanzadas.test.jsx`: con `App`, `SesionProvider` y MSW, cubre
    - el menú para superusuario, usuario y sin sesión;
    - la carga inicial con totales, el gráfico (por la tabla accesible) y las tablas;
    - los filtros con Semana y Aplicar, revisando la query del pedido;
    - el 400 con su `correlationId` y los datos anteriores todavía visibles;
    - el 401, el aviso de usuario común sin pedido, los bloques vacíos y el reintento tras un 5xx.
- **Rationale**: Es la convención de los tests del front (por ejemplo, `senales.test.jsx`). No se
  modifica ningún test existente; se verificó que ninguno cuenta los ítems del menú.
