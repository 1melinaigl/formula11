# Data Model: Mercado P2P

## Tablas

### `ofertas` (nueva, V40)

| Columna | Tipo | Reglas |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `usuario_id` | `BIGINT` | FK `usuarios`, publicador |
| `jugador_id` | `BIGINT` | FK `jugadores` |
| `tipo` | `VARCHAR(10)` | `COMPRA` o `VENTA` |
| `cantidad_total` | `INTEGER` | entre 1 y 100 |
| `cantidad_pendiente` | `INTEGER` | entre 0 y `cantidad_total` |
| `precio_unitario` | `NUMERIC(19,4)` | `> 0` |
| `estado` | `VARCHAR(12)` | `ABIERTA`, `COMPLETADA` o `CANCELADA` |
| `fecha_creacion` | `TIMESTAMPTZ` | del `Clock` |
| `fecha_cierre` | `TIMESTAMPTZ` | null mientras está abierta |

Restricciones de consistencia: `ABIERTA` ⇒ `cantidad_pendiente > 0` y `fecha_cierre IS NULL`;
`COMPLETADA` ⇒ `cantidad_pendiente = 0`; cerrada ⇒ `fecha_cierre IS NOT NULL`.

Índices:
- `ix_ofertas_abiertas (jugador_id, tipo, precio_unitario, id) WHERE estado = 'ABIERTA'` para el listado del mercado.
- `ix_ofertas_usuario (usuario_id, fecha_creacion DESC)` para "mis ofertas".

### Cambios en tablas de la 007 (V41)

| Tabla | Columna nueva | Reglas |
|---|---|---|
| `cuentas` | `saldo_reservado NUMERIC(19,4) NOT NULL DEFAULT 0` | `0 <= saldo_reservado <= saldo` |
| `tenencias` | `cantidad_reservada INTEGER NOT NULL DEFAULT 0` | `0 <= cantidad_reservada <= cantidad` |
| `transacciones` | `oferta_id BIGINT NULL` | FK `ofertas`; null en las operaciones con el superusuario |

Los `DEFAULT 0` dejan los datos existentes sin reservas. Índice `ix_transacciones_oferta (oferta_id)`.

## Modelo (`com.formula11.model.mercado`)

### `Oferta` (nueva)

```text
Oferta
  Tipo { COMPRA, VENTA }
  Estado { ABIERTA, COMPLETADA, CANCELADA }
  MARGEN_PRECIO = 0.50
  usuario, jugador, tipo, cantidadTotal, cantidadPendiente, precioUnitario, estado, fechaCreacion, fechaCierre

  new Oferta(usuario, jugador, tipo, cantidad, precio, fecha)    // ABIERTA, pendiente = cantidad
  static precioEnBanda(precio, referencia): boolean             // 50% <= precio/referencia <= 150%
  aceptar(cantidad, fecha)      // ABIERTA y 1 <= cantidad <= pendiente; pendiente -= cantidad; con 0 → COMPLETADA
  cancelar(fecha)               // ABIERTA → CANCELADA
  importe(cantidad)             // precio × cantidad, 4 decimales HALF_UP
  importePendiente()            // importe(cantidadPendiente)
  esDe(usuarioId), estaAbierta()
```

Excepciones del modelo: `DatoInvalidoException` (datos inválidos), `CantidadInsuficienteException` (aceptar más que la pendiente) y
`OfertaCerradaException` (nueva, aceptar o cancelar una oferta que no está abierta).

### `Cuenta` (cambia)

```text
saldoReservado
getSaldoDisponible() = saldo − saldoReservado
reservar(importe)          // importe <= disponible, si no CantidadInsuficienteException
liberar(importe)           // importe <= saldoReservado
debitarReservado(importe)  // saldo −= importe; saldoReservado −= importe
debitar(importe)           // ahora valida contra el disponible
```

### `Tenencia` (cambia)

```text
cantidadReservada
getDisponible() = cantidad − cantidadReservada
reservar(cantidad)            // cantidad <= disponible
liberar(cantidad)             // cantidad <= reservada
entregarReservados(cantidad)  // cantidad −= n; reservada −= n
vender(cantidad)              // ahora valida contra el disponible
```

### `Transaccion` (cambia)

Suma `ofertaId` (`Long`, columna `oferta_id`, nullable) y un constructor que lo recibe. Se
guarda el id y no la relación para que el historial no tenga que cargar la oferta.

## Transiciones de una oferta

```text
            aceptar(parcial)
           ┌──────────────┐
           ▼              │
 publicar → ABIERTA ──────┘
              │  aceptar(resto)      cancelar
              ├────────────────→ COMPLETADA
              └────────────────────────────→ CANCELADA
```

## Efecto de cada operación

| Operación | Publicador | Quien acepta | Oferta |
|---|---|---|---|
| Publicar compra (n, p) | `saldoReservado += n·p` | — | `ABIERTA`, pendiente n |
| Publicar venta (n, p) | `cantidadReservada += n` | — | `ABIERTA`, pendiente n |
| Aceptar compra (k) | `saldo −= k·p`, `saldoReservado −= k·p`, tenencia `+= k` (promedio ponderado) | tenencia `−= k`, `saldo += k·p` | pendiente `−= k` |
| Aceptar venta (k) | tenencia `−= k`, `cantidadReservada −= k`, `saldo += k·p` | `saldo −= k·p`, tenencia `+= k` (promedio ponderado) | pendiente `−= k` |
| Cancelar compra | `saldoReservado −= pendiente·p` | — | `CANCELADA` |
| Cancelar venta | `cantidadReservada −= pendiente` | — | `CANCELADA` |

Como `p` tiene 4 decimales y las cantidades son enteras, la suma de lo debitado en cada
aceptación más lo liberado al cancelar es exactamente lo reservado al publicar.

## Snapshot de auditoría P2P

```json
{"saldoUsuario":95.0000,"saldoReservadoUsuario":0.0000,"tokensUsuario":5,"tokensReservadosUsuario":0,"ofertaId":12,"pendienteOferta":0}
```

Uno por transacción, desde el punto de vista del usuario de esa transacción (research R3).

## Resultados del service (`com.formula11.service.mercado`)

- `ResultadoOperacion` (existente): la transacción de quien acepta y su saldo posterior.
- `PaginaOfertas` (nuevo): `List<Oferta> contenido`, `page`, `size`, `totalElements`, `totalPages`.
