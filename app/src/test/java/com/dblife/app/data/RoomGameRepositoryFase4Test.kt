package com.dblife.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dblife.app.core.FakeClock
import com.dblife.app.data.db.AppDatabase
import com.dblife.app.data.db.MIGRATION_1_2
import com.dblife.app.data.db.MIGRATION_2_3
import com.dblife.app.data.db.MIGRATION_3_4
import com.dblife.app.data.db.MIGRATION_4_5
import com.dblife.app.data.db.MIGRATION_5_6
import com.dblife.app.data.db.MIGRATION_6_7
import com.dblife.app.data.db.MIGRATION_7_8
import com.dblife.app.data.db.MIGRATION_8_9
import com.dblife.app.data.db.MIGRATION_9_10
import com.dblife.app.data.db.MIGRATION_10_11
import com.dblife.app.data.repository.RoomGameRepository
import com.dblife.app.domain.ChangeScheduling
import com.dblife.app.domain.HealthDataSource
import com.dblife.app.domain.HealthKind
import com.dblife.app.domain.HealthSample
import com.dblife.app.domain.HealthTotals
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.MissionProgress
import com.dblife.app.domain.RecordingKind
import com.dblife.app.domain.Reminder
import com.dblife.app.domain.ReminderScheduler
import com.dblife.app.domain.ReminderTimes
import com.dblife.app.domain.TimerStatus
import com.dblife.app.domain.VerifyType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Tests de la Fase 4 (Robolectric, Room en memoria y [FakeClock]): temporizador
 * que solo completa al agotar el tiempo, progreso de Health Connect fijado al
 * total verificado del periodo (sin registros manuales), recordatorios con
 * scheduler falso y migraciones 4→5 / 1→…→5 con ficheros reales.
 * El «hoy» y la zona los mandan el reloj falso y [zona] de estos tests.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomGameRepositoryFase4Test {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var clock: FakeClock
    private lateinit var healthSource: FakeHealthDataSource
    private lateinit var scheduler: FakeReminderScheduler
    private lateinit var repository: RoomGameRepository

    // Lunes 2026-12-07 (la semana ISO es lunes–domingo).
    private val lunes = LocalDate.of(2026, 12, 7)
    private val zona: ZoneId = ZoneId.of("Europe/Madrid")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        clock = FakeClock(lunes)
        irA(lunes, 8, 0)
        healthSource = FakeHealthDataSource()
        scheduler = FakeReminderScheduler()
        repository = RoomGameRepository(database, clock, healthSource, scheduler, zona)
    }

    @After
    fun tearDown() {
        database.close()
    }

    /** Mueve el reloj falso a la fecha y hora indicadas, en la zona de los tests. */
    private fun irA(fecha: LocalDate, hora: Int = 0, minuto: Int = 0) {
        clock.date = fecha
        clock.instant = instante(fecha, hora, minuto)
    }

    private fun instante(fecha: LocalDate, hora: Int, minuto: Int): Instant =
        LocalDateTime.of(fecha, LocalTime.of(hora, minuto)).atZone(zona).toInstant()

    private fun dia(delta: Long): LocalDate = lunes.plusDays(delta)

    private suspend fun crearMision(
        nombre: String,
        frecuencia: MissionFrequency = MissionFrequency.DAILY,
        objetivo: Int = 1,
        verifyType: VerifyType = VerifyType.MANUAL,
        timerMinutes: Int = 0,
        healthKind: HealthKind = HealthKind.STEPS,
    ): Long {
        val resultado = repository.createMission(
            name = nombre,
            iconKey = "water",
            frequency = frecuencia,
            targetQty = objetivo,
            punishmentId = null,
            verifyType = verifyType,
            timerMinutes = timerMinutes,
            healthKind = healthKind,
        )
        return resultado.missionId ?: error("La misión «$nombre» debía crearse de inmediato")
    }

    private suspend fun progresoDe(misionId: Long): MissionProgress =
        repository.missions.first().single { it.mission.id == misionId }

    private suspend fun crearTemporizador(
        nombre: String = "Meditar",
        minutos: Int = 25,
        objetivo: Int = 1,
    ): Long = crearMision(
        nombre = nombre,
        objetivo = objetivo,
        verifyType = VerifyType.TIMER,
        timerMinutes = minutos,
    )

    private suspend fun crearSalud(
        nombre: String = "Caminar",
        frecuencia: MissionFrequency = MissionFrequency.DAILY,
        objetivo: Int = 10_000,
        healthKind: HealthKind = HealthKind.STEPS,
    ): Long = crearMision(
        nombre = nombre,
        frecuencia = frecuencia,
        objetivo = objetivo,
        verifyType = VerifyType.HEALTH_CONNECT,
        healthKind = healthKind,
    )

    // ------------------------------------------------------------------
    // Temporizador
    // ------------------------------------------------------------------

    @Test
    fun temporizadorCompletaSoloAlAgotarElTiempoYPagaUnaVez() = runBlocking {
        val misionId = crearTemporizador(minutos = 25)
        val mision = progresoDe(misionId).mission
        assertEquals(VerifyType.TIMER, mision.verifyType)
        assertEquals(25, mision.timerMinutes)

        val sesion = repository.startTimer(misionId)
        assertEquals(TimerStatus.RUNNING, sesion.status)
        assertEquals(instante(lunes, 8, 0).toEpochMilli(), sesion.startedAtEpochMs)
        assertEquals(instante(lunes, 8, 25).toEpochMilli(), sesion.endsAtEpochMs)
        // El fin queda programado en el scheduler con el instante exacto.
        assertEquals(listOf(sesion.id to sesion.endsAtEpochMs), scheduler.timerFinishScheduled)
        assertEquals(sesion, repository.timerSessions.first().single())

        // Antes de la hora no completa ni suma progreso ni paga.
        irA(lunes, 8, 24)
        assertFalse(repository.completeTimerSession(sesion.id))
        assertEquals(0, progresoDe(misionId).currentQty)
        assertEquals(0, repository.player.first().coins)
        assertEquals(TimerStatus.RUNNING, repository.timerSessions.first().single().status)

        // A la hora exacta sí: suma 1, paga la diaria (10) y da su XP (10).
        irA(lunes, 8, 25)
        assertTrue(repository.completeTimerSession(sesion.id))
        assertEquals(1, progresoDe(misionId).currentQty)
        assertTrue(progresoDe(misionId).completed)
        assertEquals(10, repository.player.first().coins)
        assertEquals(10, repository.player.first().xp)
        assertEquals(TimerStatus.COMPLETED, repository.timerSessions.first().single().status)

        // Repetir el completado no repite ni progreso ni recompensa.
        assertFalse(repository.completeTimerSession(sesion.id))
        assertEquals(1, progresoDe(misionId).currentQty)
        assertEquals(10, repository.player.first().coins)
    }

    @Test
    fun adelantarLaHoraSinAvanzarElRelojMonotonoNoCompleta() = runBlocking {
        // Regresión B1: con el mismo arranque, saltar la hora de pared no
        // basta; manda también el fin monótono persistido al iniciar.
        val misionId = crearTemporizador(minutos = 25)
        val sesion = repository.startTimer(misionId)
        clock.elapsedRealtimeMsOverride = sesion.endsAtElapsedRealtimeMs - 60_000L

        irA(lunes, 10, 0) // la pared ya pasó el fin hace rato…
        assertFalse(repository.completeTimerSession(sesion.id))
        assertEquals(TimerStatus.RUNNING, repository.timerSessions.first().single().status)
        assertEquals(0, progresoDe(misionId).currentQty)
        assertEquals(0, repository.player.first().coins)

        // …pero cuando el monótono también llega, completa y paga una vez.
        clock.elapsedRealtimeMsOverride = sesion.endsAtElapsedRealtimeMs
        assertTrue(repository.completeTimerSession(sesion.id))
        assertEquals(10, repository.player.first().coins)
    }

    @Test
    fun trasUnReinicioMandaElFinDePared() = runBlocking {
        val misionId = crearTemporizador(minutos = 25)
        val sesion = repository.startTimer(misionId)
        irA(lunes, 9, 0)
        clock.bootCountValue = 7 // arranque distinto al de la sesión (0)
        clock.elapsedRealtimeMsOverride = 1_000L // monótono recién reiniciado
        assertTrue(repository.completeTimerSession(sesion.id))
        assertEquals(10, repository.player.first().coins)
    }

    @Test
    fun borrarLaMisionCancelaSuTemporizadorEnCurso() = runBlocking {
        // Regresión B2: ninguna sesión RUNNING sobrevive a su misión.
        val misionId = crearTemporizador(minutos = 25)
        val sesion = repository.startTimer(misionId)

        repository.deleteMission(misionId)

        assertEquals(
            TimerStatus.CANCELLED,
            repository.timerSessions.first().single().status,
        )
        assertEquals(listOf(sesion.id), scheduler.timerFinishCancelled)
        irA(lunes, 9, 0)
        assertFalse(repository.completeTimerSession(sesion.id))
        assertEquals(0, repository.player.first().coins)
    }

    @Test
    fun temporizadorDosSesionesSumanUnoCadaUnaYLaEnCursoVaPrimera() = runBlocking {
        val misionId = crearTemporizador(minutos = 25, objetivo = 2)

        val primera = repository.startTimer(misionId)
        irA(lunes, 8, 25)
        assertTrue(repository.completeTimerSession(primera.id))
        assertEquals(1, progresoDe(misionId).currentQty)
        assertEquals(0, repository.player.first().coins) // aún no cruza el objetivo

        // Con la primera COMPLETED se puede iniciar otra; ninguna RUNNING duplicada.
        val segunda = repository.startTimer(misionId)
        val sesiones = repository.timerSessions.first()
        assertEquals(segunda.id, sesiones.first().id)
        assertEquals(TimerStatus.RUNNING, sesiones.first().status)
        assertEquals(primera.id, sesiones[1].id)

        irA(lunes, 8, 50)
        assertTrue(repository.completeTimerSession(segunda.id))
        assertEquals(2, progresoDe(misionId).currentQty)
        assertEquals(10, repository.player.first().coins) // paga una sola vez, al cruzar
        assertFalse(repository.completeTimerSession(segunda.id))
        assertEquals(10, repository.player.first().coins)
    }

    @Test
    fun cancelarTemporizadorNoCompletaNiPagaAunquePaseSuFin() = runBlocking {
        val misionId = crearTemporizador(minutos = 25)
        val sesion = repository.startTimer(misionId)

        assertTrue(repository.cancelTimer(sesion.id))
        assertEquals(listOf(sesion.id), scheduler.timerFinishCancelled)
        assertEquals(TimerStatus.CANCELLED, repository.timerSessions.first().single().status)
        // Cancelar de nuevo no hace nada.
        assertFalse(repository.cancelTimer(sesion.id))

        irA(lunes, 9, 0) // ya pasado el fin: tampoco completa
        assertFalse(repository.completeTimerSession(sesion.id))
        assertEquals(0, progresoDe(misionId).currentQty)
        assertEquals(0, repository.player.first().coins)
    }

    @Test
    fun startDuplicadoRechazadoYStartEnMisionManualLanza() = runBlocking {
        val timerId = crearTemporizador()
        repository.startTimer(timerId)
        try {
            repository.startTimer(timerId)
            fail("Un segundo temporizador en curso para la misma misión debe rechazarse")
        } catch (e: IllegalStateException) {
            assertTrue(e.message.orEmpty().contains("temporizador"))
        }
        // Sigue habiendo una sola sesión en curso y un solo aviso programado.
        assertEquals(1, repository.timerSessions.first().count { it.status == TimerStatus.RUNNING })
        assertEquals(1, scheduler.timerFinishScheduled.size)

        val manualId = crearMision("Beber agua")
        try {
            repository.startTimer(manualId)
            fail("Iniciar un temporizador en una misión manual debe lanzar")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("temporizador"))
        }
        try {
            repository.startTimer(9999L)
            fail("Iniciar un temporizador de una misión inexistente debe lanzar")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("No existe"))
        }
    }

    @Test
    fun addProgressEnTimerYSaludLanzaYCrearTimerSinDuracionLanza() = runBlocking {
        val timerId = crearTemporizador()
        try {
            repository.addProgress(timerId, 1)
            fail("Marcar a mano una misión de temporizador debe lanzar")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("mano"))
        }
        assertEquals(0, progresoDe(timerId).currentQty)

        val saludId = crearSalud()
        try {
            repository.addProgress(saludId, 1)
            fail("Marcar a mano una misión de salud debe lanzar")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("mano"))
        }
        assertEquals(0, progresoDe(saludId).currentQty)
        assertEquals(0, repository.player.first().coins)

        try {
            crearMision(
                nombre = "Sin duración",
                verifyType = VerifyType.TIMER,
                timerMinutes = 0,
            )
            fail("Un temporizador sin duración (0 minutos) debe rechazarse")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("minuto"))
        }
    }

    @Test
    fun actualizarUnaMisionAManualTemporizadorGuardaDuracionYPermiteIniciar() = runBlocking {
        val misionId = crearMision("Respirar", objetivo = 1)
        assertEquals(
            ChangeScheduling.APPLIED_IMMEDIATELY,
            repository.updateMission(
                id = misionId,
                name = "Respirar",
                iconKey = "water",
                frequency = MissionFrequency.DAILY,
                targetQty = 2,
                punishmentId = null,
                verifyType = VerifyType.TIMER,
                timerMinutes = 15,
                healthKind = HealthKind.STEPS,
            ),
        )
        val editada = progresoDe(misionId).mission
        assertEquals(VerifyType.TIMER, editada.verifyType)
        assertEquals(15, editada.timerMinutes)
        assertEquals(2, editada.targetQty)

        val sesion = repository.startTimer(misionId)
        assertEquals(instante(lunes, 8, 15).toEpochMilli(), sesion.endsAtEpochMs)
    }

    @Test
    fun trasElSetupElLunesUnaMisionTimerProgramadaApareceElMartesConSuDuracion() = runBlocking {
        crearMision("Beber agua")
        repository.completeInitialSetup()

        // Lunes tras el setup: queda en borrador para el martes.
        val resultado = repository.createMission(
            name = "Meditar",
            iconKey = "moon",
            frequency = MissionFrequency.DAILY,
            targetQty = 1,
            punishmentId = null,
            verifyType = VerifyType.TIMER,
            timerMinutes = 25,
        )
        assertTrue(resultado.scheduledTuesday)
        assertNull(resultado.missionId)
        assertEquals(1, repository.missions.first().size)

        irA(dia(1), 0, 0) // martes 00:00: el borrador se aplica al liquidar
        repository.settleElapsedPeriods()
        val timer = repository.missions.first().single { it.mission.name == "Meditar" }.mission
        assertEquals(VerifyType.TIMER, timer.verifyType)
        assertEquals(25, timer.timerMinutes)
    }

    // ------------------------------------------------------------------
    // Health Connect (fuente falsa)
    // ------------------------------------------------------------------

    @Test
    fun saludFijaElProgresoAlTotalExcluyendoManualesYPagaUnaVezAlCruzar() = runBlocking {
        val misionId = crearSalud(objetivo = 10_000)
        healthSource.permissions[HealthKind.STEPS] = true

        // 4000 verificados (6000 manuales fuera): progreso fijado, sin paga.
        healthSource.samplesByKind[HealthKind.STEPS] = listOf(
            HealthSample(4_000, RecordingKind.ACTIVE),
            HealthSample(6_000, RecordingKind.MANUAL),
        )
        assertEquals(1, repository.refreshHealthProgress())
        assertEquals(4_000, progresoDe(misionId).currentQty)
        assertEquals(0, repository.player.first().coins)

        // 12000 verificados: se fija con tope en el objetivo y paga una vez.
        healthSource.samplesByKind[HealthKind.STEPS] = listOf(
            HealthSample(6_000, RecordingKind.ACTIVE),
            HealthSample(2_000, RecordingKind.PASSIVE),
            HealthSample(4_000, RecordingKind.UNKNOWN),
            HealthSample(5_000, RecordingKind.MANUAL),
        )
        assertEquals(1, repository.refreshHealthProgress())
        assertEquals(10_000, progresoDe(misionId).currentQty)
        assertTrue(progresoDe(misionId).completed)
        assertEquals(10, repository.player.first().coins)
        assertEquals(10, repository.player.first().xp)

        // Repetir la sincronización no paga dos veces.
        assertEquals(1, repository.refreshHealthProgress())
        assertEquals(10, repository.player.first().coins)

        // El progreso se fija (no se suma): si la fuente baja, el progreso baja,
        // pero lo ya pagado no se devuelve ni se vuelve a pagar.
        healthSource.samplesByKind[HealthKind.STEPS] = listOf(
            HealthSample(3_000, RecordingKind.ACTIVE),
        )
        assertEquals(1, repository.refreshHealthProgress())
        assertEquals(3_000, progresoDe(misionId).currentQty)
        assertEquals(10, repository.player.first().coins)
    }

    @Test
    fun saludSinPermisoNoTocaNadaYFuenteVaciaTampoco() = runBlocking {
        val misionId = crearSalud(objetivo = 10_000)
        healthSource.permissions[HealthKind.STEPS] = false
        healthSource.samplesByKind[HealthKind.STEPS] = listOf(
            HealthSample(10_000, RecordingKind.ACTIVE),
        )
        assertEquals(0, repository.refreshHealthProgress())
        assertEquals(0, progresoDe(misionId).currentQty)
        assertEquals(0, repository.player.first().coins)

        // Con permiso sí sincroniza; si luego la fuente devuelve vacío, no toca.
        healthSource.permissions[HealthKind.STEPS] = true
        healthSource.samplesByKind[HealthKind.STEPS] = listOf(
            HealthSample(5_000, RecordingKind.ACTIVE),
        )
        assertEquals(1, repository.refreshHealthProgress())
        assertEquals(5_000, progresoDe(misionId).currentQty)

        healthSource.samplesByKind[HealthKind.STEPS] = emptyList()
        assertEquals(0, repository.refreshHealthProgress())
        assertEquals(5_000, progresoDe(misionId).currentQty)
        assertEquals(0, repository.player.first().coins)
    }

    @Test
    fun saludEjercicioConvierteSegundosAMinutosYCompleta() = runBlocking {
        val misionId = crearSalud(
            nombre = "Ejercicio",
            objetivo = 30,
            healthKind = HealthKind.EXERCISE,
        )
        assertEquals(HealthKind.EXERCISE, progresoDe(misionId).mission.healthKind)
        healthSource.permissions[HealthKind.EXERCISE] = true
        // 1200 s activos + 600 s pasivos = 1800 s = 30 min; 3600 s manuales fuera.
        healthSource.samplesByKind[HealthKind.EXERCISE] = listOf(
            HealthSample(1_200, RecordingKind.ACTIVE),
            HealthSample(3_600, RecordingKind.MANUAL),
            HealthSample(600, RecordingKind.PASSIVE),
        )
        assertEquals(1, repository.refreshHealthProgress())
        assertEquals(30, progresoDe(misionId).currentQty)
        assertEquals(10, repository.player.first().coins)
    }

    @Test
    fun saludLeeElRangoDelPeriodoSemanalEnLaZonaDelRepositorio() = runBlocking {
        irA(LocalDate.of(2026, 12, 9), 10, 0) // miércoles
        crearSalud(
            nombre = "Pasos de la semana",
            frecuencia = MissionFrequency.WEEKLY,
            objetivo = 50_000,
        )
        healthSource.permissions[HealthKind.STEPS] = true
        healthSource.samplesByKind[HealthKind.STEPS] = listOf(
            HealthSample(100, RecordingKind.ACTIVE),
        )

        assertEquals(1, repository.refreshHealthProgress())
        // Semana ISO lunes 2026-12-07 00:00 → lunes 2026-12-14 00:00 en la zona del repo.
        assertEquals(
            listOf(Triple(HealthKind.STEPS, instante(lunes, 0, 0), instante(dia(7), 0, 0))),
            healthSource.readRanges,
        )
    }

    @Test
    fun healthTotalsExcluyeManualesYConvierteEjercicioAMinutos() {
        assertEquals(
            10_000L,
            HealthTotals.total(
                samples = listOf(
                    HealthSample(6_000, RecordingKind.ACTIVE),
                    HealthSample(4_000, RecordingKind.MANUAL),
                    HealthSample(2_000, RecordingKind.PASSIVE),
                    HealthSample(2_000, RecordingKind.UNKNOWN),
                ),
                kind = HealthKind.STEPS,
            ),
        )
        assertEquals(
            50L,
            HealthTotals.total(
                samples = listOf(
                    HealthSample(1_800, RecordingKind.ACTIVE),
                    HealthSample(3_600, RecordingKind.MANUAL),
                    HealthSample(1_200, RecordingKind.PASSIVE),
                ),
                kind = HealthKind.EXERCISE,
            ),
        )
        // Menos de un minuto de ejercicio no suma minuto completo.
        assertEquals(
            0L,
            HealthTotals.total(
                samples = listOf(HealthSample(59, RecordingKind.ACTIVE)),
                kind = HealthKind.EXERCISE,
            ),
        )
        assertEquals(0L, HealthTotals.total(emptyList(), HealthKind.STEPS))
        assertEquals(0L, HealthTotals.total(emptyList(), HealthKind.EXERCISE))
    }

    // ------------------------------------------------------------------
    // Recordatorios
    // ------------------------------------------------------------------

    @Test
    fun recordatoriosCrudYElSchedulerRecibeScheduleYCancelConReminderTimes() = runBlocking {
        val misionId = crearMision("Beber agua")
        val esperado = ReminderTimes.nextTriggerEpochMs(clock.instant, zona, 9 * 60 + 30)
        assertEquals(instante(lunes, 9, 30).toEpochMilli(), esperado)

        val id = repository.addReminder(misionId, 9 * 60 + 30)
        val aviso = repository.reminders.first().single()
        assertEquals(id, aviso.id)
        assertEquals(misionId, aviso.missionId)
        assertEquals("Beber agua", aviso.missionName)
        assertEquals(570, aviso.timeMinutesOfDay)
        assertTrue(aviso.enabled)
        assertEquals(listOf(aviso to esperado), scheduler.reminderScheduled)

        // Apagarlo cancela en el scheduler; encenderlo vuelve a programar.
        assertTrue(repository.setReminderEnabled(id, false))
        assertEquals(listOf(id), scheduler.reminderCancelled)
        assertFalse(repository.reminders.first().single().enabled)
        assertTrue(repository.setReminderEnabled(id, true))
        assertEquals(2, scheduler.reminderScheduled.size)
        assertEquals(esperado, scheduler.reminderScheduled.last().second)
        assertFalse(repository.setReminderEnabled(9999L, true))

        // Borrarlo cancela y lo elimina; borrarlo otra vez devuelve false.
        assertTrue(repository.deleteReminder(id))
        assertEquals(id, scheduler.reminderCancelled.last())
        assertTrue(repository.reminders.first().isEmpty())
        assertFalse(repository.deleteReminder(id))

        // General (sin misión) y validaciones en español.
        val generalId = repository.addReminder(null, 60)
        val general = repository.reminders.first().single()
        assertEquals(generalId, general.id)
        assertNull(general.missionId)
        assertNull(general.missionName)

        try {
            repository.addReminder(null, 1440)
            fail("Una hora de 1440 minutos debe rechazarse")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("00:00"))
        }
        try {
            repository.addReminder(9999L, 60)
            fail("Un recordatorio para una misión inexistente debe lanzar")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("No existe"))
        }
    }

    @Test
    fun nextTriggerEsHoyMananaYRespetaLaZonaExplicita() {
        val nuevaYork = ZoneId.of("America/New_York")
        val despues = instante(lunes, 8, 0)

        // Hoy más tarde, en la misma zona.
        assertEquals(
            instante(lunes, 9, 30).toEpochMilli(),
            ReminderTimes.nextTriggerEpochMs(despues, zona, 570),
        )
        // Justo a la hora pedida: estrictamente posterior → mañana.
        assertEquals(
            instante(dia(1), 9, 30).toEpochMilli(),
            ReminderTimes.nextTriggerEpochMs(instante(lunes, 9, 30), zona, 570),
        )
        // Ya pasada la hora de hoy → mañana.
        assertEquals(
            instante(dia(1), 9, 30).toEpochMilli(),
            ReminderTimes.nextTriggerEpochMs(instante(lunes, 23, 0), zona, 570),
        )
        // Zona explícita: 08:00 en Madrid son las 02:00 en Nueva York (EST, UTC−5);
        // pedir las 03:00 de Nueva York es hoy allí.
        val esperadoNuevaYork = LocalDateTime.of(lunes, LocalTime.of(3, 0))
            .atZone(nuevaYork).toInstant().toEpochMilli()
        assertEquals(
            esperadoNuevaYork,
            ReminderTimes.nextTriggerEpochMs(despues, nuevaYork, 180),
        )
        // Y si en Nueva York ya pasaron las 03:00 (05:00 allí), toca mañana allí.
        val esperadoMananaNuevaYork = LocalDateTime.of(dia(1), LocalTime.of(3, 0))
            .atZone(nuevaYork).toInstant().toEpochMilli()
        assertEquals(
            esperadoMananaNuevaYork,
            ReminderTimes.nextTriggerEpochMs(instante(lunes, 10, 0), nuevaYork, 180),
        )
    }

    @Test
    fun nextTriggerRechazaMinutosFueraDelDia() {
        for (invalidos in listOf(-1, 1440)) {
            try {
                ReminderTimes.nextTriggerEpochMs(instante(lunes, 8, 0), zona, invalidos)
                fail("Los minutos del día $invalidos deben rechazarse")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message.orEmpty().contains("00:00"))
            }
        }
    }

    // ------------------------------------------------------------------
    // Aviso de castigos a punto de vencer
    // ------------------------------------------------------------------

    @Test
    fun avisoDeCastigoInmediatoSeProgramaUnaVezYQuedaConsumidoAlProgramar() = runBlocking {
        crearMision("Beber agua") // diaria sin hacer el lunes

        // Martes 08:00: se genera el castigo del lunes (plazo miércoles 00:00,
        // a 16 h): aviso inmediato (trigger = ahora) y marcado consumido.
        irA(dia(1), 8, 0)
        repository.settleElapsedPeriods()

        val castigo = repository.punishments.first().single()
        assertFalse(castigo.reduced)
        assertTrue(castigo.warned)
        assertEquals(
            listOf(castigo.id to instante(dia(1), 8, 0).toEpochMilli()),
            scheduler.punishmentWarningsScheduled,
        )

        // Repetir la liquidación no duplica el aviso.
        repository.settleElapsedPeriods()
        assertEquals(1, scheduler.punishmentWarningsScheduled.size)

        // Ya consumido al programar: consume devuelve false y no reavisa.
        assertFalse(repository.consumePunishmentWarning(castigo.id))
        assertEquals(1, scheduler.punishmentWarningsScheduled.size)
    }

    @Test
    fun avisoDeCastigoFuturoSeProgramaEnDeadlineMenos24hYConsumeUnaVez() = runBlocking {
        crearMision(
            nombre = "Correr la semana",
            frecuencia = MissionFrequency.WEEKLY,
            objetivo = 1,
        )

        // Lunes siguiente 08:00: se liquida la semana anterior y nace el castigo
        // con plazo el lunes 2026-12-21 00:00 (a 7 días): aviso en deadline−24 h.
        irA(dia(7), 8, 0)
        repository.settleElapsedPeriods()

        val castigo = repository.punishments.first().single()
        assertFalse(castigo.warned)
        val esperado = instante(LocalDate.of(2026, 12, 20), 0, 0).toEpochMilli()
        assertEquals(listOf(castigo.id to esperado), scheduler.punishmentWarningsScheduled)

        // Repetir la liquidación no duplica la programación.
        repository.settleElapsedPeriods()
        assertEquals(1, scheduler.punishmentWarningsScheduled.size)

        // Al llegar el aviso, el receiver lo consume una sola vez.
        irA(LocalDate.of(2026, 12, 20), 10, 0)
        assertTrue(repository.consumePunishmentWarning(castigo.id))
        assertTrue(repository.punishments.first().single().warned)
        assertFalse(repository.consumePunishmentWarning(castigo.id))
        assertFalse(repository.consumePunishmentWarning(9999L))
        assertEquals(1, scheduler.punishmentWarningsScheduled.size)
    }

    // ------------------------------------------------------------------
    // Migraciones 4→5 y cadena 1→…→5 (ficheros reales)
    // ------------------------------------------------------------------

    @Test
    fun migracionDeLaV4A5ConservaDatosYAnadeColumnasYTablasNuevas() {
        val nombreBd = "lifedigital-migracion-4a5-test.db"
        val fichero = context.getDatabasePath(nombreBd)
        fichero.delete()
        fichero.parentFile?.mkdirs()

        val antigua = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(fichero, null)
        antigua.use { db ->
            crearEsquemaV4(db)
            db.execSQL(
                "INSERT INTO player_state (id, coins, xp, level, lives, streakDays, setupCompleted) " +
                    "VALUES (1, 55, 3, 1, 4, 2, 1)",
            )
            db.execSQL(
                "INSERT INTO missions (name, iconKey, frequency, verifyType, targetQty, " +
                    "createdAtEpochMs, punishmentId) " +
                    "VALUES ('Meditar', 'moon', 'DAILY', 'TIMER', 2, 1796342400000, NULL)",
            )
            db.execSQL(
                "INSERT INTO punishment_defs (name, createdAtEpochMs) VALUES ('Caminar 1 km', 1796342400000)",
            )
            val plazo = LocalDate.of(2026, 12, 20).toEpochDay()
            db.execSQL(
                "INSERT INTO pending_punishments (missionId, punishmentId, missionName, punishmentName, " +
                    "sourceFrequency, sourcePeriodKey, deadlineEndExclusiveEpochDay, status, " +
                    "generatedAtEpochMs, reduced) " +
                    "VALUES (1, 1, 'Meditar', 'Caminar 1 km', 'DAILY', '2026-12-07', $plazo, 'PENDING', " +
                    "1796342400000, 1)",
            )
            // Borrador de configuración aún sin aplicar: debe sobrevivir a la migración.
            db.execSQL(
                "INSERT INTO pending_config_changes (kind, name, applyEpochDay, createdAtEpochMs) " +
                    "VALUES ('ADD_PUNISHMENT', 'Nadar 20 minutos', 99999, 1796342400000)",
            )
            db.version = 4
        }

        val migrada = Room.databaseBuilder(context, AppDatabase::class.java, nombreBd)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = RoomGameRepository(migrada, clock, healthSource, scheduler, zona)
            runBlocking {
                val jugador = repo.player.first()
                assertEquals(55, jugador.coins)
                assertEquals(4, jugador.lives)
                assertTrue(jugador.setupCompleted)

                val mision = repo.missions.first().single().mission
                assertEquals("Meditar", mision.name)
                assertEquals(VerifyType.TIMER, mision.verifyType)
                assertEquals(0, mision.timerMinutes) // DEFAULT 0 de la migración
                assertEquals(HealthKind.STEPS, mision.healthKind) // DEFAULT 'STEPS'

                val castigo = repo.punishments.first().single()
                assertEquals("Caminar 1 km", castigo.punishmentName)
                assertTrue(castigo.reduced)
                assertFalse(castigo.warned) // DEFAULT 0 de la migración

                assertTrue(repo.timerSessions.first().isEmpty())
                assertTrue(repo.reminders.first().isEmpty())
            }
        } finally {
            migrada.close()
        }

        // Comprobación en crudo: columnas nuevas, tablas nuevas y borrador conservado.
        try {
            val cruda = android.database.sqlite.SQLiteDatabase.openDatabase(
                fichero.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY,
            )
            cruda.use { db ->
                fun columnasDe(tabla: String): List<String> {
                    val columnas = mutableListOf<String>()
                    db.rawQuery("PRAGMA table_info($tabla)", null).use { cursor ->
                        while (cursor.moveToNext()) columnas += cursor.getString(1)
                    }
                    return columnas
                }
                assertTrue("timerMinutes" in columnasDe("missions"))
                assertTrue("healthKind" in columnasDe("missions"))
                assertTrue("warned" in columnasDe("pending_punishments"))
                assertTrue("verifyType" in columnasDe("pending_config_changes"))
                assertTrue("timerMinutes" in columnasDe("pending_config_changes"))
                assertTrue("healthKind" in columnasDe("pending_config_changes"))

                val tablas = mutableSetOf<String>()
                db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type = 'table'", null,
                ).use { cursor ->
                    while (cursor.moveToNext()) tablas += cursor.getString(0)
                }
                assertTrue("timer_sessions" in tablas)
                assertTrue("reminders" in tablas)

                db.rawQuery(
                    "SELECT timerMinutes, healthKind FROM missions WHERE id = 1", null,
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(0, cursor.getInt(0))
                    assertEquals("STEPS", cursor.getString(1))
                }
                db.rawQuery("SELECT COUNT(*) FROM pending_config_changes", null).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(1, cursor.getInt(0))
                }
            }
        } finally {
            fichero.delete()
        }
    }

    @Test
    fun migracionEnCadenaDeLaV1A5ConservaJugadorYMisiones() {
        val nombreBd = "lifedigital-migracion-1a5-test.db"
        val fichero = context.getDatabasePath(nombreBd)
        fichero.delete()
        fichero.parentFile?.mkdirs()

        val antigua = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(fichero, null)
        antigua.use { db ->
            // Esquema v1 exacto (el que generó la Fase 1).
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `player_state` (`id` INTEGER NOT NULL, " +
                    "`coins` INTEGER NOT NULL, `xp` INTEGER NOT NULL, `level` INTEGER NOT NULL, " +
                    "`lives` INTEGER NOT NULL, `streakDays` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `missions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `frequency` TEXT NOT NULL, " +
                    "`verifyType` TEXT NOT NULL, `targetQty` INTEGER NOT NULL, `createdAtEpochMs` INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `mission_completions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`missionId` INTEGER NOT NULL, `periodKey` TEXT NOT NULL, `qty` INTEGER NOT NULL, " +
                    "`rewarded` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_mission_completions_missionId_periodKey` " +
                    "ON `mission_completions` (`missionId`, `periodKey`)",
            )
            db.execSQL(
                "INSERT INTO player_state (id, coins, xp, level, lives, streakDays) " +
                    "VALUES (1, 77, 12, 2, 4, 3)",
            )
            db.execSQL(
                "INSERT INTO missions (name, iconKey, frequency, verifyType, targetQty, createdAtEpochMs) " +
                    "VALUES ('Beber agua', 'water', 'DAILY', 'MANUAL', 2, 1796342400000)",
            )
            db.version = 1
        }

        val migrada = Room.databaseBuilder(context, AppDatabase::class.java, nombreBd)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = RoomGameRepository(migrada, clock, healthSource, scheduler, zona)
            runBlocking {
                val jugador = repo.player.first()
                assertEquals(77, jugador.coins)
                assertEquals(4, jugador.lives)
                assertFalse(jugador.setupCompleted)

                val mision = repo.missions.first().single().mission
                assertEquals("Beber agua", mision.name)
                assertEquals(0, mision.timerMinutes)
                assertEquals(HealthKind.STEPS, mision.healthKind)

                assertTrue(repo.timerSessions.first().isEmpty())
                assertTrue(repo.reminders.first().isEmpty())
                assertNull(repo.blackOffer.first())
            }
        } finally {
            migrada.close()
            fichero.delete()
        }
    }

    /** Esquema v4 exacto (v3 + `reduced` en castigos + `effect_state`), sin datos. */
    private fun crearEsquemaV4(db: android.database.sqlite.SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `player_state` (`id` INTEGER NOT NULL, " +
                "`coins` INTEGER NOT NULL, `xp` INTEGER NOT NULL, `level` INTEGER NOT NULL, " +
                "`lives` INTEGER NOT NULL, `streakDays` INTEGER NOT NULL, " +
                "`setupCompleted` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `missions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `frequency` TEXT NOT NULL, " +
                "`verifyType` TEXT NOT NULL, `targetQty` INTEGER NOT NULL, " +
                "`createdAtEpochMs` INTEGER NOT NULL, `punishmentId` INTEGER)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `mission_completions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`missionId` INTEGER NOT NULL, `periodKey` TEXT NOT NULL, `qty` INTEGER NOT NULL, " +
                "`rewarded` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_mission_completions_missionId_periodKey` " +
                "ON `mission_completions` (`missionId`, `periodKey`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `punishment_defs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `createdAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pending_punishments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`missionId` INTEGER NOT NULL, `punishmentId` INTEGER, `missionName` TEXT NOT NULL, " +
                "`punishmentName` TEXT NOT NULL, `sourceFrequency` TEXT NOT NULL, `sourcePeriodKey` TEXT NOT NULL, " +
                "`deadlineEndExclusiveEpochDay` INTEGER NOT NULL, `status` TEXT NOT NULL, " +
                "`generatedAtEpochMs` INTEGER NOT NULL, `resolvedAtEpochMs` INTEGER, " +
                "`reduced` INTEGER NOT NULL DEFAULT 0)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `period_settlements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`missionId` INTEGER NOT NULL, `periodKey` TEXT NOT NULL, `settledAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_period_settlements_missionId_periodKey` " +
                "ON `period_settlements` (`missionId`, `periodKey`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `inventory_items` (`itemKey` TEXT NOT NULL, " +
                "`quantity` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`itemKey`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `purchase_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`itemKey` TEXT NOT NULL, `pricePaid` INTEGER NOT NULL, `idempotencyKey` TEXT NOT NULL, " +
                "`purchasedAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_purchase_logs_idempotencyKey` " +
                "ON `purchase_logs` (`idempotencyKey`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `resurrection_state` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                "`iconKey` TEXT NOT NULL, `verifyType` TEXT NOT NULL, `targetQty` INTEGER NOT NULL, " +
                "`currentQty` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pending_config_changes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`kind` TEXT NOT NULL, `missionId` INTEGER, `name` TEXT, `iconKey` TEXT, `frequency` TEXT, " +
                "`targetQty` INTEGER, `punishmentId` INTEGER, `applyEpochDay` INTEGER NOT NULL, " +
                "`createdAtEpochMs` INTEGER NOT NULL, `blackItemId` INTEGER, `priceCoins` INTEGER, " +
                "`limitType` TEXT)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `black_item_defs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `priceCoins` INTEGER NOT NULL, " +
                "`limitType` TEXT NOT NULL, `createdAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `black_offers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`dateKey` TEXT NOT NULL, `blackItemId` INTEGER NOT NULL, `itemName` TEXT NOT NULL, " +
                "`iconKey` TEXT NOT NULL, `priceCoins` INTEGER NOT NULL, `limitType` TEXT NOT NULL, " +
                "`createdAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_black_offers_dateKey` ON `black_offers` (`dateKey`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `black_coupons` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`offerId` INTEGER NOT NULL, `purchaseLogId` INTEGER NOT NULL, `blackItemId` INTEGER NOT NULL, " +
                "`itemName` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `priceCoins` INTEGER NOT NULL, " +
                "`purchasedAtEpochMs` INTEGER NOT NULL, `enjoyedAtEpochMs` INTEGER)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_black_coupons_offerId` ON `black_coupons` (`offerId`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `effect_state` (`id` INTEGER NOT NULL, " +
                "`xpBoostUntilEpochMs` INTEGER, `umbrellaArmed` INTEGER NOT NULL, " +
                "`campingRestEpochDay` INTEGER, `seedPlantedEpochDay` INTEGER, " +
                "`seedPerfectDays` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
    }

    /** Fuente de salud falsa: permisos y muestras por tipo, con registro de rangos leídos. */
    private class FakeHealthDataSource : HealthDataSource {

        val permissions: MutableMap<HealthKind, Boolean> = mutableMapOf()
        val samplesByKind: MutableMap<HealthKind, List<HealthSample>> = mutableMapOf()
        val readRanges: MutableList<Triple<HealthKind, Instant, Instant>> = mutableListOf()

        override suspend fun hasPermission(kind: HealthKind): Boolean =
            permissions[kind] ?: false

        override suspend fun readSamples(
            kind: HealthKind,
            from: Instant,
            to: Instant,
        ): List<HealthSample> {
            readRanges += Triple(kind, from, to)
            return samplesByKind[kind].orEmpty()
        }
    }

    /** Scheduler falso: solo graba las llamadas, sin alarmas ni sistema. */
    private class FakeReminderScheduler : ReminderScheduler {

        val reminderScheduled: MutableList<Pair<Reminder, Long>> = mutableListOf()
        val reminderCancelled: MutableList<Long> = mutableListOf()
        val timerFinishScheduled: MutableList<Pair<Long, Long>> = mutableListOf()
        val timerFinishCancelled: MutableList<Long> = mutableListOf()
        val punishmentWarningsScheduled: MutableList<Pair<Long, Long>> = mutableListOf()
        val punishmentWarningsCancelled: MutableList<Long> = mutableListOf()

        override fun scheduleReminder(reminder: Reminder, triggerEpochMs: Long) {
            reminderScheduled += reminder to triggerEpochMs
        }

        override fun cancelReminder(id: Long) {
            reminderCancelled += id
        }

        override fun scheduleTimerFinish(sessionId: Long, triggerEpochMs: Long) {
            timerFinishScheduled += sessionId to triggerEpochMs
        }

        override fun cancelTimerFinish(sessionId: Long) {
            timerFinishCancelled += sessionId
        }

        override fun schedulePunishmentWarning(punishmentId: Long, triggerEpochMs: Long) {
            punishmentWarningsScheduled += punishmentId to triggerEpochMs
        }

        override fun cancelPunishmentWarning(punishmentId: Long) {
            punishmentWarningsCancelled += punishmentId
        }
    }
}
