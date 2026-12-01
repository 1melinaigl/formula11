# Feature Specification: Métricas avanzadas

**Feature Branch**: `entrega3-metricas-avanzadas`

**Created**: 2026-11-30

**Status**: Draft

**Input**: Entrega 3, integrante B (Observabilidad): "`GET /api/metricas/avanzadas` (solo superusuario) con: volumen operado por día o por semana (cantidad de operaciones y monto total, separando superusuario y P2P); top 10 de jugadores más negociados y de los que más subieron o bajaron de cotización; usuarios activos y ranking de usuarios por valor de portfolio; porcentaje de aciertos de las señales, reutilizando `MedidorAciertos`. Filtros desde y hasta, consultas agregadas en el repositorio (nada de traer todo y sumar en Java) y tests de integración."

## Scope

El superusuario consulta en un solo pedido un tablero del mercado para un período: cuánto se operó y por qué canal, qué jugadores se movieron más, cuántos usuarios participaron, quiénes tienen los portfolios más valiosos y qué tan buenas fueron las señales. La feature solo lee datos que ya existen (transacciones, cotizaciones, tenencias, cuentas, señales). No cambia ninguna operación ni ningún endpoint existente.

Quedan fuera: un frontend para mostrar el tablero (lo puede sumar quien haga el front), las métricas de Prometheus (feature 016) y cualquier dato histórico de tenencias, que hoy no se guarda.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Volumen operado por período y por canal (Priority: P1)

Como superusuario, quiero ver cuántas operaciones se hicieron y por cuánto dinero en cada día o semana de un período, separando las operaciones contra el superusuario de las P2P entre usuarios, para saber cuánto se usa el mercado y si el P2P está creciendo.

**Why this priority**: Es la métrica central del tablero y la única que pide el corte por canal, que solo existe desde que está el P2P. Sola ya da un endpoint útil.

**Independent Test**: Con compras y ventas contra el superusuario y operaciones P2P en días distintos, pedir el volumen diario de esos días y comparar cantidad y monto de cada canal con lo que se operó.

**Acceptance Scenarios**:

1. **Given** dos compras contra el superusuario y una operación P2P el mismo día, **When** el superusuario pide el volumen diario de ese día, **Then** ve 2 operaciones del canal superusuario y 1 del canal P2P, cada una con la suma de sus montos.
2. **Given** una operación P2P, **When** se calcula el volumen, **Then** cuenta una sola vez, aunque deje registrada una compra para quien compra y una venta para quien vende.
3. **Given** un período con días sin operaciones, **When** se pide el volumen diario, **Then** esos días aparecen con cantidad y monto en cero.
4. **Given** la agrupación semanal, **When** se pide el volumen, **Then** cada fila es una semana que empieza el lunes y suma las operaciones de los siete días.
5. **Given** un pedido sin fechas, **When** se pide el tablero, **Then** el período son los últimos 30 días hasta hoy.

---

### User Story 2 - Jugadores más negociados y con más movimiento de cotización (Priority: P1)

Como superusuario, quiero ver los 10 jugadores más negociados del período y los 10 que más subieron y más bajaron de cotización, para detectar qué jugadores concentran la actividad y cuáles cambiaron más de valor.

**Why this priority**: Es la segunda métrica de la consigna y la que explica el volumen: dónde está la actividad.

**Independent Test**: Con operaciones sobre varios jugadores y cotizaciones en dos semanas del período, pedir el tablero y comprobar el orden del top de negociados (por tokens) y el de subas y bajas (por variación porcentual).

**Acceptance Scenarios**:

1. **Given** operaciones sobre varios jugadores en el período, **When** se pide el tablero, **Then** el top de negociados muestra hasta 10 jugadores ordenados por cantidad de tokens operados, con su cantidad de operaciones y el monto, contando cada operación P2P una sola vez.
2. **Given** cotizaciones de la estrategia activa al inicio y al final del período, **When** se pide el tablero, **Then** el top de subas muestra hasta 10 jugadores con la mayor variación porcentual positiva, con el precio inicial, el final y la variación.
3. **Given** lo mismo, **When** se pide el tablero, **Then** el top de bajas muestra hasta 10 jugadores con la variación más negativa.
4. **Given** un jugador sin cotización al inicio o al final del período, **When** se calcula la variación, **Then** no aparece en los tops de subas ni de bajas.

