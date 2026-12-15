package com.dblife.app.ui.screens

import com.dblife.app.ui.components.PixelPrimaryButton
import com.dblife.app.ui.components.pixelCardColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.R
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.CosmeticCatalog
import com.dblife.app.domain.CosmeticDef
import com.dblife.app.domain.CosmeticSlot
import com.dblife.app.domain.CosmeticState
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.Player
import com.dblife.app.domain.PlayerEffects
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.domain.ShopEffectType
import com.dblife.app.domain.ShopItem
import com.dblife.app.ui.components.PixelCrossIcon
import com.dblife.app.ui.components.PixelHearts
import com.dblife.app.ui.components.PixelHudCoinIcon
import com.dblife.app.ui.components.PixelStreakSegment
import com.dblife.app.ui.components.CustomShopIconCatalog
import com.dblife.app.ui.components.PixelShopGalleryIcon
import com.dblife.app.ui.components.PixelShopIcon
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.dblife.app.ui.components.pixelOnErrorColor
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelGreenText
import com.dblife.app.ui.components.pixelErrorText
import com.dblife.app.ui.components.pixelSubtleBorder
import com.dblife.app.ui.components.pixelCardElevation
import com.dblife.app.ui.components.PixelActionButton
import com.dblife.app.ui.components.PixelColoredButton
import com.dblife.app.ui.components.PixelGoldButton
import com.dblife.app.ui.components.PixelTonalButton
import com.dblife.app.ui.components.pixelActionColor
import com.dblife.app.ui.components.pixelOnActionColor

/**
 * Rareza de tienda: desde BD v10 es el enum de dominio
 * (`domain.ShopRarity`); la UI solo le aporta presentación por extensión:
 * [label] es el texto literal del chip y [color] sale de los tokens
 * `Rarity*` de `PixelColors`. Alias de tipo para no duplicar dos enums con
 * la misma semántica en la capa `ui/`.
 */
typealias ShopRarity = com.dblife.app.domain.ShopRarity

/** Etiqueta visible en español de cada rareza (texto literal del chip). */
val ShopRarity.label: String
    get() = when (this) {
        ShopRarity.BASICO -> "Básico"
        ShopRarity.COMUN -> "Común"
        ShopRarity.RARA -> "Rara"
        ShopRarity.EPICA -> "Épica"
        ShopRarity.LEGENDARIA -> "Legendaria"
    }

/** Color de rareza de los tokens `Rarity*` de `PixelColors`. */
val ShopRarity.color: Color
    get() = when (this) {
        ShopRarity.BASICO -> PixelColors.RarityBasico
        ShopRarity.COMUN -> PixelColors.RarityComun
        ShopRarity.RARA -> PixelColors.RarityRara
        ShopRarity.EPICA -> PixelColors.RarityEpica
        ShopRarity.LEGENDARIA -> PixelColors.RarityLegendaria
    }

/** Nombre legible en español de cada efecto del catálogo cerrado (13). */
fun shopEffectLabel(effectType: ShopEffectType): String = when (effectType) {
    ShopEffectType.REROLL_PUNISHMENT -> "Cambiar castigo por otro"
    ShopEffectType.EXTEND_DEADLINE_24H -> "+24 h a un castigo"
    ShopEffectType.DOUBLE_XP_TODAY -> "Doble XP hoy"
    ShopEffectType.HALVE_PUNISHMENT -> "Castigo a la mitad"
    ShopEffectType.PLANT_SEED -> "Plantar semilla"
    ShopEffectType.ANNUL_PUNISHMENT -> "Anular castigo"
    ShopEffectType.PROTECT_STREAK -> "Proteger la racha"
    ShopEffectType.LIFE_OR_ANNUL -> "+1 vida o anular castigo"
    ShopEffectType.REST_TOMORROW -> "Descanso mañana"
    ShopEffectType.DOUBLE_COINS_TODAY -> "Doble monedas hoy"
    ShopEffectType.PROTECTED_DAY -> "Día protegido"
    ShopEffectType.COMPLETE_TODAY_NO_REWARD -> "Completar el día sin recompensa"
    ShopEffectType.SACRIFICE_LIFE -> "Sacrificio de vida"
}

