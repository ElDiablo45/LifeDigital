package com.dblife.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
import com.dblife.app.R
import com.dblife.app.ui.components.CharacterImage
import com.dblife.app.ui.components.HeroSpotlightStage
import com.dblife.app.ui.components.ObsidianCard
import com.dblife.app.ui.components.PixelBannerSurface
import com.dblife.app.ui.components.PixelPrimaryButton
import com.dblife.app.ui.components.PixelTonalButton
import com.dblife.app.ui.components.pixelCardColor
import com.dblife.app.ui.components.pixelCardElevation
import com.dblife.app.ui.components.pixelErrorText
import com.dblife.app.ui.components.pixelGreenText
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelSubtleBorder
import com.dblife.app.ui.theme.LocalPixelBreathing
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
 * Inventario (pestaña propia de la barra inferior), como la referencia del
 * usuario: fondo plano del tema único, el muñeco centrado arriba en una
 * franja de ~140 dp sin marco de tarjeta (sobre el fondo, igual que en
 * Inicio), título «Inventario» grande a la izquierda y, si hay objetos,
 * rejilla de SOLO ICONOS en 5 columnas de losetas cuadradas `surface` con
 * borde del color de la rareza y resplandor suave solo en el borde, icono
 * Lucide blanco centrado en toda la loseta y SIN contador visible (loseta
 * limpia): la cantidad se ve al tocar, en el detalle («Tienes N»). Sin
 * nombre visible bajo el icono: la semántica fusionada de cada loseta conserva
 * «<nombre>, <rareza>, ×<cantidad>». Al tocar una loseta se abre el detalle
 * en `Dialog` (misma carta que el detalle de tienda) con rareza,
 * «Tienes N», descripción, efecto y las acciones de uso según el objeto.
 * Si el stock llega a 0 al usar, la entrada desaparece de la lista resuelta
 * y el detalle se cierra solo. Sin objetos: avatar + título + tarjeta con
 * «Todavía no tienes objetos en el inventario.».
 *
 * Rejilla: `GridCells.Fixed(5)` siempre. A 320 dp de ancho de pantalla
 * (márgenes laterales de 16 dp y huecos de 8 dp) cada loseta mide
 * (320 − 32 − 4·8) / 5 = 51,2 dp, por encima de los 48 dp mínimos.
 */
