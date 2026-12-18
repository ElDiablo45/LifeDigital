package com.dblife.app.ui.screens

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.BlackItemDef
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.ChangeScheduling
import com.dblife.app.domain.CustomShopItemDraft
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.HealthKind
import com.dblife.app.domain.Mission
import com.dblife.app.domain.Player
import com.dblife.app.domain.Reminder
import com.dblife.app.domain.ResurrectionMission
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.domain.ShopEffectType
import com.dblife.app.domain.ShopItem
import com.dblife.app.domain.VerifyType
import com.dblife.app.system.update.ApkDownloadError
import com.dblife.app.system.update.ApkDownloadResult
import com.dblife.app.system.update.ApkDownloader
import com.dblife.app.system.update.ApkInstallOutcome
import com.dblife.app.system.update.ApkInstaller
import com.dblife.app.system.update.UpdateChecker
import com.dblife.app.system.update.UpdateInfo
import com.dblife.app.ui.components.CharacterImage
import com.dblife.app.ui.components.CustomShopIconCatalog
import com.dblife.app.ui.components.MissionIconCatalog
import com.dblife.app.ui.components.PixelMissionIcon
import com.dblife.app.ui.components.PixelShopGalleryIcon
import com.dblife.app.ui.components.nextWeekdayNameInSpanish
import com.dblife.app.ui.components.weekdayNameInSpanish
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.time.LocalTime
import java.util.Locale
import com.dblife.app.ui.components.PixelColoredButton
import com.dblife.app.ui.components.pixelAccentText
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelCardColor
import com.dblife.app.ui.components.pixelCardElevatedColor
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelGreenText
import com.dblife.app.ui.components.pixelErrorText
import com.dblife.app.ui.components.pixelPrimaryColor
import com.dblife.app.ui.components.pixelBorderColor
import com.dblife.app.ui.components.pixelSubtleBorder
import com.dblife.app.ui.components.pixelCardElevation
import com.dblife.app.ui.components.pixelDisabledContainer
import com.dblife.app.ui.components.pixelActionColor
import com.dblife.app.ui.components.pixelOnActionColor
import com.dblife.app.ui.components.pixelSurfaceVariantColor
import com.dblife.app.ui.components.PixelPrimaryButton
import com.dblife.app.ui.components.PixelActionButton
import com.dblife.app.ui.components.PixelGoldButton
import com.dblife.app.ui.components.PixelTonalButton
import com.dblife.app.ui.components.UpdateDialog

