# Espiga SceneView 3D — evaluación del personaje vivo

Fecha: 2026-12-11. Objetivo: comprobar si un personaje 3D real (con animaciones) es viable en dbLife con Compose, sin meter un motor de juego completo.

## Qué se montó

- **SceneView 4.18.0** (`io.github.sceneview:sceneview`), la fila compatible con nuestro toolchain (compileSdk 36, AGP 8.13.2, Kotlin 2.2.21). Exige **JVM target 21** (Java y Kotlin), aplicado en `app/build.gradle.kts`.
- **Filament** renderiza glTF/GLB dentro de Compose (`SceneView` + `ModelNode`), sin Unity/Godot.
- **Modelo:** KayKit Adventurers «Rogue» (`app/src/main/assets/models/Rogue.glb`, 3,4 MB, licencia **CC0**), con 84 animaciones embebidas: `Idle`, `Cheer`, `Hit_A/B`, `Death_A`, `Lie_Idle`, `Interact`, `PickUp`, `Jump_Idle`, caminar/correr, etc.
- Pantalla aislada «Probar personaje 3D» desde Inicio: botones para cambiar de animación en vivo; la UI principal no se ha sustituido todavía.

## Verificado

- `testDebugUnitTest` (58 tests) y `assembleDebug` en verde con JDK 21 independiente (`C:\Users\mdavi\.jdks\jbr-21.0.11`); el JBR embebido de Android Studio ahora es Java 25, incompatible con Gradle 8.13.
- En el emulador **Pixel_9** (API 37.2): la pantalla 3D abre, el modelo carga y las animaciones cambian de pose (reposo y celebración capturados, proceso vivo, sin errores en logcat de la app).
- Tamaño: la APK debug crece a **42,4 MB** (librerías Filament para todas las arquitecturas + modelo). En release con AAB/ABI splits el coste por dispositivo baja mucho; a medir si se adopta.

## Problemas encontrados (a resolver si se adopta)

1. **GPU del emulador:** con `-gpu swiftshader_indirect` y `-gpu angle_indirect`, Filament aborta al compilar `base_lit_opaque` («Vertex shader active uniforms exceed GL_MAX_VERTEX_UNIFORM_VECTORS (256)»). Con **`-gpu host`** funciona. En un Pixel real la GPU expone límites normales de OpenGL ES, pero hay que probarlo en el móvil del usuario antes de darlo por bueno.
2. **Encuadre:** `autoFitContent` encuadra mal según la pose (en reposo recorta cabeza/pies; en celebración se ve entero). Si se adopta, cámara manual con posición/lookAt fijos por modelo y sin autoFit.
3. **Personaje:** el «Rogue» de la espiga (capucha, ballesta y dagas) no es el niño de la imagen de referencia. KayKit ofrece Barbarian/Knight/Mage/Rogue; ninguno trae expresiones faciales (sin blendshapes) ni cambio de ropa por capas — la personalización sería recolorear materiales o cambiar de modelo, no vestir al mismo personaje.
4. **Tests:** Robolectric no ejecuta la pantalla 3D (no se abre en humos); la validación visual/táctil es en emulador (y en su día, Pixel real).

## Mapeo evento → animación (si se adopta)

| Evento del juego | Animación glTF |
|---|---|
| Reposo | `Idle` |
| Completar misión / cobrar | `Cheer` (+ monedas volando en Compose) |
| Progreso parcial | `Interact` (gesto de ánimo) |
| Perder vida (castigo vencido) | `Hit_A` |
| 0 vidas | `Death_A` → `Lie_Idle` de fondo |
| Resucitar | `Jump_Idle` / `Cheer` |
| Comprar capricho / disfrutar vale | `PickUp` / `Interact` |

## Actualización tras la elección del usuario (personaje sencillo)

El usuario eligió SceneView 3D pidiendo un personaje sencillo, sin ballesta/pico/dagas. En la espiga eso se resolvió ocultando en tiempo de ejecución los nodos de armas del glTF (`Knife`, `Knife_Offhand`, `1H_Crossbow`, `2H_Crossbow`, `Throwable`) y la capa (`Rogue_Cape`) — sin modificar el modelo CC0 —. La cámara pasó a fija (`autoFitContent = false`, `scaleToUnits = 1.35`, origen inferior centrado): en reposo el personaje se ve entero y sin armas en el emulador. Resta por pulir si se adopta: algunas animaciones traen desplazamiento de raíz (p. ej. `Cheer` aleja al personaje de cámara), así que el encuadre fino se ajusta por animación o se recorta el movimiento de raíz al integrar.

En el emulador, además, el shader de Filament solo compila con **`-gpu host`** (con SwiftShader/ANGLE aborta por límite de uniformes, 256); en el Pixel real queda por confirmar en la revisión manual.

## Integración en Inicio (tras la espiga)

El usuario aprobó integrar el personaje sencillo en Inicio. La pantalla de espiga se retiró y el personaje principal es ahora el 3D (con fallback pixel en Robolectric vía `LocalUse3DCharacter=false`), animado por eventos: `Idle` en reposo, `Jump_Idle` al completar misión o resucitar, `Hit_A` al perder vida, `Death_A` al llegar a 0 y `Lie_Idle` tumbado. Verificado en el emulador Pixel_9 con GPU host (reposo y tumbado a 0 vidas capturados; el tumbado requirió levantar el modelo en el encuadre porque el cuerpo se extiende en profundidad). Pendiente de confirmar en el Pixel físico: compilación del shader de Filament en su GPU y aspecto/timing definitivos ya con la UI oscura de juego de la pasada de estilo.

## Veredicto de la espiga

Técnicamente viable: personaje 3D vivo dentro de Compose, sin motor de juego, con assets CC0 y coste cero de licencia. Los riesgos son de acabado (encuadre de cámara, elección/modelo del personaje coherente con personalización de ropa/pelo/mochila bastón de la Fase 5) y de plataforma (GPU del emulador; confirmar en Pixel real). La alternativa Rive (runtime MIT, editor por suscripción solo para quitar el splash al exportar: Cadet 9 $/mes) sigue abierta si se prefiere un personaje 2D con expresiones faciales ricas y personalización por capas; y el vectorial Compose puro queda como fallback sin dependencias.
