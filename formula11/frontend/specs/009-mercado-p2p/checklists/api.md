# API and UX Requirements Checklist: Mercado P2P

**Purpose**: Evaluar la completitud, claridad, consistencia y verificabilidad de los requisitos de la pantalla del mercado P2P contra `backend/specs/019-mercado-p2p/contracts/openapi-p2p.yaml`, con foco en las pestañas, el doble envío y los datos que cambian entre la consulta y la aceptación.
**Created**: 2026-11-29
**Feature**: [spec.md](../spec.md)

**Marker Semantics**: `[x]` means the criterion has been reviewed and satisfied for requirements quality. It does not mean implementation work is complete.

## Requirement Completeness

- [x] CHK001 - ¿Está definido qué lista cada pestaña y con qué parámetro del contrato? [Completeness, Spec §Clarifications]
- [x] CHK002 - ¿Se define qué ve el usuario con sus propias ofertas en Comprar y Vender? [Completeness, Spec §US1-4]
- [x] CHK003 - ¿Están documentados los datos del panel Publicar y de dónde salen? [Completeness, Spec §US2-1]
- [x] CHK004 - ¿Se especifica qué pasa al publicar (panel y pestaña)? [Completeness, Spec §US2-3]
- [x] CHK005 - ¿Están definidos los estados vacíos de cada pestaña? [Completeness, Spec §Edge Cases]

## Requirement Clarity

- [x] CHK006 - ¿Queda claro el orden de las validaciones del formulario? [Clarity, Spec §US2-2]
- [x] CHK007 - ¿Está definido el rango y el valor inicial de la cantidad al aceptar? [Clarity, Spec §Clarifications]
- [x] CHK008 - ¿Está especificada la navegación por teclado entre pestañas? [Clarity, Spec §US1-2]

## Requirement Consistency

- [x] CHK009 - ¿Es consistente la regla del superusuario entre menú, detalle y `/mercado` con el `403` del backend? [Consistency, Spec §US4]
- [x] CHK010 - ¿Coinciden las validaciones con las del DTO del backend (1–100, 4 decimales, ±50%)? [Consistency, Spec §FR-003]

## Scenario and Edge Case Coverage

- [x] CHK011 - ¿Se cubre la carrera entre dos usuarios que aceptan la misma oferta (`409`)? [Coverage, Spec §US1-6]
- [x] CHK012 - ¿Se cubre el doble envío de una aceptación y de una publicación? [Coverage, Spec §US1-5]
- [x] CHK013 - ¿Se especifica que solo se piden los datos de la pestaña abierta? [Coverage, Spec §Edge Cases]
