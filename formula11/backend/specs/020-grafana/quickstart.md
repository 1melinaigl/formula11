# Quickstart: Grafana local para métricas de Formula11

Guía de verificación manual de la feature 020. Grafana consulta el Prometheus local
de la feature 016. No se necesitan datos de partidos de WhoScored para generar
métricas HTTP, JVM o de conexiones.

## Requisitos

- Docker Desktop abierto y el engine corriendo.
- Backend disponible en `http://localhost:8080`.
- Prometheus local configurado con el token de superusuario vigente, guardado en
  `backend/docker/prometheus/token` (archivo ignorado por Git).
- Para observar métricas de negocio, credenciales de un usuario de prueba y acceso
  a los endpoints de mercado/cotizaciones descritos en el quickstart de la spec 016.

## 1. Preparar o renovar el token de Prometheus

Desde el directorio `backend`:

```powershell
Set-Content -NoNewline -Encoding ascii docker\prometheus\token "<token del superusuario>"
```

El token no debe agregarse al repositorio. Prometheus ya lo lee del archivo en cada
scrape.

## 2. Levantar Prometheus y Grafana

Desde el directorio `backend`:

```powershell
docker compose -f docker\prometheus\docker-compose.yml up -d
```

Grafana queda enlazado únicamente a `127.0.0.1:3000`; Prometheus permanece en
`http://localhost:9090`.

## 3. Abrir Grafana

Abrir [http://localhost:3000](http://localhost:3000). El dashboard Formula11 y el
datasource Prometheus se aprovisionan al iniciar. El acceso anónimo permite consultar
el dashboard con rol `Viewer`, sin login. El datasource tiene el UID
`formula11-prometheus`, que usan todos los paneles del dashboard.

Si Grafana indica que el datasource no existe, confirmar que el provisioning está
cargado y que su UID es `formula11-prometheus`; no crear otro datasource desde la UI.

Para administrar Grafana, usar las credenciales predeterminadas documentadas por la
imagen `grafana/grafana:11.2.0` (por defecto, `admin` / `admin`) o configurar
`GF_SECURITY_ADMIN_USER` y `GF_SECURITY_ADMIN_PASSWORD` en el entorno local antes de
crear el servicio. No guardar credenciales personalizadas en archivos versionados.
Las credenciales predeterminadas son solo para la demo local.

## 4. Generar actividad y observar métricas

1. Abrir el dashboard `Formula11`.
2. Generar pedidos HTTP al backend, por ejemplo consultar endpoints públicos o
   autenticados. Después del siguiente scrape (hasta 15 segundos), revisar pedidos
   por endpoint/estado, latencia y respuestas 4xx/5xx.
3. Para comprobar operaciones de mercado, iniciar sesión con un usuario local de
   prueba y completar una compra o venta válida. El panel muestra el incremento por
   tipo. El perfil `local` puede iniciar con operaciones demo previas.
4. Ejecutar un recálculo de cotizaciones como superusuario y revisar duración y
   resultado `ok` o `error`:

   ```powershell
   $super = (Get-Content -Raw docker\prometheus\token).Trim()
   Invoke-RestMethod -Method Post http://localhost:8080/api/cotizaciones/recalcular `
     -Headers @{ Authorization = "Bearer $super" } `
     -ContentType application/json -Body '{}'
   ```

   Se envía `{}` como cuerpo JSON; un POST sin cuerpo no ejecuta correctamente el
   recálculo en este entorno.
5. Revisar los paneles JVM y Hikari. No dependen de actividad de partidos.
6. Si un panel aún no tiene muestras, debe indicar que no hay datos para el período;
   se puede ampliar el rango de tiempo o generar más actividad.

## 5. Chequeo automático liviano

Desde el directorio `backend`, ejecutar el test unitario que valida el JSON del
dashboard, sus paneles y las métricas usadas:

```powershell
mvn -Punitarios -Dtest=GrafanaDashboardTest test
```

El chequeo usa JUnit y Jackson ya disponibles; no necesita Docker, Grafana ni el
backend levantado.

## 6. Apagar el entorno

Desde el directorio `backend`:

```powershell
docker compose -f docker\prometheus\docker-compose.yml down
```

No hay volumen de datos de Grafana. Al volver a levantar el Compose, datasource y
dashboard se cargan de nuevo desde los archivos versionados de provisioning.
