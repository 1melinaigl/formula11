# Quickstart: Mercado P2P

Prueba manual con el perfil `local` y dos usuarios. Todos los comandos desde `formula11/backend`.

## 1. Levantar y preparar

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

Registrar dos usuarios (A y B) con `POST /api/usuarios/registro` y guardar sus tokens. Cada uno
arranca con 100 créditos. Elegir un jugador (`GET /api/jugadores`) y anotar su id (`J`).

B compra tokens al superusuario para tener algo que vender:

```http
POST /api/ordenes/compra
Authorization: Bearer <token B>
{"jugadorId": J, "cantidad": 10}
```

## 2. Oferta de compra de A, aceptada por B

```http
POST /api/ofertas
Authorization: Bearer <token A>
{"jugadorId": J, "tipo": "COMPRA", "cantidad": 5, "precioUnitario": 1.2}
```

Esperado: `201`, `estado: ABIERTA`, `cantidadPendiente: 5`. En la base, la cuenta de A tiene
`saldo_reservado = 6.0000`.

Probar la banda: con `precioUnitario: 2` (con la cotización inicial de 1 crédito) → `422`.

```http
GET /api/ofertas?jugadorId=J&tipo=COMPRA
Authorization: Bearer <token B>
```

Esperado: la oferta de A con `publicador: <nombre de A>` y `propia: false`.

```http
POST /api/ofertas/{id}/aceptar
Authorization: Bearer <token B>
{"cantidad": 2}
```

Esperado: `201` con una `VENTA` de 2 tokens a 1.2, `contraparte: <nombre de A>`. La oferta queda
`ABIERTA` con pendiente 3. Aceptar 4 más → `409`.

## 3. Cancelar

```http
DELETE /api/ofertas/{id}
Authorization: Bearer <token A>
```

Esperado: `200`, `estado: CANCELADA`. El `saldo_reservado` de A vuelve a 0. Cancelarla de nuevo → `409`;
que la cancele B → `403`.

## 4. Oferta de venta de B, comprada por A

```http
POST /api/ofertas
Authorization: Bearer <token B>
{"jugadorId": J, "tipo": "VENTA", "cantidad": 3, "precioUnitario": 1.1}
```

Mientras está abierta, B tiene 8 tokens y 3 reservados: vender 6 al superusuario
(`POST /api/ordenes/venta`) → `422`; vender 5 → `201`.

A la acepta con `{"cantidad": 3}` → `201` con una `COMPRA`. La oferta queda `COMPLETADA`.

## 5. Historial, portfolio y métricas

- `GET /api/usuarios/{idA}/transacciones`: compras P2P con `contraparte` = nombre de B.
- `GET /api/usuarios/{idA}/portfolio`: los tokens comprados por P2P, con el precio promedio recalculado.
- `GET /actuator/prometheus` con el token del superusuario: `formula11_mercado_operaciones_total{tipo="p2p"} 2.0`.

## 6. Tests

```bash
mvn verify                 # todo
mvn verify -Punitarios     # solo unit
mvn verify -Pintegracion   # integración (Testcontainers)
mvn verify -Pe2e           # end to end
```
