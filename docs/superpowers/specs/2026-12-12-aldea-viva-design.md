# «Aldea viva» — rediseño total de interfaces y eliminación del 3D: especificación

> Estado: **aprobada por el usuario el 2026-12-12** (concepto A sin personaje, doble tema). Pendiente revisión del usuario de este documento antes del plan de implementación.
> Fecha: 2026-12-12 · Sustituye visualmente al rediseño oscuro/claro del 2026-12-12 (mismo sistema de tokens Nunito/spacing, composición completamente nueva). La skill `ui-ux-pro-max` se consultó mano a mano: su base para «RPG/cozy game» no devolvió sistema útil (azul corporativo genérico; 0 resultados en dominio producto) y varios CSV faltan en la instalación; la dirección se sintetiza desde las directrices del usuario (oscuro de sus imágenes de referencia, bordes finos, radios grandes, iconos vectoriales, acentos de juego) + la paleta oscura validada por la skill (`#0F0F23`) + `pro-rules.md`. Queda registrado como fallback fundamentado, no como resultado de la base de datos.

## 1. Decisiones tomadas

1. **Fuera el avatar 3D por completo** (no me gusta — usuario): se elimina de Inicio y del proyecto (ver §5). Sin personaje sustituto (decisión explícita frente a la mascotita 2D).
2. **Concepto «Aldea viva»**: escenas ilustradas vectoriales a pantalla completa por pestaña, UI en paneles de cristal flotantes sobre la escena. Nada de reutilizar la composición actual (fondo plano + lista de tarjetas + header con personaje).
3. **Solo se editan las interfaces que ya existen** (Inicio, Mercado, Mercado negro, Configuración, Calendario, Estadísticas, diálogos, barra inferior): mismos textos, flujos, semántica y navegación; layouts y jerarquía nuevos.
4. **Doble tema del sistema** (claro = día/amanecer, oscuro = anochecer) sobre los tokens y la Nunito ya commiteados (commits `1d0025b`/`b9f5f72`). Se conserva `PixelSpacing` y el kit de botones de `PixelKit.kt` como base de interacción (presión 0.97, disabled reales).
5. **Consecuencia asumida**: los atuendos comprables (Caballero/Bárbaro/Mago/Pícaro) pierden su preview — sin avatar no hay modelo que enseñar. La sección «Ropa y estilo» sigue permitiendo comprar/equipar (dominio intacto) pero sin representación visual en Inicio; el accesorio equipado deja de mostrar insignia en Inicio. Si más adelante se quiere preview 2D, será un trabajo nuevo.

## 2. Lenguaje visual

- **Escenas por pantalla** (Canvas vectorial en código, arte original, sin assets externos; se amplía `PixelBackground` con una variante por escena y paleta por tema):
  - Inicio: plaza del pueblo (casitas, colinas, valla, sol/luna) — la actual, elevada a fondo completo sin hueco de personaje.
  - Mercado: puestos con toldos a rayas en la parte baja y banderines.
  - Mercado negro: callejón nocturno siempre (faroles, arco oscuro), en ambos temas más cerrado en claro.
  - Configuración: taller/apartado (madera, estanterías simplificadas) muy atenuada con velo (la legibilidad manda sobre el detalle).
  - Calendario y Estadísticas: detalle de plaza atenuado con velo.
- **Paneles de cristal**: superficie del tema con alpha 0.92 (oscuro) / 0.94 (claro), borde 1dp `outline`, radio 20–28dp según jerarquía (lámina inferior 28dp arriba). Sombra suave solo en claro.
- **Acentos de juego** (sin cambios de token): violeta marca, dorado monedas/insignias, verde acción, rojo peligro/vidas. El color nunca es único indicador.
- **Barra inferior flotante**: píldora de cristal despegada (margen lateral 16dp, inferior 12dp + insets del sistema), radio 24dp, item activo con pastilla violeta e icono+etiqueta.
- **Tipografía**: Nunito existente, escala actual; cifras del HUD en ExtraBold.

## 3. Pantallas (composición nueva, contenido idéntico)