@Composable
fun InventoryScreen(
    repository: GameRepository,
    modifier: Modifier = Modifier,
    onOpenMarket: () -> Unit = {},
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
    // Imagen del personaje elegida en Configuración (null si no hay ninguna),
    // igual que en Inicio: se pinta en la franja superior sin marco.
    val characterImagePath by repository.characterImagePath.collectAsStateWithLifecycle(
        initialValue = null,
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
                                    // Con castigo pendiente, este objeto no:
                                    // completaría misiones (progresar está
                                    // bloqueado; el Inventario libre es para
                                    // anular/proteger, no para progresar).
                                    !usePending && entry.quantity > 0 && punishment == null,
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
            // Franja del muñeco (~140 dp, centrado, sin marco de tarjeta):
            // el personaje entero (cabeza→pies, `Fit` en `CharacterImage`)
            // sobre el fondo plano, como en la foto de referencia y en la
            // cabecera de Inicio.
            HeroSpotlightStage(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
            ) {
                CharacterImage(
                    path = characterImagePath,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Inventario",
                    fontSize = 32.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = pixelPrimaryText(),
                    modifier = Modifier.semantics { heading() },
                )
                if (inventoryEntries.isNotEmpty()) {
                    Surface(
                        color = PixelColors.SurfaceElevated,
                        border = BorderStroke(1.dp, PixelColors.BorderStrong),
                        shape = RoundedCornerShape(percent = 50),
                    ) {
                        Text(
                            text = "${inventoryEntries.size} ${if (inventoryEntries.size == 1) "objeto" else "objetos"}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PixelColors.TextSecondary,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier.padding(
                                horizontal = 10.dp,
                                vertical = 5.dp,
                            ),
                        )
                    }
                }
            }
            if (errorMessage != null) {
                PixelBannerSurface(
                    text = errorMessage.orEmpty(),
                    isError = true,
                    onDismiss = { errorMessage = null },
                )
            }
            if (message != null) {
                PixelBannerSurface(
                    text = message.orEmpty(),
                    isError = false,
                    onDismiss = { message = null },
                )
            }
            if (inventoryEntries.isEmpty()) {
                ObsidianCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = 20.dp,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(
                                    PixelColors.AccentSoft,
                                    RoundedCornerShape(16.dp),
                                )
                                .border(
                                    1.dp,
                                    PixelColors.Accent.copy(alpha = 0.35f),
                                    RoundedCornerShape(16.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lucide_backpack),
                                contentDescription = null,
                                tint = PixelColors.TextPrimary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            text = "Todavía no tienes objetos en el inventario.",
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = pixelSecondaryText(),
                        )
                        PixelTonalButton(
                            text = "Ir al Mercado",
                            onClick = onOpenMarket,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PixelSpacing.ButtonHeight),
                        )
                    }
                }
            } else {
                // Rejilla de solo iconos: 5 columnas fijas con hueco de 8 dp.
                // A 320 dp de pantalla la loseta mide 51,2 dp (≥ 48 dp).
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = PixelSpacing.ScrollEndPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
 * Loseta cuadrada de la rejilla (solo icono, sin nombre visible), recompuesta
 * limpia tras comparar con la foto de referencia campo a campo:
 * - Ocupa toda la celda (`aspectRatio(1f)`); radio de esquina PROPORCIONAL
 *   al lado (~26 % de la loseta, como en la foto: a 320 dp ≈ 13,3 dp y a
 *   411 dp ≈ 18 dp, no un fijo que en estrecho redondea de más).
 * - Fondo plano `#101012` (sin textura) y borde FINO de 1 dp del color de
 *   la rareza.
 * - Resplandor/halo SOLO exterior y difuso: seis bandas translúcidas tras
 *   la loseta (`drawBehind`) expandidas en pasos iguales hasta el ~7 % del
 *   lado (3,6 dp a 320 dp; 4,9 dp a 411 dp), cuyo radio es siempre
 *   esquina+expansión y cuyos alfas por capa (0,030 → 0,089 de fuera a
 *   dentro) suman una caída acumulada suave 0,03 → 0,28 junto al borde,
 *   sin escalón duro ni doble línea pegada a la loseta (las antiguas dos
 *   bandas de 2/3 dp se leían como un anillo). La sombra tintada de Compose
 *   y el filtro de desenfoque de Canvas no se usan a propósito: en las
 *   capturas Robolectric se renderizan como rectángulo duro o no se ven,
 *   mientras que estos pasos se ven igual de suaves en captura y en
 *   dispositivo. Caen en el hueco de 8 dp entre losetas (extensión máxima
 *   5 dp < hueco) sin encoger la loseta ni restar tamaño táctil.
 * - Loseta LIMPIA, sin contador visible: no hay píldora «×N» ni reserva
 *   superior; la cantidad se ve únicamente al tocar la loseta, dentro del
 *   detalle («Tienes N» de `InventoryDetailDialog`).
 * - Icono Lucide blanco centrado en TODA la loseta (ópticamente centrado
 *   al quitar la píldora y su reserva de 18 dp). Caja proporcional al
 *   52 % del lado (clamp 24-48 dp, la misma de antes): como el trazo
 *   Lucide deja su margen interno dentro de la caja, el glifo visible
 *   ocupa ~45-48 % del lado (medido en captura), con aire limpio
 *   alrededor y sin tocar los bordes. La celda no cambia: a 320 dp la
 *   loseta sigue midiendo ~51,2 dp (≥ 48 dp).
 * Sin `clip` de tarjeta: nada recorta el icono en pantallas estrechas.
 * Semántica fusionada «<nombre>, <rareza>, ×<cantidad>» intacta (la
 * cantidad ya no se ve, pero TalkBack y los humos la siguen anunciando).
 */
@Composable
private fun InventoryTile(
    entry: InventoryEntry,
    onClick: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f),
    ) {
        val tile = maxWidth
        val corner = (tile * 0.26f).coerceIn(12.dp, 20.dp)
        val shape = RoundedCornerShape(corner)
        val iconSize = (tile * 0.52f).coerceIn(24.dp, 48.dp)
        // Halo difuso: extensión total ~7 % del lado (máx. 5 dp < hueco de
        // 8 dp entre losetas) en 6 pasos iguales; los alfas por capa, de
        // fuera a dentro, componen la caída acumulada 0,03 → 0,28.
        val haloExtent = (tile * 0.07f).coerceIn(3.dp, 5.dp)
        val haloAlphas = listOf(0.030f, 0.031f, 0.043f, 0.056f, 0.071f, 0.089f)
        // Feedback de presión sutil (0.96) sin cambiar el diseño de la loseta.
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val breathing = LocalPixelBreathing.current
        val targetScale = if (pressed) 0.96f else 1f
        val animatedScale by animateFloatAsState(
            targetValue = targetScale,
            animationSpec = if (breathing) tween(durationMillis = 120) else snap(),
            label = "inventoryTilePress",
        )
        val pressScale = if (breathing) animatedScale else targetScale
        Box(
            modifier = Modifier
                .fillMaxSize()
                // Resplandor exterior en seis pasos iguales: halo suave y
                // uniforme alrededor, con el radio creciendo con la
                // expansión, sin anillo pegajoso junto al borde.
                .drawBehind {
                    haloAlphas.forEachIndexed { index, alpha ->
                        val expandDp = haloExtent * ((index + 1) / haloAlphas.size.toFloat())
                        val expand = expandDp.toPx()
                        val radius = (corner + expandDp).toPx()
                        drawRoundRect(
                            color = entry.rarity.color.copy(alpha = alpha),
                            topLeft = Offset(-expand, -expand),
                            size = Size(size.width + expand * 2, size.height + expand * 2),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                    }
                }
                .background(PixelColors.InventoryTile, shape)
                .border(1.dp, entry.rarity.color, shape)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .semantics(mergeDescendants = true) {
                    contentDescription =
                        "${entry.title}, ${entry.rarity.label}, ×${entry.quantity}"
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                ) { onClick() },
        ) {
            // Loseta limpia: solo el icono, centrado en toda la loseta
            // (sin píldora «×N» ni reserva superior). La cantidad se ve
            // al tocar, en el detalle («Tienes N»); la semántica fusionada
            // de arriba conserva «<nombre>, <rareza>, ×<cantidad>».
            WhiteShopIcon(
                iconKey = entry.iconKey,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(iconSize),
            )
        }
    }
}

