# Feature Specification: Grafana local para métricas de Formula11

**Feature Branch**: `020-grafana`

**Created**: 2026-11-30

**Status**: Draft

**Input**: User description: "Agregar Grafana al entorno local de observabilidad para visualizar las métricas del backend que ya recolecta Prometheus (spec 016)."

**Related features**: Extiende el entorno local de Prometheus definido en `specs/016-actuator-prometheus/` y sus métricas de negocio. No modifica la exposición ni la seguridad de `/actuator/prometheus`, la configuración existente de Prometheus ni el comportamiento del backend.

## Clarifications

### Session 2026-11-30

- Q: ¿Cómo se accede a Grafana en la demo sin versionar secretos? → A: Se habilita acceso anónimo de solo lectura con rol `Viewer`. El acceso administrador usa únicamente los valores por defecto documentados por la imagen o variables de entorno; no se agregan contraseñas nuevas al repositorio.
- Q: ¿Qué versión de Grafana se utiliza? → A: La imagen queda fijada a `grafana/grafana:11.2.0`, sin usar una etiqueta flotante.
- Q: ¿En qué puerto se publica Grafana? → A: En el puerto `3000`, enlazado solo a `localhost`.
- Q: ¿Se persisten los datos de Grafana? → A: No se monta un volumen de datos. El datasource, el dashboard y la configuración local necesaria se recrean al iniciar mediante provisioning y configuración del servicio.
- Q: ¿Cómo se verifica Grafana? → A: El quickstart incluye una prueba manual del servicio, datasource, dashboard y métricas generadas desde la aplicación. Además, conviene un chequeo automático liviano que valide que el JSON versionado del dashboard es válido, usando herramientas disponibles en el repositorio y sin agregar dependencias al backend.
- Q: ¿Dónde se ubican el Compose y los archivos de Grafana? → A: Se conserva el Compose existente en `backend/docker/prometheus/docker-compose.yml`; la configuración de provisioning y el dashboard se ubican bajo `backend/docker/prometheus/`.

## Alcance

Se agrega Grafana al entorno local y de demo que ya levanta Prometheus. Al iniciar los servicios, Grafana debe recibir automáticamente la configuración del datasource Prometheus y un dashboard de Formula11 versionado en el repositorio. La persona que prepara o muestra la demo no debe crear datasources ni importar dashboards manualmente desde la interfaz.

El dashboard permite explorar el tráfico HTTP y el estado del backend, la actividad del mercado y el recálculo de cotizaciones, además de recursos de la JVM y conexiones a la base de datos. Para comprobarlo no se requiere cargar datos de partidos de WhoScored: se usa actividad generada al operar la aplicación.

La feature es exclusivamente para uso local y demos; no convierte el entorno en un despliegue productivo ni cambia el backend.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Levantar Grafana junto con Prometheus (Priority: P1)

Como integrante del equipo, quiero iniciar Grafana junto con el Prometheus local existente, para abrir una interfaz de dashboards sin configurar un segundo entorno.

**Why this priority**: Grafana necesita el Prometheus que ya recolecta las métricas del backend; integrarlos en el mismo entorno permite preparar la demo de forma reproducible.

**Independent Test**: Con el backend disponible y un token válido de superusuario preparado según la guía existente, levantar el entorno con Docker Compose y abrir Grafana en el navegador. Comprobar que Grafana está disponible y que Prometheus aparece como datasource configurado.

**Acceptance Scenarios**:

1. **Given** el backend disponible y el token de Prometheus preparado, **When** se levanta el entorno local existente, **Then** Prometheus y Grafana quedan disponibles sin iniciar servicios por separado.
2. **Given** Grafana levantado, **When** se consulta la configuración de datasources, **Then** existe un datasource Prometheus que apunta al servicio Prometheus del mismo entorno y puede consultarlo.
3. **Given** que se reinician los servicios, **When** Grafana vuelve a estar disponible, **Then** el datasource y la configuración provisionada siguen presentes sin intervención manual en la UI.

### User Story 2 - Consultar un dashboard de Formula11 provisionado (Priority: P1)

Como integrante del equipo, quiero abrir un dashboard de Formula11 ya disponible en Grafana, para visualizar las métricas del backend durante el desarrollo o una demo.

**Why this priority**: La integración solo es útil para la demo si el dashboard se encuentra listo al levantar el servicio y cubre las métricas requeridas.

**Independent Test**: Levantar el entorno, abrir el dashboard provisionado y comprobar que contiene paneles de pedidos HTTP por endpoint y estado, latencia, errores 4xx/5xx, operaciones de mercado por tipo, duración del recálculo, memoria y CPU de la JVM, y conexiones a la base.

