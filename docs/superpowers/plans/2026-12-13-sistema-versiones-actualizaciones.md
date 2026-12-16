# Sistema de versiones y aviso de actualización — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Versión visible en la app y popup opcional de «nueva versión disponible» al abrir, comparando contra un manifiesto público en el repo (con `versionCode` monotónico y actualizaciones in-place que conservan los datos).

**Architecture:** `settings` en BD v9 guarda `lastUpdateCheckEpochMs` + `dismissedUpdateVersionCode`; `android-sistema` baja el manifiesto con HttpURLConnection (sin dependencias) y compara contra `BuildConfig.VERSION_CODE`; la UI muestra el diálogo (botones «Más tarde»/«Actualizar» → navegador). El versionado (`versionCode`/`versionName`) se sube en cada release desde `app/build.gradle.kts`.

**Spec:** `docs/superpowers/specs/2026-12-13-sistema-versiones-actualizaciones-design.md`.

## Global Constraints

- Único uso de red de la app: GET al manifiesto público al abrir, máx. 1 vez/24 h, sin datos del usuario, fallo silencioso siempre. Nada de cuentas, telemetría ni servidor propio.
- Actualizar conserva datos: misma firma + versionCode mayor + Room migra solo. Prohibido repetir el error de la clave distinta sin avisar.
- El repo pasa a público (autorizado por el usuario): ningún secreto puede entrar nunca (revisor lo verifica en el diff del manifiesto).
- El agente principal commitea/pushea y ejecuta la publicación (repo público + manifiesto + release) en la Task 4.

---

### Task 1: Estado del chequeo en BD v9 (logica-juego)

**Files:**
- Modify: `data/entity/AppSettingsEntity.kt`, `data/db/AppDatabase.kt` (v9 + `MIGRATION_8_9`), `data/AppContainer.kt`, `domain/GameRepository.kt`, `data/repository/RoomGameRepository.kt`
- Test: ampliar `RoomGameRepositoryPersonajeTest.kt` o clase nueva homóloga; registrar `MIGRATION_8_9` en tests de migración antiguos si compilarlo lo exige.

**Interfaces (exactas):**
- Columnas nuevas en `settings`: `lastUpdateCheckEpochMs INTEGER NOT NULL DEFAULT 0`, `dismissedUpdateVersionCode INTEGER NOT NULL DEFAULT 0`.
- Dominio: `AppSettings` (o los dos valores sueltos en la interfaz si encaja mejor con el patrón actual — decide siguiendo `characterImagePath` y dilo): `val lastUpdateCheckEpochMs: Flow<Long>`, `val dismissedUpdateVersionCode: Flow<Int>`, `suspend fun setLastUpdateCheckEpochMs(value: Long)`, `suspend fun setDismissedUpdateVersionCode(code: Int)`.
- `setCharacterImagePath` y el resto de `settings` no cambian de comportamiento (la fila singleton se sigue creando al vuelo; las columnas nuevas con defaults no exigen fila previa).

- [ ] **Step 1: Tests (rojo)**: defaults 0/0 sin fila; guardar y releer el timestamp y el descartado (incl. sobrescritura); migración 8→9 con fichero real (settings con ruta de personaje conservada, columnas nuevas a 0) y cadena 1→9 si el patrón lo permite.
- [ ] **Step 2:** Implementa entidad/migración/repo siguiendo el patrón de `characterImagePath` (upsert singleton; liquidación previa según la convención que ya fijó esa función — sé consistente y documenta).
- [x] **Step 3:** Suite datos/dominio verde y completa sin regresiones. Informe (sin commit). **Hecha**: BD v9 con `lastUpdateCheckEpochMs`/`dismissedUpdateVersionCode` en `settings` (159 tests; migración registrada en los tests antiguos, con la única expectativa de columnas de `settings` actualizada a las 4 columnas vigentes).

### Task 2: Versionado visible y bump (agente principal)

- [ ] Sube en `app/build.gradle.kts`: `versionCode = 2`, `versionName = "0.7.0"` (primera versión con el sistema; las releases de `v0.6` e anteriores iban con código 1). Commit propio verificado compilando (`assembleDebug` y el `aapt`/dump del APK muestran 0.7.0/(2)).

### Task 3: Chequeo de actualización + popup (android-sistema + interfaz-pixel)