/** Descripción corta en español de cada efecto (selector del editor). */
fun shopEffectDescription(effectType: ShopEffectType): String = when (effectType) {
    ShopEffectType.REROLL_PUNISHMENT ->
        "Sustituye un castigo pendiente por otro al azar de tu lista."
    ShopEffectType.EXTEND_DEADLINE_24H ->
        "Añade 24 horas al plazo de un castigo pendiente."
    ShopEffectType.DOUBLE_XP_TODAY ->
        "Doble de experiencia hasta el fin del día de activación."
    ShopEffectType.HALVE_PUNISHMENT ->
        "Marca un castigo pendiente como reducido a la mitad."
    ShopEffectType.PLANT_SEED ->
        "Planta la semilla: tras 3 días perfectos seguidos florece una maceta."
    ShopEffectType.ANNUL_PUNISHMENT ->
        "Anula un castigo pendiente al usarlo."
    ShopEffectType.PROTECT_STREAK ->
        "El próximo día no perfecto no romperá tu racha."
    ShopEffectType.LIFE_OR_ANNUL ->
        "Recupera 1 vida o anula un castigo, a elegir al usarlo."
    ShopEffectType.REST_TOMORROW ->
        "Reserva mañana de descanso: sin castigos ese día y la racha se conserva."
    ShopEffectType.DOUBLE_COINS_TODAY ->
        "Doble de monedas en las recompensas hasta el fin del día de activación."
    ShopEffectType.PROTECTED_DAY ->
        "Hoy no habrá castigos ni pérdida de vida, y la racha se conserva."
    ShopEffectType.COMPLETE_TODAY_NO_REWARD ->
        "Completa las misiones diarias de hoy sin cobrar recompensa."
    ShopEffectType.SACRIFICE_LIFE ->
        "Completa una misión o anula un castigo a cambio de 1 vida."
}

/**
 * Texto del límite de compra de un objeto según su tipo: «2/semana» o
 * «1/mes» (manda `limitType`+`limitCount`; `weeklyLimit` solo lo refleja).
 */
fun shopLimitLabel(item: ShopItem): String = when (item.limitType) {
    BlackLimitType.WEEKLY -> "${item.limitCount}/semana"
    BlackLimitType.MONTHLY -> "${item.limitCount}/mes"
}

/**
 * Rareza por clave de objeto/cosmético (tabla literal del usuario para los
 * objetos; ropa provisional por precio). Sin clave en la tabla (atuendo
 * inicial, maceta): `BASICO` provisional.
 */
fun shopRarityForKey(key: String): ShopRarity = when (key) {
    ShopCatalog.DICE, ShopCatalog.HOURGLASS -> ShopRarity.BASICO
    ShopCatalog.COFFEE, ShopCatalog.LIGHT_BOOTS -> ShopRarity.COMUN
    ShopCatalog.MYSTERY_SEED, ShopCatalog.SHIELD -> ShopRarity.RARA
    ShopCatalog.STREAK_UMBRELLA, ShopCatalog.LIFE_FLASK -> ShopRarity.EPICA
    ShopCatalog.CAMPING_DAY -> ShopRarity.LEGENDARIA
    CosmeticCatalog.BACKPACK -> ShopRarity.RARA
    CosmeticCatalog.KNIGHT, CosmeticCatalog.HAT -> ShopRarity.EPICA
    CosmeticCatalog.BARBARIAN, CosmeticCatalog.MAGE -> ShopRarity.LEGENDARIA
    else -> ShopRarity.BASICO
}

/** Selección del detalle abierto al tocar una fila de la tienda. */
private sealed interface ShopDetailSelection {
    data class ShopItemDetail(val key: String) : ShopDetailSelection
    data class CosmeticDetail(val key: String) : ShopDetailSelection
}

/** Novedad de la tienda: la condición histórica de los objetos nuevos. */
private fun isNewShopItem(key: String): Boolean =
    key == ShopCatalog.DICE || key == ShopCatalog.CAMPING_DAY

/** Acción usable de una fila del inventario. */
private data class InventoryAction(
    val label: String,
    val enabled: Boolean,
    val onClick: () -> Unit,
)

/**
 * Fila del inventario: objeto comprable con stock, el adorno equipable
 * `flower_pot` o un cosmético poseído. [showQuantity] es false solo para el
 * atuendo inicial «Pícaro», que se posee sin ocupar inventario.
 */
private data class InventoryEntry(
    val key: String,
    val title: String,
    val iconKey: String,
    val quantity: Int,
    val showQuantity: Boolean = true,
    /** Rareza para la loseta del icono (de serie/propio o provisional de cosmético). */
    val rarity: ShopRarity = ShopRarity.BASICO,
    /** Efecto del objeto de tienda; null en cosméticos y en la maceta. */
    val effectType: ShopEffectType? = null,
)

