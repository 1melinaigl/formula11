# Research: Mercado P2P (frontend)

## R1. Pestañas sin "Todas"

**Decisión**: tres pestañas: Comprar (ofertas `VENTA` de otros), Vender (ofertas `COMPRA` de otros) y Mis ofertas. Abre en Comprar.
**Por qué**: cada pestaña responde una pregunta concreta ("¿qué puedo comprar?", "¿a quién le puedo vender?") y su botón de fila es siempre el mismo verbo. Una pestaña "Todas" mezclaría los dos tipos con botones distintos en la misma tabla. Para ver todos los jugadores, alcanza con no elegir jugador.
**Accesibilidad**: patrón ARIA de pestañas con activación automática: `tablist`, `tab` con `aria-selected` y `aria-controls`, `tabpanel` con `aria-labelledby`, flechas, Inicio y Fin, y `tabIndex` solo en la pestaña activa.

## R2. Publicar en un panel

**Decisión**: con jugador elegido, el botón "Publicar oferta" abre un panel arriba de las pestañas; al publicar se cierra y se selecciona Mis ofertas. Sin jugador, se explica cómo elegir uno desde el catálogo.
**Por qué**: el precio de referencia y la banda dependen del jugador, y el catálogo ya resuelve la búsqueda. El panel deja la pantalla limpia cuando solo se quiere mirar el mercado. El panel monta su propio `useMercado`, así el formulario nace con el precio de referencia ya cargado.

## R3. Solo la pestaña abierta pide datos

**Decisión**: se monta solo el contenido de la pestaña activa; al cambiar, la nueva pide su página. Después de una operación (o de un `409`/`422`) la página sube un contador `version` y la pestaña abierta vuelve a pedir su página, sin repetir el pedido inicial. Si el panel está abierto, también se vuelven a pedir saldo y tokens.
**Por qué**: menos pedidos y datos siempre frescos al entrar a una pestaña.

## R4. Marca P2P en el historial

**Decisión**: `TablaHistorial` muestra "(P2P)" si `contraparte` existe y no es `superusuario`; si no, mantiene "(precio inicial)" cuando `estrategia` es `null`.
**Por qué**: el contrato no agrega campos a `OperacionResponse`; los fixtures existentes usan `contraparte: 'superusuario'`.