**Files:**
- Create: `system/update/UpdateChecker.kt` (fetch + parseo + decisión, con fetcher inyectable para tests)
- Modify: `app/src/main/AndroidManifest.xml` (permiso INTERNET sin el `tools:node="remove"` para INTERNET; el resto de retiradas se quedan), `ui/LifeDigitalShell.kt` (disparo al abrir + diálogo), `ui/screens/ProfileScreen.kt` (pie con versión visible)
- Test: unidad JVM del comparador/throttle/descartado con fetcher falso; humo UI del popup con un manifiesto falso inyectado si la arquitectura lo permite sin red (si el fetcher es un parámetro del shell para tests, mejor).

**Interfaces:**
- `UpdateChecker`: `suspend fun fetchLatest(): UpdateInfo?` con `data class UpdateInfo(latestVersionCode: Int, latestVersionName: String, downloadUrl: String, releaseNotes: String)`; decisión pura testeable: `fun shouldShowUpdate(installedVersionCode: Int, lastCheckEpochMs: Long, dismissedVersionCode: Int, info: UpdateInfo?, nowEpochMs: Long): Boolean` = info != null && latest > installed && latest > dismissed && now - lastCheck >= 24h (o lastCheck == 0). Parseo defensivo (cualquier campo raro → null).
- Shell: `LaunchedEffect(Unit)` una vez por sesión en la entrada normal (no en onboarding): si toca chequeo, lanza el fetch en IO, guarda `lastUpdateCheck`, y si `shouldShowUpdate` muestra el diálogo profesional centrado («Nueva versión disponible», `v<latestVersionName>`, notas, «Más tarde» → guarda descartado; «Actualizar» → Intent VIEW a downloadUrl).
- Perfil: línea al pie de la tarjeta del jugador «dbLife v<versionName> · código <versionCode>» desde BuildConfig (en tests, el valor de debug).

- [ ] **Step 1: Tests del comparador (rojo→verde)**: sin info no muestra; misma versión no muestra; descartada no muestra; throttle 24h (recién comprobado no repite, pasado el plazo sí); última comprobación en 0 siempre comprueba.
- [ ] **Step 2:** `UpdateChecker` con HttpURLConnection (timeout ≤5s, solo https, cierre correcto) + interfaz inyectable mínima para el fetcher.
- [ ] **Step 3:** Manifiesto: permiso INTERNET, disparo en shell con la guarda de setup completado, diálogo y persistencia del descartado/último chequeo, versión visible en Perfil.
- [ ] **Step 4:** Suite completa verde (151+ tests) y capturas del popup (con manifiesto falso inyectado en el humo: diálogo centrado legible con botones) + pie de Perfil con la versión. Informe (sin commit).

### Task 4: Publicación (agente principal)

- [x] Repo público: `gh repo edit ElDiablo45/LifeDigital --visibility public` (autorizado por el usuario) y verificación de que no hay secretos en el repo (revisor ya lo ha ido confirmando por diffs; hacer una pasada final rápida de grep de patrones de secreto sobre el árbol publicado).
- [x] Manifiesto inicial en `main:update-manifest.json` apuntando a la release de prueba `v0.7` (tag + release con APK código 2 construida desde `desarrollo` y subida como asset `dblife-v0.7.0.apk`), para poder probar el popup de punta a punta.
- [x] `probador-dispositivo`: instalar la build código 1 (v0.6) en el emulador, abrir → tras el chequeo debe salir el popup de la 0.7.0. «Más tarde» → no reaparece al relanzar; reiniciar el chequeo forzando el timestamp (o reinstalando la 0.7.0) → entra directo y Perfil muestra `v0.7.0 · código 2`, **con los datos de juego intactos** (verificar misiones/monedas previas). **PASA E2E** (con la secuencia real 2→3: popup 0.7.1 sobre la 0.7.0, «Más tarde» persistente vía BD, «Actualizar» abre Chrome en la descarga sin descargar, e instalación de la 0.7.1 encima conservando nombre/misiones/monedas y pie «dbLife v0.7.1 · código 3» en Perfil).
- [x] `revisor`: estático — permiso INTERNET justificado y único uso de red, sin datos del usuario en el chequeo, manifiesto sin secretos, versionado correcto.
- [x] Commit + push de lo que quede en `desarrollo` y merge a `main` como **`v0.7`** solo tras visto bueno del usuario probando su Pixel.

### Fuera de este plan

- GitHub Pages (spec/plan propio, siguiente iteración), Play Core In-App Updates (solo si algún día se publica en Play Store), comprobar actualizaciones en segundo plano con WorkManager (el chequeo al abrir basta).