---

### User Story 3 - Usuarios activos y ranking por valor de portfolio (Priority: P2)

Como superusuario, quiero saber cuántos usuarios operaron en el período y ver el ranking de los 10 usuarios con el portfolio más valioso, para medir la participación y reconocer a los mejores inversores.

**Why this priority**: Completa el tablero con la mirada por usuario. No depende del corte por canal.

**Independent Test**: Con usuarios que operaron dentro y fuera del período y tenencias de distinto valor, pedir el tablero y comprobar la cantidad de activos y el orden del ranking.

**Acceptance Scenarios**:

1. **Given** usuarios que operaron en el período (contra el superusuario o P2P, comprando o vendiendo) y otros que no, **When** se pide el tablero, **Then** la cantidad de usuarios activos cuenta solo a los primeros, una vez cada uno, junto con el total de usuarios registrados.
2. **Given** usuarios con saldo y tenencias, **When** se pide el tablero, **Then** el ranking muestra hasta 10 usuarios ordenados por valor de portfolio (saldo más el valor de sus tenencias a la cotización vigente), con nombre, email, saldo, valor de las tenencias y total.
3. **Given** el superusuario, **When** se arma el ranking, **Then** no aparece: no es un inversor.

---

### User Story 4 - Porcentaje de aciertos de las señales (Priority: P3)

Como superusuario, quiero ver qué porcentaje de las señales del período acertó, con el mismo criterio que el panel de aciertos, para evaluar si las señales sirven.

**Why this priority**: Reutiliza una regla que ya existe. Suma al tablero, pero el panel de aciertos ya da esta información sin filtro de fechas.

**Independent Test**: Con señales en dos semanas distintas y cotizaciones de la semana siguiente, pedir el tablero con un período que incluye una sola de esas semanas y comprobar que el porcentaje sale solo de esa semana.

**Acceptance Scenarios**:

1. **Given** señales en el período con cotizaciones de la semana siguiente, **When** se pide el tablero, **Then** se ve el porcentaje de aciertos, la diferencia promedio contra el mercado y la cantidad de señales evaluadas, calculados como en el panel de aciertos.
2. **Given** señales fuera del período, **When** se pide el tablero, **Then** no cuentan.
3. **Given** un período sin señales evaluables, **When** se pide el tablero, **Then** el porcentaje es 0 y la cantidad de señales evaluadas es 0.

---

### Edge Cases

- Un usuario común o alguien sin sesión pide el tablero: 403 y 401, con el formato de error de la API.
- `desde` posterior a `hasta`: 400 con un mensaje claro.
- Solo una de las dos fechas: la otra toma el valor por defecto (`hasta` es hoy y `desde` es 30 días antes de `hasta`).
- Agrupación desconocida: 400.
- Un período de más de 366 días: 400. Evita respuestas enormes con la agrupación diaria.
- Período sin operaciones: volumen en cero, tops de negociados vacíos y 0 usuarios activos. El ranking de portfolios igual se muestra, porque es la foto actual.
- Las fechas de las operaciones se cuentan en la zona horaria del negocio (Buenos Aires). Una operación de las 23:30 del lunes es del lunes.
- No hay estrategia activa: los tops de subas y bajas quedan vacíos y el ranking valúa las tenencias a 1 crédito, como el portfolio.
- Una oferta P2P aceptada en partes deja una operación por cada aceptación, y cada una cuenta por separado.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: El sistema MUST ofrecer un tablero de métricas avanzadas que solo puede consultar el superusuario (401 sin sesión, 403 para otros usuarios).
- **FR-002**: El tablero MUST aceptar un período opcional (`desde`, `hasta`, inclusive) y una agrupación opcional (día o semana). Por defecto, los últimos 30 días hasta hoy, agrupados por día.
- **FR-003**: El tablero MUST mostrar, para cada día o semana del período (incluidos los que no tienen operaciones), la cantidad de operaciones y el monto total de cada canal: superusuario y P2P.
- **FR-004**: Una operación P2P MUST contarse una sola vez en el volumen, en los jugadores más negociados y en los montos.
- **FR-005**: El tablero MUST mostrar los 10 jugadores con más tokens operados en el período, con la cantidad de operaciones y el monto.
- **FR-006**: El tablero MUST mostrar los 10 jugadores con mayor suba y los 10 con mayor baja porcentual de cotización en la estrategia activa entre el inicio y el final del período, con precio inicial, precio final y variación.
- **FR-007**: El tablero MUST mostrar la cantidad de usuarios que operaron en el período y el total de usuarios registrados, sin contar al superusuario.
- **FR-008**: El tablero MUST mostrar el ranking de los 10 usuarios con mayor valor de portfolio actual, sin el superusuario, calculado como en la pantalla de portfolio.
- **FR-009**: El tablero MUST mostrar el porcentaje de aciertos de las señales del período, la diferencia promedio contra el mercado y la cantidad de señales evaluadas, con la misma regla que el panel de aciertos.
- **FR-010**: Los agregados (volumen, negociados, variaciones, activos y ranking) MUST calcularse en la base de datos, sin traer todas las filas para sumarlas en la aplicación.
- **FR-011**: Pedidos con un período inválido (desde posterior a hasta, o más de 366 días) o una agrupación desconocida MUST responder 400.

