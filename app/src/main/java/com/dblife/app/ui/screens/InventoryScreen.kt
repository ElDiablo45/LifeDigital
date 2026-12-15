package com.dblife.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.CosmeticCatalog
import com.dblife.app.domain.CosmeticDef
import com.dblife.app.domain.CosmeticSlot
import com.dblife.app.domain.CosmeticState
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.Player
import com.dblife.app.domain.PlayerEffects
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.domain.ShopEffectType
import com.dblife.app.ui.components.PixelTonalButton
import com.dblife.app.ui.components.pixelCardColor
import com.dblife.app.ui.components.pixelCardElevation
import com.dblife.app.ui.components.pixelErrorText
import com.dblife.app.ui.components.pixelGreenText
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelSubtleBorder
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Acción usable del detalle del inventario (mismos textos que el antiguo Inventario del Mercado). */
private data class InventoryAction(
    val label: String,
    val enabled: Boolean,
    val onClick: () -> Unit,
)

/**
 * Objeto poseído del inventario: objeto comprable con stock (también borrado
 * de la Tienda, resuelto vía `shopItemsIncludingDeleted`), la maceta
 * equipable `flower_pot` o un cosmético poseído. El orden es el mismo que
 * usaba la sección Inventario del Mercado: serie y propios en orden de
 * catálogo, la maceta y los cosméticos del catálogo.
 */
private data class InventoryEntry(
    val key: String,
    val title: String,
    val description: String,
    val iconKey: String,
    val quantity: Int,
    val rarity: ShopRarity,
    /** Efecto del objeto de tienda; null en cosméticos y en la maceta. */
    val effectType: ShopEffectType? = null,
)

/**
 * Inventario profesional (pestaña propia de la barra inferior): fondo plano
 * del tema único, título «Inventario» y, si hay objetos, rejilla de losetas
 * oscuras `surface` con borde del color de la rareza y resplandor suave solo
 * en la loseta (patrón de la tienda), icono Lucide blanco centrado e insignia
 * de cantidad en píldora de rareza. Al tocar una loseta se abre el detalle en
 * `Dialog` (misma carta que el detalle de tienda) con rareza, «Tienes N»,
 * descripción, efecto y las acciones de uso según el objeto. Si el stock
 * llega a 0 al usar, la entrada desaparece de la lista resuelta y el detalle
 * se cierra solo.
 *
 * Rejilla: 4 columnas; por debajo de 340 dp de ancho disponible baja a 3
 * para que las losetas no se recorten en pantallas estrechas (320 dp).
 */
