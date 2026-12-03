# Presupuesto de latencia punta-a-punta

Objetivo: que una alerta in-scope llegue al usuario con margen respecto al **ciclo de paso**, antes de que el pie entre en la zona &lt; 0.4 m.

## Modelo de marcha (valores de diseño)

| Parámetro | Valor | Fuente de diseño |
|---|---|---|
| Velocidad peatonal \(v\) | 1.35 m/s | típico urbano |
| Longitud de paso | 0.70 m | típico |
| Periodo de paso \(T_{step}\) | **520 ms** | ≈ 0.70 / 1.35 |
| Distancia de look-ahead útil | 0.40 – 1.50 m | [threat-scope.md](threat-scope.md) |
| Tiempo hasta zona crítica a 1.0 m | \(1.0 / 1.35 ≈ **740 ms**\) | cinemática |
| Tiempo hasta zona crítica a 0.6 m | \(0.6 / 1.35 ≈ **444 ms**\) | cinemática |

**Margen duro:** desde detección a 1.0 m hasta &lt; 0.4 m quedan ≈ **444 ms** de movimiento. Dentro de ese margen debe caber pipeline + percepción humana.

## Cadena de latencia

| Etapa | ID en `LatencyTracer` | Presupuesto objetivo | Notas |
|---|---|---|---|
| Captura cámara + depth sync | `capture` | ≤ 50 ms | frame time @ ~30 fps + sync ARCore |
| Unproject + filtro confidence | `unproject` | ≤ 25 ms | CPU; subsampleo permitido |
| Ajuste plano de suelo (IMU pitch) | `ground_fit` | ≤ 20 ms | RANSAC ligero / least-squares |
| Clustering + decisión hazard | `detect` | ≤ 15 ms | ROI acotada |
| Emisión háptica / UI | `alert` | ≤ 20 ms | VibrationEffect |
| Percepción humana (no software) | `human` | ~150–250 ms | no controlable; se reserva |
| **Total software** | `e2e_software` | **≤ 130 ms** | suma etapas SW |
| **Total con humano** | `e2e_with_human` | **≤ 380 ms** | vs ~444 ms a 0.6 m |

```
Margen @ 1.0 m → 0.4 m ≈ 444 ms
Software budget                 ≤ 130 ms
Reserva humana                  ≈ 200 ms
Holgura                         ≈ 114 ms  (thermal, GC, jitter)
```

Si `e2e_software` medido supera **130 ms** p95, el PoC **falla el presupuesto** aunque la detección geométrica sea correcta.

## Cómo medir en dispositivo

1. Activar overlay de latencia en la app (chip “Latency”).
2. Andar 60 s en pasillo conocido.
3. Exportar / leer Logcat tag `GroundHazardLatency` (JSON por frame procesado).
4. Calcular p50 / p95 de `e2e_software` y de cada etapa.

También: `./scripts/latency_budget.py` resume márgenes teóricos y valida un CSV de muestras:

```bash
python3 scripts/latency_budget.py
python3 scripts/latency_budget.py --csv samples/latency_sample.csv
```

## Criterio de aceptación (todo latency-budget)

- Documentados \(T_{step}\), look-ahead y presupuestos por etapa (este archivo).
- Instrumentación en runtime (`LatencyTracer`) con stages anteriores.
- Script offline que calcula margen vs ciclo de paso y marca PASS/FAIL a 130 ms p95.
- Tests unitarios del modelo de presupuesto (`LatencyBudgetTest`).
