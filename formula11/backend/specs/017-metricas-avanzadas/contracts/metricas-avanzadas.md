# Contrato: GET /api/metricas/avanzadas

Solo superusuario. `Authorization: Bearer <token>`.

## Parámetros (query, todos opcionales)

| Parámetro | Formato | Por defecto |
|---|---|---|
| `desde` | `yyyy-MM-dd` | `hasta` − 29 días |
| `hasta` | `yyyy-MM-dd` | hoy (Buenos Aires) |
| `agrupacion` | `dia` o `semana` (sin distinguir mayúsculas) | `dia` |

## 200

```json
{
  "periodo": { "desde": "2026-11-01", "hasta": "2026-11-30", "agrupacion": "DIA" },
  "volumen": [
    { "inicio": "2026-11-01", "superusuario": { "operaciones": 2, "monto": 3.5000 },
      "p2p": { "operaciones": 1, "monto": 1.2000 } },
    { "inicio": "2026-11-02", "superusuario": { "operaciones": 0, "monto": 0 },
      "p2p": { "operaciones": 0, "monto": 0 } }
  ],
  "jugadoresMasNegociados": [
    { "jugadorId": 15, "nombre": "Alessandro Bastoni", "equipo": "Inter de Milán",
      "tokens": 7, "operaciones": 3, "monto": 8.4000 }
  ],
  "mayoresSubas": [
    { "jugadorId": 4, "nombre": "...", "equipo": "...",
      "precioInicial": 1.0000, "precioFinal": 1.2500, "variacionPorcentual": 25.00 }
  ],
  "mayoresBajas": [],
  "usuarios": { "activos": 3, "registrados": 5 },
  "rankingPortfolios": [
    { "posicion": 1, "usuarioId": 7, "nombre": "Demo 1", "email": "demo1@formula11.com",
      "saldo": 80.0000, "valorTenencias": 26.5000, "valorTotal": 106.5000 }
  ],
  "aciertosSenales": { "tasaAcierto": 62.50, "diferenciaPromedio": 1.37, "senalesEvaluadas": 8 }
}
```

- En `volumen` hay una fila por cada día o semana del período, en orden y con ceros si no hubo
  operaciones. Con `semana`, `inicio` es el lunes.
- Los tops traen hasta 10 elementos; pueden venir vacíos.
- `rankingPortfolios` es la foto actual y no depende de `desde` ni de `hasta`.

## Errores

| Caso | Código | `mensaje` |
|---|---|---|
| Sin sesión | 401 | `La autenticación es requerida` |
| Usuario que no es superusuario | 403 | `No tiene permisos para realizar esta operación` |
| `desde` > `hasta` | 400 | `La fecha desde no puede ser posterior a hasta` |
| Más de 366 días | 400 | `El período no puede superar los 366 días` |
| Agrupación desconocida | 400 | `La agrupación debe ser dia o semana` |
| Fecha mal escrita | 400 | el mensaje genérico de tipo inválido de `GlobalExceptionHandler` |

Cuerpo de error: `ErrorResponse` (`mensaje`, `timestamp`, `correlationId`), como el resto de la API.
