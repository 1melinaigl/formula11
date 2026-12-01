# Formula11

Mercado de tokens de jugadores de fútbol de las cinco ligas principales: catálogo, cotización semanal según estrategia, compra y venta de tokens, y portfolio de cada usuario.

- `formula11/backend`: API REST en Spring Boot (Java 21, PostgreSQL, Flyway).
- `formula11/frontend`: aplicación web en React + Vite.

## Arquitectura

El backend es un **monolito en capas**. Las capas son los paquetes de primer nivel de `com.formula11`, y dentro de cada una las clases se agrupan por **área funcional**:

```
com.formula11
├── controller/    traduce HTTP: recibe DTOs, valida y delega en el service
├── service/       reglas de negocio y transacciones
├── persistence/   repositorios de Spring Data
├── model/         entidades y lógica de dominio
├── dto/           requests y responses de la API
├── adapter/       integraciones externas (football-data, WhoScored)
├── config/        configuración (transversal)
├── exception/     errores y su traducción a HTTP (transversal)
├── observabilidad/ auditoría de web services y métricas (transversal)
└── security/      autenticación con JWT (transversal)
```

Las áreas funcionales se repiten en cada capa:

| Área | Qué abarca |
|---|---|
| `usuarios` | registro, login, roles y superusuario |
| `jugadores` | catálogo y sincronización con football-data |
| `metricas` | métricas por partido (WhoScored) y su carga |
| `cotizaciones` | estrategias, recálculo semanal, historial y ranking |
| `mercado` | compra y venta de tokens, cuentas, tenencias y auditoría |
| `portfolio` | portfolio, evolución e historial de operaciones del usuario |
| `senales` | detección de jugadores subvaluados |

Por ejemplo, la compra de tokens recorre `controller/mercado` → `service/mercado` → `persistence/mercado`, sobre las entidades de `model/mercado`. Entre las capas funcionales, las dependencias van hacia abajo: los controllers no usan repositorios, y el modelo no depende de controller, service, persistence ni DTOs. El test `ArquitecturaTest` hace cumplir estas reglas automáticamente.

Los tests siguen la misma estructura: `unit/<capa>/<área>`, `integration/<área>` y `e2e/<área>`.

## Mercado P2P

Además de comprar y vender al superusuario, los usuarios operan entre ellos con ofertas (feature 019):

| Endpoint | Qué hace |
|---|---|
| `POST /api/ofertas` | publica una oferta de `COMPRA` o `VENTA` de un jugador, con cantidad (1 a 100) y precio unitario |
| `GET /api/ofertas?jugadorId=&tipo=` | ofertas abiertas de todos; con `tipo`, ordenadas por mejor precio |
| `GET /api/ofertas/mias?estado=` | ofertas propias en cualquier estado |
| `POST /api/ofertas/{id}/aceptar` | acepta una oferta entera o una parte; si es de compra, quien acepta vende |
| `DELETE /api/ofertas/{id}` | cancela una oferta propia abierta |

- **Reservas**: una oferta de compra reserva el importe en la cuenta (`saldo_reservado`) y una de venta reserva los tokens en la tenencia (`cantidad_reservada`). Lo reservado sigue siendo del usuario y se ve en el portfolio, pero no se puede usar para otra oferta, para comprar ni para vender al superusuario. Al cancelar se libera lo pendiente.
- **Precio**: libre, pero entre el 50% y el 150% de la cotización vigente del jugador al publicar.
- **Registro**: cada aceptación deja una `COMPRA` para el comprador y una `VENTA` para el vendedor, con la otra persona como contraparte en el historial, y una auditoría para cada una. Suma en `formula11_mercado_operaciones_total{tipo="p2p"}`.
- **Concurrencia**: aceptar y cancelar bloquean la fila de la oferta, no la del jugador; dos ofertas del mismo jugador se aceptan en paralelo.

## Observabilidad

### Auditoría