/**
 * Mercado profesional: fondo plano, saldo con vidas/monedas/racha, título
 * «Tienda del pueblo» y 1 columna de filas neutras oscuras por rareza con
 * los objetos de `shopItems` (los 9 de serie del [ShopCatalog] seguidos de
 * los propios visibles; el Escudo es una fila Rara más; la
 * rareza solo tiñe borde + resplandor de la loseta del icono y su etiqueta,
 * y el precio va en amarillo con moneda Lucide), tira de efectos activos,
 * sección «Ropa y estilo» (Fase 5, cosméticos comprables sin límite
 * semanal, sin preview, con las mismas filas) e Inventario al final con la
 * acción de uso de cada objeto y equipar/quitar de los cosméticos
 * poseídos. Tocar una fila abre el detalle en `Dialog` con la misma
 * tarjeta neutra en grande y la acción dentro.
 *
 * Raíz con scroll vertical clásico (`Column` + `verticalScroll`), sin
 * `LazyColumn`: las filas se componen siempre (las pruebas de humo no
 * dependen de desplazar la lista para encontrarlas).
 *
 * «Comprar» (en el detalle) se deshabilita por objeto sin saldo, a 0 vidas
 * (cartel «Cerrado hasta resucitar»), con el límite semanal alcanzado según
 * `weeklyPurchaseCounts` o con esa compra en curso (`buyingKey`). Los usos
 * comparten un `usePending` global en pantalla. Los errores del repositorio
 * se muestran tal cual; un `false` se traduce a un texto honesto en español.
 */
