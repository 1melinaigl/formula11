# Implementation Plan: Mercado P2P de tokens entre usuarios

**Branch**: `019-mercado-p2p` | **Date**: 2026-11-28 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/019-mercado-p2p/spec.md`

## Summary

Se agrega la entidad `Oferta` (compra o venta de tokens de un jugador a un precio, con cantidad
pendiente y estado) y un `OfertaService` con tres operaciones reutilizables: publicar, aceptar y
cancelar. Publicar reserva saldo (compra) o tokens (venta) en la misma cuenta o tenencia, con
dos columnas nuevas: `cuentas.saldo_reservado` y `tenencias.cantidad_reservada`. Aceptar opera
al precio de la oferta y registra una `COMPRA` y una `VENTA` con la otra persona como contraparte,
cada una con su auditoría. El lock es por oferta, no por jugador. Se exponen cinco endpoints en
`/api/ofertas`, la métrica `p2p` de la 016 cuenta cada aceptación y el historial muestra el
nombre de la contraparte.

## Technical Context

- **Language/Version**: Java 21, Spring Boot 3.5.5.
- **Primary Dependencies**: sin dependencias nuevas.
- **Storage**: PostgreSQL. Migraciones `V40__crear_ofertas.sql` y `V41__agregar_reservas_mercado.sql` (rango V40–V49, research R9).
- **Testing**: JUnit 5 y Mockito (unit), Testcontainers con perfil `test` (integración), MockMvc con perfil `e2e`.
- **Target Platform**: el mismo backend.
- **Performance Goals**: el listado usa un índice parcial sobre las ofertas abiertas; aceptar bloquea una oferta, dos cuentas y dos tenencias.
- **Constraints**: no se modifica ni se borra ningún test existente. Las compras y ventas al superusuario no cambian de comportamiento (SC-007). No se cambian constructores que usan tests existentes (`MercadoService`, `SincronizacionService`).
- **Scale/Scope**: 5 endpoints, 1 entidad nueva, 3 entidades modificadas, 2 migraciones.
- **Dependencias de otras ramas**: usa `MetricasNegocio` de la 016 (ya en `dev`). Si el PR #43 (018) se mergea antes, no hay archivos en común.
- **Migraciones**: V40 y V41.

## Constitution Check

| Principio | Cumplimiento |
|---|---|
| 1. Capas | `OfertaController` → `OfertaService` → repositorios. Todo dentro del área `mercado` de cada capa (README y `ArquitecturaTest`). El controller no usa repositorios ni modelo fuera de lo que devuelve el service. |
| 2. Modelo rico | Las reglas viven en el modelo: `Oferta.aceptar/cancelar/precioEnBanda`, `Cuenta.reservar/liberar/debitarReservado`, `Tenencia.reservar/liberar/entregarReservados`. |
| 3. Validaciones | DTO: forma (cantidad 1–100, precio positivo con 4 decimales, tipo válido). Service: existencia, propiedad, disponibilidad, banda de precio y estado de la oferta. Modelo: invariantes (nunca negativos, reservado ≤ total, transiciones de estado). |
| 4. Seguridad | Los cinco endpoints piden JWT (`anyRequest().authenticated()`, sin cambios en `SecurityConfig`). El publicador y quien acepta salen del JWT. Solo se muestra el nombre de otros usuarios. |
| 5. Observabilidad | Log estructurado por evento (`p2p_oferta_publicada`, `p2p_oferta_aceptada`, `p2p_oferta_cancelada`) con `correlationId`; métrica `p2p`; la auditoría de web services de la 015 cubre los endpoints sola. |
| 6. Tests | Unit del modelo y del service, integración (flujos, consistencia, concurrencia) y E2E. Tests existentes sin cambios. |
| 7. DoD | Auditoría inmutable por cada transacción P2P. Swagger con anotaciones en el controller y Postman con una carpeta "Mercado P2P". |
| 8. Idioma | `Oferta`, `OfertaService`, `cantidadPendiente`, mensajes en español. |
| 9. Clock | Fechas de creación, cierre, transacción y auditoría del `Clock` inyectado. |
| 10. Tokens reutilizables | `OfertaService.publicar/aceptar/cancelar` no dependen de HTTP. |

**Resultado**: pasa, sin violaciones. Se vuelve a chequear después del diseño: igual.

## Project Structure

### Documentation (this feature)

```text
specs/019-mercado-p2p/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/openapi-p2p.yaml
├── checklists/requirements.md
└── tasks.md
```

### Source Code

```text
formula11/backend/
├── postman/formula11-registro-catalogo.json                    (modificado: carpeta "Mercado P2P")
├── src/main/resources/db/migration/
│   ├── V40__crear_ofertas.sql                                  (nuevo)
│   └── V41__agregar_reservas_mercado.sql                       (nuevo)
├── src/main/java/com/formula11/
│   ├── model/mercado/
│   │   ├── Oferta.java                                         (nuevo)
│   │   ├── Cuenta.java                                         (modificado: saldo reservado)
│   │   ├── Tenencia.java                                       (modificado: cantidad reservada)
│   │   └── Transaccion.java                                    (modificado: ofertaId)
│   ├── model/excepciones/OfertaCerradaException.java           (nuevo)
│   ├── persistence/mercado/
│   │   ├── OfertaRepository.java                               (nuevo)
│   │   └── TransaccionRepository.java                          (modificado: join fetch contraparte)
│   ├── persistence/jugadores/JugadorRepository.java            (modificado: tieneOfertas)
│   ├── service/mercado/
│   │   ├── OfertaService.java                                  (nuevo)
│   │   ├── PaginaOfertas.java                                  (nuevo)
│   │   └── MercadoService.java                                 (modificado: valida contra lo disponible)
│   ├── service/jugadores/SincronizacionService.java            (modificado: conserva legacy con ofertas)
│   ├── exception/
│   │   ├── OfertaAjenaException.java                           (nuevo, 403)
│   │   └── GlobalExceptionHandler.java                         (modificado: OfertaCerrada 409, OfertaAjena 403)
│   ├── dto/mercado/
│   │   ├── OfertaRequest.java                                  (nuevo)
│   │   ├── AceptarOfertaRequest.java                           (nuevo)
│   │   ├── OfertaResponse.java                                 (nuevo)
│   │   ├── OfertasPageResponse.java                            (nuevo)
│   │   └── OperacionResponse.java                              (modificado: contraparte real)
│   └── controller/mercado/OfertaController.java                (nuevo)
└── src/test/java/com/formula11/
    ├── unit/model/mercado/
    │   ├── OfertaTest.java                                     (nuevo)
    │   └── ReservasMercadoTest.java                            (nuevo)
    ├── unit/service/mercado/OfertaServiceTest.java             (nuevo)
    ├── integration/mercado/
    │   ├── OfertaServiceIntegrationTest.java                   (nuevo)
    │   └── OfertaConcurrenciaIntegrationTest.java              (nuevo)
    └── e2e/mercado/OfertaE2ETest.java                          (nuevo)
