# Fase 4 — Temporizador, Health Connect y recordatorios: plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use `subagent-driven-development` o `executing-plans`.

**Goal:** Misiones verificables por temporizador (solo completan al agotarse el tiempo, aunque se apague la pantalla) y por Health Connect (pasos/ejercicio, ignorando registros manuales, nunca marcables a mano); recordatorios por hora/misión y aviso de castigos a punto de vencer (< 24 h). Todo local, sin red.

**Architecture:** Dominio/datos primero (repositorio con interfaces de sistema inyectables y falsas en tests), luego capa `system/` (servicio en primer plano, alarmas, Health Connect real), luego UI. BD **v5** (migración 4→5).

**Spec:** `docs/PLAN.md` §3-§4 (temporizador/Health/recordatorios) y §6 Fase 4. Versiones: Health Connect `androidx.health.connect:connect-client:1.1.0` (estable; 1.2 va en alpha).

## Global Constraints

- Paquete `com.dblife.app`, textos en español. Reloj inyectable en dominio/datos; las interfaces de sistema se inventan en tests (nunca se toca el móvil del usuario para probar lógica).
- Antitrampas: `addProgress` manual sobre misiones TIMER/HEALTH **lanza** en el repo; el temporizador solo completa si `now >= endsAt`; Health ignora registros manuales.
- Solo el agente principal commitea/pushea. Cierre: `probador-dispositivo` en emulador Pixel_9 + `revisor` en paralelo.

---

### Task 1: Dominio/datos Fase 4 (logica-juego)

**Interfaces nuevas (exactas):**
- `enum HealthKind { STEPS, EXERCISE }`; `enum RecordingKind { ACTIVE, PASSIVE, MANUAL, UNKNOWN }`; `data class HealthSample(val value: Long, val recording: RecordingKind)` (pasos, o segundos de ejercicio); `fun interface HealthDataSource { suspend fun hasPermission(kind: HealthKind): Boolean; suspend fun readSamples(kind: HealthKind, from: Instant, to: Instant): List<HealthSample> }` (en `domain/`).
- `object HealthTotals { fun total(samples, kind): Long }` (suma excluyendo `MANUAL`; EXERCISE devuelve minutos = segundos/60).
- `enum TimerStatus { RUNNING, COMPLETED, CANCELLED }`; `data class TimerSession(id, missionId, startedAtEpochMs, endsAtEpochMs, status)`.
- `data class Reminder(id, missionId: Long?, missionName: String?, timeMinutesOfDay: Int, enabled: Boolean)`.
- `object ReminderTimes { fun nextTriggerEpochMs(after: Instant, zone: ZoneId, minutesOfDay: Int): Long }` (estrictamente posterior a `after`).
- `interface ReminderScheduler` (en `domain/`): `scheduleReminder(reminder, triggerEpochMs)`, `cancelReminder(id)`, `scheduleTimerFinish(sessionId, triggerEpochMs)`, `cancelTimerFinish(sessionId)`, `schedulePunishmentWarning(punishmentId, triggerEpochMs)`, `cancelPunishmentWarning(punishmentId)`. Implementación real en Task 2; en tests, falso que graba llamadas.
- `Mission` gana `timerMinutes: Int = 0` y `healthKind: HealthKind = STEPS`. `PendingPunishment` gana `warned: Boolean = false`.
- `GameRepository` además:
  - `val timerSessions: Flow<List<TimerSession>>` (RUNNING primero, luego recientes)
  - `val reminders: Flow<List<Reminder>>`
  - `suspend fun startTimer(missionId: Long): TimerSession` (valida TIMER y sin sesión RUNNING para esa misión; `endsAt = now + timerMinutes`; programa el fin vía scheduler)
  - `suspend fun cancelTimer(sessionId: Long): Boolean`
  - `suspend fun completeTimerSession(sessionId: Long): Boolean` (solo si RUNNING y `now >= endsAt`; al completar suma 1 de progreso con la misma lógica de recompensa que `addProgress`)
  - `suspend fun refreshHealthProgress(): Int` (nº de misiones sincronizadas; sin permiso/Health no cambia nada ni lanza)
  - `suspend fun addReminder(missionId: Long?, timeMinutesOfDay: Int): Long`, `suspend fun deleteReminder(id: Long): Boolean`, `suspend fun setReminderEnabled(id: Long, enabled: Boolean): Boolean`
  - `suspend fun consumePunishmentWarning(punishmentId: Long): Boolean` (true solo la primera vez que se avisa)
  - `createMission/updateMission` aceptan `timerMinutes: Int = 0, healthKind: HealthKind = STEPS` (con defaults para no romper llamantes Fase 1-3); `addProgress` lanza `IllegalArgumentException` en español si la misión no es MANUAL.