@Composable
fun InventoryScreen(
    repository: GameRepository,
    modifier: Modifier = Modifier,
) {
    val player by repository.player.collectAsStateWithLifecycle(
        initialValue = Player(
            coins = 0, xp = 0, level = 1, lives = GameConfig.maxLives, streakDays = 0,
        ),
    )
    val inventory by repository.inventory.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val punishments by repository.punishments.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val effects by repository.effects.collectAsStateWithLifecycle(
        initialValue = PlayerEffects(),
    )
    // Incluye los propios borrados (soft delete): sus copias siguen aquí
    // con nombre, icono, rareza y efecto hasta agotar el stock.
    val allShopItems by repository.shopItemsIncludingDeleted.collectAsStateWithLifecycle(
        initialValue = ShopCatalog.items,
    )
    val cosmetics by repository.cosmetics.collectAsStateWithLifecycle(
        initialValue = CosmeticState(),
    )

    val scope = rememberCoroutineScope()
    // Los usos comparten un `usePending` global en pantalla (como en el Mercado).
    var usePending by remember { mutableStateOf(false) }
    // Pending global de cosméticos: equipar/quitar comparten un único bloqueo.
    var cosmeticPending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    // Clave del detalle abierto al tocar una loseta; null = cerrado. El
    // detalle se resuelve contra la lista viva: si el stock llega a 0, la
    // entrada desaparece y el `Dialog` deja de componerse.
    var selectedKey by remember { mutableStateOf<String?>(null) }

    val firstPunishment = punishments.firstOrNull()
    // Lecturas de presentación (la verdad de si el efecto aplica la decide
    // el repositorio al activar/usar), iguales que en el Mercado.
    val coffeeActive = (effects.xpBoostUntilEpochMs ?: 0L) > System.currentTimeMillis()
    val coinsActive = (effects.coinsBoostUntilEpochMs ?: 0L) > System.currentTimeMillis()
    val protectedToday = effects.protectedEpochDay != null &&
        effects.protectedEpochDay == java.time.LocalDate.now().toEpochDay()

    fun runUse(title: String, failureMessage: () -> String, action: suspend () -> Boolean) {
        if (usePending) return
        usePending = true
        errorMessage = null
        message = null
        scope.launch {
            try {
                val done = action()
                if (done) {
                    message = "Objeto usado: $title."
                } else {
                    errorMessage = failureMessage()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo usar $title."
            } finally {
                usePending = false
            }
        }
    }

    fun isCosmeticEquipped(def: CosmeticDef): Boolean = when (def.slot) {
        CosmeticSlot.CLOTHES -> cosmetics.equippedClothes == def.key
        CosmeticSlot.ACCESSORY -> cosmetics.equippedAccessory == def.key
    }

    fun runCosmetic(
        successMessage: String,
        failureMessage: () -> String,
        action: suspend () -> Boolean,
    ) {
        if (cosmeticPending) return
        cosmeticPending = true
        errorMessage = null
        message = null
        scope.launch {
            try {
                val done = action()
                if (done) {
                    message = successMessage
                } else {
                    errorMessage = failureMessage()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo completar la acción de estilo."
            } finally {
                cosmeticPending = false
            }
        }
    }

    fun equipCosmeticItem(def: CosmeticDef) {
        val successMessage = if (def.slot == CosmeticSlot.CLOTHES) {
            "Atuendo equipado: ${def.title}."
        } else {
            "Accesorio equipado: ${def.title}."
        }
        runCosmetic(
            successMessage = successMessage,
            failureMessage = { "No se pudo equipar ${def.title}." },
        ) {
            repository.equipCosmetic(def.key)
        }
    }

    val stockByKey = inventory.associate { it.itemKey to it.quantity }
    // Mismo orden y misma resolución que la antigua sección del Mercado:
    // serie+propios (incluidos borrados) en orden de catálogo, la maceta y
    // los cosméticos poseídos (el «Pícaro» inicial solo cuando no va equipado).
    val inventoryEntries = allShopItems.mapNotNull { item ->
        val quantity = stockByKey[item.key]?.takeIf { it > 0 } ?: return@mapNotNull null
        InventoryEntry(
            key = item.key,
            title = item.title,
            description = item.description,
            iconKey = item.iconKey,
            quantity = quantity,
            rarity = item.rarity,
            effectType = item.effectType,
        )
    } + listOfNotNull(
        stockByKey[ShopCatalog.FLOWER_POT]
            ?.takeIf { it > 0 }
            ?.let {
                InventoryEntry(
                    key = ShopCatalog.FLOWER_POT,
                    title = "Maceta",
                    description = CosmeticCatalog.flowerPotDef.description,
                    iconKey = ShopCatalog.FLOWER_POT,
                    quantity = it,
                    rarity = ShopRarity.BASICO,
                )
            },
    ) + CosmeticCatalog.items.mapNotNull { def ->
        if (def.key == CosmeticCatalog.ROGUE) {
            if (cosmetics.equippedClothes == CosmeticCatalog.ROGUE) {
                null
            } else {
                InventoryEntry(
                    key = def.key,
                    title = def.title,
                    description = def.description,
                    iconKey = def.iconKey,
                    quantity = 1,
                    rarity = shopRarityForKey(def.key),
                )
            }
        } else {
            val quantity = stockByKey[def.key]?.takeIf { it > 0 } ?: return@mapNotNull null
            InventoryEntry(
                key = def.key,
                title = def.title,
                description = def.description,
                iconKey = def.iconKey,
                quantity = quantity,
                rarity = shopRarityForKey(def.key),
            )
        }
    }

    // Acciones del detalle: exactamente los métodos, etiquetas, habilitaciones
    // y mensajes que usaba el Inventario del Mercado (de serie por clave; los
    // propios por EFECTO, consumiendo serie→propio vía el repositorio).
    fun inventoryActions(entry: InventoryEntry): List<InventoryAction> = buildList {
        when (entry.key) {
            ShopCatalog.SHIELD -> {
                val punishment = firstPunishment
                if (punishment != null) {
                    add(
                        InventoryAction("Anular castigo", !usePending) {
                            runUse("Escudo", { "No se pudo anular el castigo con escudo." }) {
                                repository.useShieldOnPunishment(punishment.id)
                            }
                        },
                    )
                }
            }
            ShopCatalog.LIFE_FLASK -> {
                add(
                    InventoryAction(
                        "+1 vida",
                        !usePending && player.lives in 1 until GameConfig.maxLives,
                    ) {
                        runUse("Frasco de vida", {
                            when {
                                player.lives <= 0 ->
                                    "Con 0 vidas manda la misión de resurrección."
                                player.lives >= GameConfig.maxLives ->
                                    "Ya tienes el máximo de vidas."
                                else -> "No se pudo usar el frasco de vida."
                            }
                        }) {
                            repository.useLifeFlaskForLife()
                        }
                    },
                )
                val punishment = firstPunishment
                if (punishment != null) {
                    add(
                        InventoryAction("Anular castigo", !usePending) {
                            runUse("Frasco de vida", { "No se pudo anular el castigo con el frasco." }) {
                                repository.useLifeFlaskOnPunishment(punishment.id)
                            }
                        },
                    )
                }
            }
            ShopCatalog.DICE -> {
                val punishment = firstPunishment
                if (punishment != null) {
                    add(
                        InventoryAction("Usar en el más próximo", !usePending) {
                            runUse("Dado del destino", { "No se pudo usar el dado del destino." }) {
                                repository.rerollPunishment(punishment.id)
                            }
                        },
                    )
                }
            }
            ShopCatalog.HOURGLASS -> {
                val punishment = firstPunishment
                if (punishment != null) {
                    add(
                        InventoryAction("Usar en el más próximo", !usePending) {
                            runUse("Reloj de arena", { "No se pudo usar el reloj de arena." }) {
                                repository.extendPunishment(punishment.id)
                            }
                        },
                    )
                }
            }
            ShopCatalog.LIGHT_BOOTS -> {
                val punishment = firstPunishment
                if (punishment != null) {
                    add(
                        InventoryAction(
                            "Usar en el más próximo",
                            !usePending && !punishment.reduced,
                        ) {
                            runUse("Botas ligeras", { "No se pudieron usar las botas ligeras." }) {
                                repository.halvePunishment(punishment.id)
                            }
                        },
                    )
                }
            }
            ShopCatalog.COFFEE -> {
                add(
                    InventoryAction(
                        "Activar hoy",
                        !usePending && entry.quantity > 0 && !coffeeActive,
                    ) {
                        runUse("Café del granjero", { "No se pudo activar el café del granjero." }) {
                            repository.activateCoffee()
                        }
                    },
                )
            }
            ShopCatalog.STREAK_UMBRELLA -> {
                add(
                    InventoryAction(
                        "Activar",
                        !usePending && entry.quantity > 0 && !effects.umbrellaArmed,
                    ) {
                        runUse("Paraguas de racha", { "No se pudo activar el paraguas de racha." }) {
                            repository.armUmbrella()
                        }
                    },
                )
            }
            ShopCatalog.MYSTERY_SEED -> {
                add(
                    InventoryAction(
                        "Plantar",
                        !usePending && entry.quantity > 0 && effects.seedPlantedEpochDay == null,
                    ) {
                        runUse("Semilla misteriosa", { "No se pudo plantar la semilla misteriosa." }) {
                            repository.plantSeed()
                        }
                    },
                )
            }
            ShopCatalog.CAMPING_DAY -> {
                add(
                    InventoryAction(
                        "Reservar mañana",
                        !usePending && entry.quantity > 0 && effects.campingRestEpochDay == null,
                    ) {
                        runUse("Día de acampada", { "No se pudo reservar el día de acampada." }) {
                            repository.scheduleCamping()
                        }
                    },
                )
            }
            else -> {
                // Objetos propios: las acciones van por EFECTO del objeto
                // elegido (los dirigidos reutilizan los métodos por efecto
                // ya existentes, con el título de ESTE objeto en los
                // mensajes). El sacrificio se lanza desde las tarjetas de Inicio.
                val effect = entry.effectType
                if (effect != null) {
                    val punishment = firstPunishment
                    when (effect) {
                        ShopEffectType.DOUBLE_XP_TODAY -> {
                            add(
                                InventoryAction(
                                    "Activar hoy",
                                    !usePending && entry.quantity > 0 && !coffeeActive,
                                ) {
                                    runUse(entry.title, {
                                        "No se pudo activar ${entry.title}."
                                    }) {
                                        repository.activateItem(entry.key)
                                    }
                                },
                            )
                        }
                        ShopEffectType.DOUBLE_COINS_TODAY -> {
                            add(
                                InventoryAction(
                                    "Activar",
                                    !usePending && entry.quantity > 0 && !coinsActive,
                                ) {
                                    runUse(entry.title, {
                                        "No se pudo activar ${entry.title}."
                                    }) {
                                        repository.activateItem(entry.key)
                                    }
                                },
                            )
                        }
                        ShopEffectType.PLANT_SEED -> {
                            add(
                                InventoryAction(
                                    "Plantar",
                                    !usePending && entry.quantity > 0 &&
                                        effects.seedPlantedEpochDay == null,
                                ) {
                                    runUse(entry.title, {
                                        "No se pudo plantar ${entry.title}."
                                    }) {
                                        repository.activateItem(entry.key)
                                    }
                                },
                            )
                        }
                        ShopEffectType.PROTECT_STREAK -> {
                            add(
                                InventoryAction(
                                    "Activar",
                                    !usePending && entry.quantity > 0 && !effects.umbrellaArmed,
                                ) {
                                    runUse(entry.title, {
                                        "No se pudo activar ${entry.title}."
                                    }) {
                                        repository.activateItem(entry.key)
                                    }
                                },
                            )
                        }
                        ShopEffectType.REST_TOMORROW -> {
                            add(
                                InventoryAction(
                                    "Reservar mañana",
                                    !usePending && entry.quantity > 0 &&
                                        effects.campingRestEpochDay == null,
                                ) {
                                    runUse(entry.title, {
                                        "No se pudo reservar ${entry.title}."
                                    }) {
                                        repository.activateItem(entry.key)
                                    }
                                },
                            )
                        }
                        ShopEffectType.PROTECTED_DAY -> {
                            add(
                                InventoryAction(
                                    "Activar hoy",
                                    !usePending && entry.quantity > 0 && !protectedToday,
                                ) {
                                    runUse(entry.title, {
                                        "No se pudo activar ${entry.title}."
                                    }) {
                                        repository.activateItem(entry.key)
                                    }
                                },
                            )
                        }
                        ShopEffectType.COMPLETE_TODAY_NO_REWARD -> {
                            add(
                                InventoryAction(
                                    "Usar",
                                    !usePending && entry.quantity > 0,
                                ) {
                                    runUse(entry.title, {
                                        "No se pudo usar ${entry.title}."
                                    }) {
                                        repository.activateItem(entry.key)
                                    }
                                },
                            )
                        }
                        ShopEffectType.ANNUL_PUNISHMENT -> {
                            if (punishment != null) {
                                add(
                                    InventoryAction("Anular castigo", !usePending) {
                                        runUse(entry.title, {
                                            "No se pudo anular el castigo con ${entry.title}."
                                        }) {
                                            repository.useShieldOnPunishment(punishment.id)
                                        }
                                    },
                                )
                            }
                        }
                        ShopEffectType.LIFE_OR_ANNUL -> {
                            add(
                                InventoryAction(
                                    "+1 vida",
                                    !usePending && player.lives in 1 until GameConfig.maxLives,
                                ) {
                                    runUse(entry.title, {
                                        when {
                                            player.lives <= 0 ->
                                                "Con 0 vidas manda la misión de resurrección."
                                            player.lives >= GameConfig.maxLives ->
                                                "Ya tienes el máximo de vidas."
                                            else -> "No se pudo usar ${entry.title}."
                                        }
                                    }) {
                                        repository.useLifeFlaskForLife()
                                    }
                                },
                            )
                            if (punishment != null) {
                                add(
                                    InventoryAction("Anular castigo", !usePending) {
                                        runUse(entry.title, {
                                            "No se pudo anular el castigo con ${entry.title}."
                                        }) {
                                            repository.useLifeFlaskOnPunishment(punishment.id)
                                        }
                                    },
                                )
                            }
                        }
                        ShopEffectType.REROLL_PUNISHMENT -> {
                            if (punishment != null) {
                                add(
                                    InventoryAction("Usar en el más próximo", !usePending) {
                                        runUse(entry.title, {
                                            "No se pudo usar ${entry.title}."
                                        }) {
                                            repository.rerollPunishment(punishment.id)
                                        }
                                    },
                                )
                            }
                        }
                        ShopEffectType.EXTEND_DEADLINE_24H -> {
                            if (punishment != null) {
                                add(
                                    InventoryAction("Usar en el más próximo", !usePending) {
                                        runUse(entry.title, {
                                            "No se pudo usar ${entry.title}."
                                        }) {
                                            repository.extendPunishment(punishment.id)
                                        }
                                    },
                                )
                            }
                        }
                        ShopEffectType.HALVE_PUNISHMENT -> {
                            if (punishment != null) {
                                add(
                                    InventoryAction(
                                        "Usar en el más próximo",
                                        !usePending && !punishment.reduced,
                                    ) {
                                        runUse(entry.title, {
                                            "No se pudieron usar ${entry.title}."
                                        }) {
                                            repository.halvePunishment(punishment.id)
                                        }
                                    },
                                )
                            }
                        }
                        ShopEffectType.SACRIFICE_LIFE -> {
                            // Sin botón aquí: el sacrificio se usa desde la
                            // tarjeta del castigo o de la misión en Inicio
                            // (con su confirmación visible del coste de 1 vida).
                        }
                    }
                } else {
                    // Cosméticos poseídos (atuendos, accesorios y la maceta):
                    // equipar/equipado y, para el accesorio equipado, «Quitar».
                    val def = CosmeticCatalog.equippableDef(entry.key)
                    if (def != null) {
                        if (isCosmeticEquipped(def)) {
                            add(InventoryAction("Equipado", false) {})
                            if (def.slot == CosmeticSlot.ACCESSORY) {
                                add(
                                    InventoryAction("Quitar", !cosmeticPending) {
                                        runCosmetic(
                                            successMessage = "Accesorio quitado.",
                                            failureMessage = {
                                                "No había ningún accesorio equipado."
                                            },
                                        ) {
                                            repository.unequipAccessory()
                                        }
                                    },
                                )
                            }
                        } else {
                            add(
                                InventoryAction("Equipar", !cosmeticPending) {
                                    equipCosmeticItem(def)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pixelScreenColor()),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = PixelSpacing.ScreenMargin,
                    end = PixelSpacing.ScreenMargin,
                    top = PixelSpacing.StepLarge,
                    bottom = PixelSpacing.StepLarge,
                ),
            verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
        ) {
            Text(
                text = "Inventario",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = pixelPrimaryText(),
                modifier = Modifier.fillMaxWidth(),
            )
            if (errorMessage != null) {
                Surface(
                    color = pixelCardColor(),
                    border = BorderStroke(1.dp, pixelErrorText()),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = pixelErrorText(),
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            if (message != null) {
                Surface(
                    color = pixelCardColor(),
                    border = BorderStroke(1.dp, pixelGreenText()),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = message.orEmpty(),
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = pixelGreenText(),
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            if (inventoryEntries.isEmpty()) {
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Todavía no tienes objetos en el inventario.",
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = pixelSecondaryText(),
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // 4 columnas; en estrecho (p. ej. 320 dp) 3, sin recortar losetas.
                    val columns = if (maxWidth < 340.dp) 3 else 4
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = PixelSpacing.ScrollEndPadding),
                        horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
                        verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
                    ) {
                        items(inventoryEntries, key = { it.key }) { entry ->
                            InventoryTile(
                                entry = entry,
                                onClick = {
                                    errorMessage = null
                                    selectedKey = entry.key
                                },
                            )
                        }
                    }
                }
            }
        }

        // Detalle al tocar una loseta: resuelto contra la lista viva, así
        // que al agotar el stock el diálogo se cierra y la loseta desaparece.
        val selectedEntry = selectedKey?.let { key ->
            inventoryEntries.firstOrNull { it.key == key }
        }
        if (selectedEntry != null) {
            InventoryDetailDialog(
                entry = selectedEntry,
                actions = inventoryActions(selectedEntry),
                errorText = errorMessage,
                onDismiss = { selectedKey = null },
            )
        }
    }
}

/**
 * Loseta de la rejilla: `surface` oscura con borde del color de la rareza y
 * resplandor suave solo en su borde (banda translúcida + sombra tintada,
 * patrón de la tienda), icono Lucide blanco centrado, insignia «×N» arriba
 * a la izquierda en píldora del color de rareza con texto oscuro y el nombre
 * debajo a 2 líneas como máximo. Semántica fusionada
 * «<nombre>, <rareza>, ×<cantidad>».
 */
@Composable
private fun InventoryTile(
    entry: InventoryEntry,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    // Banda translúcida del color de rareza alrededor de la loseta: el
    // resplandor suave visible en captura (la sombra tintada sola apenas
    // se percibe sobre el fondo oscuro), como en `RarityIconTile`.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(entry.rarity.color.copy(alpha = 0.20f), RoundedCornerShape(18.dp))
            .padding(3.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = shape,
                    ambientColor = entry.rarity.color,
                    spotColor = entry.rarity.color,
                )
                .background(PixelColors.Surface, shape)
                .border(1.5.dp, entry.rarity.color, shape)
                .clip(shape)
                .semantics(mergeDescendants = true) {
                    contentDescription = "${entry.title}, ${entry.rarity.label}, ×${entry.quantity}"
                }
                .clickable { onClick() },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 6.dp, end = 6.dp, top = 14.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                WhiteShopIcon(iconKey = entry.iconKey, modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = entry.title,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.TextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // Insignia de cantidad: píldora del color de la rareza, texto oscuro.
            Surface(
                color = entry.rarity.color,
                shape = RoundedCornerShape(percent = 50),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
            ) {
                Text(
                    text = "×${entry.quantity}",
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PixelColors.Background,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

/**
 * Detalle del inventario al tocar una loseta: la misma carta neutra en
 * grande que el detalle de tienda (loseta grande con resplandor de rareza,
 * puntito + texto de rareza, nombre), con la cantidad («Tienes N»), la
 * descripción, la línea de efecto en español y las acciones de uso dentro.
 * Se cierra con la ✕ («Cerrar»), tocando fuera y con Atrás (el `Dialog`).
 */
@Composable
private fun InventoryDetailDialog(
    entry: InventoryEntry,
    actions: List<InventoryAction>,
    errorText: String?,
    onDismiss: () -> Unit,
) {
    // Línea de efecto: la del catálogo cerrado; la maceta conserva su
    // etiqueta histórica «Adorno» y los cosméticos no llevan línea de efecto.
    val effectLine = entry.effectType?.let { shopEffectLabel(it) }
        ?: if (entry.key == ShopCatalog.FLOWER_POT) "Adorno" else null
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = PixelColors.SurfaceElevated,
            border = BorderStroke(1.dp, PixelColors.Border),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RarityIconTile(iconKey = entry.iconKey, rarity = entry.rarity, tileSize = 72.dp, iconSize = 40.dp)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        RarityDotLabel(entry.rarity)
                        Text(
                            text = entry.title,
                            fontSize = 20.sp,
                            lineHeight = 25.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PixelColors.TextPrimary,
                            maxLines = 2,
                        )
                        Text(
                            text = "Tienes ${entry.quantity}",
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = PixelColors.TextSecondary,
                        )
                    }
                    CloseDetailButton(onDismiss)
                }
                Text(
                    text = entry.description,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = PixelColors.TextSecondary,
                )
                if (effectLine != null) {
                    Text(
                        text = effectLine,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.TextPrimary,
                    )
                }
                if (errorText != null) {
                    Text(
                        text = errorText,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = PixelColors.Danger,
                    )
                }
                actions.forEach { action ->
                    // Botón tonal neutro del kit, como las antiguas filas del inventario.
                    PixelTonalButton(
                        text = action.label,
                        onClick = action.onClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(PixelSpacing.ButtonHeight),
                        enabled = action.enabled,
                    )
                }
            }
        }
    }
}
