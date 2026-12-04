# groundhazard

**Repositorio:** https://github.com/marianoalda/groundhazard

Investigación previa a cualquier app móvil: detectar irregularidades del suelo a partir de **dos fotogramas sucesivos** (estéreo temporal) tomados al caminar, con telemetría de orientación y foco.

> Fase actual: solo investigación offline. No hay implementación Android en este repositorio.

---

## Objetivo central

Obtener una **visión 3D útil del suelo delante** a partir de un par de imágenes y su telemetría, con calidad suficiente como para valorar riesgos (escalones, socavones, desniveles) antes de decidir arquitectura de producto.

### Preguntas de investigación

1. **Correspondencias** — ¿cómo seleccionar y casar elementos verdaderamente representativos entre los dos fotogramas (p. ej. normalización de contraste en HSI compartida)?
2. **Autocalibrado relativo** — ¿se puede recuperar la pose relativa de las dos cámaras virtuales por análisis estereoscópico / mínimos cuadrados a partir de esos puntos?
3. **Geometría 3D** — con esa calibración, ¿qué malla o nube del suelo es estable y interpretable?
4. **Visión estéreo** — ¿cómo presentar el resultado con dos vistas coherentes (cámaras virtuales) para inspección humana y métricas?

### Fuera de alcance (por ahora)

- Aplicación Android, ARCore, APK, UI móvil
- Producto, alertas en tiempo real o certificación de seguridad
- Pipelines de implementación “cerrados”; primero validar el método con datos reales

---

## Datos de captura

Las únicas evidencias retenidas de la fase previa están en [`investigacion/`](investigacion/): pares de fotos + JSON de telemetría (pitch/roll, foco, altura estimada, acelerómetro).

Sesión inicial: [`investigacion/capturas/20261203_201824/`](investigacion/capturas/20261203_201824/).

---

## Próximos pasos

Trabajar exclusivamente bajo `investigacion/`: hipótesis, notebooks/scripts de análisis, métricas y conclusiones. La app móvil solo se planteará cuando el método esté validado offline.
