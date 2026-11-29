# Data Model: Mercado P2P (frontend)

## Oferta normalizada (`normalizarOferta`)

```js
{
  id, tipo,                // 'COMPRA' | 'VENTA'
  jugadorId, nombre, posicion, equipo,
  publicador, propia,      // propia: la publicó el usuario de la sesión
  cantidadTotal, cantidadPendiente,
  precioUnitario, importePendiente,   // números
  estado,                  // 'ABIERTA' | 'COMPLETADA' | 'CANCELADA'
  fechaCreacion, fechaCierre,
}
```

## Página (`normalizarPaginaOfertas`)

`{ ofertas: Oferta[], page, totalPages, totalElements }`.

## Consultas

- Abiertas: `{ page, jugadorId?, tipo }` → `jugadorId=&tipo=&page=&size=10`.
- Mías: `{ page, estado }` → `estado=&page=&size=10` (`estado` vacío = todas).

## Validaciones

- `validarOferta({ tipo, cantidad, precio, referencia, saldo, tenencia })` → primer error o `null`.
- `validarAceptacion({ oferta, cantidad })` → primer error o `null` (1 a la pendiente).
- `rangoPrecio(referencia)` → `{ minimo, maximo }` (50% y 150%, 4 decimales).

## Estado de la pantalla

```js
{
  pestana: 'comprar' | 'vender' | 'mias',   // arranca en 'comprar'
  publicando: boolean,                      // panel Publicar abierto (solo con jugador elegido)
  version: number,                          // sube después de cada operación: la pestaña abierta vuelve a pedir sus datos
}
```

`PESTANAS_MERCADO` (en `ofertas.js`): `comprar` → ofertas `VENTA`, `vender` → ofertas `COMPRA`, `mias` → ofertas propias.