@Composable
fun MarketScreen(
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
    val weeklyCounts by repository.weeklyPurchaseCounts.collectAsStateWithLifecycle(
        initialValue = emptyMap(),
    )
    val monthlyCounts by repository.monthlyPurchaseCounts.collectAsStateWithLifecycle(
        initialValue = emptyMap(),
    )
    // Catálogo visible de la Tienda (BD v10): serie en orden + propios no
    // borrados. `allShopItems` conserva también los borrados para resolver
    // nombre/icono/rareza/efecto de las copias que quedan en el Inventario.
    val shopItemsState by repository.shopItems.collectAsStateWithLifecycle(
        initialValue = ShopCatalog.items,
    )
    val allShopItems by repository.shopItemsIncludingDeleted.collectAsStateWithLifecycle(
        initialValue = ShopCatalog.items,
    )
    val cosmetics by repository.cosmetics.collectAsStateWithLifecycle(
        initialValue = CosmeticState(),
    )

    val scope = rememberCoroutineScope()
    var buyingKey by remember { mutableStateOf<String?>(null) }
    var usePending by remember { mutableStateOf(false) }
    // Pending global de cosméticos (Fase 5): comprar/equipar/quitar comparten
    // un único bloqueo en pantalla.
    var cosmeticPending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    // Detalle abierto al tocar una fila (objeto o cosmético); null = cerrado.
    // Se cierra solo al comprar/equipar con éxito, para que el mensaje de
    // confirmación de la lista quede a la vista.
    var selectedDetail by remember { mutableStateOf<ShopDetailSelection?>(null) }

    val closed = player.lives <= 0
    val firstPunishment = punishments.firstOrNull()
    // El café está activo si su fin está en el futuro (comparación solo de
    // presentación; la verdad la decide el repositorio al activar/usar).
    val coffeeActive = (effects.xpBoostUntilEpochMs ?: 0L) > System.currentTimeMillis()
    // Dobles monedas y día protegido (BD v10): misma lectura de presentación
    // que el café; la verdad de si el efecto aplica la decide el repositorio.
    val coinsActive = (effects.coinsBoostUntilEpochMs ?: 0L) > System.currentTimeMillis()
    val protectedToday = effects.protectedEpochDay != null &&
        effects.protectedEpochDay == java.time.LocalDate.now().toEpochDay()

    fun buy(item: ShopItem) {
        if (buyingKey == item.key) return
        buyingKey = item.key
        errorMessage = null
        message = null
        scope.launch {
            try {
                val bought = repository.buyItem(item.key)
                if (bought) {
                    message = "Compra realizada: ${item.title}."
                    selectedDetail = null
                } else {
                    errorMessage = when {
                        player.lives <= 0 ->
                            "El mercado está cerrado hasta resucitar."
                        player.coins < item.priceCoins ->
                            "No tienes monedas suficientes para comprar ${item.title}."
                        item.limitType == BlackLimitType.MONTHLY &&
                            (monthlyCounts[item.key] ?: 0) >= item.limitCount ->
                            "Ya has alcanzado el límite mensual de ${item.title}."
                        item.limitType == BlackLimitType.WEEKLY &&
                            (weeklyCounts[item.key] ?: 0) >= item.limitCount ->
                            "Ya has alcanzado el límite semanal de ${item.title}."
                        else ->
                            "No se pudo completar la compra de ${item.title}."
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo completar la compra."
            } finally {
                buyingKey = null
            }
        }
    }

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

    fun canBuy(item: ShopItem): Boolean =
        !closed &&
            player.coins >= item.priceCoins &&
            when (item.limitType) {
                BlackLimitType.WEEKLY ->
                    (weeklyCounts[item.key] ?: 0) < item.limitCount
                BlackLimitType.MONTHLY ->
                    (monthlyCounts[item.key] ?: 0) < item.limitCount
            } &&
            buyingKey != item.key

    // ---------- Cosméticos (Fase 5) ----------

    fun isCosmeticOwned(def: CosmeticDef): Boolean =
        def.key == CosmeticCatalog.ROGUE ||
            (inventory.firstOrNull { it.itemKey == def.key }?.quantity ?: 0) > 0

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
                    selectedDetail = null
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

    fun buyCosmeticItem(def: CosmeticDef) {
        runCosmetic(
            successMessage = "Compra realizada: ${def.title}.",
            failureMessage = {
                when {
                    player.lives <= 0 ->
                        "El mercado está cerrado hasta resucitar."
                    player.level < def.requiredLevel ->
                        "Necesitas nivel ${def.requiredLevel} para comprar ${def.title}."
                    player.coins < def.priceCoins ->
                        "No tienes monedas suficientes para comprar ${def.title}."
                    isCosmeticOwned(def) ->
                        "Ya tienes ${def.title} en el inventario."
                    else ->
                        "No se pudo completar la compra de ${def.title}."
                }
            },
        ) {
            repository.buyCosmetic(def.key)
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

    fun canBuyCosmetic(def: CosmeticDef): Boolean =
        !closed &&
            player.level >= def.requiredLevel &&
            player.coins >= def.priceCoins &&
            !cosmeticPending

    val stockByKey = inventory.associate { it.itemKey to it.quantity }
    // El Inventario resuelve cada copia contra `shopItemsIncludingDeleted`:
    // los objetos propios borrados de la Tienda (soft delete) siguen aquí
    // con su nombre, icono, rareza y efecto hasta agotar el stock.
    val inventoryEntries = allShopItems.mapNotNull { item ->
        val quantity = stockByKey[item.key]?.takeIf { it > 0 } ?: return@mapNotNull null
        InventoryEntry(
            key = item.key,
            title = item.title,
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
                    iconKey = ShopCatalog.FLOWER_POT,
                    quantity = it,
                )
            },
    ) + CosmeticCatalog.items.mapNotNull { def ->
        // Cosméticos poseídos en el inventario. El «Pícaro» inicial solo
        // aparece cuando no está equipado (para poder volver a él sin
        // romper el inventario vacío de quien aún no ha comprado nada);
        // el resto exige 1 unidad en stock.
        if (def.key == CosmeticCatalog.ROGUE) {
            if (cosmetics.equippedClothes == CosmeticCatalog.ROGUE) {
                null
            } else {
                InventoryEntry(
                    key = def.key,
                    title = def.title,
                    iconKey = def.iconKey,
                    quantity = 1,
                    showQuantity = false,
                    rarity = shopRarityForKey(def.key),
                )
            }
        } else {
            val quantity = stockByKey[def.key]?.takeIf { it > 0 } ?: return@mapNotNull null
            InventoryEntry(
                key = def.key,
                title = def.title,
                iconKey = def.iconKey,
                quantity = quantity,
                rarity = shopRarityForKey(def.key),
            )
        }
    }

    val activeEffects = buildList {
        if (coffeeActive) add("Café activo: XP doble hoy")
        if (coinsActive) add("Doble monedas hoy")
        if (protectedToday) add("Día protegido hoy")
        if (effects.umbrellaArmed) add("Paraguas armado")
        if (effects.campingRestEpochDay != null) add("Acampada reservada")
        if (effects.seedPlantedEpochDay != null) {
            add("Semilla: ${effects.seedPerfectDays}/3 días perfectos")
        }
    }

    // Fondo plano profesional: todo el contenido scrollea en paneles neutros.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pixelScreenColor()),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = PixelSpacing.ScreenMargin,
                    end = PixelSpacing.ScreenMargin,
                    top = PixelSpacing.StepLarge,
                    bottom = PixelSpacing.StepLarge,
                ),
            verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
        ) {
            // Píldoras oscuras: vidas y monedas en una fila. La píldora de
            // monedas lleva dentro el segmento de racha (fuego de librería +
            // días y bonus, con su semántica «Racha: N días» completa); ya no
            // hay píldora de racha aparte a todo ancho. El texto visible
            // «Monedas: N» se conserva intacto junto al icono de moneda.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(percent = 50),
                    modifier = Modifier
                        .height(PixelSpacing.HudPillHeight)
                        .semantics {
                            contentDescription = "Vidas: ${player.lives} de ${GameConfig.maxLives}"
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = PixelSpacing.StepSmall),
                        contentAlignment = Alignment.Center,
                    ) {
                        PixelHearts(lives = player.lives, heartSize = 16.dp)
                    }
                }
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(percent = 50),
                    modifier = Modifier
                        .widthIn(max = 200.dp)
                        .height(PixelSpacing.HudPillHeight)
                        .semantics {
                            contentDescription = "Monedas: ${player.coins}"
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = PixelSpacing.StepSmall),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        PixelHudCoinIcon(modifier = Modifier.size(18.dp))
                        Text(
                            text = "Monedas: ${player.coins}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        PixelStreakSegment(streakDays = player.streakDays, fontSize = 14.sp)
                    }
                }
            }

            Text(
                text = "Tienda del pueblo",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = pixelPrimaryText(),
                modifier = Modifier.fillMaxWidth(),
            )

            // Cartel de cierre a 0 vidas (compras deshabilitadas en toda la pantalla).
            if (closed) {
                Surface(
                    color = pixelCardColor(),
                    border = BorderStroke(1.dp, pixelErrorText()),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Cerrado hasta resucitar",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelErrorText(),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Los mercados están cerrados hasta que resucites " +
                                "con la misión de resurrección.",
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = pixelSecondaryText(),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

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

            // Tira de efectos activos (solo los que aplican).
            if (activeEffects.isNotEmpty()) {
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        activeEffects.forEach { effectText ->
                            Text(
                                text = effectText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = pixelPrimaryText(),
                            )
                        }
                    }
                }
            }

            // Objetos del catálogo en 1 columna de filas oscuras por rareza
            // (el Escudo es una fila Rara más, en su orden del catálogo; los
            // objetos propios visibles van tras los de serie con la misma
            // tarjeta y sin etiqueta «Nuevo», reservada a su condición
            // histórica de serie). Tocar una fila abre el detalle con la
            // acción de compra dentro.
            shopItemsState.forEach { item ->
                RarityListRow(
                    iconKey = item.iconKey,
                    title = item.title,
                    priceCoins = item.priceCoins,
                    rarity = item.rarity,
                    isNew = isNewShopItem(item.key),
                    onClick = {
                        errorMessage = null
                        selectedDetail = ShopDetailSelection.ShopItemDetail(item.key)
                    },
                )
            }

            // Sección «Ropa y estilo» (Fase 5): una tarjeta por cosmético
            // comprable, tras la rejilla de objetos y antes del Inventario.
            // Sus compras no cuentan para el límite semanal de la rejilla.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Ropa y estilo",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(PixelColors.Border),
                )
            }
            CosmeticCatalog.purchasableItems.forEach { def ->
                // Mismas filas oscuras que los objetos; el detalle muestra
                // además el nivel requerido y la acción según el estado.
                RarityListRow(
                    iconKey = def.iconKey,
                    title = def.title,
                    priceCoins = def.priceCoins,
                    rarity = shopRarityForKey(def.key),
                    isNew = false,
                    onClick = {
                        errorMessage = null
                        selectedDetail = ShopDetailSelection.CosmeticDetail(def.key)
                    },
                )
            }

            // Sección Inventario: una fila por objeto en stock (y la maceta).
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Inventario",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(PixelColors.Border),
                )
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
            }
            inventoryEntries.forEach { entry ->
                val actions = buildList {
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
                            // Objetos propios (BD v10): las acciones van por
                            // EFECTO del objeto elegido. Los instantáneos se
                            // activan con `activateItem(clave)` sobre esta
                            // copia; los dirigidos reutilizan los métodos por
                            // efecto ya existentes (consumen serie→propio,
                            // como el gesto genérico de Inicio), con el título
                            // de ESTE objeto en los mensajes. El sacrificio
                            // se lanza desde las tarjetas de Inicio.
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
                                        // Sin botón aquí: el sacrificio se usa
                                        // desde la tarjeta del castigo o de la
                                        // misión en Inicio (con su confirmación
                                        // visible del coste de 1 vida).
                                    }
                                }
                            } else {
                            // Cosméticos poseídos (atuendos, accesorios y la
                            // maceta de la semilla): equipar/equipado y, para
                            // el accesorio equipado, «Quitar».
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
                InventoryRow(
                    entry = entry,
                    actions = actions,
                    isAdorn = entry.key == ShopCatalog.FLOWER_POT,
                )
            }

            // Espaciador final de scroll: el último elemento nunca queda
            // pegado a la barra inferior.
            Spacer(modifier = Modifier.height(PixelSpacing.ScrollEndPadding))
        }
    }

    // Detalle al tocar una fila: la misma carta oscura en grande, con la
    // descripción y la acción (Comprar/Equipar) dentro del diálogo.
    val shopDetailItem = (selectedDetail as? ShopDetailSelection.ShopItemDetail)
        ?.let { selection ->
            shopItemsState.firstOrNull { it.key == selection.key }
                ?: ShopCatalog.item(selection.key)
        }
    if (shopDetailItem != null) {
        ShopDetailDialog(
            item = shopDetailItem,
            rarity = shopDetailItem.rarity,
            isNew = isNewShopItem(shopDetailItem.key),
            canBuy = canBuy(shopDetailItem),
            errorText = errorMessage,
            onDismiss = { selectedDetail = null },
            onBuy = { buy(shopDetailItem) },
        )
    }
    val cosmeticDetailDef = (selectedDetail as? ShopDetailSelection.CosmeticDetail)
        ?.let { selection -> CosmeticCatalog.items.firstOrNull { it.key == selection.key } }
    if (cosmeticDetailDef != null) {
        CosmeticDetailDialog(
            def = cosmeticDetailDef,
            rarity = shopRarityForKey(cosmeticDetailDef.key),
            owned = isCosmeticOwned(cosmeticDetailDef),
            equipped = isCosmeticEquipped(cosmeticDetailDef),
            canBuy = canBuyCosmetic(cosmeticDetailDef),
            cosmeticPending = cosmeticPending,
            errorText = errorMessage,
            onDismiss = { selectedDetail = null },
            onBuy = { buyCosmeticItem(cosmeticDetailDef) },
            onEquip = { equipCosmeticItem(cosmeticDetailDef) },
        )
    }
}

