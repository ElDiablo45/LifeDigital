# Inicio con personaje propio y contadores — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (proyecto: `logica-juego` datos, `interfaz-pixel` UI). Steps use checkbox (`- [ ]`) syntax.

**Goal:** Hueco superior en Inicio para la imagen que el usuario coloque en Configuración (sin personajes de serie), icono propio de misión con check verde al completar y contador hechas/totales en Diarias, Semanales y Mensuales.

**Architecture:** Nueva tabla singleton `settings` (BD v7) con `characterImagePath`; la UI copia el contenido elegido a `filesDir` y guarda la ruta; Inicio decodifica con downsampling. Contadores e icono de completada son presentación pura desde el estado ya cargado.

**Spec:** `docs/superpowers/specs/2026-12-13-inicio-personaje-contadores-design.md`.

## Global Constraints

- Sin personajes incluidos ni dibujados: si no hay imagen, hueco vacío.
- Sin red, sin permisos nuevos (el picker del sistema no pide almacenamiento). Imagen siempre en almacenamiento interno.
- Dominio solo gana la persistencia de la ruta (Task 1); reglas de juego intactas. Migración 6→7 sin fallback destructivo, con cadena 1→…→7 registrada.
- Textos de pantallas intactos salvo los nuevos de la sección Personaje («Personaje», «Elegir imagen», «Quitar imagen», «Sin imagen») y el formato de cabeceras con contador.

---

### Task 1: Persistencia de la imagen (logica-juego)

**Files:**
- Modify: `data/db/AppDatabase.kt` (versión 7 + `MIGRATION_6_7`), `data/AppContainer.kt` (cadena completa), `domain/GameRepository.kt`
- Create: `data/entity/AppSettingsEntity.kt`, `data/dao/AppSettingsDao.kt`
- Modify: `data/repository/RoomGameRepository.kt` (+ mapper si procede)
- Test: `data/RoomGameRepositoryFase5Test.kt` o archivo nuevo `RoomGameRepositoryPersonajeTest.kt`

**Interfaces (exactas):**
- `GameRepository`: `val characterImagePath: Flow<String?>` y `suspend fun setCharacterImagePath(path: String?)`.
- Tabla `settings`: `id INTEGER PK` (singleton 1), `characterImagePath TEXT` (nullable). Migración 6→7 crea la tabla; la fila se crea al leer/escribir (upsert), nunca hace falta sembrar para que el Flow emita `null` por defecto.

- [ ] **Step 1: Tests (rojo)**: repo con BD en memoria — por defecto `characterImagePath` emite `null`; guardar una ruta y releerla; poner `null` (quitar) y releer `null`; migración 6→7 con BD en fichero (datos de jugador/misión previos conservados, `settings` vacía o con null) y cadena 1→7.
- [ ] **Step 2:** Implementa entidad/DAO/migración/repo siguiendo el patrón de `CosmeticState` (singleton, upsert). Las mutaciones siguen el patrón del repo (liquidación previa si esa es la convención de las mutaciones de estado; si `setCharacterImagePath` es ajuste cosmético sin efecto de juego, documéntalo en el KDoc y sé consistente con `equipCosmetic`).
- [ ] **Step 3:** Suite de datos/dominio verde (`--tests "com.dblife.app.data.*" --tests "com.dblife.app.domain.*"` + completa sin regresiones en humos: la interfaz nueva no rompe firmas existentes). Registra `MIGRATION_6_7` en los tests de migración antiguos solo si hace falta compilarlos (como en la v6) y repórtalo.
- [x] **Step 4: Informe** (sin commit). **Hecha**: tabla `settings` singleton (BD v7, cadena 1→…→7), `characterImagePath`/`setCharacterImagePath` con liquidación previa (decisión documentada y fijada por test), 6 tests nuevos (142 en total) y migraciones antiguas registradas sin cambiar aserciones.

