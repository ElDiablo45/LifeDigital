# Configuración inicial guiada — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (proyecto: `logica-juego` datos, `interfaz-pixel` UI, `android-sistema` solo si el permiso/lo necesita el paso de notificaciones). Steps use checkbox (`- [ ]`) syntax.

**Goal:** Asistente de primera ejecución por pasos (bienvenida, nombre, notificaciones, misiones, castigos, caprichos, resumen) con mínimos obligatorios, que sustituye al aviso suelto de Configuración.

**Architecture:** El shell muestra `OnboardingScreen` cuando `!player.setupCompleted` (sin barra inferior); cada paso guarda al momento vía repositorio (modo inicial libre ya vigente). El nombre persiste en BD v8 (`player.displayName`) y se muestra en Inicio («Hola, X») y Perfil. Plantillas = filas marcables que crean/borran con los métodos existentes.

**Spec:** `docs/superpowers/specs/2026-12-13-configuracion-inicial-design.md`.

## Global Constraints

- Mínimos para avanzar: nombre no vacío (paso 2) y ≥1 misión, ≥1 castigo y ≥1 capricho antes del resumen. Sin botón de saltar todo.
- Sin permisos nuevos en el manifiesto: el permiso de notificaciones se pide con el helper ya existente (flujo Fase 4) solo al pulsar «Activar notificaciones».
- Textos existentes intactos salvo: «Hola, <nombre>» en Inicio, nombre en Perfil, textos propios del asistente y el renombre ya hecho. La regla lunes→martes no cambia (el asistente solo vive con `setupCompleted == false`).
- El agente principal commitea/pushea; fuera del lote: `gradle.properties`.

---

### Task 1: Nombre del jugador en BD v8 (logica-juego)

**Files:**
- Modify: `domain/Models.kt` (`Player.displayName`), `domain/GameRepository.kt`, `data/entity/PlayerStateEntity.kt`, `data/db/AppDatabase.kt` (v8 + `MIGRATION_7_8`), `data/AppContainer.kt`, `data/repository/RoomGameRepository.kt` (+ mapper)
- Test: `data/RoomGameRepositoryPersonajeTest.kt` (ampliar) o archivo nuevo de onboarding; registrar `MIGRATION_7_8` en tests de migración antiguos si la compilación lo exige.

**Interfaces (exactas):**
- `Player.displayName: String = ""`.
- `suspend fun setPlayerDisplayName(name: String)` — recorta, `IllegalArgumentException` si queda vacío tras trim; sigue la convención de liquidación de mutaciones del repo (decisión documentada en KDoc como en CosmeticState/setCharacterImagePath).

- [ ] **Step 1: Tests (rojo)**: por defecto `displayName == ""`; guardar «Alex» recorta espacios y persiste/relee; nombre vacío/blancos lanza IllegalArgumentException sin tocar la BD; migración 7→8 con fichero real (datos v7 conservados, displayName vacío) y cadena 1→8 si el patrón lo permite.
- [ ] **Step 2:** Implementa modelo/entidad/migración/repo siguiendo el patrón de columnas añadidas en fases anteriores (default `''` en SQL y en dominio).
- [x] **Step 3:** Suite datos/dominio verde y completa sin regresiones (150 tests). Informe (sin commit). **Hecha**: BD v8 con `displayName`, setter con trim+validación+liquidación previa documentada, migración registrada en los tests antiguos sin tocar aserciones.

### Task 2: Asistente de configuración inicial (interfaz-pixel)

**Files:**
- Create: `ui/screens/OnboardingScreen.kt`
- Modify: `ui/LifeDigitalShell.kt` (puerta `!setupCompleted` → asistente sin barra; al terminar vuelve al shell normal), `ui/screens/HomeScreen.kt` (saludo «Hola, <nombre>» si no vacío), `ui/screens/ProfileScreen.kt` (nombre en la tarjeta del jugador), humos según navegación nueva.
- Reutiliza: diálogos/formularios de creación existentes (`NewMissionDialog` y los de castigos/caprichos en ConfigScreen) o extrae solo lo imprescindible; helper de permiso de notificaciones existente (Fase4UiHelpers); `finishInitialSetup()` existente.