```

Además: sección "Mercado P2P" en el `README.md` del backend.

**Structure Decision**: todo va en el área `mercado` de cada capa, como el resto del mercado
de la 007. Fuera de esa área solo se toca una consulta de `JugadorRepository`, la condición de
borrado de legacy en `SincronizacionService` y el handler global de errores.

## Architecture and Design

### Aceptar una oferta

```text
POST /api/ofertas/{id}/aceptar {cantidad}
  OfertaController → usuarioService.obtenerIdPorEmail(jwt)
    → OfertaService.aceptar(usuarioId, ofertaId, cantidad)          @Transactional
        oferta  = ofertaRepository.findByIdForUpdate(id)             lock 1: la oferta
        validar: existe (404), no es superusuario (403), no es propia (422),
                 abierta y con pendiente >= cantidad (409)
        comprador, vendedor = según oferta.tipo
        cuentas  = findByUsuarioIdForUpdate en orden de id           lock 2 y 3
        tenencias = findByUsuarioIdAndJugadorIdForUpdate en orden    lock 4 y 5 (crea la del comprador si falta)
        validar lo disponible de quien acepta (422)
        antes = snapshots
        oferta.aceptar(cantidad, fecha)
        mover créditos y tokens (reservado del publicador, disponible de quien acepta)
        guardar COMPRA y VENTA con ofertaId, y una auditoría por cada una
        metricasNegocio.registrarOperacionMercado(P2P)              suma en afterCommit
        → ResultadoOperacion(transacción de quien acepta, su saldo)
  ← 201 OperacionResponse
