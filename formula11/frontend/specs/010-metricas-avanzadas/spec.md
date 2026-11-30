# Feature Specification: Pantalla de métricas avanzadas

**Feature Branch**: `entrega3-metricas-front` (sale de `entrega3-metricas-avanzadas`, que trae el endpoint del backend 017)
**Created**: 2026-11-30
**Status**: Draft
**Input**: Entrega 3, integrante B. El backend `017-metricas-avanzadas` expone `GET /api/metricas/avanzadas` (solo superusuario) con el tablero del mercado de un período. El front lo muestra en una pantalla para el superusuario, con filtros de fechas y agrupación, un gráfico del volumen por canal y tablas con los tops, el ranking y los aciertos de las señales, para poder mostrarlo en la demo.

## Clarifications

- Q: ¿Qué contrato gobierna la pantalla? → A: `backend/specs/017-metricas-avanzadas/contracts/metricas-avanzadas.md`, que sigue las convenciones del contrato 005 (fechas ISO, montos con 4 decimales, `Error` con `mensaje` y `correlationId`).
- Q: ¿Quién ve la pantalla? → A: Solo el superusuario. Para el resto, el ítem no aparece en el menú y la ruta muestra un aviso.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Ver el tablero del último mes (Priority: P1)

Como superusuario, quiero entrar desde el menú a una pantalla de métricas y ver de un vistazo cuánto se operó en el último mes, separando las operaciones contra el superusuario de las P2P, para saber cómo se está usando el mercado.

**Why this priority**: Es la razón de la pantalla: mostrar el tablero sin usar Swagger. Sola ya sirve para la demo.

**Independent Test**: Con la sesión del superusuario y una respuesta simulada del endpoint, la pantalla muestra el período, los totales por canal, el gráfico de volumen y los usuarios activos.

**Acceptance Scenarios**:

1. **Given** una sesión de superusuario, **When** abre el menú principal, **Then** ve el ítem "Métricas avanzadas" y al elegirlo llega a la pantalla de métricas.
2. **Given** la pantalla recién abierta, **When** se carga, **Then** se piden las métricas sin filtros y se muestra el período que devolvió el backend (por defecto, los últimos 30 días por día).
3. **Given** la respuesta, **Then** se ven los totales del período de cada canal (cantidad de operaciones y monto, superusuario y P2P) y la cantidad de usuarios activos sobre los registrados.
4. **Given** la respuesta, **Then** un gráfico muestra cada día o semana del período con la cantidad de operaciones de cada canal, en dos series distinguibles con su leyenda.
5. **Given** un período sin operaciones, **Then** los totales están en cero y en lugar del gráfico se ve "Sin operaciones en el período".

---

### User Story 2 - Elegir el período y la agrupación (Priority: P1)

Como superusuario, quiero elegir las fechas desde y hasta y si agrupar por día o por semana, para mirar el período que me interesa con el detalle adecuado.

**Why this priority**: Sin filtros, el tablero solo muestra el último mes y no se pueden ver las operaciones de la demo, que están en otras fechas.

**Independent Test**: Cambiar las fechas y la agrupación y aplicar: la pantalla vuelve a pedir las métricas con esos parámetros y muestra el período nuevo; un período inválido muestra el mensaje del backend con su `correlationId`.

**Acceptance Scenarios**:

1. **Given** la pantalla con datos, **When** el superusuario completa "Desde" y "Hasta", elige "Semana" y pulsa "Aplicar", **Then** se piden las métricas con esos tres valores y el gráfico muestra una barra por semana.
2. **Given** los filtros, **When** se cargan los datos, **Then** los campos muestran las fechas y la agrupación del período devuelto.
3. **Given** "Desde" posterior a "Hasta", **When** se aplica, **Then** se ve el mensaje del backend ("La fecha desde no puede ser posterior a hasta") con su `correlationId`, y los datos anteriores no se pierden.
4. **Given** un pedido en curso, **When** se espera la respuesta, **Then** se ve un estado de carga y el botón "Aplicar" queda deshabilitado.

---

### User Story 3 - Ver los tops, el ranking y los aciertos (Priority: P2)

Como superusuario, quiero ver en tablas los jugadores más negociados, las mayores subas y bajas de cotización, el ranking de portfolios y el porcentaje de aciertos de las señales, para entender qué se movió y quién va ganando.

**Why this priority**: Completa el tablero. La historia 1 ya da el panorama general.

**Independent Test**: Con una respuesta simulada con datos en cada bloque, se ven las cinco secciones con sus columnas. Con bloques vacíos, cada sección muestra su estado vacío.

**Acceptance Scenarios**:

1. **Given** jugadores negociados, **Then** una tabla muestra hasta 10 con jugador, equipo, tokens, operaciones y monto; el nombre lleva al detalle del jugador.
2. **Given** subas y bajas, **Then** dos tablas muestran jugador, precio inicial, precio final y variación porcentual, con la variación en el color de suba o baja.
3. **Given** el ranking de portfolios, **Then** una tabla muestra posición, nombre, email, saldo, valor de las tenencias y total.
4. **Given** los aciertos de las señales, **Then** se ve la tasa de acierto, la diferencia promedio contra el mercado y la cantidad de señales evaluadas.
5. **Given** un bloque vacío (por ejemplo, sin subas en el período), **Then** esa sección muestra un estado vacío con un texto que explica por qué, sin afectar a las demás.

