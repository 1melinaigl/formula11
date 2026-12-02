# Implementation Plan: Grafana local para métricas de Formula11

**Branch**: `020-grafana` | **Date**: 2026-11-30 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/020-grafana/spec.md`

## Summary

Agregar Grafana 11.2.0 al Compose local de Prometheus, enlazado solo a
`127.0.0.1:3000`. Grafana consultará Prometheus por la red de Compose y cargará
automáticamente un datasource y un dashboard Formula11 versionado. El dashboard
cubrirá las métricas HTTP, las métricas de negocio, JVM y Hikari. El acceso anónimo
será de solo lectura (`Viewer`); no se versionarán contraseñas y no se persistirán
datos de Grafana en un volumen.

La implementación no altera la definición existente del servicio Prometheus,
`prometheus.yml`, la autenticación de `/actuator/prometheus` ni el código de métricas
Java. Incluirá documentación de uso y un test unitario del JSON con Jackson ya
disponible.

## Technical Context

- **Language/Version**: Java 21, Spring Boot 3.5.5.
- **Existing monitoring**: Prometheus `prom/prometheus:v2.53.3`, job `formula11`,
  scrape interval de 15 segundos, endpoint de backend `host.docker.internal:8080`.
- **Grafana**: imagen fija `grafana/grafana:11.2.0`, datasource Prometheus
  `http://prometheus:9090`, puerto del host `127.0.0.1:3000`.
- **Configuration**: provisioning del datasource y dashboard bajo
  `backend/docker/prometheus/grafana/`; bind mounts de solo lectura; sin volumen
  persistente de datos.
- **Security**: anónimo con rol `Viewer`; administración con defaults documentados
  por la imagen o variables de entorno locales, sin secretos nuevos en archivos
  versionados.
- **Testing**: JUnit 5 y Jackson existentes. Un test unitario valida el JSON, los
  paneles requeridos y las métricas consultadas; no necesita iniciar servicios.
- **Dependencies**: no se agregan dependencias Maven.
- **Out of scope**: alertas, despliegue productivo, cambios Java y métricas nuevas.

## Design

### Docker Compose

Modificar únicamente `backend/docker/prometheus/docker-compose.yml` para añadir el
servicio Grafana. No cambiar el bloque del servicio `prometheus`, sus mounts,
`extra_hosts`, puertos o configuración. No modificar `prometheus.yml` ni el archivo
local `token`.

El servicio nuevo:

- Usa `grafana/grafana:11.2.0`.
- Expone `127.0.0.1:3000:3000`.
- Se conecta a Prometheus por el DNS interno de Compose, `http://prometheus:9090`.
- Configura acceso anónimo Viewer por variables de entorno del servicio.
- Permite que las credenciales de administrador provengan de variables de entorno
  locales; si no se definen, conserva los valores documentados por la imagen.
- Monta provisioning y dashboard en solo lectura.
- No declara un volumen de datos; dashboard y datasource se reconstruyen al iniciar.

### Provisioning y dashboard

Guardar todos los archivos de Grafana bajo `backend/docker/prometheus/grafana/`:

```text
grafana/
├── dashboards/
│   └── formula11.json
└── provisioning/
    ├── dashboards/
    │   └── dashboards.yml
    └── datasources/
        └── prometheus.yml
```

El datasource apunta al servicio de Compose por `http://prometheus:9090`. El provider
de dashboards carga `dashboards/formula11.json` automáticamente. El datasource tiene
el UID fijo `formula11-prometheus`; cada panel del dashboard debe declarar
`datasource.uid: formula11-prometheus` para que las referencias coincidan con el
datasource provisionado. Los paneles usan las series existentes identificadas en
[research.md](research.md); si la revisión autenticada del endpoint durante la
implementación revela una diferencia de nombres o labels, se ajustan las consultas
antes de dar por cerrado el dashboard.

### Chequeo automático

Agregar
`backend/src/test/java/com/formula11/unit/observabilidad/GrafanaDashboardTest.java`.
Desde el directorio de trabajo de Maven (`backend`), el test leerá
`docker/prometheus/grafana/dashboards/formula11.json`, lo parseará con Jackson y
verificará:

1. El archivo es JSON válido y contiene el dashboard esperado.
2. Están presentes los paneles requeridos en la spec.
3. Todos los paneles refieren el datasource por el UID fijo `formula11-prometheus`.
4. Las consultas cubren `http_server_requests_seconds`,
   `formula11_mercado_operaciones_total`,
   `formula11_cotizaciones_recalculo_seconds`, `jvm_memory_used_bytes`,
   `process_cpu_usage` y las series Hikari usadas.

El test no agrega dependencias Maven ni requiere Docker, Grafana o una conexión al
backend.

### Documentación

- `backend/specs/020-grafana/quickstart.md`: requisitos, token local, arranque,
  acceso a Grafana, generación de actividad y apagado.
- README raíz: ampliar Observabilidad con Grafana, el acceso local y la relación
  con Prometheus, manteniendo las instrucciones existentes.

## Requirement Mapping

| Requisito | Decisión de diseño |
|---|---|
| FR-001–FR-002 | Añadir Grafana al Compose local existente, iniciado en el mismo comando. |
| FR-003–FR-004 | Provisionar datasource y dashboard desde archivos versionados. |
| FR-005–FR-007 | Consultar las series existentes y demostrar muestras con actividad de la aplicación. |
| FR-008–FR-009 | Crear quickstart y actualizar Observabilidad del README raíz. |
| FR-010–FR-011 | No guardar secretos ni cambiar Prometheus existente o el backend. |
| FR-012–FR-018 | Viewer anónimo, imagen y puerto fijados, sin volumen de datos, rutas acordadas y test JSON JUnit. |
| FR-019 | Provisionar el datasource con UID fijo y verificar que cada panel use ese UID. |

## Validation Strategy

1. Ejecutar el test unitario enfocado del dashboard con el perfil `unitarios`.
2. Seguir el quickstart con la aplicación disponible y un token vigente en el archivo
   local existente; validar acceso anónimo Viewer, datasource, dashboard y datos.
3. Confirmar en Prometheus que el target sigue `UP` y que Grafana llega a
   `http://prometheus:9090`.
4. Verificar las métricas estándar contra `/actuator/prometheus` autenticado y ajustar
   consultas si corresponde; no modificar la configuración de scrape.
5. Revisar que el servicio escucha solo en loopback, que los montajes de configuración
   son de solo lectura y que no existe un volumen de datos.
6. Confirmar que no se versionan token ni credenciales y que `prometheus.yml` conserva
   su contenido.

## Risks

| Riesgo | Mitigación |
|---|---|
| Métrica estándar ausente o con nombre/label distinto al esperado | Confirmar en endpoint autenticado durante la implementación y alinear dashboard y test. |
| Scrape aún sin muestras | El dashboard debe representar la ausencia de datos sin inventar ceros ni fallos. |
| Cambios guardados manualmente en Grafana | Provisioning versionado es fuente de verdad; sin volumen, la UI no persiste cambios al recrear el servicio. |
| Acceso anónimo interpretado como apto para despliegue | Enlace a loopback y documentación explícita de uso solo local/demo. |
| Credenciales locales compartidas accidentalmente | Usar defaults documentados solo en local o env vars; nunca añadir contraseñas a archivos versionados. |

## Complexity Tracking

Sin dependencias nuevas ni cambios al backend de producción.