/**
 * Loseta del icono de tienda: el ÚNICO sitio con color de rareza. Borde de
 * 1,5 dp del color de la rareza y resplandor suave de ese color (sombra
 * ambiental/puntual tintada), icono Lucide blanco dentro sobre
 * `surfaceElevated`. La tarjeta que la envuelve es neutra.
 */
@Composable
private fun RarityIconTile(
    iconKey: String,
    rarity: ShopRarity,
    tileSize: Dp = 56.dp,
    iconSize: Dp = 32.dp,
) {
    val shape = RoundedCornerShape(14.dp)
    val haloShape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier.size(tileSize + 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Banda translúcida del color de rareza tras la loseta: el resplandor
        // suave visible en captura (la sombra tintada por sí sola apenas se
        // percibe sobre el fondo oscuro).
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(rarity.color.copy(alpha = 0.20f), haloShape),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(4.dp)
                .background(rarity.color.copy(alpha = 0.28f), shape),
        )
        Box(
            modifier = Modifier
                .size(tileSize)
                .shadow(
                    elevation = 10.dp,
                    shape = shape,
                    ambientColor = rarity.color,
                    spotColor = rarity.color,
                )
                .background(PixelColors.SurfaceElevated, shape)
                .border(1.5.dp, rarity.color, shape),
            contentAlignment = Alignment.Center,
        ) {
            WhiteShopIcon(iconKey = iconKey, modifier = Modifier.size(iconSize))
        }
    }
}