**Acceptance Scenarios**:

1. **Given** Grafana y Prometheus levantados, **When** se abre Grafana, **Then** el dashboard de Formula11 está disponible sin importarlo desde la UI.
2. **Given** pedidos HTTP observados por Prometheus, **When** se consulta el dashboard, **Then** se pueden distinguir los pedidos por endpoint y estado HTTP y consultar su latencia.
3. **Given** respuestas HTTP con estado 4xx o 5xx observadas por Prometheus, **When** se consulta el dashboard, **Then** se muestran separadas las métricas de errores 4xx y 5xx.
4. **Given** operaciones de mercado registradas, **When** se consulta el dashboard, **Then** las operaciones aparecen separadas por tipo (`compra`, `venta` y `p2p`).
5. **Given** uno o más recálculos de cotizaciones, **When** se consulta el dashboard, **Then** se puede visualizar la duración registrada por la métrica de recálculo, incluyendo ejecuciones con resultado `ok` o `error`.
6. **Given** la JVM y el pool de conexiones activos, **When** se consulta el dashboard, **Then** se pueden observar memoria y CPU de la JVM y las conexiones a la base de datos.

### User Story 3 - Usar el dashboard sin datos de partidos (Priority: P2)

Como integrante del equipo, quiero verificar el dashboard usando la actividad normal de la aplicación, para preparar la demo sin depender de datos de partidos de WhoScored.

**Why this priority**: La disponibilidad de datos externos no debe ser un prerrequisito para demostrar la observabilidad del backend.

**Independent Test**: Con el backend iniciado sin cargar datos de partidos de WhoScored, generar pedidos HTTP y actividad válida de mercado desde la aplicación, esperar el scrape de Prometheus y comprobar que los paneles correspondientes reciben muestras.

**Acceptance Scenarios**:

1. **Given** el backend iniciado y sin datos de partidos de WhoScored, **When** se generan pedidos a la aplicación, **Then** Prometheus los recolecta y los paneles HTTP muestran las muestras disponibles.
2. **Given** que se ejecuta una operación válida de mercado desde la aplicación, **When** Prometheus vuelve a recolectar las métricas, **Then** el panel de operaciones muestra el incremento por tipo.
3. **Given** que se ejecuta un recálculo desde la aplicación, **When** Prometheus vuelve a recolectar las métricas, **Then** el panel de duración muestra la ejecución registrada, aun cuando el resultado sea `error`.
4. **Given** que todavía no se generaron muestras para un panel, **When** se abre el dashboard, **Then** el panel informa que no hay datos para ese período sin impedir consultar los demás paneles.

## Edge Cases

