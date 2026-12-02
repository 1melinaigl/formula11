# Research: Mercado P2P

## R1. Reservar sin mover de tabla

**Decisión**: lo que compromete una oferta abierta se guarda como reserva en la misma fila:
`cuentas.saldo_reservado` para las ofertas de compra y `tenencias.cantidad_reservada` para las
de venta. El saldo y la cantidad siguen siendo los totales del usuario. Lo disponible es
total − reservado.

**Por qué**: el portfolio (`PortfolioService.consultar`) lee la cuenta y las tenencias, y la
evolución reconstruye las tenencias desde las transacciones. Si al publicar se sacaran los
tokens o el saldo de su fila (escrow), el portfolio dejaría de coincidir con la evolución,
aunque el usuario siga siendo dueño de lo que ofreció. Con la reserva, nada de eso cambia.

**Alternativas descartadas**:
- Escrow (descontar al publicar y devolver al cancelar): rompe la coherencia portfolio/evolución descripta arriba.
- Calcular lo reservado con una suma de las ofertas abiertas en cada operación: la regla quedaría en el service y no en el modelo (constitución, punto 2), y cada compra al superusuario tendría que consultar ofertas.
- No reservar y validar recién al aceptar: un usuario podría ofrecer lo mismo varias veces y la aceptación fallaría por culpa del publicador.

**Impacto en la 007**: `Cuenta.debitar` y `Tenencia.vender` pasan a validar contra lo
disponible y `MercadoService` compara contra `getSaldoDisponible()` y `getDisponible()`. Sin
reservas (todos los datos y tests actuales) lo disponible es igual al total: el
comportamiento no cambia. El superusuario nunca tiene reservas.

## R2. Las operaciones P2P son COMPRA y VENTA

**Decisión**: cada aceptación genera dos `Transaccion` con los tipos existentes: `COMPRA` para
el comprador (contraparte: el vendedor) y `VENTA` para el vendedor (contraparte: el
comprador), con `oferta_id` apuntando a la oferta.

**Por qué**: el portfolio, la evolución, el historial y su filtro por tipo funcionan sin tocar
su lógica. El `CHECK (tipo IN ('COMPRA','VENTA'))` de V23 no cambia. El aspecto de métricas
de la 016 solo cuenta `MercadoService.comprar/vender`, así que las P2P no se cuentan dos veces
como compra o venta.

**Alternativa descartada**: un `Transaccion.Tipo.P2P`. Habría que tocar el portfolio, la
evolución, el historial, el contrato 005 y el `CHECK` de la tabla.

## R3. Auditoría por transacción y desde la perspectiva de cada usuario

**Decisión**: una `AuditoriaMercado` por cada una de las dos transacciones (la tabla tiene
`operacion_id UNIQUE`). El autor es quien acepta. El snapshot es el del usuario de esa
transacción: `saldoUsuario`, `saldoReservadoUsuario`, `tokensUsuario`,
`tokensReservadosUsuario`, `ofertaId` y `pendienteOferta`.

**Por qué**: el historial lee `saldoUsuario` del `despues` (`AuditoriaSaldoParser`) para mostrar
el saldo final de cada operación. Con un snapshot por usuario, el historial de los dos muestra
su propio saldo.

**Publicar y cancelar** no generan auditoría de mercado: no mueven créditos ni tokens entre
usuarios y la auditoría exige una transacción. Su rastro queda en la oferta (estado y fechas),
en el log estructurado (`p2p_oferta_publicada`, `p2p_oferta_cancelada`) y en la auditoría de
web services de la 015.

## R4. Concurrencia: lock por oferta y orden fijo de locks

**Decisión**: aceptar y cancelar toman primero un `PESSIMISTIC_WRITE` sobre la fila de la
oferta. Después, aceptar bloquea las dos cuentas por id de usuario ascendente y las dos
tenencias por id de usuario ascendente. Publicar bloquea solo la cuenta (compra) o la tenencia
(venta) del publicador.

**Por qué**:
- El lock es por oferta, no por jugador: dos aceptaciones de ofertas distintas del mismo jugador no se esperan. Es justo lo que Ivar marcó del lock sobre el stock del superusuario en la 007.
- La lógica de la aceptación queda en el modelo (`Oferta.aceptar`), como pide la constitución. Un `UPDATE ... WHERE cantidad_pendiente >= :n` resolvería la carrera, pero dejaría la regla en SQL.
- Sin deadlocks: todos los caminos toman oferta → cuentas → tenencias, siempre en el mismo orden. `MercadoService` toma cuenta del usuario → tenencia del superusuario → tenencia del usuario, y el P2P nunca toca filas del superusuario, así que no se forma un ciclo.

## R5. Banda de precio

**Decisión**: el precio de una oferta tiene que estar entre el 50% y el 150% de la cotización
vigente del jugador al publicar. La regla vive en `Oferta.precioEnBanda(precio, referencia)`
con la constante `MARGEN_PRECIO = 0.50`; el service la consulta y, si da falso, rechaza con
`422` (`OperacionNoValidaException`), como las demás validaciones de lo que es posible operar. La referencia sale de `CotizacionVigentePort`.

**Por qué**: es la propuesta que aceptó el grupo. La banda se controla solo al publicar: una
oferta publicada no se invalida si después cambia la cotización (el precio de la oferta es el
que el publicador aceptó).

## R6. Métrica P2P

**Decisión**: `OfertaService.aceptar` llama a
`MetricasNegocio.registrarOperacionMercado(TipoOperacionMercado.P2P)` dentro del método
`@Transactional`. `MetricasNegocio` suma recién en el `afterCommit`, así que una aceptación
con rollback no cuenta. Es el uso que propone `contracts/metricas-negocio.md` de la 016.

## R7. Contraparte en el historial

**Decisión**: `OperacionResponse.from` deja de escribir `"superusuario"` fijo: escribe
`superusuario` si la contraparte lo es y, si no, el nombre de la contraparte. El historial
(`TransaccionRepository.buscarHistorial`) suma `join fetch t.contraparte`, porque el DTO se arma
fuera de la transacción (`open-in-view: false`).

**Por qué**: el contrato 005 define `contraparte` como `string` con ejemplo `superusuario`; un
nombre de usuario también es un string, así que el contrato no cambia. Las respuestas de
compra y venta al superusuario siguen diciendo `superusuario`.

## R8. Jugadores LEGACY con ofertas

**Decisión**: `JugadorRepository.tieneOfertas(jugadorId)` y la sincronización conserva los
legacy que tengan ofertas.

**Por qué**: un usuario puede publicar una oferta de compra de un jugador legacy sin
transacciones; al borrarlo, la FK de `ofertas` haría fallar la sincronización. Se usa el
repositorio de jugadores, que el service ya recibe, para no cambiar el constructor de
`SincronizacionService` ni su test (constitución, punto 6).

## R9. Numeración

- Spec backend `019` (en `dev` están la 014, la 015 y la 016; la 018 es el PR #43; la 017 queda para las métricas avanzadas).
- Migraciones `V40` y `V41`: rango V40–V49, siguiendo los rangos de diez por feature (007 en V20–V29, 018 en V30).
- Spec frontend `009-mercado-p2p`.
