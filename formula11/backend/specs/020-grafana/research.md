# Research: Grafana local para métricas de Formula11

**Date**: 2026-11-30

**Feature**: [spec.md](spec.md)

## Decisiones y evidencia

### Integración Docker local

- El Compose existente es `backend/docker/prometheus/docker-compose.yml` y el servicio se llama `prometheus`.
- Prometheus usa `prom/prometheus:v2.53.3`, publica `9090:9090` y monta `prometheus.yml` y el token en solo lectura.
- `prometheus.yml` define `job_name: formula11`, scrape cada 15 segundos, y consulta `host.docker.internal:8080/actuator/prometheus` con el token del archivo.
- Grafana debe consultar al servicio por DNS de Compose en `http://prometheus:9090`. No debe usarse `localhost:9090` desde el contenedor Grafana, porque `localhost` sería el propio contenedor.
- Los únicos datos durables para reconstruir la experiencia son los archivos versionados de provisioning y dashboard. Por alcance no se agrega volumen de datos de Grafana; las modificaciones manuales hechas en la UI no son fuente de verdad.
- Las carpetas de configuración y dashboard se ubican bajo `backend/docker/prometheus/grafana/` y se montan como solo lectura. El servicio Grafana queda fijado a `grafana/grafana:11.2.0` y publica `127.0.0.1:3000:3000`.
- El datasource provisionado usa el UID fijo `formula11-prometheus`. Cada panel de `dashboards/formula11.json` debe incluir `datasource.uid: formula11-prometheus`; usar el mismo identificador evita referencias a un datasource inexistente tras provisionar o reiniciar Grafana.

### Acceso

- Se habilita el acceso anónimo para el rol `Viewer`, de modo que la demo pueda consultar el dashboard sin login.
- La interfaz solo se enlaza a loopback. Esto reduce la exposición de la configuración anónima al host local y no se presenta como configuración productiva.
- El acceso administrador conserva los valores por defecto documentados por la imagen o recibe `GF_SECURITY_ADMIN_USER` y `GF_SECURITY_ADMIN_PASSWORD` desde el entorno local. No se guarda una contraseña en Compose, provisioning ni dashboard.
- El datasource y el dashboard se aprovisionan desde archivos; el rol de viewer no tiene que importar ni guardar cambios en la UI.

## Consultas PromQL propuestas

Prometheus asigna `job="formula11"` según su configuración existente. La siguiente tabla propone consultas basadas en las series que expone el backend. Las métricas de negocio se contrastaron con `MetricasNegocio`, la spec 016 y su contrato Prometheus. Las métricas estándar se confirmaron en una respuesta autenticada del endpoint durante la implementación.

| Panel | Consulta PromQL propuesta | Interpretación |
|---|---|---|
| Pedidos por endpoint y estado | `sum by (uri, method, status) (rate(http_server_requests_seconds_count{job="formula11"}[5m]))` | Tasa de pedidos HTTP por URI, método y status. |
| Latencia media por endpoint | `sum by (uri, method) (rate(http_server_requests_seconds_sum{job="formula11"}[5m])) / sum by (uri, method) (rate(http_server_requests_seconds_count{job="formula11"}[5m]))` | Media móvil en segundos. No se presupone que haya buckets de histograma ni percentiles configurados. |
| Errores 4xx | `sum by (uri, status) (rate(http_server_requests_seconds_count{job="formula11",status=~"4.."}[5m]))` | Tasa de respuestas cliente por URI y código. |
| Errores 5xx | `sum by (uri, status) (rate(http_server_requests_seconds_count{job="formula11",status=~"5.."}[5m]))` | Tasa de respuestas servidor por URI y código. |
| Operaciones de mercado por tipo | `sum by (tipo) (increase(formula11_mercado_operaciones_total{job="formula11"}[1h]))` | Incremento estimado durante la última hora para `compra`, `venta` y `p2p`. |
| Duración media de recálculo por resultado | `sum by (resultado) (rate(formula11_cotizaciones_recalculo_seconds_sum{job="formula11"}[5m])) / sum by (resultado) (rate(formula11_cotizaciones_recalculo_seconds_count{job="formula11"}[5m]))` | Media móvil en segundos para `ok` y `error`; no representa una observación individual. |
| Máximo de recálculo por resultado | `max by (resultado) (formula11_cotizaciones_recalculo_seconds_max{job="formula11"})` | Última duración máxima exportada por la serie Timer. |
| Memoria JVM usada | `sum by (area) (jvm_memory_used_bytes{job="formula11"})` | Bytes usados, separados por heap y non-heap. |
| CPU del proceso | `100 * process_cpu_usage{job="formula11"}` | Porcentaje de CPU del proceso según la fracción reportada por Micrometer. |
| Conexiones activas, idle, pendientes y máximo | `hikaricp_connections_active`, `hikaricp_connections_idle`, `hikaricp_connections_pending` y `hikaricp_connections_max`, cada una filtrada por `{job="formula11"}` | Estado y capacidad del pool Hikari; se conserva el label `pool` si hay más de un pool. |

Las series de negocio se exportan como:

- `formula11_mercado_operaciones_total{tipo="compra|venta|p2p"}`.
- `formula11_cotizaciones_recalculo_seconds_count|sum|max{resultado="ok|error"}`.

El timer de recálculo está documentado como `summary`; por ello se usa `rate(sum)/rate(count)` para la media del intervalo y no se promete p95/p99. Las métricas HTTP también son un timer y su media se calcula del mismo modo mientras no se habiliten histogramas.

## Verificación del endpoint

En la elaboración inicial del plan, `http://localhost:8080/actuator/prometheus` no respondió (`HTTP 000`). Durante la implementación, con el backend local activo y autenticación de superusuario, el endpoint respondió `200`.

Se confirmaron estas series y labels:

- `http_server_requests_seconds_count`, `_sum` y `_max` con labels `error`, `exception`, `method`, `outcome`, `status` y `uri`.
- `jvm_memory_used_bytes` con labels `area` e `id`.
- `process_cpu_usage`, sin labels.
- `hikaricp_connections_active`, `idle`, `max`, `min` y `pending`, con label `pool`. También están presentes las series Hikari de acquire, creation, timeout y usage.

Las consultas del dashboard usan nombres y labels presentes en la respuesta; no fue necesario ajustarlas. `job="formula11"` es el label que añade Prometheus al recolectar el target y no forma parte de las muestras directas de Actuator.

## Chequeo automático del dashboard

El backend ya tiene JUnit 5, Jackson por Spring Boot y tests unitarios bajo `src/test/java/com/formula11/unit/`. Se propone `GrafanaDashboardTest` en `unit/observabilidad`, leyendo el JSON versionado desde `docker/prometheus/grafana/dashboards/formula11.json`, relativo al directorio de trabajo de Maven (`backend`). El test debe parsear el documento con `ObjectMapper`, comprobar los paneles requeridos, verificar que todos los paneles referencien el UID fijo `formula11-prometheus` y buscar en las expresiones sus métricas de origen. No hace falta agregar dependencias ni levantar Grafana, Docker o el backend para este chequeo.
