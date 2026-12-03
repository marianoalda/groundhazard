# Arquitectura del PoC

```
ARCore Session (Depth / Raw Depth)
        │
        ▼
DepthFrame (depth + confidence + intrinsics + pose)
        │
        ├──────────────────┐
        ▼                  ▼
 Unprojector          IMU pitch / gait gate
        │                  │
        └────────┬─────────┘
                 ▼
         GroundPlaneFitter
                 │
                 ▼
          HazardDetector  ← ThreatScope thresholds
                 │
                 ├─ LatencyTracer (per stage)
                 ▼
         Haptic / Compose UI alert
```

**No** se implementa estéreo temporal casero de 2 frames como núcleo. La profundidad viene de **ARCore Depth** (depth-from-motion / ToF si existe); el IMU corrige pitch y puede gatear frames con blur/bounce extremo.