/**
 * Configuración (Fase 2): se abre desde Inicio (no es una pestaña).
 *
 * Secciones: configuración inicial (terminarla activa el bloqueo del día
 * de edición elegido, por defecto lunes),
 * personaje (imagen propia para Inicio, cosmética libre cualquier día),
 * misiones (editar/borrar), retos castigo (añadir/borrar), caprichos del
 * mercado negro (Fase 3: añadir/editar/borrar con límite semanal o mensual,
 * tras los retos y antes de la resurrección), recordatorios y estado de
 * Health Connect (Fase 4, tras los caprichos y antes de la resurrección),
 * misión de resurrección (nombre y objetivo; se conserva el `iconKey` actual)
 * y actualizaciones (tras «Día de edición»: versión instalada y búsqueda
 * manual con descarga e instalador dentro de la app).
 *
 * Cada resultado del repositorio se muestra como texto visible:
 * `SCHEDULED_TUESDAY` avisa de que se aplicará el día siguiente al de
 * edición y lo aplicado al
 * instante lo confirma. Las `IllegalStateException` de gating se muestran
 * tal cual, en español, sin sustituirlas por un genérico. Mientras hay una
 * operación en curso (`pending` global), los botones están deshabilitados.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialSectionKey: String? = null,
    updateChecker: UpdateChecker = UpdateChecker(),
    apkDownloaderProvider: (Context) -> ApkDownloader = { context -> ApkDownloader(context) },
    apkInstaller: ApkInstaller = ApkInstaller(),
) {
    val player by repository.player.collectAsStateWithLifecycle(
        initialValue = Player(
            coins = 0, xp = 0, level = 1, lives = GameConfig.maxLives, streakDays = 0,
        ),
    )
    val missions by repository.missions.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val punishmentDefs by repository.punishmentDefs.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val blackItemDefs by repository.blackItemDefs.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    // Objetos de tienda visibles (BD v10): serie + propios no borrados. La
    // sección «Objetos de la tienda» solo lista los propios (los de serie
    // no se pueden editar ni borrar y no se mezclan como editables).
    val shopItems by repository.shopItems.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val customShopItems = shopItems.filter { item ->
        ShopCatalog.items.none { it.key == item.key }
    }
    val reminders by repository.reminders.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    // Imagen del personaje (Inicio): ruta en almacenamiento interno o null.
    // Cambiarla/quitarla es cosmético y libre cualquier día (sin lunes).
    val characterImagePath by repository.characterImagePath.collectAsStateWithLifecycle(
        initialValue = null,
    )
    // Día de edición configurable (BD v11): los textos de programación y
    // el selector de la sección «Día de edición» salen de aquí.
    val editWeekday by repository.editWeekday.collectAsStateWithLifecycle(
        initialValue = 1,
    )
    val editWeekdayName = weekdayNameInSpanish(editWeekday)
    val nextWeekdayName = nextWeekdayNameInSpanish(editWeekday)

    // Estado de Health Connect para la línea de estado de esta pantalla:
    // se lee con degradación segura (en Robolectric sale «no disponible»).
    val context = LocalContext.current
    var healthUiState by remember {
        mutableStateOf(HealthUiState(sdkAvailable = false, grantedKinds = emptySet()))
    }
    var healthRefreshKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(context, healthRefreshKey) {
        healthUiState = try {
            readHealthUiState(context)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            HealthUiState(sdkAvailable = false, grantedKinds = emptySet())
        }
    }
    val resurrection by repository.resurrection.collectAsStateWithLifecycle(
        initialValue = ResurrectionMission(
            name = "Misión de resurrección",
            iconKey = "heart",
            targetQty = 1,
            verifyType = VerifyType.MANUAL,
            currentQty = 0,
        ),
    )

    // Versión instalada para la sección «Actualizaciones»: leída del
    // PackageManager igual que en el shell y en Perfil (BuildConfig no se
    // genera en este proyecto: AGP sin `buildFeatures.buildConfig`). La
    // comparación con el manifiesto se hace por código; el texto muestra
    // el nombre instalado. Si no se puede leer, código 0 y nombre vacío.
    val installedVersion = remember(context) {
        try {
            val packageInfo =
                context.packageManager.getPackageInfo(context.packageName, 0)
            Pair(
                packageInfo.versionName.orEmpty(),
                PackageInfoCompat.getLongVersionCode(packageInfo).toInt(),
            )
        } catch (e: Exception) {
            null
        }
    }
    val installedVersionName = installedVersion?.first.orEmpty()
    val installedVersionCode = installedVersion?.second ?: 0
    val installedVersionLabel =
        if (installedVersionName.isBlank()) "desconocida" else "v$installedVersionName"

    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf(false) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    // Sección Actualizaciones (búsqueda manual): máquina de estados
    // propia, sin pasar por `pending` global (que deshabilitaría media
    // pantalla). Idle → buscando (`updateChecking`) → popup
    // (`updateInfoToShow`) → permiso (`showInstallPermissionDialog`) o
    // descarga (`downloadingUpdate` + `downloadJob`) → idle con aviso.
    var updateChecking by remember { mutableStateOf(false) }
    var updateInfoToShow by remember { mutableStateOf<UpdateInfo?>(null) }
    var showInstallPermissionDialog by remember { mutableStateOf(false) }
    var downloadingUpdate by remember { mutableStateOf(false) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var downloadCancelledByUser by remember { mutableStateOf(false) }
    var downloadDownloadedBytes by remember { mutableLongStateOf(0L) }
    var downloadTotalBytes by remember { mutableLongStateOf(-1L) }
    // Sección Personaje: ocupado propio (copia/borrado en IO) y error visible
    // dentro de la propia sección, sin pasar por los avisos generales.
    var characterBusy by remember { mutableStateOf(false) }
    var characterError by remember { mutableStateOf<String?>(null) }
    var newPunishmentName by remember { mutableStateOf("") }
    var editingMission by remember { mutableStateOf<Mission?>(null) }
    var newBlackName by remember { mutableStateOf("") }
    var newBlackPriceText by remember { mutableStateOf("") }
    var newBlackLimit by remember { mutableStateOf(BlackLimitType.WEEKLY) }
    var newBlackIconKey by remember { mutableStateOf(MissionIconCatalog.first().key) }
    var editingBlackItem by remember { mutableStateOf<BlackItemDef?>(null) }
    // Creación de objeto propio (BD v10) en diálogo: el estado de los
    // campos vive en el propio diálogo (apoyos por defecto: Común, gema,
    // doble monedas hoy y límite semanal ×2) y se descarta al cancelar.
    var showCreateCustomItem by remember { mutableStateOf(false) }
    var editingCustomItem by remember { mutableStateOf<ShopItem?>(null) }
    var showAddReminder by remember { mutableStateOf(false) }
    val newBlackPrice = newBlackPriceText.trim().toIntOrNull()
    val newBlackPriceValid = newBlackPrice != null && newBlackPrice >= 1

    // Campos de la misión de resurrección: se sincronizan con el flujo solo
    // hasta que el usuario empieza a editar (dirty) para no pisar su texto.
    var resurrectionName by remember { mutableStateOf("") }
    var resurrectionTarget by remember { mutableIntStateOf(1) }
    var resurrectionDirty by remember { mutableStateOf(false) }
    LaunchedEffect(resurrection.name, resurrection.targetQty, resurrectionDirty) {
        if (!resurrectionDirty) {
            resurrectionName = resurrection.name
            resurrectionTarget = resurrection.targetQty.coerceAtLeast(1)
        }
    }

    fun showScheduling(scheduling: ChangeScheduling, appliedText: String, scheduledText: String) {
        errorMessage = null
        infoMessage = if (scheduling == ChangeScheduling.SCHEDULED_TUESDAY) {
            scheduledText
        } else {
            appliedText
        }
    }

    fun showError(e: Exception, fallback: String) {
        errorMessage = e.message?.takeIf { it.isNotBlank() } ?: fallback
        infoMessage = null
    }

    // Búsqueda manual de actualización: ignora el throttle de 24 h y el
    // descartado previo (lo pide la persona a mano) y persiste el instante
    // del intento como hace el shell, haya info o fallo. El resultado se
    // pinta con los avisos info/error generales de esta pantalla.
    fun checkForUpdatesManually() {
        if (pending || updateChecking || downloadingUpdate) return
        updateChecking = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val nowMs = System.currentTimeMillis()
                val info = try {
                    updateChecker.fetchLatest()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                try {
                    repository.setLastUpdateCheckEpochMs(nowMs)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Sin persistencia, el resultado se muestra igual; el
                    // siguiente arranque reintentará el chequeo de apertura.
                }
                when {
                    info == null -> {
                        errorMessage = "No se pudo comprobar si hay actualizaciones. " +
                            "Revisa tu conexión e inténtalo de nuevo."
                        infoMessage = null
                    }
                    info.latestVersionCode <= installedVersionCode -> {
                        errorMessage = null
                        infoMessage = "Ya tienes la última versión ($installedVersionLabel)."
                    }
                    else -> {
                        errorMessage = null
                        infoMessage = null
                        updateInfoToShow = info
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                updateChecking = false
            }
        }
    }

    // «Actualizar» del popup (dentro de la app, no el navegador): primero
    // el permiso de instalación —sin él NO se descarga— y, con él, la
    // descarga en `cacheDir/updates` y la apertura del instalador del
    // sistema en el hilo principal (este `scope` es el de composición).
    fun startUpdateDownload(info: UpdateInfo) {
        if (updateChecking || downloadingUpdate) return
        if (!apkInstaller.canRequestInstalls(context)) {
            updateInfoToShow = null
            showInstallPermissionDialog = true
            return
        }
        updateInfoToShow = null
        downloadingUpdate = true
        downloadCancelledByUser = false
        downloadDownloadedBytes = 0L
        downloadTotalBytes = -1L
        val downloader = apkDownloaderProvider(context)
        downloadJob = scope.launch {
            try {
                val result = downloader.downloadApk(
                    url = info.downloadUrl,
                    apkVersionName = info.latestVersionName,
                ) { downloaded, total ->
                    // `onProgress` llega en IO: se salta a Main con un
                    // lanzamiento en este scope antes de pintar el progreso.
                    scope.launch {
                        downloadDownloadedBytes = downloaded
                        downloadTotalBytes = total
                    }
                }
                when (result) {
                    is ApkDownloadResult.Success -> {
                        when (apkInstaller.openInstaller(context, result.file)) {
                            ApkInstallOutcome.InstallerOpened -> {
                                errorMessage = null
                                infoMessage = "Se ha abierto el instalador: " +
                                    "confirma «Instalar» para terminar de actualizar."
                            }
                            ApkInstallOutcome.NeedsInstallPermission -> {
                                showInstallPermissionDialog = true
                            }
                            is ApkInstallOutcome.Error -> {
                                errorMessage =
                                    "No se pudo abrir el instalador. Inténtalo de nuevo."
                                infoMessage = null
                            }
                        }
                    }
                    is ApkDownloadResult.Failure -> {
                        errorMessage = downloadErrorText(result.error)
                        infoMessage = null
                    }
                }
            } catch (e: CancellationException) {
                if (downloadCancelledByUser) {
                    // Cancelar la descarga es un abandono válido (el
                    // sistema borra el parcial y propaga la cancelación):
                    // se vuelve a idle con un aviso tranquilo, sin error.
                    errorMessage = null
                    infoMessage = "Descarga cancelada."
                } else {
                    throw e
                }
            } catch (e: Exception) {
                errorMessage = "No se pudo descargar la actualización. Inténtalo de nuevo."
                infoMessage = null
            } finally {
                downloadingUpdate = false
                downloadJob = null
                downloadCancelledByUser = false
            }
        }
    }

    fun cancelUpdateDownload() {
        if (!downloadingUpdate) return
        downloadCancelledByUser = true
        downloadJob?.cancel()
    }

    fun finishInitialSetup() {
        if (pending) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                repository.completeInitialSetup()
                infoMessage = "Configuración inicial terminada. " +
                    "Solo puedes editar en $editWeekdayName; los cambios se aplican el $nextWeekdayName."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo terminar la configuración inicial.")
            } finally {
                pending = false
            }
        }
    }

    fun deleteMission(mission: Mission) {
        if (pending) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val scheduling = repository.deleteMission(mission.id)
                showScheduling(
                    scheduling,
                    appliedText = "Misión «${mission.name}» borrada.",
                    scheduledText = "Borrado de la misión programado: se aplicará el $nextWeekdayName",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo borrar la misión.")
            } finally {
                pending = false
            }
        }
    }

    fun addPunishment() {
        val cleanName = newPunishmentName.trim()
        if (pending || cleanName.isEmpty()) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val newId = repository.addPunishment(cleanName)
                newPunishmentName = ""
                errorMessage = null
                infoMessage = if (newId == -1L) {
                    "Reto programado: se aplicará el $nextWeekdayName"
                } else {
                    "Reto añadido."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo añadir el reto.")
            } finally {
                pending = false
            }
        }
    }

    fun deletePunishment(id: Long, name: String) {
        if (pending) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val scheduling = repository.deletePunishment(id)
                showScheduling(
                    scheduling,
                    appliedText = "Reto «$name» borrado.",
                    scheduledText = "Borrado del reto programado: se aplicará el $nextWeekdayName",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo borrar el reto.")
            } finally {
                pending = false
            }
        }
    }

    fun addBlackItem() {
        val cleanName = newBlackName.trim()
        val price = newBlackPrice
        if (pending || cleanName.isEmpty() || price == null || price < 1) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val newId = repository.addBlackItem(
                    name = cleanName,
                    iconKey = newBlackIconKey,
                    priceCoins = price,
                    limitType = newBlackLimit,
                )
                newBlackName = ""
                newBlackPriceText = ""
                newBlackLimit = BlackLimitType.WEEKLY
                newBlackIconKey = MissionIconCatalog.first().key
                errorMessage = null
                infoMessage = if (newId == -1L) {
                    "Capricho programado: se aplicará el $nextWeekdayName"
                } else {
                    "Capricho añadido."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo añadir el capricho.")
            } finally {
                pending = false
            }
        }
    }

    fun deleteBlackItem(def: BlackItemDef) {
        if (pending) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val scheduling = repository.deleteBlackItem(def.id)
                showScheduling(
                    scheduling,
                    appliedText = "Capricho borrado.",
                    scheduledText = "Borrado del capricho programado: se aplicará el $nextWeekdayName",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo borrar el capricho.")
            } finally {
                pending = false
            }
        }
    }

    // Día de edición: meta-ajuste inmediato, guardable cualquier día (no
    // exige que hoy sea ese día ni se programa para el siguiente).
    fun saveEditWeekday(weekday: Int) {
        if (pending || weekday == editWeekday) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                repository.setEditWeekday(weekday)
                errorMessage = null
                infoMessage = "Día de edición guardado: ${weekdayNameInSpanish(weekday)}. " +
                    "Los cambios se aplicarán el ${nextWeekdayNameInSpanish(weekday)}."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo guardar el día de edición.")
            } finally {
                pending = false
            }
        }
    }

    fun deleteCustomShopItem(item: ShopItem) {
        if (pending) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val scheduling = repository.deleteCustomShopItem(item.key)
                showScheduling(
                    scheduling,
                    appliedText = "Objeto «${item.title}» borrado.",
                    scheduledText = "Borrado del objeto programado: se aplicará el $nextWeekdayName",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo borrar el objeto.")
            } finally {
                pending = false
            }
        }
    }

    // Permiso de notificaciones solo al activar/añadir el primer
    // recordatorio: si se deniega, el aviso no sonará pero el
    // recordatorio queda guardado igual (nota visible en la sección).
    val ensureNotificationsPermission = rememberEnsureNotificationsPermission(
        onDenied = {
            infoMessage = "Si deniegas el permiso de notificaciones, los avisos no sonarán."
        },
    )

    fun deleteReminder(reminder: Reminder) {
        if (pending) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                repository.deleteReminder(reminder.id)
                errorMessage = null
                infoMessage = "Recordatorio borrado."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo borrar el recordatorio.")
            } finally {
                pending = false
            }
        }
    }

    fun setReminderEnabled(reminder: Reminder, enabled: Boolean) {
        if (pending) return
        fun toggle() {
            pending = true
            errorMessage = null
            infoMessage = null
            scope.launch {
                try {
                    repository.setReminderEnabled(reminder.id, enabled)
                    errorMessage = null
                    infoMessage = if (enabled) {
                        "Recordatorio activado."
                    } else {
                        "Recordatorio desactivado."
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    showError(e, "No se pudo guardar el recordatorio.")
                } finally {
                    pending = false
                }
            }
        }
        // Al activar el primero se pide el permiso de notificaciones.
        if (enabled && reminders.none { it.enabled }) {
            ensureNotificationsPermission { toggle() }
        } else {
            toggle()
        }
    }

    // «Conceder permiso» abre la pantalla del sistema de Health Connect
    // solo con los tipos que faltan para las misiones de salud existentes
    // (permisos mínimos); al volver se refrescan el estado leído por la UI
    // y el progreso del repositorio.
    val healthPermissionRequester = rememberHealthPermissionRequester(
        onResult = {
            pending = false
            healthRefreshKey++
            scope.launch {
                try {
                    repository.refreshHealthProgress()
                    errorMessage = null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    showError(e, "No se pudo actualizar el progreso de salud.")
                }
            }
        },
    )

    fun requestMissingHealthPermissions() {
        if (pending) return
        val neededKinds = missions
            .map { it.mission }
            .filter { it.verifyType == VerifyType.HEALTH_CONNECT }
            .map { it.healthKind }
            .toSet()
        val missingKinds = neededKinds - healthUiState.grantedKinds
        if (missingKinds.isEmpty()) return
        pending = true
        errorMessage = null
        infoMessage = null
        healthPermissionRequester(missingKinds)
    }

    fun saveResurrection() {
        val cleanName = resurrectionName.trim()
        if (pending || cleanName.isEmpty()) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val scheduling = repository.saveResurrectionConfig(
                    name = cleanName,
                    iconKey = resurrection.iconKey,
                    targetQty = resurrectionTarget,
                )
                showScheduling(
                    scheduling,
                    appliedText = "Misión de resurrección guardada.",
                    scheduledText = "Misión de resurrección programada: se aplicará el $nextWeekdayName",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo guardar la misión de resurrección.")
            } finally {
                pending = false
            }
        }
    }

    // Personaje: al recibir la imagen del selector del sistema se copia el
    // stream a un temporal único en almacenamiento interno, se valida, se
    // renombra al nombre final único (`character_image_<UUID>.<ext>`,
    // extensión desde el tipo MIME o «img») y solo entonces se guarda la
    // ruta absoluta. Que el nombre sea único por copia hace que la ruta
    // cambie siempre y que el `produceState` (clave = path) de
    // `CharacterImage` decodifique la imagen nueva sin salir de la pantalla
    // (M1). Si la copia, la validación o el guardado fallan, se borran el
    // temporal y el final recién creado y la imagen anterior queda intacta
    // y referenciada (M2); solo tras guardar la ruta nueva se borra el
    // fichero anterior si el nombre difiere. Todo el trabajo de fichero va
    // en IO y el selector (`GetContent`, tipo `image/*`) no necesita
    // ningún permiso.
    fun copyCharacterImage(uri: Uri) {
        if (characterBusy) return
        characterBusy = true
        characterError = null
        scope.launch {
            var tempFile: File? = null
            var finalFile: File? = null
            var pathSaved = false
            // Limpieza en fallo: temporal y final recién creado (nunca el
            // anterior, que sigue referenciado hasta que el guardado de la
            // ruta nueva tiene éxito). En IO y no cancelable: debe correr
            // también si la corrutina fue cancelada.
            suspend fun cleanupCopiedFiles() {
                withContext(NonCancellable + Dispatchers.IO) {
                    runCatching { tempFile?.let { if (it.exists()) it.delete() } }
                    if (!pathSaved) {
                        runCatching { finalFile?.let { if (it.exists()) it.delete() } }
                    }
                }
            }
            try {
                val previousPath = characterImagePath
                val savedPath = withContext(Dispatchers.IO) {
                    val mimeType = context.contentResolver.getType(uri)
                    val extension = MimeTypeMap.getSingleton()
                        .getExtensionFromMimeType(mimeType)
                        ?.lowercase(Locale.ROOT)
                        ?.filter { it.isLetterOrDigit() }
                        ?.takeIf { it.isNotEmpty() }
                        ?: "img"
                    val unique = UUID.randomUUID().toString()
                    val temp = File(context.filesDir, "character_image_tmp_$unique.$extension")
                    val destination = File(context.filesDir, "character_image_$unique.$extension")
                    tempFile = temp
                    finalFile = destination
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("No se pudo leer la imagen elegida.")
                    input.use { stream ->
                        temp.outputStream().use { output -> stream.copyTo(output) }
                    }
                    if (temp.length() == 0L) {
                        throw IllegalStateException("La imagen elegida está vacía.")
                    }
                    if (!temp.renameTo(destination)) {
                        throw IllegalStateException("No se pudo guardar la imagen elegida.")
                    }
                    destination.absolutePath
                }
                repository.setCharacterImagePath(savedPath)
                pathSaved = true
                if (previousPath != null && previousPath != savedPath) {
                    withContext(Dispatchers.IO) {
                        runCatching { File(previousPath).delete() }
                    }
                }
                characterError = null
            } catch (e: CancellationException) {
                cleanupCopiedFiles()
                throw e
            } catch (e: Exception) {
                cleanupCopiedFiles()
                characterError = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo copiar la imagen elegida. Inténtalo de nuevo."
            } finally {
                characterBusy = false
            }
        }
    }

    fun removeCharacterImage() {
        val pathToRemove = characterImagePath ?: return
        if (characterBusy) return
        characterBusy = true
        characterError = null
        scope.launch {
            try {
                // Primero se guarda null (la imagen deja de estar
                // referenciada y el hueco queda vacío) y después se borra
                // el fichero, comprobando el resultado: si el guardado
                // falla, el fichero anterior queda intacto; si el borrado
                // falla, no se rompe la UI (la ruta ya es null) y queda un
                // aviso visible en la sección en vez de un crash.
                repository.setCharacterImagePath(null)
                val deleted = withContext(Dispatchers.IO) {
                    val file = File(pathToRemove)
                    !file.exists() || file.delete()
                }
                characterError = if (deleted) {
                    null
                } else {
                    "La imagen se quitó, pero no se pudo borrar su fichero."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                characterError = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo quitar la imagen. Inténtalo de nuevo."
            } finally {
                characterBusy = false
            }
        }
    }

    val characterPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            copyCharacterImage(uri)
        }
    }

    // Apertura en una sección concreta (CTA del Mercado vacío): se espera a
    // las colecciones reales de Room y se desplaza al índice calculado de
    // «objetos-header» contando los items previos de esta misma lista.
    val listState = rememberLazyListState()
    LaunchedEffect(initialSectionKey) {
        if (initialSectionKey == "objetos-header") {
            val missionsCount = runCatching { repository.missions.first().size }
                .getOrDefault(missions.size)
            val punishmentCount = runCatching { repository.punishmentDefs.first().size }
                .getOrDefault(punishmentDefs.size)
            val blackCount = runCatching { repository.blackItemDefs.first().size }
                .getOrDefault(blackItemDefs.size)
            var index = 1 // tras «header»
            if (errorMessage != null) index++
            if (infoMessage != null) index++
            index += 2 // inicial (cabecera + tarjeta)
            index += 2 // día de edición (cabecera + tarjeta)
            index += 2 // actualizaciones (cabecera + tarjeta)
            index += 2 // personaje (cabecera + tarjeta)
            index += 1 // misiones-header
            index += if (missionsCount == 0) 1 else missionsCount
            index += 2 // retos-header + retos-form
            index += if (punishmentCount == 0) 1 else punishmentCount
            index += 2 // caprichos-header + caprichos-form
            index += if (blackCount == 0) 1 else blackCount
            try {
                listState.scrollToItem(index)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Si los datos cambian entre medias, se abre arriba sin scroll.
            }
        }
    }

    // Fondo plano profesional: las secciones van en paneles neutros
    // `surface`; campos, switches, selectores y steppers conservan sus tokens.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pixelScreenColor()),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = PixelSpacing.ScreenMargin,
            end = PixelSpacing.ScreenMargin,
            top = PixelSpacing.StepLarge,
            bottom = PixelSpacing.ScrollEndPadding,
        ),
        // El hueco entre elementos es el inferior de sección (10 dp); el
        // superior de cada título (24 dp en total) lo añade SectionTitle.
        verticalArrangement = Arrangement.spacedBy(PixelSpacing.SectionGapBottom),
    ) {
        item(key = "header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Configuración",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                    modifier = Modifier.weight(1f),
                )
                PixelPrimaryButton(
                    text = "Volver",
                    onClick = onBack,
                    modifier = Modifier.height(PixelSpacing.ButtonHeight),
                )
            }
        }

        if (errorMessage != null) {
            item(key = "error") {
                MessageSurface(
                    text = errorMessage.orEmpty(),
                    borderColor = pixelErrorText(),
                    textColor = pixelErrorText(),
                )
            }
        }
        if (infoMessage != null) {
            item(key = "info") {
                MessageSurface(
                    text = infoMessage.orEmpty(),
                    borderColor = pixelGreenText(),
                    textColor = pixelGreenText(),
                )
            }
        }

        // --- Configuración inicial -------------------------------------
        item(key = "inicial-header") {
            SectionTitle(text = "Configuración inicial")
        }
        item(key = "inicial-card") {
            Surface(
                color = pixelCardColor(),
                border = pixelSubtleBorder(),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = pixelCardElevation(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!player.setupCompleted) {
                        Text(
                            text = "Estás en la configuración inicial: " +
                                "los cambios se aplican al instante.",
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = pixelPrimaryText(),
                        )
                        ConfigActionButton(
                            text = "Terminar configuración inicial",
                            enabled = !pending,
                            containerColor = pixelActionColor(),
                            contentColor = pixelOnActionColor(),
                            onClick = { finishInitialSetup() },
                        )
                    } else {
                        Text(
                            text = "Solo puedes editar en $editWeekdayName; los cambios se aplican el $nextWeekdayName",
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = pixelPrimaryText(),
                        )
                    }
                }
            }
        }

        // --- Día de edición (BD v11) ------------------------------------
        // Meta-ajuste inmediato y guardable cualquier día: no exige que hoy
        // sea el día elegido. Los textos de programación del resto de
        // secciones salen de `editWeekday` collectado arriba.
        item(key = "dia-edicion-header") {
            SectionTitle(text = "Día de edición")
        }
        item(key = "dia-edicion-card") {
            Surface(
                color = pixelCardColor(),
                border = pixelSubtleBorder(),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = pixelCardElevation(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Solo el $editWeekdayName puedes crear, editar o borrar " +
                            "misiones, retos, caprichos, objetos de la tienda y la " +
                            "misión de resurrección; lo que guardes ese día se " +
                            "aplicará el $nextWeekdayName a las 00:00. " +
                            "Este ajuste puedes cambiarlo cualquier día.",
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = pixelPrimaryText(),
                    )
                    WeekdaySelector(
                        selectedWeekday = editWeekday,
                        enabled = !pending,
                        onSelect = { saveEditWeekday(it) },
                    )
                }
            }
        }

        // --- Actualizaciones (búsqueda manual) --------------------------
        // Compacta y arriba (tras «Día de edición») para verse sin scroll
        // eterno: versión instalada y un único botón primario de 48 dp,
        // deshabilitado mientras comprueba o descarga.
        item(key = "actualizaciones-header") {
            SectionTitle(text = "Actualizaciones")
        }
        item(key = "actualizaciones-card") {
            Surface(
                color = pixelCardColor(),
                border = pixelSubtleBorder(),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = pixelCardElevation(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (installedVersionName.isBlank()) {
                            "Versión actual: desconocida"
                        } else {
                            "Versión actual: v$installedVersionName"
                        },
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = pixelPrimaryText(),
                    )
                    ConfigActionButton(
                        text = when {
                            updateChecking -> "Buscando…"
                            downloadingUpdate -> "Descargando…"
                            else -> "Buscar actualización"
                        },
                        enabled = !pending && !updateChecking && !downloadingUpdate,
                        containerColor = pixelActionColor(),
                        contentColor = pixelOnActionColor(),
                        onClick = { checkForUpdatesManually() },
                    )
                }
            }
        }

        // --- Personaje (imagen propia de Inicio) -----------------------
        // Cosmético y libre cualquier día: no crea/edita misiones, castigos,
        // caprichos ni la resurrección, así que no aplica el día de edición.
        // La imagen elegida se copia a almacenamiento interno (ver
        // copyCharacterImage) y aquí se previsualiza en un marco de ~120 dp.
        item(key = "personaje-header") {
            SectionTitle(text = "Personaje")
        }
        item(key = "personaje-card") {
            Surface(
                color = pixelCardColor(),
                border = pixelSubtleBorder(),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = pixelCardElevation(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Preview a la izquierda y acciones a la derecha en la
                    // misma fila: el panel queda compacto (~148 dp) y no
                    // empuja el resto de secciones fuera de la primera
                    // pantalla de Configuración.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(pixelCardElevatedColor(), RoundedCornerShape(16.dp))
                                .border(1.dp, pixelBorderColor(), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            // Imagen efectiva: la propia si hay ruta
                            // guardada; si no, el personaje por defecto del
                            // recurso (lo resuelve CharacterImage con
                            // path == null). Sin texto «Sin imagen».
                            CharacterImage(
                                path = characterImagePath,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ConfigActionButton(
                                text = "Elegir imagen",
                                enabled = !pending && !characterBusy,
                                containerColor = pixelActionColor(),
                                contentColor = pixelOnActionColor(),
                                onClick = { characterPicker.launch("image/*") },
                            )
                            if (characterImagePath != null) {
                                ConfigActionButton(
                                    text = "Quitar imagen",
                                    enabled = !pending && !characterBusy,
                                    containerColor = PixelColors.Danger,
                                    contentColor = PixelColors.CardWhite,
                                    onClick = { removeCharacterImage() },
                                )
                            }
                        }
                    }
                    if (characterError != null) {
                        Text(
                            text = characterError.orEmpty(),
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = pixelErrorText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // --- Misiones ---------------------------------------------------
        item(key = "misiones-header") {
            SectionTitle(text = "Misiones")
        }
        if (missions.isEmpty()) {
            item(key = "misiones-vacio") {
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Todavía no tienes misiones.",
                        fontSize = 15.sp,
                        color = pixelSecondaryText(),
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        } else {
            items(
                items = missions,
                key = { "config-mission-${it.mission.id}" },
            ) { progress ->
                val mission = progress.mission
                val linkedPunishment = mission.punishmentId?.let { punishmentId ->
                    punishmentDefs.firstOrNull { it.id == punishmentId }?.name
                }
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = mission.name,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                        )
                        Text(
                            text = "Frecuencia: ${frequencyLabelLower(mission.frequency)}",
                            fontSize = 14.sp,
                            color = pixelSecondaryText(),
                        )
                        Text(
                            text = "Objetivo: ${mission.targetQty}",
                            fontSize = 14.sp,
                            color = pixelSecondaryText(),
                        )
                        Text(
                            text = if (linkedPunishment != null) {
                                "Reto si falla: $linkedPunishment"
                            } else {
                                "Reto si falla: Primero de la lista"
                            },
                            fontSize = 14.sp,
                            color = pixelSecondaryText(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PixelGoldButton(
                                text = "Editar",
                                onClick = { editingMission = mission },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(PixelSpacing.ButtonHeight),
                                enabled = !pending,
                            )
                            PixelPrimaryButton(
                                text = "Borrar",
                                onClick = { deleteMission(mission) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(PixelSpacing.ButtonHeight),
                                enabled = !pending,
                            )
                        }
                    }
                }
            }
        }

        // --- Retos castigo ---------------------------------------------
        item(key = "retos-header") {
            SectionTitle(text = "Retos castigo")
        }
        item(key = "retos-form") {
            Surface(
                color = pixelCardColor(),
                border = pixelSubtleBorder(),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = pixelCardElevation(),
                modifier = Modifier.fillMaxWidth(),
            ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                OutlinedTextField(
                    value = newPunishmentName,
                    onValueChange = {
                        if (it.length <= 60) newPunishmentName = it
                    },
                    label = { Text(text = "Nombre del reto castigo", fontSize = 14.sp) },
                    placeholder = { Text(text = "Ej.: Caminar 1 km", fontSize = 14.sp) },
                    singleLine = true,
                    enabled = !pending,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = pixelPrimaryColor(),
                        unfocusedBorderColor = pixelBorderColor(),
                        focusedContainerColor = pixelCardColor(),
                        unfocusedContainerColor = pixelCardColor(),
                        cursorColor = pixelPrimaryColor(),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PixelSpacing.FieldHeight),
                )
                ConfigActionButton(
                    text = "Añadir reto",
                    enabled = !pending && newPunishmentName.isNotBlank(),
                    containerColor = pixelActionColor(),
                    contentColor = pixelOnActionColor(),
                    onClick = { addPunishment() },
                )
            }
            }
        }
        if (punishmentDefs.isEmpty()) {
            item(key = "retos-vacio") {
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Todavía no tienes retos castigo.",
                        fontSize = 15.sp,
                        color = pixelSecondaryText(),
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        } else {
            items(
                items = punishmentDefs,
                key = { "retos-${it.id}" },
            ) { def ->
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Text(
                            text = def.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                            modifier = Modifier.weight(1f),
                        )
                        PixelPrimaryButton(
                            text = "Borrar",
                            onClick = { deletePunishment(def.id, def.name) },
                            modifier = Modifier.height(PixelSpacing.ButtonHeight),
                            enabled = !pending,
                        )
                    }
                }
            }
        }

        // --- Caprichos del contrabando (Fase 3) -----------------------
        item(key = "caprichos-header") {
            SectionTitle(text = "Caprichos del contrabando")
        }
        item(key = "caprichos-form") {
            Surface(
                color = pixelCardColor(),
                border = pixelSubtleBorder(),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = pixelCardElevation(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    // Etiquetas con el mismo gap (8 dp) sobre su campo.
                    verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
                ) {
                    // Títulos fijos sobre los campos (como en la misión de
                    // resurrección): la etiqueta precede siempre a su campo
                    // en el árbol y no se solapa con el texto al escribir.
                    Text(
                        text = "Nombre del capricho",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
                    )
                    OutlinedTextField(
                        value = newBlackName,
                        onValueChange = {
                            if (it.length <= 60) newBlackName = it
                        },
                        placeholder = { Text(text = "Ej.: Hamburguesa", fontSize = 14.sp) },
                        singleLine = true,
                        enabled = !pending,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = pixelPrimaryColor(),
                            unfocusedBorderColor = pixelBorderColor(),
                            focusedContainerColor = pixelCardColor(),
                            unfocusedContainerColor = pixelCardColor(),
                            disabledContainerColor = pixelDisabledContainer(),
                            cursorColor = pixelPrimaryColor(),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(PixelSpacing.FieldHeight),
                    )
                    Text(
                        text = "Precio en monedas",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
                    )
                    OutlinedTextField(
                        value = newBlackPriceText,
                        onValueChange = {
                            if (it.length <= 9) newBlackPriceText = it
                        },
                        placeholder = { Text(text = "Ej.: 5", fontSize = 14.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = !pending,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = pixelPrimaryColor(),
                            unfocusedBorderColor = pixelBorderColor(),
                            focusedContainerColor = pixelCardColor(),
                            unfocusedContainerColor = pixelCardColor(),
                            disabledContainerColor = pixelDisabledContainer(),
                            cursorColor = pixelPrimaryColor(),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(PixelSpacing.FieldHeight),
                    )
                    Text(
                        text = "Límite",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
                    )
                    BlackLimitSelector(
                        limitType = newBlackLimit,
                        enabled = !pending,
                        onSelect = { newBlackLimit = it },
                    )
                    Text(
                        text = "Icono",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
                    )
                    BlackIconGrid(
                        iconKey = newBlackIconKey,
                        enabled = !pending,
                        onSelect = { newBlackIconKey = it },
                    )
                    ConfigActionButton(
                        text = "Añadir capricho",
                        enabled = !pending && newBlackName.isNotBlank() && newBlackPriceValid,
                        containerColor = pixelActionColor(),
                        contentColor = pixelOnActionColor(),
                        onClick = { addBlackItem() },
                    )
                }
            }
        }
        if (blackItemDefs.isEmpty()) {
            item(key = "caprichos-vacio") {
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Todavía no tienes caprichos.",
                        fontSize = 15.sp,
                        color = pixelSecondaryText(),
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        } else {
            items(
                items = blackItemDefs,
                key = { "caprichos-${it.id}" },
            ) { def ->
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(pixelSurfaceVariantColor(), RoundedCornerShape(14.dp))
                                    .padding(6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                PixelMissionIcon(
                                    iconKey = def.iconKey,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = def.name,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pixelPrimaryText(),
                                    maxLines = 2,
                                )
                                Text(
                                    text = "${def.priceCoins} monedas",
                                    fontSize = 14.sp,
                                    color = pixelSecondaryText(),
                                )
                                Text(
                                    text = blackLimitLabel(def.limitType),
                                    fontSize = 14.sp,
                                    color = pixelSecondaryText(),
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PixelGoldButton(
                                text = "Editar",
                                onClick = { editingBlackItem = def },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(PixelSpacing.ButtonHeight),
                                enabled = !pending,
                            )
                            PixelPrimaryButton(
                                text = "Borrar",
                                onClick = { deleteBlackItem(def) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(PixelSpacing.ButtonHeight),
                                enabled = !pending,
                            )
                        }
                    }
                }
            }
        }

        // --- Objetos de la tienda (BD v10) -----------------------------
        // Solo se listan los objetos PROPIOS (los de serie no se pueden
        // editar ni borrar). La creación abre un diálogo con los mismos
        // campos que la edición; la cabecera solo lleva el botón de apertura.
        item(key = "objetos-header") {
            SectionTitle(text = "Objetos de la tienda")
        }
        item(key = "objetos-crear") {
            ConfigActionButton(
                text = "Crear objeto",
                enabled = !pending,
                containerColor = pixelActionColor(),
                contentColor = pixelOnActionColor(),
                onClick = { showCreateCustomItem = true },
            )
        }
        if (customShopItems.isEmpty()) {
            item(key = "objetos-vacio") {
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Todavía no tienes objetos propios.",
                        fontSize = 15.sp,
                        color = pixelSecondaryText(),
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        } else {
            items(
                items = customShopItems,
                key = { "objeto-propio-${it.key}" },
            ) { item ->
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(pixelCardElevatedColor(), RoundedCornerShape(14.dp))
                                    .border(1.5.dp, item.rarity.color, RoundedCornerShape(14.dp))
                                    .padding(6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                PixelShopGalleryIcon(
                                    iconKey = item.iconKey,
                                    tint = PixelColors.TextPrimary,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = item.title,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pixelPrimaryText(),
                                    maxLines = 2,
                                )
                                Text(
                                    text = "${item.priceCoins} monedas",
                                    fontSize = 14.sp,
                                    color = pixelSecondaryText(),
                                )
                                Text(
                                    text = item.rarity.label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = item.rarity.color,
                                )
                                Text(
                                    text = "Efecto: ${shopEffectLabel(item.effectType)}",
                                    fontSize = 14.sp,
                                    color = pixelSecondaryText(),
                                )
                                Text(
                                    text = "Límite: ${shopLimitLabel(item)}",
                                    fontSize = 14.sp,
                                    color = pixelSecondaryText(),
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PixelGoldButton(
                                text = "Editar",
                                onClick = { editingCustomItem = item },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(PixelSpacing.ButtonHeight),
                                enabled = !pending,
                            )
                            PixelPrimaryButton(
                                text = "Borrar",
                                onClick = { deleteCustomShopItem(item) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(PixelSpacing.ButtonHeight),
                                enabled = !pending,
                            )
                        }
                    }
                }
            }
        }

        // --- Recordatorios (Fase 4) ------------------------------------
        item(key = "recordatorios-header") {
            SectionTitle(text = "Recordatorios")
        }
        item(key = "recordatorios-add") {
            Surface(
                color = pixelCardColor(),
                border = pixelSubtleBorder(),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = pixelCardElevation(),
                modifier = Modifier.fillMaxWidth(),
            ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                ConfigActionButton(
                    text = "Añadir recordatorio",
                    enabled = !pending,
                    containerColor = pixelActionColor(),
                    contentColor = pixelOnActionColor(),
                    onClick = { showAddReminder = true },
                )
                Text(
                    text = "Si deniegas el permiso de notificaciones, los avisos no sonarán.",
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    color = pixelSecondaryText(),
                )
            }
            }
        }
        if (reminders.isEmpty()) {
            item(key = "recordatorios-vacio") {
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Todavía no tienes recordatorios.",
                        fontSize = 15.sp,
                        color = pixelSecondaryText(),
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        } else {
            items(
                items = reminders,
                key = { "recordatorio-${it.id}" },
            ) { reminder ->
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = reminderTimeLabel(reminder.timeMinutesOfDay),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = pixelPrimaryText(),
                            )
                            Text(
                                text = reminder.missionName ?: "General",
                                fontSize = 14.sp,
                                color = pixelSecondaryText(),
                                maxLines = 2,
                            )
                        }
                        Switch(
                            checked = reminder.enabled,
                            onCheckedChange = { enabled ->
                                setReminderEnabled(reminder, enabled)
                            },
                            enabled = !pending,
                        )
                        PixelPrimaryButton(
                            text = "Borrar",
                            onClick = { deleteReminder(reminder) },
                            modifier = Modifier.height(PixelSpacing.ButtonHeight),
                            enabled = !pending,
                        )
                    }
                }
            }
        }
        item(key = "health-estado") {
            Surface(
                color = pixelCardColor(),
                border = pixelSubtleBorder(),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = pixelCardElevation(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Health Connect",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
                    )
                    val neededHealthKinds = missions
                        .map { it.mission }
                        .filter { it.verifyType == VerifyType.HEALTH_CONNECT }
                        .map { it.healthKind }
                        .toSet()
                    val missingHealthKinds = neededHealthKinds - healthUiState.grantedKinds
                    Text(
                        text = when {
                            !healthUiState.sdkAvailable ->
                                "Health Connect no disponible"
                            neededHealthKinds.isNotEmpty() && missingHealthKinds.isEmpty() ->
                                "Health Connect: permiso concedido"
                            healthUiState.grantedKinds.isNotEmpty() -> {
                                val falta = missingHealthKinds.joinToString(", ") { kind ->
                                    if (kind == HealthKind.STEPS) "Pasos" else "Ejercicio"
                                }
                                if (falta.isBlank()) {
                                    "Health Connect: permiso concedido"
                                } else {
                                    "Health Connect: permiso parcial (falta: $falta)"
                                }
                            }
                            else ->
                                "Health Connect: sin permiso"
                        },
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = pixelSecondaryText(),
                    )
                    if (!healthUiState.sdkAvailable) {
                        Text(
                            text = "Instala Health Connect desde Play Store " +
                                "para verificar esta misión",
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = pixelSecondaryText(),
                        )
                    }
                    if (healthUiState.sdkAvailable && missingHealthKinds.isNotEmpty()) {
                        ConfigActionButton(
                            text = "Conceder permiso",
                            enabled = !pending,
                            containerColor = PixelColors.Accent,
                            contentColor = PixelColors.CardWhite,
                            onClick = { requestMissingHealthPermissions() },
                        )
                    }
                }
            }
        }

        // --- Misión de resurrección ------------------------------------
        item(key = "resurreccion-header") {
            SectionTitle(text = "Misión de resurrección")
        }
        item(key = "resurreccion-form") {
            Surface(
                color = pixelCardColor(),
                border = pixelSubtleBorder(),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = pixelCardElevation(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    // Etiquetas con el mismo gap (8 dp) sobre su campo.
                    verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
                ) {
                    // Título fijo sobre el campo (sin etiqueta flotante: al
                    // sincronizar el valor desde el flujo, la etiqueta
                    // animada se solapaba con el texto en las capturas).
                    Text(
                        text = "Nombre de la misión",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
                    )
                    OutlinedTextField(
                        value = resurrectionName,
                        onValueChange = {
                            if (it.length <= 45) {
                                resurrectionName = it
                                resurrectionDirty = true
                            }
                        },
                        singleLine = true,
                        enabled = !pending,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = pixelPrimaryColor(),
                            unfocusedBorderColor = pixelBorderColor(),
                            focusedContainerColor = pixelCardColor(),
                            unfocusedContainerColor = pixelCardColor(),
                            cursorColor = pixelPrimaryColor(),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(PixelSpacing.FieldHeight),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        // Etiqueta en una sola línea con ancho fijo; el
                        // stepper queda alineado a la derecha en la misma fila.
                        Text(
                            text = "Objetivo",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.width(96.dp),
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        StepperButton(
                            text = "-",
                            enabled = !pending && resurrectionTarget > 1,
                            onClick = {
                                if (resurrectionTarget > 1) {
                                    resurrectionTarget--
                                    resurrectionDirty = true
                                }
                            },
                        )
                        Text(
                            text = resurrectionTarget.toString(),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.size(width = 52.dp, height = 28.dp),
                        )
                        StepperButton(
                            text = "+",
                            enabled = !pending && resurrectionTarget < 999,
                            onClick = {
                                if (resurrectionTarget < 999) {
                                    resurrectionTarget++
                                    resurrectionDirty = true
                                }
                            },
                        )
                    }
                    Text(
                        text = "Progreso actual: ${resurrection.currentQty} de ${resurrection.targetQty}",
                        fontSize = 14.sp,
                        color = pixelSecondaryText(),
                    )
                    ConfigActionButton(
                        text = "Guardar",
                        enabled = !pending && resurrectionName.isNotBlank(),
                        containerColor = pixelActionColor(),
                        contentColor = pixelOnActionColor(),
                        onClick = { saveResurrection() },
                    )
                }
            }
        }
        }
    }

    // Popup de actualización tras la búsqueda manual: el mismo
    // `UpdateDialog` del arranque en el shell, sin tocar su comportamiento
    // allí. «Más tarde» persiste el descartado como en el shell;
    // «Actualizar» descarga dentro de la app (ver startUpdateDownload).
    val updateInfoBeingShown = updateInfoToShow
    if (updateInfoBeingShown != null) {
        UpdateDialog(
            info = updateInfoBeingShown,
            onLater = {
                updateInfoToShow = null
                scope.launch {
                    try {
                        repository.setDismissedUpdateVersionCode(
                            updateInfoBeingShown.latestVersionCode,
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // El diálogo ya está cerrado; si el guardado falla,
                        // la versión podrá avisarse en un chequeo próximo.
                    }
                }
            },
            onUpdate = { startUpdateDownload(updateInfoBeingShown) },
        )
    }
    if (showInstallPermissionDialog) {
        InstallPermissionDialog(
            onOpenSettings = {
                showInstallPermissionDialog = false
                apkInstaller.openInstallPermissionSettings(context)
            },
            onCancel = { showInstallPermissionDialog = false },
        )
    }
    if (downloadingUpdate) {
        DownloadUpdateDialog(
            downloadedBytes = downloadDownloadedBytes,
            totalBytes = downloadTotalBytes,
            onCancelDownload = { cancelUpdateDownload() },
        )
    }

    val missionBeingEdited = editingMission
    if (missionBeingEdited != null) {
        NewMissionDialog(
            onDismiss = { editingMission = null },
            punishmentDefs = punishmentDefs,
            initialName = missionBeingEdited.name,
            initialIconKey = missionBeingEdited.iconKey,
            initialFrequency = missionBeingEdited.frequency,
            initialTargetQty = missionBeingEdited.targetQty,
            initialPunishmentId = missionBeingEdited.punishmentId,
            initialVerifyType = missionBeingEdited.verifyType,
            initialTimerMinutes = missionBeingEdited.timerMinutes,
            initialHealthKind = missionBeingEdited.healthKind,
            editingMissionId = missionBeingEdited.id,
            onUpdate = { name, iconKey, frequency, targetQty, punishmentId,
                         verifyType, timerMinutes, healthKind ->
                repository.updateMission(
                    id = missionBeingEdited.id,
                    name = name,
                    iconKey = iconKey,
                    frequency = frequency,
                    targetQty = targetQty,
                    punishmentId = punishmentId,
                    verifyType = verifyType,
                    timerMinutes = timerMinutes,
                    healthKind = healthKind,
                )
            },
            onSavedUpdated = { scheduling ->
                editingMission = null
                showScheduling(
                    scheduling,
                    appliedText = "Misión actualizada.",
                    scheduledText = "Edición programada: se aplicará el $nextWeekdayName",
                )
            },
            onError = { message ->
                // El diálogo muestra el mensaje tal cual; queda también en
                // la pantalla de Configuración al cerrarlo.
                errorMessage = message
            },
        )
    }

    val blackItemBeingEdited = editingBlackItem
    if (blackItemBeingEdited != null) {
        EditBlackItemDialog(
            def = blackItemBeingEdited,
            onDismiss = { editingBlackItem = null },
            onUpdate = { name, iconKey, priceCoins, limitType ->
                repository.updateBlackItem(
                    id = blackItemBeingEdited.id,
                    name = name,
                    iconKey = iconKey,
                    priceCoins = priceCoins,
                    limitType = limitType,
                )
            },
            onSavedUpdated = { scheduling ->
                editingBlackItem = null
                showScheduling(
                    scheduling,
                    appliedText = "Capricho actualizado.",
                    scheduledText = "Edición del capricho programada: se aplicará el $nextWeekdayName",
                )
            },
            onError = { message ->
                // El diálogo muestra el mensaje tal cual; queda también en
                // la pantalla de Configuración al cerrarlo.
                errorMessage = message
            },
        )
    }

    if (showCreateCustomItem) {
        CreateCustomShopItemDialog(
            onDismiss = { showCreateCustomItem = false },
            onCreate = { draft ->
                val key = repository.createCustomShopItem(draft)
                // `createCustomShopItem` devuelve siempre la clave: si aún
                // no aparece en el catálogo visible, quedó programada para
                // el día siguiente al de edición.
                if (repository.shopItems.first().any { it.key == key }) {
                    ChangeScheduling.APPLIED_IMMEDIATELY
                } else {
                    ChangeScheduling.SCHEDULED_TUESDAY
                }
            },
            onSavedCreated = { scheduling, cleanName ->
                showCreateCustomItem = false
                showScheduling(
                    scheduling,
                    appliedText = "Objeto «$cleanName» creado.",
                    scheduledText = "Objeto «$cleanName» programado: se aplicará el $nextWeekdayName",
                )
            },
            onError = { message ->
                // El diálogo muestra el mensaje tal cual; queda también en
                // la pantalla de Configuración al cerrarlo.
                errorMessage = message
            },
        )
    }

    val customItemBeingEdited = editingCustomItem
    if (customItemBeingEdited != null) {
        EditCustomShopItemDialog(
            item = customItemBeingEdited,
            onDismiss = { editingCustomItem = null },
            onUpdate = { draft ->
                repository.updateCustomShopItem(customItemBeingEdited.key, draft)
            },
            onSavedUpdated = { scheduling ->
                editingCustomItem = null
                showScheduling(
                    scheduling,
                    appliedText = "Objeto actualizado.",
                    scheduledText = "Edición del objeto programada: se aplicará el $nextWeekdayName",
                )
            },
            onError = { message ->
                // El diálogo muestra el mensaje tal cual; queda también en
                // la pantalla de Configuración al cerrarlo.
                errorMessage = message
            },
        )
    }

    if (showAddReminder) {
        AddReminderDialog(
            missions = missions.map { it.mission },
            requestNotificationsOnSave = reminders.none { it.enabled },
            onDismiss = { showAddReminder = false },
            onSave = { missionId, timeMinutesOfDay ->
                repository.addReminder(missionId, timeMinutesOfDay)
            },
            onSaved = {
                showAddReminder = false
                errorMessage = null
                infoMessage = "Recordatorio añadido."
            },
            onError = { message ->
                // El diálogo muestra el mensaje tal cual; queda también en
                // la pantalla de Configuración al cerrarlo.
                errorMessage = message
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = pixelAccentText(),
        // Ritmo uniforme en todas las secciones: 24 dp sobre el título
        // (10 del arreglo vertical de la lista + 14 aquí) y 10 dp debajo
        // (los del arreglo vertical hasta el siguiente elemento).
        modifier = Modifier.padding(top = PixelSpacing.SectionTitleTopExtra),
    )
}

@Composable
private fun MessageSurface(
    text: String,
    borderColor: androidx.compose.ui.graphics.Color,
    textColor: androidx.compose.ui.graphics.Color,
) {
    Surface(
        color = pixelCardColor(),
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(16.dp),
        shadowElevation = pixelCardElevation(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            color = textColor,
            modifier = Modifier.padding(10.dp),
        )
    }
}

@Composable
private fun ConfigActionButton(
    text: String,
    enabled: Boolean,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    // Puente al kit: misma presión 0.97, radio 16 dp y altura 48 dp; los
    // llamantes ya pasan el verde/dorado con los tokens del tema en curso.
    PixelColoredButton(
        text = text,
        onClick = onClick,
        enabled = enabled,
        containerColor = containerColor,
        contentColor = contentColor,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Texto exacto del límite de un capricho: «1 por semana» o «1 por mes». */