/** Rareza como puntito + texto en su color (el color nunca va solo). */
@Composable
private fun RarityDotLabel(rarity: ShopRarity) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(rarity.color, RoundedCornerShape(percent = 50)),
        )
        Text(
            text = rarity.label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = rarity.color,
            maxLines = 1,
        )
    }
}

/** Precio en amarillo con moneda Lucide (solo en tienda). */
@Composable
private fun PriceLabel(priceCoins: Int, fontSize: TextUnit = 16.sp) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_lucide_circle_dollar_sign),
            contentDescription = null,
            tint = PixelColors.PriceGold,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "$priceCoins monedas",
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            color = PixelColors.PriceGold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Icono del objeto en blanco: los de librería Lucide se tiñen en blanco con
 * el `Icon`; los vectoriales propios sin equivalente (botas, maceta y
 * atuendos) se aplanan a silueta blanca con el filtro de la capa gráfica
 * (misma forma, un color).
 */
@Composable
private fun WhiteShopIcon(iconKey: String, modifier: Modifier = Modifier) {
    // Toda la galería de objetos propios (serie, misión y Lucide nuevos) se
    // tiñe en blanco con el mismo render de `PixelShopGalleryIcon`; las
    // botas y la maceta conservan su dibujo propio aplanado a blanco abajo.
    val inGallery = CustomShopIconCatalog.any { it.key == iconKey }
    if (inGallery &&
        iconKey != ShopCatalog.LIGHT_BOOTS &&
        iconKey != ShopCatalog.FLOWER_POT
    ) {
        PixelShopGalleryIcon(
            iconKey = iconKey,
            modifier = modifier,
            tint = PixelColors.TextPrimary,
        )
        return
    }
    val libraryIcon = when (iconKey) {
        CosmeticCatalog.BACKPACK -> R.drawable.ic_lucide_backpack
        CosmeticCatalog.KNIGHT -> R.drawable.ic_lucide_hard_hat
        else -> null
    }
    if (libraryIcon != null) {
        Icon(
            painter = painterResource(libraryIcon),
            contentDescription = null,
            tint = PixelColors.TextPrimary,
            modifier = modifier,
        )
        return
    }
    Box(
        modifier = modifier.graphicsLayer {
            colorFilter = ColorFilter.tint(PixelColors.TextPrimary, BlendMode.SrcIn)
        },
    ) {
        PixelShopIcon(iconKey = iconKey, modifier = Modifier.fillMaxSize())
    }
}

