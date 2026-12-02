---
description: "Tareas para agregar Grafana al entorno local de observabilidad"
---

# Tasks: Grafana local para métricas de Formula11

**Input**: Documentos de diseño en `specs/020-grafana/`

**Prerequisites**: [spec.md](spec.md), [plan.md](plan.md), [research.md](research.md), [quickstart.md](quickstart.md)

**Tests**: Incluye un test unitario con JUnit y Jackson ya disponibles. La validación final también verifica métricas reales y el quickstart local.

**Organization**: Setup e integración, dashboard y documentación, luego verificación en vivo y validación final.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: se puede realizar en paralelo con otra tarea marcada [P], porque trabaja en archivos independientes.
- **[Story]**: historia de usuario de [spec.md](spec.md): US1 levantar Grafana, US2 consultar el dashboard, US3 generar actividad sin datos de WhoScored.

## Path Conventions

- Los comandos Maven y Docker Compose se ejecutan desde `backend`.
- Compose existente: `backend/docker/prometheus/docker-compose.yml`.
- Configuración Grafana: `backend/docker/prometheus/grafana/`.
- Test unitario: `backend/src/test/java/com/formula11/unit/observabilidad/`.

## Restricciones

- Agregar Grafana al Compose sin cambiar el servicio `prometheus`, `prometheus.yml`, el token local ni el scrape existente.
- Imagen fijada `grafana/grafana:11.2.0`, puerto enlazado a `127.0.0.1:3000`, sin volumen de datos.
- No versionar credenciales ni agregar dependencias Maven o métricas Java.
- El datasource provisionado tiene UID fijo `formula11-prometheus`; cada panel del dashboard debe referenciarlo explícitamente.
- El dashboard se aprovisiona desde archivos versionados y no requiere configuración manual en la UI.

---

## Phase 1: Setup e integración local

**Purpose**: agregar el servicio y el provisioning sin alterar el entorno de Prometheus existente.

- [X] T001 [P] [US1] Agregar el servicio `grafana` a `backend/docker/prometheus/docker-compose.yml`: imagen `grafana/grafana:11.2.0`, publicación `127.0.0.1:3000:3000`, acceso anónimo Viewer por variables de entorno, credenciales de administrador desde defaults documentados o variables locales, mounts de solo lectura y sin volumen de datos. No modificar la definición existente de `prometheus`.
- [X] T002 [P] [US1] Crear `backend/docker/prometheus/grafana/provisioning/datasources/prometheus.yml` con datasource Prometheus, URL interna `http://prometheus:9090` y UID fijo `formula11-prometheus`; crear `backend/docker/prometheus/grafana/provisioning/dashboards/dashboards.yml` para provisionar el dashboard versionado.
- [X] T003 [P] [US2] Crear `backend/docker/prometheus/grafana/dashboards/formula11.json` con paneles HTTP por endpoint/estado, latencia, errores 4xx/5xx, operaciones por tipo, duración de recálculo, memoria y CPU JVM, y conexiones Hikari. Configurar `datasource.uid` como `formula11-prometheus` en todos los paneles y usar las consultas PromQL de [research.md](research.md).

## Phase 2: Dashboard verificable y documentación

**Purpose**: asegurar la integridad del dashboard versionado y dejar documentado su uso local.

- [X] T004 [US2] Agregar `GrafanaDashboardTest` en `backend/src/test/java/com/formula11/unit/observabilidad/GrafanaDashboardTest.java`. Leer `docker/prometheus/grafana/dashboards/formula11.json` con Jackson y validar JSON, paneles requeridos, que todos los paneles referencien `formula11-prometheus` y que las consultas incluyan las métricas existentes descritas en la spec. No agregar dependencias. Depende de T003.
- [X] T005 [P] [US1] Actualizar `backend/specs/020-grafana/quickstart.md` con requisitos, preparación del token local, arranque del Compose, acceso a `http://localhost:3000` sin login como Viewer, credenciales admin permitidas, actividad de la aplicación, test automatizado y apagado.
- [X] T006 [P] [US1] Actualizar la sección Observabilidad del README raíz para incluir Grafana local, el acceso, provisioning, la relación con Prometheus y las métricas existentes, conservando las instrucciones actuales.

## Phase 3: Verificación en vivo y validación final

**Purpose**: contrastar las consultas con las métricas reales y probar la experiencia local completa.

- [X] T007 [US2] Con el backend levantado con perfil `local` y un token vigente de superusuario, consultar `/actuator/prometheus` y confirmar los nombres y labels reales de `http_server_requests_seconds`, `jvm_memory_used_bytes`, `process_cpu_usage` y `hikaricp_connections_*`. Comparar las series con cada PromQL de `formula11.json`; si algún nombre o label difiere, ajustar el dashboard y `GrafanaDashboardTest` a la respuesta real, sin agregar métricas Java ni modificar Prometheus. Depende de T003 y T004.
- [X] T008 [US3] Validación final: desde `backend`, ejecutar `mvn -Punitarios test` y confirmar que corren en verde `GrafanaDashboardTest` y `ArquitecturaTest`; con Docker Desktop abierto, seguir todos los pasos de [quickstart.md](quickstart.md). Confirmar que Prometheus sigue `UP`, Grafana abre en `http://localhost:3000` enlazado solo a loopback, el datasource `formula11-prometheus` conecta sin “datasource not found”, los paneles reciben actividad generada desde la aplicación sin datos de WhoScored y el entorno se apaga con el comando documentado. Revisar además que no se versionan secretos ni se agrega volumen de datos. Depende de T001 a T007.

## Requirement Mapping

| Requisito | Tareas |
|---|---|
| FR-001–FR-003, FR-010–FR-017 | T001, T002 |
| FR-004–FR-007, FR-018 | T003, T004, T007, T008 |
| FR-008–FR-009 | T005, T006, T008 |
| FR-019: UID fijo `formula11-prometheus` en el datasource provisionado y todos los paneles | T002, T003, T004, T008 |
| Verificación de series autenticada | T007 |
| Validación final (perfil unitarios y quickstart con Docker Desktop) | T008 |