private fun blackLimitLabel(limitType: BlackLimitType): String = when (limitType) {
    BlackLimitType.WEEKLY -> "1 por semana"
    BlackLimitType.MONTHLY -> "1 por mes"
}

/** Selector de límite del capricho: dos opciones a ancho repartido. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BlackLimitSelector(
    limitType: BlackLimitType,
    enabled: Boolean,
    onSelect: (BlackLimitType) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            BlackLimitType.WEEKLY to "1 por semana",
            BlackLimitType.MONTHLY to "1 por mes",
        ).forEach { (option, label) ->
            FilterChip(
                selected = limitType == option,
                onClick = { onSelect(option) },
                enabled = enabled,
                label = {
                    Text(
                        text = label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                shape = RoundedCornerShape(percent = 50),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = pixelCardColor(),
                    labelColor = pixelSecondaryText(),
                    selectedContainerColor = PixelColors.Accent,
                        selectedLabelColor = PixelColors.CardWhite,
                                        disabledContainerColor = pixelDisabledContainer(),
                    disabledSelectedContainerColor = pixelDisabledContainer(),
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            )
        }
    }
}

/** Selector de icono del catálogo de misiones en rejilla de 2 columnas. */
@Composable
private fun BlackIconGrid(
    iconKey: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MissionIconCatalog.chunked(2).forEach { rowIcons ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowIcons.forEach { icon ->
                    val selected = iconKey == icon.key
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (selected) PixelColors.Accent.copy(alpha = 0.35f) else pixelCardColor(),
                                RoundedCornerShape(16.dp),
                            )
                            .border(
                                width = if (selected) 3.dp else 1.5.dp,
                                color = if (selected) {
                                    PixelColors.Accent
                                } else {
                                    pixelBorderColor()
                                },
                                shape = RoundedCornerShape(16.dp),
                            )
                            .selectable(
                                selected = selected,
                                enabled = enabled,
                                role = Role.RadioButton,
                                onClick = { onSelect(icon.key) },
                            )
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PixelMissionIcon(
                            iconKey = icon.key,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = icon.label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
                if (rowIcons.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Hora de un recordatorio en formato «HH:mm» desde sus minutos del día. */
private fun reminderTimeLabel(timeMinutesOfDay: Int): String {
    val minutes = timeMinutesOfDay.coerceIn(0, 23 * 60 + 59)
    return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)
}

/**
 * Diálogo «Nuevo recordatorio» (Fase 4): selector de misión con chips
 * «General» más las misiones actuales y un [TimePicker] de Material 3
 * (hora por defecto: la actual al abrir el diálogo). Al guardar el
 * primero se pide el permiso de notificaciones antes de añadirlo; si se
 * deniega, el recordatorio se guarda igual y la nota visible lo explica.
 * Los errores del repositorio se muestran tal cual en el diálogo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddReminderDialog(
    missions: List<Mission>,
    requestNotificationsOnSave: Boolean,
    onDismiss: () -> Unit,
    onSave: suspend (missionId: Long?, timeMinutesOfDay: Int) -> Long,
    onSaved: () -> Unit,
    onError: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var selectedMissionId by remember { mutableStateOf<Long?>(null) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val initialTime = remember { LocalTime.now() }
    val timePickerState = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = true,
    )
    val ensureNotificationsPermission = rememberEnsureNotificationsPermission()

    fun save() {
        if (saving) return
        val missionId = selectedMissionId
        val timeMinutesOfDay = timePickerState.hour * 60 + timePickerState.minute
        fun launchSave() {
            saving = true
            errorMessage = null
            scope.launch {
                try {
                    onSave(missionId, timeMinutesOfDay)
                    onSaved()
                    onDismiss()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Mensaje del repositorio tal cual (en español).
                    val message = e.message?.takeIf { it.isNotBlank() }
                        ?: "No se pudo guardar el recordatorio. Inténtalo de nuevo."
                    errorMessage = message
                    onError(message)
                } finally {
                    saving = false
                }
            }
        }
        if (requestNotificationsOnSave) {
            ensureNotificationsPermission { launchSave() }
        } else {
            launchSave()
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = pixelCardElevatedColor(),
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Nuevo recordatorio",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = pixelPrimaryText(),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                Text(
                    text = "Misión",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReminderMissionChip(
                        label = "General",
                        selected = selectedMissionId == null,
                        enabled = !saving,
                        onClick = { selectedMissionId = null },
                    )
                    missions.forEach { mission ->
                        ReminderMissionChip(
                            label = mission.name,
                            selected = selectedMissionId == mission.id,
                            enabled = !saving,
                            onClick = { selectedMissionId = mission.id },
                        )
                    }
                }
                Text(
                    text = "Hora",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                )
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TimePicker(state = timePickerState)
                }
                Text(
                    text = "Si deniegas el permiso de notificaciones, los avisos no sonarán.",
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    color = pixelSecondaryText(),
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        fontSize = 14.sp,
                        color = pixelErrorText(),
                    )
                }
            }
        },
        confirmButton = {
            PixelActionButton(
                text = if (saving) "Guardando..." else "Guardar recordatorio",
                onClick = { save() },
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
                enabled = !saving,
            )
        },
        dismissButton = {
            TextButton(
                onClick = { if (!saving) onDismiss() },
                enabled = !saving,
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            ) {
                Text(
                    text = "Cancelar",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelSecondaryText(),
                )
            }
        },
    )
}

/** Chip a ancho completo del selector de misión del recordatorio. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderMissionChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        shape = RoundedCornerShape(percent = 50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = pixelCardColor(),
            labelColor = pixelSecondaryText(),
            selectedContainerColor = PixelColors.Accent,
                        selectedLabelColor = PixelColors.CardWhite,
                        disabledContainerColor = pixelDisabledContainer(),
            disabledSelectedContainerColor = pixelDisabledContainer(),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
    )
}

/**
 * Diálogo «Editar capricho» con los mismos campos que el formulario inline.
 * Los errores del repositorio (p. ej. el gating del día de edición) se muestran tal
 * cual en el diálogo y se avisan con [onError], sin sustituirlos por un
 * genérico (solo si el mensaje viniera vacío se usa un texto de reserva).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditBlackItemDialog(
    def: BlackItemDef,
    onDismiss: () -> Unit,
    onUpdate: suspend (name: String, iconKey: String, priceCoins: Int, limitType: BlackLimitType) -> ChangeScheduling,
    onSavedUpdated: (ChangeScheduling) -> Unit,
    onError: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember(def.id) { mutableStateOf(def.name) }
    var priceText by remember(def.id) { mutableStateOf(def.priceCoins.toString()) }
    var limitType by remember(def.id) { mutableStateOf(def.limitType) }
    var iconKey by remember(def.id) { mutableStateOf(def.iconKey) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val price = priceText.trim().toIntOrNull()
    val priceValid = price != null && price >= 1

    fun save() {
        val cleanName = name.trim()
        val cleanPrice = price
        if (saving || cleanName.isEmpty() || cleanPrice == null || cleanPrice < 1) return
        saving = true
        errorMessage = null
        scope.launch {
            try {
                val scheduling = onUpdate(cleanName, iconKey, cleanPrice, limitType)
                onSavedUpdated(scheduling)
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Mensaje del repositorio tal cual (en español), sin genérico.
                val message = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo guardar el capricho. Inténtalo de nuevo."
                errorMessage = message
                onError(message)
            } finally {
                saving = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = pixelCardElevatedColor(),
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Editar capricho",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = pixelPrimaryText(),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                // Etiquetas con el mismo gap (8 dp) sobre su campo.
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                Text(
                    text = "Nombre del capricho",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    placeholder = { Text(text = "Ej.: Hamburguesa", fontSize = 14.sp) },
                    singleLine = true,
                    enabled = !saving,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = pixelPrimaryColor(),
                        unfocusedBorderColor = pixelBorderColor(),
                        focusedContainerColor = pixelCardColor(),
                        unfocusedContainerColor = pixelCardColor(),
                        disabledContainerColor = pixelDisabledContainer(),
                        cursorColor = pixelPrimaryColor(),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PixelSpacing.FieldHeight),
                )
                Text(
                    text = "Precio en monedas",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { if (it.length <= 9) priceText = it },
                    placeholder = { Text(text = "Ej.: 5", fontSize = 14.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !saving,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = pixelPrimaryColor(),
                        unfocusedBorderColor = pixelBorderColor(),
                        focusedContainerColor = pixelCardColor(),
                        unfocusedContainerColor = pixelCardColor(),
                        disabledContainerColor = pixelDisabledContainer(),
                        cursorColor = pixelPrimaryColor(),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PixelSpacing.FieldHeight),
                )
                Text(
                    text = "Límite",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                )
                BlackLimitSelector(
                    limitType = limitType,
                    enabled = !saving,
                    onSelect = { limitType = it },
                )
                Text(
                    text = "Icono",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                )
                BlackIconGrid(
                    iconKey = iconKey,
                    enabled = !saving,
                    onSelect = { iconKey = it },
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        fontSize = 14.sp,
                        color = pixelErrorText(),
                    )
                }
            }
        },
        confirmButton = {
            PixelActionButton(
                text = "Guardar capricho",
                onClick = { save() },
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
                enabled = name.isNotBlank() && priceValid && !saving,
            )
        },
        dismissButton = {
            TextButton(
                onClick = { if (!saving) onDismiss() },
                enabled = !saving,
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            ) {
                Text(
                    text = "Cancelar",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelSecondaryText(),
                )
            }
        },
    )
}


// Objetos propios de tienda (BD v10): se añaden al final del fichero.
// ---------------------------------------------------------------------------

/** Campo de texto con el estilo de los formularios de Configuración. */
@Composable
private fun CustomShopTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    maxLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(text = placeholder, fontSize = 14.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = singleLine,
        maxLines = maxLines,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = pixelPrimaryColor(),
            unfocusedBorderColor = pixelBorderColor(),
            focusedContainerColor = pixelCardColor(),
            unfocusedContainerColor = pixelCardColor(),
            disabledContainerColor = pixelDisabledContainer(),
            cursorColor = pixelPrimaryColor(),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(PixelSpacing.FieldHeight),
    )
}

/** Etiqueta de campo de formulario (16 sp en negrita, sobre su campo). */
@Composable
private fun CustomShopFieldLabel(text: String) {
    Text(
        text = text,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = pixelPrimaryText(),
    )
}

/** Error junto al campo (14 sp, color de error del tema). */
@Composable
private fun CustomShopFieldError(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        color = pixelErrorText(),
    )
}

/**
 * Campos del editor de objetos propios, compartidos por los diálogos
 * de creación y de edición: nombre (con error junto al
 * campo si quedó vacío tras tocarlo), descripción, precio (error si no es
 * ≥ 1 tras tocarlo), rareza (5 chips con su color), icono (rejilla de la
 * galería cerrada), límite (tipo semanal/mensual + cantidad) y efecto
 * (13 opciones con nombre y descripción corta).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomShopItemFormFields(
    name: String,
    onNameChange: (String) -> Unit,
    nameTouched: Boolean,
    description: String,
    onDescriptionChange: (String) -> Unit,
    priceText: String,
    onPriceChange: (String) -> Unit,
    priceTouched: Boolean,
    rarity: ShopRarity,
    onRarityChange: (ShopRarity) -> Unit,
    iconKey: String,
    onIconChange: (String) -> Unit,
    limitType: BlackLimitType,
    limitCount: Int,
    onLimitTypeChange: (BlackLimitType) -> Unit,
    onLimitCountChange: (Int) -> Unit,
    effectType: ShopEffectType,
    onEffectChange: (ShopEffectType) -> Unit,
    enabled: Boolean,
) {
    val price = priceText.trim().toIntOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall)) {
        CustomShopFieldLabel(text = "Nombre del objeto")
        CustomShopTextField(
            value = name,
            onValueChange = onNameChange,
            placeholder = "Ej.: Gema de la suerte",
            enabled = enabled,
        )
        if (nameTouched && name.isBlank()) {
            CustomShopFieldError(text = "El nombre del objeto no puede estar vacío.")
        }
        CustomShopFieldLabel(text = "Descripción")
        CustomShopTextField(
            value = description,
            onValueChange = onDescriptionChange,
            placeholder = "Ej.: Brillará en tu mochila",
            enabled = enabled,
            singleLine = false,
            maxLines = 3,
        )
        CustomShopFieldLabel(text = "Precio en monedas")
        CustomShopTextField(
            value = priceText,
            onValueChange = onPriceChange,
            placeholder = "Ej.: 5",
            enabled = enabled,
            keyboardType = KeyboardType.Number,
        )
        if (priceTouched && (price == null || price < 1)) {
            CustomShopFieldError(text = "El precio debe ser al menos 1 moneda.")
        }
        CustomShopFieldLabel(text = "Rareza")
        CustomShopRaritySelector(
            rarity = rarity,
            enabled = enabled,
            onSelect = onRarityChange,
        )
        CustomShopFieldLabel(text = "Icono")
        CustomShopIconGallery(
            iconKey = iconKey,
            enabled = enabled,
            onSelect = onIconChange,
        )
        CustomShopFieldLabel(text = "Límite")
        CustomShopLimitSelector(
            limitType = limitType,
            limitCount = limitCount,
            enabled = enabled,
            onLimitTypeChange = onLimitTypeChange,
            onLimitCountChange = onLimitCountChange,
        )
        CustomShopFieldLabel(text = "Efecto")
        CustomShopEffectSelector(
            effectType = effectType,
            enabled = enabled,
            onSelect = onEffectChange,
        )
    }
}

/** Selector de rareza: las 5 etiquetas con su color (3 + 2 en dos filas). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomShopRaritySelector(
    rarity: ShopRarity,
    enabled: Boolean,
    onSelect: (ShopRarity) -> Unit,
) {
    val rarities = ShopRarity.entries
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rarities.chunked(3).forEach { rowRarities ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowRarities.forEach { option ->
                    val selected = rarity == option
                    FilterChip(
                        selected = selected,
                        onClick = { onSelect(option) },
                        enabled = enabled,
                        label = {
                            Text(
                                text = option.label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        shape = RoundedCornerShape(percent = 50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = pixelCardColor(),
                            labelColor = pixelSecondaryText(),
                            selectedContainerColor = option.color,
                            selectedLabelColor = if (option == ShopRarity.BASICO) {
                                PixelColors.Ink
                            } else {
                                PixelColors.CardWhite
                            },
                            disabledContainerColor = pixelDisabledContainer(),
                            disabledSelectedContainerColor = pixelDisabledContainer(),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    )
                }
                if (rowRarities.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Galería de iconos permitidos en rejilla de 3 columnas (icono + etiqueta). */
@Composable
private fun CustomShopIconGallery(
    iconKey: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CustomShopIconCatalog.chunked(3).forEach { rowIcons ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowIcons.forEach { icon ->
                    val selected = iconKey == icon.key
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (selected) PixelColors.Accent.copy(alpha = 0.35f) else pixelCardColor(),
                                RoundedCornerShape(16.dp),
                            )
                            .border(
                                width = if (selected) 3.dp else 1.5.dp,
                                color = if (selected) {
                                    PixelColors.Accent
                                } else {
                                    pixelBorderColor()
                                },
                                shape = RoundedCornerShape(16.dp),
                            )
                            .selectable(
                                selected = selected,
                                enabled = enabled,
                                role = Role.RadioButton,
                                onClick = { onSelect(icon.key) },
                            )
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PixelShopGalleryIcon(
                            iconKey = icon.key,
                            tint = PixelColors.TextPrimary,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = icon.label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
                repeat(3 - rowIcons.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Selector de límite: tipo (Semanal/Mensual) + cantidad (1..5 o 1..3). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomShopLimitSelector(
    limitType: BlackLimitType,
    limitCount: Int,
    enabled: Boolean,
    onLimitTypeChange: (BlackLimitType) -> Unit,
    onLimitCountChange: (Int) -> Unit,
) {
    val maxCount = if (limitType == BlackLimitType.MONTHLY) 3 else 5
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                BlackLimitType.WEEKLY to "Semanal",
                BlackLimitType.MONTHLY to "Mensual",
            ).forEach { (option, label) ->
                FilterChip(
                    selected = limitType == option,
                    onClick = { onLimitTypeChange(option) },
                    enabled = enabled,
                    label = {
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    shape = RoundedCornerShape(percent = 50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = pixelCardColor(),
                        labelColor = pixelSecondaryText(),
                        selectedContainerColor = PixelColors.Accent,
                        selectedLabelColor = PixelColors.CardWhite,
                        disabledContainerColor = pixelDisabledContainer(),
                        disabledSelectedContainerColor = pixelDisabledContainer(),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                )
            }
        }
        Text(
            text = if (limitType == BlackLimitType.WEEKLY) {
                "Veces por semana"
            } else {
                "Veces al mes"
            },
            fontSize = 14.sp,
            color = pixelSecondaryText(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (1..maxCount).forEach { count ->
                FilterChip(
                    selected = limitCount == count,
                    onClick = { onLimitCountChange(count) },
                    enabled = enabled,
                    label = {
                        Text(
                            text = count.toString(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    shape = RoundedCornerShape(percent = 50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = pixelCardColor(),
                        labelColor = pixelSecondaryText(),
                        selectedContainerColor = PixelColors.Accent,
                        selectedLabelColor = PixelColors.CardWhite,
                        disabledContainerColor = pixelDisabledContainer(),
                        disabledSelectedContainerColor = pixelDisabledContainer(),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                )
            }
        }
    }
}

/** Selector de efecto: las 13 opciones con nombre y descripción corta. */
@Composable
private fun CustomShopEffectSelector(
    effectType: ShopEffectType,
    enabled: Boolean,
    onSelect: (ShopEffectType) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ShopEffectType.entries.forEach { option ->
            val selected = effectType == option
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (selected) PixelColors.Accent.copy(alpha = 0.35f) else pixelCardColor(),
                        RoundedCornerShape(16.dp),
                    )
                    .border(
                        width = if (selected) 3.dp else 1.5.dp,
                        color = if (selected) {
                            PixelColors.Accent
                        } else {
                            pixelBorderColor()
                        },
                        shape = RoundedCornerShape(16.dp),
                    )
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) },
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = shopEffectLabel(option),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                )
                Text(
                    text = shopEffectDescription(option),
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    color = pixelSecondaryText(),
                )
            }
        }
    }
}

/** Selector de día de edición: 7 días ISO (3 + 3 + 1) en chips de 48 dp. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeekdaySelector(
    selectedWeekday: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..7).chunked(3).forEach { rowDays ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowDays.forEach { day ->
                    val name = weekdayNameInSpanish(day)
                    val label = name.substring(0, 1).uppercase(Locale.ROOT) + name.substring(1)
                    FilterChip(
                        selected = selectedWeekday == day,
                        onClick = { onSelect(day) },
                        enabled = enabled,
                        label = {
                            Text(
                                text = label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        shape = RoundedCornerShape(percent = 50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = pixelCardColor(),
                            labelColor = pixelSecondaryText(),
                            selectedContainerColor = PixelColors.Accent,
                            selectedLabelColor = PixelColors.CardWhite,
                            disabledContainerColor = pixelDisabledContainer(),
                            disabledSelectedContainerColor = pixelDisabledContainer(),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    )
                }
                // Última fila incompleta: huecos para mantener el ancho.
                repeat(3 - rowDays.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * Diálogo «Crear objeto»: mismos campos que [EditCustomShopItemDialog]
 * con apoyos por defecto (Común, gema, doble monedas hoy, límite semanal
 * ×2). Cancelar («Cerrar», toque fuera o Atrás) descarta sin guardar;
 * si el repositorio lanza, el error se muestra tal cual y no se crea nada.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateCustomShopItemDialog(
    onDismiss: () -> Unit,
    onCreate: suspend (CustomShopItemDraft) -> ChangeScheduling,
    onSavedCreated: (ChangeScheduling, String) -> Unit,
    onError: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var nameTouched by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var priceTouched by remember { mutableStateOf(false) }
    var rarity by remember { mutableStateOf(ShopRarity.COMUN) }
    var iconKey by remember { mutableStateOf("gem") }
    var limitType by remember { mutableStateOf(BlackLimitType.WEEKLY) }
    var limitCount by remember { mutableIntStateOf(2) }
    var effectType by remember { mutableStateOf(ShopEffectType.DOUBLE_COINS_TODAY) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val price = priceText.trim().toIntOrNull()
    val priceValid = price != null && price >= 1

    fun save() {
        val cleanName = name.trim()
        val cleanPrice = price
        if (saving || cleanName.isEmpty() || cleanPrice == null || cleanPrice < 1) return
        saving = true
        errorMessage = null
        scope.launch {
            try {
                val scheduling = onCreate(
                    CustomShopItemDraft(
                        title = cleanName,
                        description = description.trim(),
                        priceCoins = cleanPrice,
                        limitType = limitType,
                        limitCount = limitCount,
                        rarity = rarity,
                        iconKey = iconKey,
                        effectType = effectType,
                    ),
                )
                onSavedCreated(scheduling, cleanName)
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Mensaje del repositorio tal cual (en español), sin genérico.
                val message = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo crear el objeto. Inténtalo de nuevo."
                errorMessage = message
                onError(message)
            } finally {
                saving = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = pixelCardElevatedColor(),
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Crear objeto",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = pixelPrimaryText(),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                CustomShopItemFormFields(
                    name = name,
                    onNameChange = {
                        nameTouched = true
                        if (it.length <= 60) name = it
                    },
                    nameTouched = nameTouched,
                    description = description,
                    onDescriptionChange = {
                        if (it.length <= 160) description = it
                    },
                    priceText = priceText,
                    onPriceChange = {
                        priceTouched = true
                        if (it.length <= 9) priceText = it
                    },
                    priceTouched = priceTouched,
                    rarity = rarity,
                    onRarityChange = { rarity = it },
                    iconKey = iconKey,
                    onIconChange = { iconKey = it },
                    limitType = limitType,
                    limitCount = limitCount,
                    onLimitTypeChange = { type ->
                        limitType = type
                        val maxCount = if (type == BlackLimitType.MONTHLY) 3 else 5
                        if (limitCount > maxCount) limitCount = maxCount
                    },
                    onLimitCountChange = { limitCount = it },
                    effectType = effectType,
                    onEffectChange = { effectType = it },
                    enabled = !saving,
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        fontSize = 14.sp,
                        color = pixelErrorText(),
                    )
                }
            }
        },
        confirmButton = {
            PixelActionButton(
                text = "Guardar objeto",
                onClick = { save() },
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
                enabled = name.isNotBlank() && priceValid && !saving,
            )
        },
        dismissButton = {
            TextButton(
                onClick = { if (!saving) onDismiss() },
                enabled = !saving,
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            ) {
                Text(
                    text = "Cerrar",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelSecondaryText(),
                )
            }
        },
    )
}

/**
 * Diálogo «Editar objeto» con los mismos campos que el de creación.
 * Los errores del repositorio (p. ej. el gating del día de edición) se muestran tal
 * cual en el diálogo y se avisan con [onError], sin sustituirlos por un
 * genérico (solo si el mensaje viniera vacío se usa un texto de reserva).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditCustomShopItemDialog(
    item: ShopItem,
    onDismiss: () -> Unit,
    onUpdate: suspend (CustomShopItemDraft) -> ChangeScheduling,
    onSavedUpdated: (ChangeScheduling) -> Unit,
    onError: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember(item.key) { mutableStateOf(item.title) }
    var nameTouched by remember(item.key) { mutableStateOf(false) }
    var description by remember(item.key) { mutableStateOf(item.description) }
    var priceText by remember(item.key) { mutableStateOf(item.priceCoins.toString()) }
    var priceTouched by remember(item.key) { mutableStateOf(false) }
    var rarity by remember(item.key) { mutableStateOf(item.rarity) }
    var iconKey by remember(item.key) { mutableStateOf(item.iconKey) }
    var limitType by remember(item.key) { mutableStateOf(item.limitType) }
    var limitCount by remember(item.key) { mutableIntStateOf(item.limitCount) }
    var effectType by remember(item.key) { mutableStateOf(item.effectType) }
    var saving by remember(item.key) { mutableStateOf(false) }
    var errorMessage by remember(item.key) { mutableStateOf<String?>(null) }
    val price = priceText.trim().toIntOrNull()
    val priceValid = price != null && price >= 1

    fun save() {
        val cleanName = name.trim()
        val cleanPrice = price
        if (saving || cleanName.isEmpty() || cleanPrice == null || cleanPrice < 1) return
        saving = true
        errorMessage = null
        scope.launch {
            try {
                val scheduling = onUpdate(
                    CustomShopItemDraft(
                        title = cleanName,
                        description = description.trim(),
                        priceCoins = cleanPrice,
                        limitType = limitType,
                        limitCount = limitCount,
                        rarity = rarity,
                        iconKey = iconKey,
                        effectType = effectType,
                    ),
                )
                onSavedUpdated(scheduling)
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Mensaje del repositorio tal cual (en español), sin genérico.
                val message = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo guardar el objeto. Inténtalo de nuevo."
                errorMessage = message
                onError(message)
            } finally {
                saving = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = pixelCardElevatedColor(),
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Editar objeto",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = pixelPrimaryText(),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                CustomShopItemFormFields(
                    name = name,
                    onNameChange = {
                        nameTouched = true
                        if (it.length <= 60) name = it
                    },
                    nameTouched = nameTouched,
                    description = description,
                    onDescriptionChange = {
                        if (it.length <= 160) description = it
                    },
                    priceText = priceText,
                    onPriceChange = {
                        priceTouched = true
                        if (it.length <= 9) priceText = it
                    },
                    priceTouched = priceTouched,
                    rarity = rarity,
                    onRarityChange = { rarity = it },
                    iconKey = iconKey,
                    onIconChange = { iconKey = it },
                    limitType = limitType,
                    limitCount = limitCount,
                    onLimitTypeChange = { type ->
                        limitType = type
                        val maxCount = if (type == BlackLimitType.MONTHLY) 3 else 5
                        if (limitCount > maxCount) limitCount = maxCount
                    },
                    onLimitCountChange = { limitCount = it },
                    effectType = effectType,
                    onEffectChange = { effectType = it },
                    enabled = !saving,
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        fontSize = 14.sp,
                        color = pixelErrorText(),
                    )
                }
            }
        },
        confirmButton = {
            PixelActionButton(
                text = "Guardar objeto",
                onClick = { save() },
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
                enabled = name.isNotBlank() && priceValid && !saving,
            )
        },
        dismissButton = {
            TextButton(
                onClick = { if (!saving) onDismiss() },
                enabled = !saving,
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            ) {
                Text(
                    text = "Cancelar",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelSecondaryText(),
                )
            }
        },
    )
}

/**
 * Texto en español por tipo de fallo de descarga, tal como sugiere el
 * KDoc de `ApkDownloader` en la capa de sistema. El detalle técnico de
 * `Network`/`Io` no se pinta: es para diagnóstico, no para la persona.
 */
private fun downloadErrorText(error: ApkDownloadError): String = when (error) {
    ApkDownloadError.InvalidUrl -> "La dirección de descarga no es válida."
    is ApkDownloadError.Http ->
        "El servidor de descargas no respondió (código ${error.code})."
    ApkDownloadError.TooLarge -> "El archivo descargado es demasiado grande."
    ApkDownloadError.EmptyResponse -> "La descarga venía vacía."
    is ApkDownloadError.Network ->
        "Sin conexión o la descarga se cortó. Inténtalo de nuevo."
    is ApkDownloadError.Io -> "No se pudo guardar la actualización en el móvil."
}

/** Bytes en MB con un decimal (coma decimal en español), para el progreso. */
private fun formatUpdateMegabytes(bytes: Long): String =
    String.format(Locale("es", "ES"), "%.1f MB", bytes.coerceAtLeast(0L) / 1_048_576.0)

/**
 * Diálogo «Permiso necesario» (actualización dentro de la app): Android
 * exige permitir instalar actualizaciones para dbLife en los Ajustes del
 * sistema; sin ese permiso no se descarga ni se abre el instalador.
 * «Abrir ajustes» lleva allí vía `ApkInstaller`; «Cancelar» (o el Atrás
 * del sistema) vuelve a Configuración sin descargar nada.
 */
@Composable
private fun InstallPermissionDialog(
    onOpenSettings: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = pixelCardElevatedColor(),
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Permiso necesario",
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pixelPrimaryText(),
            )
        },
        text = {
            Text(
                text = "Android exige permitir instalar actualizaciones " +
                    "para dbLife en Ajustes. Ábrelo, permite la instalación " +
                    "para dbLife y vuelve a intentarlo.",
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = pixelSecondaryText(),
            )
        },
        confirmButton = {
            PixelActionButton(
                text = "Abrir ajustes",
                onClick = onOpenSettings,
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            )
        },
        dismissButton = {
            PixelTonalButton(
                text = "Cancelar",
                onClick = onCancel,
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            )
        },
    )
}