```

### Publicar y cancelar

```text
publicar(usuarioId, jugadorId, tipo, cantidad, precio)
  usuario (404/403) → jugador (404) → cotización vigente → banda de precio (422)
  COMPRA: cuenta FOR UPDATE → reservar(importe) (422 si no alcanza)
  VENTA : tenencia FOR UPDATE → reservar(cantidad) (422 si no hay)
  guardar Oferta ABIERTA → log p2p_oferta_publicada

cancelar(usuarioId, ofertaId)
  oferta FOR UPDATE (404) → superusuario (403) → ajena (403) → cerrada (409)
  COMPRA: cuenta FOR UPDATE → liberar(importePendiente)
  VENTA : tenencia FOR UPDATE → liberar(cantidadPendiente)
  oferta.cancelar(fecha) → log p2p_oferta_cancelada
```

### Decisiones clave (detalle en [research.md](research.md))

- Reserva en la misma fila, sin escrow (R1).
- Las P2P son `COMPRA`/`VENTA` con `ofertaId` (R2).
- Auditoría por transacción con snapshot de cada usuario (R3).
- Lock por oferta y orden fijo oferta → cuentas → tenencias (R4).
- Banda de ±50% al publicar (R5); métrica `p2p` (R6); contraparte con nombre (R7); legacy con ofertas (R8).

### Mapeo de errores

| Situación | Excepción | HTTP |
|---|---|---|
| Body o parámetros inválidos | validación de Spring / `IllegalArgumentException` | 400 |
| Jugador u oferta inexistente | `RecursoNoEncontradoException` | 404 |
| Superusuario | `SuperusuarioNoOperaException` | 403 |
| Cancelar oferta ajena | `OfertaAjenaException` (nueva) | 403 |
| Oferta cerrada o sin esa pendiente | `ConflictoMercadoException` (service) / `OfertaCerradaException` (modelo) | 409 |
| Oferta propia, sin disponible, precio fuera de banda | `OperacionNoValidaException` | 422 |

## Riesgos

| Riesgo | Mitigación |
|---|---|
| Cambiar `Cuenta.debitar` y `Tenencia.vender` afecta la 007 | Sin reservas, disponible = total; los tests existentes deben pasar sin cambios (T001 y T033). |
| Deadlock entre una compra al superusuario y una aceptación | Orden fijo de locks (R4); el P2P nunca bloquea filas del superusuario. |
| `LazyInitializationException` al armar la contraparte en el historial | `join fetch t.contraparte` en `buscarHistorial` (R7). |
| Tests existentes que borran usuarios con ofertas guardadas | Cada clase de test usa su propio contenedor; los tests nuevos borran `ofertas` antes y después. |
| `ArquitecturaTest` | Todo en el área `mercado`; `OfertaService` usa `MetricasNegocio` del paquete transversal `observabilidad`, que no es una capa controlada. |

## Release notes (para el PR)

- Mercado P2P: los usuarios publican ofertas de compra o de venta de tokens (`POST /api/ofertas`),
  ven las ofertas abiertas (`GET /api/ofertas`) y las propias (`GET /api/ofertas/mias`), aceptan
  una oferta entera o una parte (`POST /api/ofertas/{id}/aceptar`) y cancelan las suyas
  (`DELETE /api/ofertas/{id}`). Lo ofrecido queda reservado hasta que se acepta o se cancela. El
  precio tiene que estar dentro de ±50% de la cotización vigente. Cada aceptación deja una compra
  y una venta en el historial, con la otra persona como contraparte, y suma en
  `formula11_mercado_operaciones_total{tipo="p2p"}`. Migraciones V40 y V41.

## Complexity Tracking

Sin violaciones de la constitución.