- Si Prometheus todavía no recolectó una muestra, el dashboard debe mostrar que no hay datos y no simular valores.
- Si Prometheus no está disponible, Grafana debe indicar que no puede consultar el datasource; los paneles no deben presentar ese estado como métricas válidas.
- Si no hubo errores HTTP, los paneles 4xx y 5xx no deben inventar errores ni ocultar la ausencia de muestras.
- Los contadores de negocio pueden reiniciarse al reiniciar el backend; el dashboard debe consultar las métricas recolectadas por Prometheus y no asumir que el contador es un total persistente de la aplicación.
- El token de superusuario sigue siendo el archivo local ignorado por Git que ya utiliza Prometheus; no debe quedar incluido en el dashboard, el datasource provisionado ni otros archivos versionados.
- El dashboard y su provisionamiento deben poder cargarse de nuevo al reiniciar Grafana sin acciones manuales ni depender de cambios guardados únicamente en la UI.
- Esta integración no debe cambiar los puertos, el scrape ni la autenticación del Prometheus existente.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: El entorno local de Prometheus MUST incorporar un servicio Grafana en el mismo Docker Compose, orientado exclusivamente a desarrollo local y demos.
- **FR-002**: Grafana MUST poder iniciarse junto con Prometheus mediante el flujo de arranque documentado del entorno existente.
- **FR-003**: El datasource Prometheus MUST quedar configurado automáticamente mediante provisioning y apuntar al servicio Prometheus del entorno, sin configuración manual en la UI.
- **FR-004**: El repositorio MUST incluir un dashboard de Formula11 versionado y provisionado automáticamente al iniciar Grafana, sin importación manual en la UI.
- **FR-005**: El dashboard MUST incluir paneles para pedidos HTTP por endpoint y estado, latencia, errores 4xx y 5xx, operaciones de mercado por tipo, duración del recálculo de cotizaciones, memoria y CPU de la JVM, y conexiones a la base de datos.
- **FR-006**: Los paneles MUST consultar las métricas existentes que Prometheus recolecta del backend; esta feature MUST NOT requerir cambios ni métricas nuevas en Java.
- **FR-007**: La verificación de la integración MUST poder realizarse generando actividad desde la aplicación y MUST NOT depender de datos de partidos de WhoScored.
- **FR-008**: La guía rápida de esta spec MUST documentar los requisitos previos, cómo levantar el entorno, dónde abrir Grafana y cómo generar actividad de la aplicación para ver métricas.
- **FR-009**: La sección Observabilidad del README raíz MUST documentar la disponibilidad de Grafana, el acceso local y la relación entre Grafana, Prometheus y las métricas existentes.
- **FR-010**: La configuración versionada MUST NOT incluir tokens, contraseñas ni otros secretos. El token de scraping conserva el mecanismo local ignorado por Git existente.
- **FR-011**: La integración MUST NOT cambiar el comportamiento, la autorización ni la configuración de scrape existentes de Prometheus y del backend.
- **FR-012**: Grafana MUST permitir acceso anónimo de solo lectura con rol `Viewer`, sin solicitar login para consultar el dashboard.
- **FR-013**: El acceso administrador MUST usar los valores por defecto documentados por la imagen de Grafana o variables de entorno; MUST NOT versionarse una contraseña nueva.
- **FR-014**: El servicio MUST usar la imagen fijada `grafana/grafana:11.2.0`.
- **FR-015**: Grafana MUST exponerse en el puerto `3000`, enlazado exclusivamente a `127.0.0.1`.
- **FR-016**: Grafana MUST ejecutarse sin volumen de datos persistente; su datasource, dashboard y configuración MUST recrearse al iniciar desde provisioning y configuración del servicio.
- **FR-017**: El Compose existente MUST permanecer en `backend/docker/prometheus/docker-compose.yml`; el provisioning y el dashboard MUST ubicarse bajo `backend/docker/prometheus/`.
- **FR-018**: El repositorio MUST incluir un test unitario JUnit que lea el JSON del dashboard con Jackson y valide su sintaxis, los paneles requeridos y el uso de las métricas existentes, sin agregar dependencias al backend.
- **FR-019**: El datasource Prometheus provisionado MUST tener el UID fijo `formula11-prometheus` y todos los paneles de `formula11.json` MUST referenciarlo explícitamente mediante ese UID.

### Key Entities

- **Datasource Prometheus**: configuración provisionada en Grafana que consulta la instancia local existente.
- **Dashboard de Formula11**: definición versionada de paneles para las métricas HTTP, de negocio, JVM y base de datos.
- **Muestras de métricas**: series existentes recolectadas por Prometheus desde el backend; la feature no agrega ni persiste métricas en la aplicación.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Con el backend disponible y el token existente preparado, un único arranque documentado deja Prometheus y Grafana disponibles en el entorno local.
- **SC-002**: En el primer inicio de Grafana, el datasource Prometheus y el dashboard de Formula11 están disponibles sin pasos manuales en la UI.
- **SC-003**: El dashboard contiene los ocho grupos requeridos: HTTP por endpoint/estado, latencia, errores 4xx/5xx, operaciones de mercado por tipo, duración del recálculo, memoria JVM, CPU JVM y conexiones a la base.
- **SC-004**: Sin datos de partidos de WhoScored, pedidos HTTP y operaciones generadas desde la aplicación aparecen en los paneles correspondientes después de la recolección de Prometheus.
- **SC-005**: La configuración del dashboard y el datasource está versionada en el repositorio y vuelve a provisionarse al reiniciar Grafana.
- **SC-006**: La configuración existente de Prometheus y la protección de `/actuator/prometheus` mantienen su comportamiento.

## Assumptions

- Prometheus ya está configurado en `backend/docker/prometheus/docker-compose.yml` para recolectar `/actuator/prometheus` en el puerto 8080 con un JWT de superusuario del archivo local ignorado por Git.
- Las métricas existentes de negocio son `formula11_mercado_operaciones_total{tipo="compra|venta|p2p"}` y `formula11_cotizaciones_recalculo_seconds{resultado="ok|error"}`; también están disponibles las métricas estándar de Micrometer para HTTP, JVM y Hikari.
- Grafana y Prometheus se usan en la misma máquina local para desarrollo y demos. No se requiere configuración de despliegue productivo, alertas ni alta disponibilidad.
- Los datos que se muestran dependen del scrape y del tráfico generado; un dashboard sin muestras nuevas no garantiza que el backend o Prometheus estén fallando.
- La documentación explica cómo generar muestras mediante la aplicación, sin requerir importar datos de partidos de WhoScored.