### Key Entities

- **Período del tablero**: desde, hasta y agrupación. No se guarda.
- **Volumen por período**: inicio del día o la semana; cantidad y monto del canal superusuario; cantidad y monto del canal P2P.
- **Jugador negociado**: jugador, tokens operados, cantidad de operaciones y monto.
- **Variación de cotización**: jugador, precio al inicio, precio al final y variación porcentual.
- **Ranking de portfolio**: usuario (nombre y email), saldo, valor de las tenencias y total.
- **Aciertos de señales**: porcentaje de aciertos, diferencia promedio contra el mercado y señales evaluadas.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Con un conjunto de operaciones conocido, el volumen por canal coincide exactamente con lo operado: cada operación P2P cuenta una vez y cada operación contra el superusuario cuenta una vez.
- **SC-002**: El superusuario obtiene todo el tablero de un período de 30 días con un solo pedido, sin que la cantidad de consultas a la base crezca con la cantidad de transacciones.
- **SC-003**: El 100 % de los pedidos sin superusuario se rechazan (401 o 403), verificado por test.
- **SC-004**: El porcentaje de aciertos del tablero, pedido sin filtro de fechas efectivo (un período que cubre todas las señales), coincide con el del panel de aciertos existente.
- **SC-005**: Ningún test existente cambia su resultado.

## Assumptions

- **Canal**: una transacción con oferta P2P asociada es del canal P2P; el resto son del canal superusuario (compras y ventas contra el superusuario). Para no contar dos veces, de cada operación P2P se toma solo la compra.
- **Monto**: el total de la transacción (precio unitario por cantidad), en créditos.
- **Semana**: de lunes a domingo, identificada por su lunes.
- **Variación de cotización**: precio inicial es la última cotización de la estrategia activa en o antes de `desde` (o la primera del período si no hay ninguna anterior); precio final es la última en o antes de `hasta`. Si las dos fechas coinciden, no hay variación para mostrar.
- **Ranking de portfolio**: es la foto actual y no depende del período, porque las tenencias pasadas no se guardan. Incluye saldo reservado y tokens reservados por ofertas abiertas, porque siguen siendo del usuario.
- **Usuarios activos**: usuarios con al menos una operación en el período, de cualquier canal y en cualquiera de los dos lados de una operación P2P.
- **Aciertos**: se filtran las señales por su fecha dentro del período y se reutiliza `MedidorAciertos`, que es una regla de dominio que ya trabaja sobre semanas.
- La ruta queda bajo `/api/metricas`, junto a la carga de métricas, y se restringe al superusuario igual que esos endpoints, sin tocar `SecurityConfig`.
- Datos chicos (decenas de usuarios y jugadores, cientos de transacciones): no hace falta cache. Si el docente pide otra métrica, se reemplaza una de estas (la consigna lo permite).
