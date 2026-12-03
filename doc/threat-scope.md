# Alcance de amenazas y métricas (PoC)

Documento operativo del PoC **groundhazard**. Define qué irregularidades están *in scope*, qué queda fuera, y cómo medir falsos positivos/negativos. Sin este contrato, el pipeline ARCore+IMU no tiene criterio de éxito.

## Principio

El sistema es **asistencia**, no garantía de seguridad. Solo se evalúan amenazas **gruesas** con umbrales explícitos; las micro-irregularidades de acera quedan fuera a propósito (ver análisis crítico).

## Amenazas in-scope

| ID | Amenaza | Altura / profundidad mín. | Distancia útil | Notas |
|---|---|---|---|---|
| H1 | Escalón / bordillo alto | ≥ **8 cm** | **0.4 – 1.5 m** delante | Desnivel positivo respecto al plano de suelo |
| H2 | Caída / agujero | ≥ **8 cm** | **0.4 – 1.5 m** | Desnivel negativo (residuo bajo el plano) |
| H3 | Obstáculo bajo voluminoso | altura ≥ **10 cm**, ancho aparente ≥ **15 cm** | **0.4 – 1.5 m** | Cúmulo de puntos no-suelo en ROI central |

**ROI de evaluación:** franja central del FOV proyectada al suelo, aproximadamente el pasillo de marcha (±0.4 m lateral del eje de avance estimado).

**Confianza mínima:** solo se cuenta una detección si la fracción de puntos del clúster con confidence ARCore/Raw Depth ≥ umbral `minDepthConfidence` (por defecto **0.5**) supera el **40 %** del clúster.

## Amenazas out-of-scope (explícitas)

- Irregularidades **&lt; 8 cm** (grietas, adoquín irregular, juntas).
- Peligros **&gt; 1.5 m** (aviso demasiado temprano / ruido de profundidad).
- Peligros **&lt; 0.4 m** (ya en zona de apoyo; latencia humana insuficiente).
- Obstáculos dinámicos (peatones, bicis) salvo que persistan ≥ 3 frames como no-suelo.
- Superficies sin textura / noche total / lluvia intensa (condiciones no soportadas en PoC).
- Uso como sustituto de bastón, perro guía o atención visual.

## Definiciones de métrica

Sobre un dataset etiquetado de clips al andar (cada frame o ventana de 200 ms con ground-truth de hazard en ROI):

| Métrica | Definición |
|---|---|
| **TP** | Hay hazard in-scope en ROI y el sistema emite alerta en ≤ **300 ms** tras la primera evidencia etiquetada |
| **FP** | Alerta sin hazard in-scope en ROI (incluye alertas por basura de depth o plano mal ajustado) |
| **FN** | Hazard in-scope presente y no hay alerta a tiempo (antes de que el pie entre a &lt; 0.4 m) |
| **TN** | Sin hazard y sin alerta |
| **Precision** | TP / (TP + FP) |
| **Recall** | TP / (TP + FN) |
| **F1** | 2 · Precision · Recall / (Precision + Recall) |
| **Alert rate** | alertas / minuto en trayectos “suelo limpio” (proxy de molestia UX) |

### Objetivos del PoC (no producto)

| Condición | Precision | Recall | Alert rate (suelo limpio) |
|---|---|---|---|
| Interior + buena luz | ≥ 0.70 | ≥ 0.60 | ≤ 2 / min |
| Exterior día, acera texturizada | ≥ 0.60 | ≥ 0.50 | ≤ 3 / min |

Si no se alcanzan, el PoC se considera **no listo** para ampliar umbrales hacia micro-hazards.

## Constantes alineadas con código

Valores canónicos en `ThreatScope` (`app/.../ThreatScope.kt`):

- `MIN_HAZARD_HEIGHT_M = 0.08`
- `MIN_BULKY_HEIGHT_M = 0.10`
- `MIN_RANGE_M = 0.40`
- `MAX_RANGE_M = 1.50`
- `ROI_HALF_WIDTH_M = 0.40`
- `MIN_DEPTH_CONFIDENCE = 0.50`
- `MIN_CLUSTER_CONFIDENT_FRACTION = 0.40`
- `MAX_ALERT_LATENCY_MS = 300`

Cualquier cambio de umbral debe actualizar **este documento y el código** a la vez.
