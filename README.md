# groundhazard (PoC)

**Repositorio público:** https://github.com/marianoalda/groundhazard

Prueba de concepto Android: detectar **irregularidades gruesas del suelo** mientras se anda, usando **ARCore Depth** (depth-from-motion / ToF si existe) + **IMU** + ajuste de plano de suelo. **No** implementa estéreo temporal casero de 2 frames como núcleo.

> Asistencia experimental — no es un sistema de seguridad certificado.

## Documentación del plan

| Documento | Contenido |
|---|---|
| [doc/threat-scope.md](doc/threat-scope.md) | Amenazas in/out of scope, FP/FN, umbrales |
| [doc/latency-budget.md](doc/latency-budget.md) | Presupuesto vs ciclo de paso |
| [doc/architecture.md](doc/architecture.md) | Pipeline |

## Requisitos

- JDK 17+, Android SDK (`platforms/android-35`)
- Dispositivo con ARCore y Depth API para el modo cámara (el botón **Synthetic** funciona sin depth hardware)

```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties   # ya apunta a /home/mjam/Android/Sdk en este árbol
```

## Build / test / install

```bash
./gradlew :app:testDebugUnitTest
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Latencia offline

```bash
python3 scripts/latency_budget.py
python3 scripts/latency_budget.py --csv samples/latency_sample.csv
```

En dispositivo: Logcat tag `GroundHazardLatency` (JSON por frame).

## Uso

1. **Start ARCore** — pide cámara; mueve el teléfono para que ARCore genere depth.
2. **Synthetic** — inyecta un escalón sintético ~12 cm a ~0.9 m (valida detector + latencia sin hardware depth).
3. Overlay muestra e2e software, p95 vs presupuesto 130 ms y margen cinemático.

## Umbrales canónicos (`ThreatScope`)

- Altura mín. hazard: **8 cm**
- Rango: **0.4 – 1.5 m**
- ROI lateral: **±0.4 m**
- Presupuesto software p95: **≤ 130 ms**