Cada llamada a la API deja una línea en `logs/auditoria.log` (dentro de `formula11/backend`), con fecha, correlation ID, usuario (o `anónimo`), operación, parámetros, duración en ms y resultado. Las contraseñas y los tokens se enmascaran con `****`. El archivo rota por día y guarda 30 días; la carpeta se cambia con `APP_AUDITORIA_DIRECTORIO`.

### Actuator

| Endpoint | Quién lo ve |
|---|---|
| `/actuator/health` | cualquiera; sin superusuario muestra solo `UP` o `DOWN` |
| `/actuator/info` (nombre y versión), `/actuator/metrics`, `/actuator/prometheus`, `/actuator/loggers` | solo el superusuario (sin sesión 401, usuario común 403) |

El health tiene un componente propio, `cargaMetricas`. Da `DOWN` (y el health responde 503) si la última carga de métricas de WhoScored terminó fallida, porque el recálculo de la semana usaría datos viejos. Una carga parcial no lo baja. Con `POST /actuator/loggers/AUDITORIA` y `{"configuredLevel":"WARN"}` se apaga la auditoría en caliente; se vuelve con `"INFO"`.

### Métricas de negocio

- `formula11_mercado_operaciones_total{tipo="compra|venta|p2p"}`: operaciones de mercado confirmadas. Los tres tipos están desde el arranque; el P2P lo registra su feature con `MetricasNegocio.registrarOperacionMercado(TipoOperacionMercado.P2P)`.
- `formula11_cotizaciones_recalculo_seconds{resultado="ok|error"}`: duración de cada recálculo de cotizaciones, manual o del job semanal.

### Métricas avanzadas

`GET /api/metricas/avanzadas?desde=&hasta=&agrupacion=dia|semana` (solo superusuario) devuelve un tablero del período. Por defecto son los últimos 30 días, agrupados por día, con un máximo de 366 días. Trae:

- el volumen operado por día o semana, separando las operaciones contra el superusuario de las P2P (cada operación P2P cuenta una vez);
- el top 10 de jugadores más negociados y el de mayores subas y bajas de cotización en la estrategia activa;
- los usuarios activos del período y el ranking de los 10 portfolios más valiosos de hoy;
- el porcentaje de aciertos de las señales del período.

Cada bloque sale de una consulta agregada en PostgreSQL (`MetricasAvanzadasRepository`).

Prometheus local (opcional), con la app corriendo en el puerto 8080:

```powershell
Set-Content -NoNewline -Encoding ascii formula11\backend\docker\prometheus\token "<token del superusuario>"
```

```powershell
docker compose -f formula11\backend\docker\prometheus\docker-compose.yml up -d
```

Se abre en `http://localhost:9090`. El token vence en una hora: se reemplaza el archivo y Prometheus lo toma en la lectura siguiente. El archivo `token` no se versiona.

### Grafana local

El mismo Compose levanta Grafana con un dashboard de Formula11 provisionado desde
`formula11/backend/docker/prometheus/grafana/`; no hace falta importar nada desde la
UI. Con el backend disponible y el token vigente preparado como arriba, ejecutar:

```powershell
docker compose -f formula11\backend\docker\prometheus\docker-compose.yml up -d
```

Abrir [http://localhost:3000](http://localhost:3000). El acceso anónimo es de solo
lectura (`Viewer`). El datasource provisionado tiene el UID fijo
`formula11-prometheus`, usado por todos los paneles. La interfaz queda enlazada solo
a `127.0.0.1`; no es una configuración para despliegue productivo.

Para administrar Grafana, usar los valores por defecto documentados por la imagen
`grafana/grafana:11.2.0` (`admin` / `admin`) o definir `GF_SECURITY_ADMIN_USER` y
`GF_SECURITY_ADMIN_PASSWORD` en el entorno local antes de levantar el Compose. No
versionar credenciales. Grafana no persiste datos en un volumen: el datasource y el
dashboard se recrean desde provisioning al reiniciar. Las métricas se generan usando
la aplicación; no hace falta cargar datos de partidos de WhoScored.
