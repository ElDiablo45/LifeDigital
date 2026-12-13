# «Aldea viva» — rediseño total de interfaces y eliminación del 3D: especificación

> Estado: **aprobada por el usuario el 2026-12-12** (concepto A sin personaje, doble tema). **Actualización 2026-12-12 (segunda)**: a petición del usuario se integra **Material Design 3** y se trabaja con tres skills a la vez — `mobile-android-design` (Material 3 + Compose), `mobile-app-ui-design` (filosofía premium tipo Duolingo/Airbnb) y `ui-ux-pro-max` (datos + checklist) — con acabado y accesibilidad de grado profesional («de empresa») en botones, interfaces y menús (ver §2.1 y §6). Pendiente revisión del usuario de este documento antes del plan de implementación.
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

### 2.1 Material Design 3 y acabado profesional (actualización con las tres skills)

- **Roles M3 completos en ambos esquemas** (`mobile-android-design`): además de los tokens actuales, se definen y usan los pares contenedor/sobre-contenedor de M3 — `primary/primaryContainer`, `secondary/secondaryContainer`, `tertiary/tertiaryContainer` (el dorado de juego vive como terciario), `error/errorContainer` (castigos y avisos de peligro), `surfaceContainerLow/High` (niveles tonales de los paneles de cristal y la lámina) y `surfaceInverse` donde la escena lo exija. Nada de hex en pantallas: todo el color pasa por `MaterialTheme.colorScheme` o por los tokens semánticos de §2.
- **Sin dynamic color** (desviación deliberada de la recomendación por defecto de la skill): la paleta de marca y las escenas ilustradas necesitan valores controlados para el test de contraste y la identidad; el color dinámico del fondo de pantalla rompería ambas. Registrado para que nadie lo «arregle» sin decidirlo.
- **Navegación M3**: la barra inferior flotante sigue el patrón `NavigationBar` de M3 — indicador activo en pastilla `secondaryContainer`, icono + etiqueta siempre visibles (nunca icono solo), estado seleccionado expuesto a accesibilidad, targets ≥48dp, orden de foco = orden visual. Los menús y diálogos usan componentes M3 (`AlertDialog`, `ModalBottomSheet` para la lámina de Inicio si el gesto lo permite sin romper los humos; si no, panel fijo equivalente con la misma jerarquía).
- **Principios `mobile-app-ui-design` aplicados**: jerarquía clara por pantalla (un elemento manda: en Inicio, la lámina de encargos; la escena adorna); acciones primarias en la **zona del pulgar** (abajo, sobre la lámina); regla de color 60/30/10 (60 % neutral/escena, 30 % superficies y texto, 10 % acentos de acción); espaciado en rejilla de 8 (ya es el sistema `PixelSpacing`); **momento pico** = completar una misión (check con spring + vuelo de monedas + saldo ya existente) y **cierre** = la cabecera de la lámina afirma el progreso del día con los datos que ya hay (sin textos nuevos obligatorios: si se añade una afirmación, será solo presentación sobre estado existente y los humos deberán seguir verdes).
- **Accesibilidad de grado profesional** (checklist `pro-rules.md` de `ui-ux-pro-max` + reglas de la skill Android de la casa): todos los botones con nombre accesible y estado (deshabilitado real con semántica, jamás «parece botón pero no hace nada»); iconos decorativos ocultos del árbol de accesibilidad junto a texto visible; menú/diálogos con orden de foco correcto y sin trampas de foco; contraste ≥4.5:1 texto y ≥3:1 iconos/bordes **incluidos los pares contenedor M3 y el cristal sobre la escena** (test ampliado); targets ≥48dp; tamaños de texto del sistema sin recortes (verificación 320dp + fuente ×1.3); movimiento reducido respetado.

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
- `revisor`: estático — sin hex fuera de tema/escenas, sin cambios de lógica/textos, 3D realmente eliminado (grep `SceneView|sceneview|LocalUse3DCharacter|models/` en `app/src/main` vacío salvo dominio), test de contraste cubre cristal sobre escena y pares contenedor M3, semántica de navegación/botones M3 correcta.
- Commit verificado en `desarrollo` + push. La fusión a `main` (`v0.6`, que ya incluía la revisión de la Fase 5 pendiente del usuario) sigue esperando su visto bueno en el Pixel físico.

