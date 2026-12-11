# Fase 1 — Versión jugable: plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use `subagent-driven-development` o `executing-plans`. Pasos con checkbox para seguimiento.

**Goal:** Crear una misión manual, completarla y recibir 10 monedas una sola vez por periodo, con guardado en Room y la app ya vestida en pixel art (Inicio, muñeco básico, barra inferior).

**Architecture:** Un módulo `:app`. Dominio puro y testeable sin Android (`Periods`, recompensas, decisión idempotente de completado) sobre interfaces de repositorio; Room persiste con UNIQUE(missionId, periodKey); Compose pinta desde un estado en memoria cargado del repositorio. Reloj inyectable `Clock` en todo el dominio.

**Tech Stack:** Gradle 8.13 (Wrapper), AGP 8.13.2, Kotlin 2.2.21 + KSP 2.2.21-2.0.5, Compose BOM 2025.12.01, Room 2.8.4, kotlinx-coroutines 1.10.2. minSdk 26 / compileSdk 36 / targetSdk 36. Sin WorkManager ni Health Connect en esta fase (Fase 4).

**Spec:** `docs/PLAN.md` (§2 arquitectura, §3 modelo de datos, §4 reglas, §5 pantallas, §6 Fase 1).

## Global Constraints

- Paquete `com.dblife.app`, nombre visible «dbLife», vertical, todo en español, sin red ni cuentas.
- Todos los números del juego solo en `core/GameConfig.kt`; recompensa diaria 10 monedas (única por periodo).
- Reloj inyectable: prohibido el reloj del sistema en el dominio. Idempotencia: ningún premio dos veces.
- Solo el agente principal commitea/pushea (en `desarrollo`). Cada tarea pasa por `revisor` + compilar + tests.

---

### Task 1: Scaffold del proyecto (agente principal)

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts` (raíz), `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/*`, `gradlew`, `gradlew.bat`
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `styles.xml` (tema sin ActionBar), `app/src/main/res/drawable/ic_launcher_foreground.xml` + `mipmap-anydpi-v26/ic_launcher.xml`
- Create: `local.properties` (solo local, gitignored) con `sdk.dir`

**Interfaces:** ninguna de dominio todavía. Entregable: `gradlew assembleDebug` compila un MainActivity vacío.

- [x] Generar Wrapper con Gradle 8.13 descargado en temporal (JAVA_HOME = JBR 21 de Android Studio).
- [x] `.\gradlew.bat --version` y `assembleDebug` en verde con la Activity vacía. (Hecho: BUILD SUCCESSFUL, APK vacío; AGP instaló solo platform 36 y build-tools 35.)

### Task 2: Tests del dominio en rojo (agente principal, TDD)

**Files:**
- Create: `app/src/test/java/com/dblife/app/core/FakeClock.kt`
- Create: `app/src/test/java/com/dblife/app/domain/PeriodsTest.kt`
- Create: `app/src/test/java/com/dblife/app/domain/MissionCompletionTest.kt`

**Interfaces (contrato que se implementa en Task 3):**
- `Clock` con `today(): LocalDate` y `now(): Instant` (core/AppClock.kt).
- `Periods.periodKey(date: LocalDate, frequency: MissionFrequency): String` — diaria `yyyy-MM-dd`, semanal `yyyy-'W'ww` lunes-domingo ISO, mensual `yyyy-MM`.
- Decisión de completado: función pura que, dado (misión, completadaEstePeriodo, progreso) devuelve si al sumar 1 se completa y cuántas monedas premia (10 diaria la primera vez; 0 si ya estaba completada).

- [x] Escribir los tests y ejecutarlos: deben FALLAR porque el dominio no existe (rojo verificado: compileDebugUnitTestKotlin FAILED con unresolved references Clock/GameConfig/Periods/policy).

### Task 3: Dominio + Room (subagente `logica-juego`)

**Files:**
- Create: `core/GameConfig.kt`, `core/AppClock.kt`
- Create: `domain/Periods.kt`, `domain/Models.kt` (MissionFrequency, Mission, Player, CompletionOutcome…), `domain/MissionService.kt`
- Create: `data/db/AppDatabase.kt` + Converters, `data/entity/` (PlayerStateEntity, MissionEntity, MissionCompletionEntity UNIQUE(missionId, periodKey)), `data/dao/`, `data/repository/` (interfaces + impl. Room)
- Test: los de Task 2 en verde.

**Interfaces producidas para UI:** repositorios con `Flow<List<Mission>>`, `Flow<Player>`, `suspend fun createMission(...)`, `suspend fun addProgress(missionId, delta)` idempotente que devuelve `CompletionOutcome(coinsAwarded:Int, justCompleted:Boolean)`.

- [x] Implementar hasta verde; `testDebugUnitTest` OK. Sin tocar `ui/` ni `system/`. (Hecho por `logica-juego`, commit `e4f5353`.)

### Task 4: UI pixel de Inicio (subagente `interfaz-pixel`)

**Files:**
- Create: `MainActivity.kt`, `LifeDigitalApp.kt` (contenedor manual), `ui/theme/` (paleta cálida pueblo/granja + fuente pixel con tildes/ñ si el TTF las trae), `ui/components/` (PixelCharacter Canvas con respiración, PixelBackground, corazones/monedas), `ui/screens/HomeScreen.kt` (misiones del periodo, progreso, botón +1/completar, formulario de misión nueva: nombre, frecuencia, objetivo, icono de catálogo), `ui/screens/PlaceholderScreens.kt` (Mercado y Mercado negro: «Próximamente», cerrados en Fase 1) y barra inferior Inicio/Mercado/Mercado negro.

**Interfaces consumidas:** las de Task 3. Entregable: crear una diaria → «+1» hasta el objetivo → salta la celebración y +10 monedas una sola vez; reabrir la app conserva monedas/misiones.

- [x] `assembleDebug` OK sin tocar `domain/` ni `data/`. (Hecho por `interfaz-pixel`; verificado por el agente principal.)

### Task 5: Revisión y cierre (agente principal + `revisor`)

- [x] `revisor` revisa el diff completo de la fase, busca trampas (doble premio, reloj del sistema en dominio) y ejecuta `testDebugUnitTest` + `assembleDebug`. (APTO, 0 bloqueantes; lint 0 errores.)
- [x] Corregir hallazgos bloqueantes y re-revisar. Si queda algo sin probar en dispositivo, decirlo. (Sin bloqueantes; menores M1–M5 corregidos por el agente principal y reverificados con tests+lint.)
- [ ] Commit verificado en `desarrollo` y `push`. Explicar al usuario cómo probarla en el Pixel 9 y esperar su visto bueno. (Commit en curso; queda la prueba en dispositivo del usuario.)