/**
 * Detalle del inventario al tocar una loseta: la misma carta neutra en
 * grande que el detalle de tienda (loseta grande con resplandor de rareza,
 * puntito + texto de rareza, nombre), con la cantidad («Tienes N»), la
 * descripción, la línea de efecto en español y las acciones de uso dentro.
 * Las acciones habilitadas se pintan azules sólidas del kit (primario,
 * como «Comprar»); las deshabilitadas, tonales apagadas. Se cierra con la
 * ✕ («Cerrar»), tocando fuera y con Atrás (el `Dialog`).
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
            border = BorderStroke(1.dp, PixelColors.BorderStrong),
            shape = RoundedCornerShape(20.dp),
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
                        Surface(
                            color = PixelColors.SurfaceHighlight,
                            border = BorderStroke(1.dp, PixelColors.BorderStrong),
                            shape = RoundedCornerShape(percent = 50),
                        ) {
                            Text(
                                text = "Tienes ${entry.quantity}",
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = PixelColors.TextPrimary,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier.padding(
                                    horizontal = 10.dp,
                                    vertical = 4.dp,
                                ),
                            )
                        }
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
                    Surface(
                        color = PixelColors.AccentSoft,
                        border = BorderStroke(
                            1.dp,
                            PixelColors.Accent.copy(alpha = 0.35f),
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Efecto",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PixelColors.AccentText,
                            )
                            Text(
                                text = effectLine,
                                fontSize = 15.sp,
                                lineHeight = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = PixelColors.TextPrimary,
                            )
                        }
                    }
                }
                if (entry.effectType == ShopEffectType.SACRIFICE_LIFE) {
                    Text(
                        text = "Úsalo desde cualquier misión pendiente o castigo en Inicio.",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = PixelColors.TextSecondary,
                    )
                }
                if (errorText != null) {
                    PixelBannerSurface(
                        text = errorText,
                        isError = true,
                    )
                }
                actions.forEach { action ->
                    // Azul cuando la acción está disponible («se puede
                    // activar/usar ahora», como «Comprar» de la tienda:
                    // `PixelPrimaryButton` azul sólido del kit con texto
                    // blanco); apagada/tonal cuando está deshabilitada,
                    // para que el azul signifique inequívocamente que se
                    // puede. El botón «Cerrar» (✕) no se tiñe de azul.
                    if (action.enabled) {
                        PixelPrimaryButton(
                            text = action.label,
                            onClick = action.onClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PixelSpacing.ButtonHeight),
                            enabled = true,
                        )
                    } else {
                        PixelTonalButton(
                            text = action.label,
                            onClick = action.onClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PixelSpacing.ButtonHeight),
                            enabled = false,
                        )
                    }
                }
            }
        }
    }
}