---

### User Story 4 - Acceso solo para el superusuario (Priority: P2)

Como responsable del sistema, quiero que la pantalla solo la use el superusuario, para que los usuarios no vean datos de otros usuarios.

**Why this priority**: El backend ya protege el endpoint. Esta historia evita mostrar un menú o una pantalla que no van a funcionar.

**Independent Test**: Con sesión de usuario común, el menú no muestra el ítem y la ruta muestra un aviso. Sin sesión, la ruta muestra el acceso denegado. Un `401` limpia la sesión.

**Acceptance Scenarios**:

1. **Given** una sesión de usuario común o ninguna sesión, **When** abre el menú, **Then** no ve "Métricas avanzadas".
2. **Given** una sesión de usuario común, **When** entra a la ruta de métricas escribiendo la dirección, **Then** ve "Solo el superusuario puede ver las métricas avanzadas" y un botón para volver al menú, sin pedir nada al backend.
3. **Given** que no hay sesión, **When** entra a la ruta, **Then** ve la pantalla de acceso denegado con el botón "Ingresar".
4. **Given** que el backend responde `401` (token vencido), **Then** la sesión se limpia y se ve el acceso denegado.
5. **Given** que el backend responde `403`, **Then** se ve su mensaje con el `correlationId`.

---

### Edge Cases

- Error de red o `5xx`: se ve el error con su `correlationId` (si lo hay) y un botón "Reintentar".
- `Escape` vuelve al menú, como en las demás pantallas.
- En pantallas de menos de 760px, las tablas se desplazan horizontalmente y las columnas secundarias (equipo, email) se ocultan, como en el ranking.
- Un período de un solo día muestra una sola barra.
- Montos y precios con el formato de precio de la app; variaciones y tasas con el formato de porcentaje con signo.
- El gráfico tiene una tabla equivalente oculta para lectores de pantalla (o un resumen accesible), porque el gráfico solo no es accesible.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: La pantalla MUST consumir solo `GET /api/metricas/avanzadas` del contrato del backend 017, a través del cliente de API y un hook.
- **FR-002**: El menú principal MUST mostrar "Métricas avanzadas" solo a una sesión de superusuario.
- **FR-003**: La pantalla MUST pedir las métricas al abrirse, sin filtros, y mostrar el período devuelto.
- **FR-004**: La pantalla MUST permitir elegir desde, hasta y la agrupación (día o semana) y volver a pedir las métricas al aplicar.
- **FR-005**: La pantalla MUST mostrar los totales del período por canal y los usuarios activos sobre los registrados.
- **FR-006**: La pantalla MUST mostrar un gráfico con la cantidad de operaciones por día o semana de cada canal.
- **FR-007**: La pantalla MUST mostrar las tablas de jugadores más negociados, mayores subas, mayores bajas y ranking de portfolios, y el resumen de aciertos de las señales, cada una con su estado vacío.
- **FR-008**: Los errores MUST mostrarse en español con su `correlationId`; un `401` MUST limpiar la sesión.
- **FR-009**: Un usuario que no es superusuario MUST NOT ver el ítem del menú, y la ruta MUST mostrarle un aviso sin consultar al backend.
- **FR-010**: La pantalla MUST respetar el estilo del mockup (paneles, tipografías, colores de suba y baja, corte en 760px) y ser navegable por teclado.

### Key Entities

- **Tablero de métricas**: la respuesta del backend 017 (`periodo`, `volumen`, `jugadoresMasNegociados`, `mayoresSubas`, `mayoresBajas`, `usuarios`, `rankingPortfolios`, `aciertosSenales`). El front no calcula nada, salvo los totales del período, que suma de las filas de `volumen` que ya recibió.
- **Filtros**: desde, hasta y agrupación elegidos en la pantalla. Viven en el estado de la página.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: El superusuario llega al tablero desde el menú en dos pasos (abrir el menú y elegir el ítem) y ve los datos sin escribir ninguna dirección.
- **SC-002**: Cambiar el período o la agrupación muestra los datos nuevos con un solo "Aplicar".
- **SC-003**: El 100 % de los bloques del tablero tiene un estado vacío probado.
- **SC-004**: Un usuario común nunca dispara un pedido al endpoint desde la pantalla, verificado por test.
- **SC-005**: `npm run build`, lint y la suite de tests pasan, sin modificar tests existentes.

## Assumptions

- El contrato es el Markdown del backend 017, porque esa feature no tiene OpenAPI propio. Es una excepción documentada al principio II de la constitución, como la del P2P (009).
- Se reutiliza recharts, que ya es dependencia del proyecto, y la página se carga en diferido como las otras pantallas con gráficos.
- Los totales del período se suman en el front a partir de las filas de `volumen`: son pocas (366 como máximo) y ya vienen agregadas. El front no recalcula ninguna otra métrica.
- El ítem del menú va en `MenuPrincipal.jsx`, que también tocó A con el P2P: se avisa en el grupo antes de mergear.
- La ruta es `/metricas`.
- Los textos de los estados vacíos explican la causa (por ejemplo, "Los tops de cotización necesitan dos cotizaciones semanales dentro del período").
