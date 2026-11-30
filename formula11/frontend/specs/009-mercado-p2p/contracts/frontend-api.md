# Contrato frontend-API: Mercado P2P

Fuente: `backend/specs/019-mercado-p2p/contracts/openapi-p2p.yaml`. Todas las llamadas van por
`solicitarProtegida` (Bearer y `X-Correlation-Id`).

| Uso en la pantalla | Llamada | Respuesta |
|---|---|---|
| Pestañas Comprar (`tipo=VENTA`) y Vender (`tipo=COMPRA`) | `GET /api/ofertas?jugadorId={id}&tipo=VENTA\|COMPRA&page={n}&size=10` | `OfertasPageResponse` |
| Pestaña Mis ofertas | `GET /api/ofertas/mias?estado={estado}&page={n}&size=10` | `OfertasPageResponse` |
| Publicar | `POST /api/ofertas` `{ jugadorId, tipo, cantidad, precioUnitario }` | `201 OfertaResponse` |
| Aceptar | `POST /api/ofertas/{id}/aceptar` `{ cantidad }` | `201 OperacionResponse` |
| Cancelar | `DELETE /api/ofertas/{id}` | `200 OfertaResponse` |
| Jugador elegido | `GET /api/jugadores/{id}` (existente) | jugador |
| Panel Publicar: precio de referencia, saldo y tokens | `GET /api/jugadores/{id}/mercado` y `GET /api/usuarios/{usuarioId}/portfolio` (existentes, por `useMercado`) | `MercadoJugadorResponse`, `PortfolioResponse` |

`OfertaResponse`: `{ id, tipo, jugador, publicador, cantidadTotal, cantidadPendiente, precioUnitario, importePendiente, estado, fechaCreacion, fechaCierre, propia }`.

Errores que la pantalla muestra con `AvisoError`: `400`, `403` (superusuario u oferta ajena),
`404`, `409` (oferta ya tomada o sin esa pendiente) y `422` (saldo o tokens disponibles, precio
fuera de banda, oferta propia). `401` limpia la sesión.

En `OperacionResponse`, `contraparte` es `superusuario` o el nombre del otro usuario (P2P).