/**
 * Diálogo de progreso «Descargando actualización…»: barra lineal
 * determinista con porcentaje y MB cuando el servidor anuncia el total
 * (`totalBytes > 0`) e indeterminada si no lo anuncia (-1). No se cierra
 * con el Atrás ni tocando fuera: la única salida es «Cancelar descarga»,
 * que cancela el `Job` (el sistema borra el parcial) y vuelve a
 * Configuración con el aviso tranquilo de cancelación.
 */
@Composable
private fun DownloadUpdateDialog(
    downloadedBytes: Long,
    totalBytes: Long,
    onCancelDownload: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { /* Solo se sale cancelando la descarga. */ },
        containerColor = pixelCardElevatedColor(),
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Descargando actualización…",
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pixelPrimaryText(),
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                if (totalBytes > 0L) {
                    val percent = ((downloadedBytes * 100L) / totalBytes)
                        .toInt().coerceIn(0, 100)
                    LinearProgressIndicator(
                        progress = {
                            (downloadedBytes.toFloat() / totalBytes.toFloat())
                                .coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        color = pixelPrimaryColor(),
                        trackColor = pixelSecondaryText().copy(alpha = 0.3f),
                    )
                    Text(
                        text = "$percent % · ${formatUpdateMegabytes(downloadedBytes)} " +
                            "de ${formatUpdateMegabytes(totalBytes)}",
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = pixelSecondaryText(),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = pixelPrimaryColor(),
                        trackColor = pixelSecondaryText().copy(alpha = 0.3f),
                    )
                    Text(
                        text = "${formatUpdateMegabytes(downloadedBytes)} descargados",
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = pixelSecondaryText(),
                    )
                }
            }
        },
        confirmButton = {
            PixelActionButton(
                text = "Cancelar descarga",
                onClick = onCancelDownload,
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            )
        },
    )
}