**Interfaces:**
- Consume: `player.displayName`, `setPlayerDisplayName`, creación de misiones/castigos/caprichos y recordatorios existentes, `finishInitialSetup`.
- Produce: `OnboardingScreen(onFinished: () -> Unit)` con los 7 pasos del spec; plantillas de misiones (Leer 20 min diaria manual hoja; Beber 2 vasos diaria×2 manual agua; Caminar 8.000 pasos diaria HEALTH/STEPS paseo; Meditar 10 min diaria TIMER 10 sol; Entrenar 30 min semanal×1 manual estrella), castigos sugeridos y caprichos sugeridos (precio 50, límite semanal al marcar desde plantilla; el formulario propio permite precio/límite propios como en Configuración).

- [ ] **Step 1: Shell + pasos 1-2-7**: puerta por `setupCompleted`, Bienvenida, Nombre (validación con error junto al campo, Continuar deshabilitado sin texto), Resumen con conteos reales y «Empezar» → `finishInitialSetup` → Inicio.
- [ ] **Step 2: Notificaciones**: explicación, botón «Activar notificaciones» con el helper existente (muestra resultado honesto concedido/denegado sin bloquear), toggle «Recordatorio diario» con selector de hora por defecto 09:00 que al continuar crea el recordatorio general si está activo.
- [ ] **Step 3: Misiones/Castigos/Caprichos**: plantillas marcables (crear al marcar; desmarcar borra solo si se creó desde la plantilla en esta sesión y no tiene uso posterior — si el repo no permite borrar en modo inicial libre, desmarcar deselecciona sin borrar y dilo), formularios propios reutilizados, y Continuar deshabilitado hasta el mínimo de cada paso. Contadores visibles en cada paso («1 misión», «0 castigos…»).
- [ ] **Step 4:** Saludo en Inicio y nombre en Perfil. Humo nuevo `OnboardingSmokeTest`: BD fresca → asistente visible → sin nombre no avanza → nombre → notificaciones (directo, sin permiso real en Robolectric: continuar sin activar) → mínimo de cada paso con plantillas → resumen → Inicio con «Hola, X» y setupCompleted. Y regresión: con setupCompleted el shell abre directo en Inicio (los humos existentes lo cubren).
- [x] **Step 5:** Suite completa verde y capturas de cada paso leídas. Informe (sin commit). **Hecha**: asistente de 7 pantallas (bienvenida sin numerar + 6 pasos) con puerta en el shell, saludo en Inicio y nombre en Perfil; `LocalOnboardingBypass` solo en setups de humos (aserciones intactas); 151 tests.

### Task 3: Verificación paralela y cierre

- [x] `probador-dispositivo`: emulador con instalación limpia (desinstalar antes): recorrer el asistente entero (plantillas, nombre, denegar notificaciones si el emulador lo permite, mínimo y resumen), verificar que no se puede terminar sin mínimos, que al empezar manda la regla del lunes (banner en Configuración), y que una BD v7 ya configurada actualiza sin asistente y sin saludo si el nombre está vacío. **PASA** los 10 pasos (diálogo real de permiso concedido; rama toggle de recordatorio no ejecutada por elección del probador; menores: semántica de selección en filas y «Continuar» bajo el teclado a IME abierto).
- [x] `revisor`: estático — migración 7→8 y cadena, sin permisos nuevos, sin saltos del mínimo ni de la regla lunes→martes por el asistente, textos/semántica de los humos existentes intactos salvo el camino de navegación nuevo. **APTO** (menores M2/M3/M4/M6/M7 corregidos después; M1/M5 documentados).
- [x] Correcciones, suite verde, commit verificado en `desarrollo` + push (sin `gradle.properties`). Instalar en el Pixel del usuario por WiFi si está alcanzable (ojo: su BD actual ya tiene setupCompleted=true, así que no verá el asistente en esa instalación; para verlo tendría que borrar los datos de la app — avisar antes de hacerlo).