**BD v5 (migración 4→5):** `missions.timerMinutes INTEGER NOT NULL DEFAULT 0`, `missions.healthKind TEXT NOT NULL DEFAULT 'STEPS'`, `pending_punishments.warned INTEGER NOT NULL DEFAULT 0`, columnas equivalentes en `pending_config_changes`; tablas nuevas `timer_sessions` y `reminders`. Sin fallback destructivo; cadena 1→…→5 registrada.

**Liquidación/aviso:** en `settle`, tras expirar/generar, para cada castigo PENDING sin avisar: si faltan ≤ 24 h para su deadline → marcar aviso consumible vía scheduler con trigger inmediato; si falta más → programar alarma en (deadline − 24 h). El receiver (Task 2) llamará `consumePunishmentWarning` y solo notificará si devuelve true.

**Tests (Robolectric + fakes):** temporizador (start→complete antes de hora false sin progreso; a la hora completa y paga una vez; doble complete no repite; cancel no completa; start duplicado rechazado; addProgress manual en TIMER lanza), Health (fake source: pasos manuales excluidos, progreso fijado al total del periodo con tope, recompensa una vez al alcanzar objetivo, sin permiso no toca nada, ejercicio segundos→minutos), recordatorios (CRUD + scheduler recibe schedule/cancel con el instante de `ReminderTimes`; `nextTriggerEpochMs` hoy/tomorrow/zona explícita), migración 4→5 y cadena 1→5 conservando datos.

- [x] Tests data/dominio en verde; sin tocar `ui/` ni `system/`. (93 data+dominio, 97 con humos; interfaces HealthDataSource/ReminderScheduler con NoOp por defecto y cableado real en Task 2.)

### Task 2: Sistema Android (android-sistema)

**Files:** `system/health/AndroidHealthDataSource.kt`, `system/timer/TimerService.kt` + `TimerAlarmReceiver.kt`, `system/notify/ReminderAlarmReceiver.kt` + `PunishmentAlarmReceiver` (o uno solo con extras tipados), `system/notify/AndroidReminderScheduler.kt`, `system/notify/Notifications.kt` (canales), `AndroidManifest.xml` (permisos HC + alias + servicio FGS + receivers), `gradle/libs.versions.toml` (connect-client 1.1.0), cableado en `AppContainer` (el agente principal lo integra si el constructor cambia).

- **Health Connect:** `HealthConnectClient.getOrCreate(context)`, `getSdkStatus` (si no disponible → `hasPermission=false` y `readSamples=vacío`, la UI explica instalarlo), permisos mínimos `READ_STEPS` / `READ_EXERCISE` según `HealthKind`; lectura **en bruto** (`ReadRecordsRequest` Steps/ExerciseSession en el rango) sumando solo registros cuyo `metadata.recordingMethod` no sea manual (Actively/Passively/Unknown cuentan; Manual no). Sin red.
- **Temporizador:** servicio en primer plano (`specialUse`, subtipo temporizador de tarea) con notificación persistente y cuentaatrás; al llegar el fin llama a `completeTimerSession` y se detiene. Alarma exacta de respaldo (`setExactAndAllowWhileIdle` si hay permiso, si no `setAndAllowWhileIdle`) programada al iniciar la sesión: si el proceso muere, el receiver completa igual. Cancelar sesión detiene servicio + alarma.
- **Notificaciones:** canal «Avisos de dbLife»; recordatorio → notificación con nombre de misión o genérica; fin de temporizador → aviso «Misión completada»; castigo por vencer → aviso con el reto. Permiso `POST_NOTIFICATIONS` lo pide la UI en el primer uso (nunca al arrancar la app en frío sin contexto).

