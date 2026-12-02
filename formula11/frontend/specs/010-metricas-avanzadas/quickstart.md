# Quickstart: Pantalla de métricas avanzadas

## Requisitos

- Backend de `entrega3-metricas-avanzadas` (o posterior) corriendo con perfil `local` en el puerto 8080.
- Front: `npm install` y `npm run dev` en `formula11/frontend` (Vite redirige `/api` al backend).

## 1. Verificación automática

```powershell
npm run lint
```

```powershell
npm test
```

```powershell
npm run build
```

Esperado: los tres sin errores, incluidos `tests/components/metricas.test.js` y
`tests/pages/metricasAvanzadas.test.jsx`, sin cambios en los tests existentes.

## 2. Recorrido manual

1. Ingresar como `superusuario@formula11.com` (contraseña en `application-local.yml` del backend).
2. En el menú, elegir "Métricas avanzadas" (flechas y Enter, o click).
3. Ver los últimos 30 días: tiles de totales, gráfico y tablas (posiblemente vacías).
4. Poner Desde `2026-08-01`, elegir "Semana" y pulsar "Aplicar": el gráfico muestra las compras
   de los usuarios demo por semana y las tablas se llenan.
5. Poner Desde posterior a Hasta y aplicar: aparece el mensaje del backend con su `correlationId`,
   y el tablero anterior sigue visible.
6. Cerrar sesión, entrar como `demo1@formula11.com`: el menú no muestra "Métricas avanzadas", y
   `/metricas` muestra el aviso de solo superusuario.
7. Achicar la ventana por debajo de 760px: los tiles y las tablas se acomodan y las columnas
   secundarias se ocultan.