- **Inicio**: escena a sangre; píldoras HUD de cristal en cabeza (vidas, monedas, nivel, racha con bonus, XP — mismas semánticas y textos, incluida la cota anti-desborde de la Fase de correcciones B1: chips acotados con elipsis + texto completo en `contentDescription`, XP mín. 32dp). Debajo, **lámina anclada** al borde inferior (radio superior 28dp) que sube sobre la escena con las secciones Diarias/Semanales/Mensuales: cada misión, «encargo» con loseta de icono, nombre, progreso animado y botones +1/Completar (temporizador y salud conservan sus estados y textos). Castigos pendientes y resurrección como tiras de cristal de alerta sobre la lámina. Accesos Calendario/Estadísticas/Configuración: tres botones de cristal en fila sobre el borde superior de la lámina. Vuelo de monedas y +10 intactos.
- **Mercado**: escena de puestos; titular y saldo en píldora de cristal; oferta destacada (Escudo) en tarjeta grande de cristal; rejilla de objetos y «Ropa y estilo» (sin preview: tarjetas con icono grande del objeto/atuendo de `PixelIcons`, insignia de nivel, precio y Comprar/Equipar/Equipado); Inventario al final. Todo el contenido scrollea sobre la escena fija con velo según zona.
- **Mercado negro**: callejón siempre nocturno; el capricho del día (o el aviso de que no hay) en una única tarjeta grande de cristal centrada; resto de secciones igual que hoy en estructura de contenido.
- **Configuración**: fondo atenuado (velo 65% sobre la escena en ambos temas); secciones existentes en paneles de cristal (misiones, castigos, caprichos, recordatorios, salud, resurrección) con campos/switches/selectores tokenizados como hoy.
- **Calendario**: escena atenuada; rejilla en panel de cristal (números en tinta primaria, marcas ✓/✕, hoy anillado, leyenda existente). Mes anterior/siguiente intactos.
- **Estadísticas**: tarjetas de cristal sobre escena atenuada, cifras ExtraBold.
- **Diálogos**: contenedor elevado del tema (sin cambio de scrim: sigue el menor M5 registrado del rediseño anterior, `DialogProperties` sin `scrimColor` en el BOM fijado).

## 4. Movimiento

- Entrada de la lámina de Inicio: subida suave única al abrir la pestaña (≤300ms, no se repite en recomposiciones).
- Check de completada con spring y vuelo de monedas: existentes, se conservan.
- Progreso de misión/XP: tween de valor ya existente.
- Botones: presión 0.97 + ripple (≤150ms). Sin loops decorativos nuevos. Movimiento reducido (harness y preferencia del sistema): estados finales directos.

## 5. Eliminación del 3D (alcance exacto)

- Borrar `ui/components/Scene3DCharacter.kt` y `app/src/main/assets/models/*.glb` (Rogue/Knight/Mage/Barbarian).
- Quitar dependencia `sceneview` de `gradle/libs.versions.toml` y `implementation(libs.sceneview)` en `app/build.gradle.kts`; revisar el `jvmTarget 21`/`toolchain` que solo exigía SceneView y dejarlo solo si otra dependencia lo requiere (si sobra, volver a 17 y decirlo).
- Quitar `LocalUse3DCharacter` de `PixelTheme.kt` y sus usos en el harness de tests (`provides false`) — los humos dejan de necesitar Filament desactivado.
- En `HomeScreen`: quitar el hueco del personaje, el estado de animación transitoria (`transientAnimationName`, mapeo Idle/Jump/Hit/Death/Lie), la insignia de accesorio sobre el escenario y el parámetro `modelAsset`. Se conserva `celebrateKey` (vuelo de monedas).
- `PixelCharacter` (muñeco pixel de reserva): si tras la limpieza queda sin usos fuera de previews, se borra con su preview; si algún preview lo referencia, se decide en el plan y se documenta.
- Resultado esperado: APK notablemente menor (Filament nativo fuera); medir tamaño antes/después con `assembleDebug` y anotarlo en el informe de cierre.
- Dominio intacto: `CosmeticCatalog` conserva atuendos/accesorios y sus modelos como datos (la referencia `modelAsset` queda sin uso visual; no se toca dominio en este trabajo).

## 6. Accesibilidad

- Todo lo del spec anterior sigue vigente: contraste ≥4.5:1 (texto) y ≥3:1 (iconos/bordes) en ambos temas **incluyendo el cristal sobre la escena** — el test de contraste añade pares cristal-sobre-el-color-de-escena más claro (cielo diurno claro / luna oscura) componiendo el alpha real de los paneles.
- Targets ≥48dp, focos/orden intactos, textos de los humos sin cambios (la elipsis del chip de racha conserva el texto completo en semántica).
- Safe areas: la barra flotante y la lámina respetan insets; el contenido scrolleable no queda oculto tras la barra (padding inferior ≥ altura de barra + 12dp).
- Verificación de tamaños: 411dp ×1.0, 320dp con fuente ×1.3 (captura Robolectric), y en emulador con ambos temas.

## 7. Verificación y cierre

- Suite completa en verde (135 tests; los humos solo regeneran capturas — se releen todas, claro y oscuro).
- `probador-dispositivo`: emulador en oscuro y claro — Inicio sin personaje (escena + lámina, completar misión y ver check/monedas), Mercado, Mercado negro, Configuración, Calendario, Estadísticas; sin solapes ni textos cortados.
- `revisor`: estático — sin hex fuera de tema/escenas, sin cambios de lógica/textos, 3D realmente eliminado (grep `SceneView|sceneview|LocalUse3DCharacter|models/` en `app/src/main` vacío salvo dominio), test de contraste cubre cristal sobre escena.
- Commit verificado en `desarrollo` + push. La fusión a `main` (`v0.6`, que ya incluía la revisión de la Fase 5 pendiente del usuario) sigue esperando su visto bueno en el Pixel físico.

## 8. Fuera de alcance

- Nuevas pantallas, cambios de dominio/datos/textos, preview 2D de atuendos, recuperación del scrim M5, y cualquier resto de la pasada de perfeccionamiento (economía, toolchain) salvo lo que la retirada de SceneView toque en build.