- [x] Compila; en emulador: permiso HC denegado/concedido se refleja sin crash, temporizador de 1 min completa con pantalla apagada (emulador: pantalla bloqueada vía `input keyevent`), recordatorio suena a la hora_relativa. (Compila y 97 tests en verde; manifiesto fusionado verificado con aapt2: permisos mínimos sin INTERNET. La prueba en emulador queda para la Task 4.)

### Task 3: UI Fase 4 (interfaz-pixel)

- **Diálogo de misión (crear/editar):** selector «Cómo se comprueba»: Manual / Temporizador / Health Connect. Si temporizador: campo «Duración (minutos)» (numérico, ≥1). Si Health: chips «Pasos» / «Ejercicio» y el objetivo pasa a ser pasos (campo numérico libre, p. ej. 10000) o minutos. Manual conserva el stepper actual.
- **Inicio, tarjetas por tipo:** MANUAL como hasta ahora. TIMER: sin sesión → botón «Iniciar temporizador (25 min)»; con sesión RUNNING → cuenta atrás (mm:ss) actualizándose por segundo y botón «Cancelar»; progreso igual. HEALTH: sin «+1»/«Completar»; botón «Actualizar» (sincroniza) y, si no hay permiso, botón «Conceder permiso» + texto «Pasos y ejercicio se verifican con Health Connect; no se pueden marcar a mano».
- **Permisos:** al pulsar Iniciar/conceder, si falta `POST_NOTIFICATIONS` (temporizador) o el permiso HC (salud), se lanza el diálogo del sistema desde la pantalla (contrato de actividad); si se deniega, mensaje en español con pasos para activarlo en Ajustes, sin bloquear el resto de la app.
- **Configuración — «Recordatorios»:** lista con hora (formato hh:mm), misión o «General», interruptor, borrar; botón «Añadir recordatorio» con selector de misión (chips: General + misiones) y selector de hora (TimePicker de Material 3). Al activar el primero se pide permiso de notificaciones.
- **Configuración — estado de Health Connect:** línea con el estado (sin permiso / concedido / no disponible) y botón para abrir el ajuste de permisos de dbLife en Health Connect (intent del cliente).
- Humo nuevo `Fase4AppSmokeTest` (Robolectric): misión temporizador visible con «Iniciar temporizador» (sin pulsar, por el servicio), misión de salud sin botones manuales y con texto de permiso, y crear un recordatorio desde Configuración hasta verlo en la lista. Los flujos con servicio/alarmas reales quedan para el probador en emulador.

- [ ] Suite completa en verde; capturas legibles sin pixel nuevo.

### Task 4: Revisión paralela y cierre

- [x] `probador-dispositivo` en emulador: temporizador 1 min con pantalla bloqueada completa y paga una vez; HC sin permiso muestra el estado correcto y denegar no crashea; recordatorio a +1 min notifica; Robolectric humos. `revisor`: antitrampas (addProgress bloqueado, completeTimer antes de hora rechazado, manuales excluidos), permisos mínimos y migración v5. (Probador APTO en emulador —temporizador completado con pantalla bloqueada, HC concedido/denegado sin crash, recordatorio real disparado— y revisor APTO tras corregir B1/B2 con regresiones; temporizador re-verificado en emulador con la build corregida.)
- [x] Bloqueantes corregidos, suite verde, commit en `desarrollo` + push. (En curso en este commit.) PR a `main` (`v0.5`) tras visto bueno del usuario. La verificación con pasos reales de Health Connect queda para su Pixel.