### Task 2: UI — hueco de personaje, sección en Configuración, icono y contadores (interfaz-pixel)

**Files:**
- Create: `ui/components/CharacterImage.kt` (carga con downsampling: `produceState`+IO, `BitmapFactory` con `inSampleSize` hasta ≤1024px, `asImageBitmap()`, null si falla)
- Modify: `ui/screens/HomeScreen.kt`, `ui/screens/ConfigScreen.kt`
- Test: humo nuevo o extensión del de Fase 2 (Inicio con imagen sembrada en el test vía `setCharacterImagePath` sobre un fichero temporal del test, y contador visible)

**Interfaces:**
- Consume: `repository.characterImagePath` / `setCharacterImagePath` de Task 1.
- Produce: hueco de personaje en cabecera de Inicio (alto reservado ~168dp, imagen `ContentScale.Fit`, `contentDescription = "Tu personaje"` si hay imagen; vacío si no), sección «Personaje» en Configuración con previsualización y botones «Elegir imagen» (picker `GetContent`/`PickVisualMedia` sin permisos) y «Quitar imagen», y contadores «N/M» en las cabeceras Diarias/Semanales/Mensuales. Icono de misión: pendiente = icono propio (`PixelMissionIcon` actual); completada = check verde en círculo (Lucide check en círculo de color `Success`) conservando píldora «✓ Hecha».

- [ ] **Step 1:** `CharacterImage` (decodificación segura) + hueco en Inicio entre la fila de nivel/XP y los accesos, sin mover textos/semántica existentes.
- [ ] **Step 2:** Sección Personaje en Configuración: al elegir imagen, copia el stream a `filesDir/character_image.<ext>` (sobreescribe la anterior y borra la antigua si el nombre cambia), guarda la ruta absoluta y muestra la previsualización; quitar borra el fichero y pone `null`. Errores honestos en texto visible si la copia/lectura falla (sin genéricos nuevos de dominio).
- [ ] **Step 3:** Icono de completada con check verde y contadores por sección calculados en presentación (hechas = misiones de la frecuencia con estado completado en el periodo actual tal como ya se pinta cada fila; totales = nº de misiones de la frecuencia).
- [ ] **Step 4:** Suite completa verde (136 tests) y capturas: Inicio con imagen (temporal sembrada en test), contador en cabeceras, Configuración con sección Personaje. Si el humo nuevo exige tocar aserciones viejas más allá del contador, dilo antes de tocarlas.
- [x] **Step 5: Informe** (sin commit). **Hecha**: `CharacterImage` con downsampling, hueco de 168dp en Inicio, sección Personaje con picker sin permisos (compacta en fila a propósito), check verde al completar y contadores N/M con semántica completa; humo nuevo `FasePersonajeContadoresSmokeTest` (143 tests).

### Task 3: Verificación paralela y cierre

- [x] `probador-dispositivo`: emulador — Inicio con hueco vacío; Configuración → Personaje: elegir una imagen si el emulador ofrece galería (si no, sembrar el fichero en los datos de la app del emulador vía run-as y decirlo), verificar que aparece en Inicio, quitarla y verificar el hueco vacío; contadores con misiones completadas/pendientes; completar una misión y ver el check verde. **PASA** con picker real del sistema (imagen sembrada solo en la galería desechable del emulador): aparece en Inicio sin deformar, persiste tras relanzar, y al quitarla desaparece el fichero; contadores 1/7→2/7 al completar verificados.
- [x] `revisor`: estático — migración 6→7 y cadena completas, sin permisos nuevos en el manifiesto, sin red, textos/reglas intactos, imagen siempre en almacenamiento interno. **APTO** (sin bloqueantes; menores M1/M2 corregidos después: nombre único por copia + temporal seguro).
- [x] Correcciones, suite verde, commit verificado en `desarrollo` + push (sin `gradle.properties`). Instalar en el Pixel del usuario por WiFi si está alcanzable.