/** Etiqueta «Nuevo»: píldora elevada con check Lucide en verde. */
@Composable
private fun NuevoPill(modifier: Modifier = Modifier) {
    Surface(
        color = PixelColors.SurfaceElevated,
        border = BorderStroke(1.dp, PixelColors.Success),
        shape = RoundedCornerShape(percent = 50),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_lucide_check),
                contentDescription = null,
                tint = PixelColors.Success,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Nuevo",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PixelColors.Success,
            )
        }
    }
}

/** Botón de cierre del detalle (además del toque fuera y Atrás). */
@Composable
private fun CloseDetailButton(onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(40.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Cerrar" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_lucide_x),
                contentDescription = null,
                tint = PixelColors.TextPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Fila neutra de la tienda (objetos y ropa): loseta del icono con borde +
 * resplandor de rareza a la izquierda y, a su derecha, nombre en blanco,
 * puntito + texto de rareza en su color, precio amarillo con moneda y la
 * etiqueta «Nuevo» verde con check donde aplica. Panel `surface` con borde
 * fino `Border`, radio 16 dp. Semántica fusionada nombre + rareza + precio
 * (+ «Nuevo» si aplica) para TalkBack.
 */
@Composable
private fun RarityListRow(
    iconKey: String,
    title: String,
    priceCoins: Int,
    rarity: ShopRarity,
    isNew: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val rowDescription = buildString {
        append(title)
        append(", ")
        append(rarity.label)
        append(", ")
        append(priceCoins)
        append(" monedas")
        if (isNew) append(", Nuevo")
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(PixelColors.Surface, shape)
            .border(1.dp, PixelColors.Border, shape)
            .clip(shape)
            .semantics(mergeDescendants = true) {
                contentDescription = rowDescription
            }
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RarityIconTile(iconKey = iconKey, rarity = rarity)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PixelColors.TextPrimary,
                    maxLines = 2,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RarityDotLabel(rarity)
                    if (isNew) {
                        NuevoPill()
                    }
                }
                PriceLabel(priceCoins = priceCoins)
            }
        }
    }
}

/** Insignia neutra del límite del detalle de un objeto («2/semana», «1/mes»). */
@Composable
private fun LimitBadge(label: String) {
    Surface(
        color = PixelColors.SurfaceElevated,
        border = BorderStroke(1.dp, PixelColors.Border),
        shape = RoundedCornerShape(percent = 50),
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = PixelColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun ShopDetailDialog(
    item: ShopItem,
    rarity: ShopRarity,
    isNew: Boolean,
    canBuy: Boolean,
    errorText: String?,
    onDismiss: () -> Unit,
    onBuy: () -> Unit,
) {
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
                    RarityIconTile(iconKey = item.iconKey, rarity = rarity, tileSize = 72.dp, iconSize = 40.dp)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        RarityDotLabel(rarity)
                        Text(
                            text = item.title,
                            fontSize = 20.sp,
                            lineHeight = 25.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PixelColors.TextPrimary,
                            maxLines = 2,
                        )
                    }
                    if (isNew) {
                        NuevoPill()
                    }
                    CloseDetailButton(onDismiss)
                }
                Text(
                    text = item.description,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = PixelColors.TextSecondary,
                )
                if (errorText != null) {
                    Text(
                        text = errorText,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = PixelColors.Danger,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        PriceLabel(priceCoins = item.priceCoins, fontSize = 18.sp)
                    }
                    LimitBadge(label = shopLimitLabel(item))
                    PixelPrimaryButton(
                        text = "Comprar",
                        onClick = onBuy,
                        modifier = Modifier
                            .width(104.dp)
                            .height(PixelSpacing.ButtonHeight),
                        enabled = canBuy,
                    )
                }
            }
        }
    }
}