## 8. Iconos de librería, barra sin letras y Perfil (actualización 2026-12-13, aprobada por el usuario)

- **Librería: Material Symbols icono a icono** (recomendación oficial de Google frente a `material-icons-extended`, retirada y enorme): se descargan como vector drawables a `res/drawable/` solo los iconos usados, estilo Rounded, rellenos donde el significado lo pide (corazón, fuego, moneda). Sin dependencia nueva ni peso en la APK.
- **Barra inferior solo iconos**: Inicio (`home`), Mercado (`storefront`), Mercado negro (`dark_mode`) y **Perfil** (`person`, destino nuevo). Sin texto visible; cada destino conserva su nombre en `contentDescription` y el estado seleccionado en semántica. La pastilla activa se mantiene. Los humos pasan a tocar la barra por `contentDescription` (los textos dentro de las pantallas no cambian).
- **HUD con iconos de librería**: corazones = `favorite` (relleno rojo / contorno para vacíos); moneda = `monetization_on` junto a la cifra; **fuego de racha** = `local_fire_department` con los días junto a las monedas — desaparece el chip de texto «Racha: N días» de la fila 2 (quedan Nivel + XP), conservando la semántica «Racha: N días» en el segmento del fuego y las cotas anti-desborde B1 en lo que quede.
- **Perfil (pantalla nueva, la única excepción pedida a «solo pantallas existentes»)**: tarjeta del jugador (nivel y XP, monedas con icono, fuego con días de racha, corazones), sección «Equipado» con el atuendo y el accesorio actuales por icono+nombre (o «Sin accesorio equipado»), y accesos a Estadísticas, Calendario y Configuración reutilizando la navegación existente. Sin avatar (decisión anterior intacta): los cosméticos se representan con su icono, que es donde la ropa sin preview gana representación.
- **Tienda**: en esta pasada solo se sustituyen iconos «raros» por equivalentes de la librería donde el hueco es el mismo (escudo, reloj de arena, café, semilla, paraguas, frasco, tienda, mochila…). El **rediseño completo de cómo se ven los ítems de la tienda y las misiones queda para la referencia que pasará el usuario** a continuación; esta actualización no lo prejuzga.

## 9. Tienda por rarezas (actualización 2026-12-13, aprobada con tabla del usuario)

Estilo de referencia del usuario (capturas de cartas de objeto de juego): filas anchas oscuras con **borde resplandeciente del color de la rareza**, icono blanco grande, chip de rareza, nombre, precio con moneda dorada y etiqueta «Nuevo» verde con check. Al tocar una fila se abre el **detalle** en la misma tarjeta grande: icono, rareza, nombre, descripción, precio + límite y botón Comprar dentro.

- **Rarezas (tabla del usuario, literal):** Básico ⚪ — Dado del destino (15), Reloj de arena (20) · Común 🟢 — Café del granjero (25), Botas ligeras (25) · Rara 🔵 — Semilla misteriosa (35), Escudo (40) · Épica 🟣 — Paraguas de racha (50), Frasco de vida (60) · Legendaria 🟠 — Día de acampada (80). Colores tokenizados en el tema (blanco/verde/azul/morado/naranja); el texto de los chips en oscuro sobre el color para ≥4.5:1. El mapeo vive solo en la UI (enum en capa de presentación); dominio intacto.
- **Ropa y estilo**: mismas filas/detalle con su nivel requerido en el detalle; rareza provisional por precio (Mochila Rara, Caballero/El Sombrero Épica, Bárbaro/Mago Legendaria) hasta que el usuario la ajuste.
- La tarjeta destacada del Escudo desaparece como banner separado: el Escudo es una fila Rara más. El Inventario adopta la misma tarjeta oscura con borde de rareza, conservando Usar/Equipar.
- «Nuevo» conserva su regla actual de aparición; cambia el aspecto (píldora verde con check).
- Las **misiones** no se tocan en esta actualización: el usuario pasará su referencia y se les aplicará este lenguaje entonces.

## 10. Fuera de alcance

- Nuevas pantallas más allá de Perfil, cambios de dominio/datos/textos de pantalla, preview 2D de atuendos con avatar, recuperación del scrim M5, y cualquier resto de la pasada de perfeccionamiento (economía, toolchain) salvo lo que la retirada de SceneView toque en build. El rediseño de ítems de tienda y tarjetas de misión se hará con la referencia del usuario (§8, última viñeta).