/**
 * Detalle de un cosmético: la misma tarjeta neutra en grande, con el nivel
 * requerido junto al precio y la acción según el estado (Comprar si no se
 * posee, Equipar si está en el inventario, Equipado si ya va puesto).
 */
/**
 * Detalle de un cosmético: la misma carta grande, con el nivel requerido
 * junto al precio y la acción según el estado (Comprar si no se posee,
 * Equipar si está en el inventario, Equipado si ya va puesto).
 */
@Composable
private fun CosmeticDetailDialog(
    def: CosmeticDef,
    rarity: ShopRarity,
    owned: Boolean,
    equipped: Boolean,
    canBuy: Boolean,
    cosmeticPending: Boolean,
    errorText: String?,
    onDismiss: () -> Unit,
    onBuy: () -> Unit,
    onEquip: () -> Unit,
) {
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
                    RarityIconTile(iconKey = def.iconKey, rarity = rarity, tileSize = 72.dp, iconSize = 40.dp)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        RarityDotLabel(rarity)
                        Text(
                            text = def.title,
                            fontSize = 20.sp,
                            lineHeight = 25.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PixelColors.TextPrimary,
                            maxLines = 2,
                        )
                    }
                    CloseDetailButton(onDismiss)
                }
                Text(
                    text = def.description,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = PixelColors.TextSecondary,
                )
                if (errorText != null) {
                    Text(
                        text = errorText,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = PixelColors.Danger,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        PriceLabel(priceCoins = def.priceCoins, fontSize = 18.sp)
                    }
                    LevelBadge(requiredLevel = def.requiredLevel)
                    when {
                        !owned -> {
                            PixelPrimaryButton(
                                text = "Comprar",
                                onClick = onBuy,
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(PixelSpacing.ButtonHeight),
                                enabled = canBuy,
                            )
                        }
                        equipped -> {
                            PixelTonalButton(
                                text = "Equipado",
                                onClick = {},
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(PixelSpacing.ButtonHeight),
                                enabled = false,
                            )
                        }
                        else -> {
                            PixelPrimaryButton(
                                text = "Equipar",
                                onClick = onEquip,
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(PixelSpacing.ButtonHeight),
                                enabled = !cosmeticPending,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Insignia neutra «Nivel <n>» de una tarjeta de ropa y estilo. */
@Composable
private fun LevelBadge(requiredLevel: Int) {
    Surface(
        color = PixelColors.SurfaceElevated,
        border = BorderStroke(1.dp, PixelColors.Border),
        shape = RoundedCornerShape(percent = 50),
    ) {
        Text(
            text = "Nivel $requiredLevel",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = PixelColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun InventoryRow(
    entry: InventoryEntry,
    actions: List<InventoryAction>,
    isAdorn: Boolean,
) {
    // Misma fila neutra: el resplandor de rareza va solo en la loseta del
    // icono; los botones Usar/Equipar/Quitar y sus textos no cambian.
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(PixelColors.Surface, shape)
            .border(1.dp, PixelColors.Border, shape)
            .clip(shape),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RarityIconTile(iconKey = entry.iconKey, rarity = entry.rarity)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (entry.showQuantity) {
                        "${entry.title}: ${entry.quantity}"
                    } else {
                        entry.title
                    },
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.TextPrimary,
                )
                if (isAdorn) {
                    Surface(
                        color = PixelColors.SurfaceElevated,
                        border = BorderStroke(1.dp, PixelColors.Border),
                        shape = RoundedCornerShape(percent = 50),
                    ) {
                        Text(
                            text = "Adorno",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                actions.forEach { action ->
                    MarketActionButton(
                        text = action.label,
                        enabled = action.enabled,
                        onClick = action.onClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun MarketActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    // Botón tonal neutro del kit, a todo ancho de la fila del inventario.
    PixelTonalButton(
        text = text,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(PixelSpacing.ButtonHeight),
        enabled = enabled,
    )
}
