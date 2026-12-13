package com.dblife.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.Brush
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
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.Player
import com.dblife.app.domain.PlayerEffects
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.domain.ShopItem
import com.dblife.app.ui.components.PixelBackground
import com.dblife.app.ui.components.PixelCrossIcon
import com.dblife.app.ui.components.PixelHearts
import com.dblife.app.ui.components.PixelHudCoinIcon
import com.dblife.app.ui.components.PixelStreakSegment
import com.dblife.app.ui.components.PixelScene
import com.dblife.app.ui.components.PixelShopIcon
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.dblife.app.ui.components.pixelGlassColor
import com.dblife.app.ui.components.pixelOnErrorColor
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelGreenText
import com.dblife.app.ui.components.pixelGoldText
import com.dblife.app.ui.components.pixelErrorText
import com.dblife.app.ui.components.pixelSubtleBorder
import com.dblife.app.ui.components.pixelCardElevation
import com.dblife.app.ui.components.PixelActionButton
import com.dblife.app.ui.components.PixelColoredButton
import com.dblife.app.ui.components.PixelGoldButton
import com.dblife.app.ui.components.PixelTonalButton
import com.dblife.app.ui.components.pixelGreenActionColor
import com.dblife.app.ui.components.pixelOnGreenActionColor

/**
 * Rareza de presentación de la tienda (spec §9): solo capa UI, el dominio
 * no conoce el concepto. [label] es el texto literal del chip y [color]
 * sale de los tokens `Rarity*` de `PixelColors`.
 */
enum class ShopRarity(val label: String, val color: Color) {
    BASICO("Básico", PixelColors.RarityBasico),
    COMUN("Común", PixelColors.RarityComun),
    RARA("Rara", PixelColors.RarityRara),
    EPICA("Épica", PixelColors.RarityEpica),
    LEGENDARIA("Legendaria", PixelColors.RarityLegendaria),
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
)

/**
 * Mercado «Aldea viva»: escena MARKET a sangre, píldoras de cristal con
 * vidas/racha/monedas, cinta dorada «Tienda del pueblo», 1 columna de
 * filas oscuras por rareza con los 9 objetos del [ShopCatalog] (el Escudo
 * es una fila Rara más), tira de efectos activos, sección «Ropa y estilo»
 * (Fase 5, cosméticos comprables sin límite semanal, sin preview, con las
 * mismas filas) e Inventario al final con la acción de uso de cada objeto
 * y equipar/quitar de los cosméticos poseídos. Tocar una fila abre el
 * detalle en `Dialog` con la misma carta grande y la acción dentro.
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
                        (weeklyCounts[item.key] ?: 0) >= item.weeklyLimit ->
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
            (weeklyCounts[item.key] ?: 0) < item.weeklyLimit &&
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
    val inventoryEntries = ShopCatalog.items.mapNotNull { item ->
        val quantity = stockByKey[item.key]?.takeIf { it > 0 } ?: return@mapNotNull null
        InventoryEntry(key = item.key, title = item.title, iconKey = item.iconKey, quantity = quantity)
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
                )
            }
        } else {
            val quantity = stockByKey[def.key]?.takeIf { it > 0 } ?: return@mapNotNull null
            InventoryEntry(
                key = def.key,
                title = def.title,
                iconKey = def.iconKey,
                quantity = quantity,
            )
        }
    }

    val activeEffects = buildList {
        if (coffeeActive) add("Café activo: XP doble hoy")
        if (effects.umbrellaArmed) add("Paraguas armado")
        if (effects.campingRestEpochDay != null) add("Acampada reservada")
        if (effects.seedPlantedEpochDay != null) {
            add("Semilla: ${effects.seedPerfectDays}/3 días perfectos")
        }
    }

    // Escena MARKET a sangre («Aldea viva»): todo el contenido scrollea
    // sobre los puestos en paneles/píldoras de cristal.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pixelScreenColor()),
    ) {
        PixelBackground(
            scene = PixelScene.MARKET,
            modifier = Modifier.fillMaxSize(),
        )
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
                    color = pixelGlassColor(),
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
                    color = pixelGlassColor(),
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

            // Cinta dorada de título con extremos en pico.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RibbonTip(modifierShape = RibbonTipShape.LEFT)
                Box(
                    modifier = Modifier.background(
                        Brush.horizontalGradient(
                            colors = listOf(PixelColors.CoinGold, PixelColors.GoldAction),
                        ),
                    ),
                ) {
                    Text(
                        text = "Tienda del pueblo",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
                RibbonTip(modifierShape = RibbonTipShape.RIGHT)
            }

            // Cartel de cierre a 0 vidas (compras deshabilitadas en toda la pantalla).
            if (closed) {
                Surface(
                    color = pixelGlassColor(),
                    border = BorderStroke(2.dp, pixelErrorText()),
                    shape = RoundedCornerShape(20.dp),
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
                    color = pixelGlassColor(),
                    border = BorderStroke(2.dp, pixelErrorText()),
                    shape = RoundedCornerShape(20.dp),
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
                    color = pixelGlassColor(),
                    border = BorderStroke(2.dp, pixelGreenText()),
                    shape = RoundedCornerShape(20.dp),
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
                    color = pixelGlassColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(20.dp),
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
            // (el Escudo es una fila Rara más, en su orden del catálogo).
            // Tocar una fila abre el detalle con la acción de compra dentro.
            ShopCatalog.items.forEach { item ->
                RarityListRow(
                    iconKey = item.iconKey,
                    title = item.title,
                    priceCoins = item.priceCoins,
                    rarity = shopRarityForKey(item.key),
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
                    modifier = Modifier
                        .background(pixelGlassColor(), RoundedCornerShape(percent = 50))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .background(PixelColors.GoldAction),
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
                    modifier = Modifier
                        .background(pixelGlassColor(), RoundedCornerShape(percent = 50))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .background(PixelColors.GoldAction),
                )
            }
            if (inventoryEntries.isEmpty()) {
                Surface(
                    color = pixelGlassColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(20.dp),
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
        ?.let { selection -> ShopCatalog.items.firstOrNull { it.key == selection.key } }
    if (shopDetailItem != null) {
        ShopDetailDialog(
            item = shopDetailItem,
            rarity = shopRarityForKey(shopDetailItem.key),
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

private enum class RibbonTipShape { LEFT, RIGHT }

/** Extremo en pico (triángulo pixel) de la cinta dorada del título. */
@Composable
private fun RibbonTip(modifierShape: RibbonTipShape) {
    Canvas(modifier = Modifier.size(width = 16.dp, height = 44.dp)) {
        val path = Path().apply {
            if (modifierShape == RibbonTipShape.LEFT) {
                moveTo(size.width, 0f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height / 2f)
            } else {
                moveTo(0f, 0f)
                lineTo(0f, size.height)
                lineTo(size.width, size.height / 2f)
            }
            close()
        }
        drawPath(path, PixelColors.ShopGoldDark)
    }
}

/**
 * Carta oscura de la tienda por rarezas (spec §9): degradado casi negro
 * azulado en ambos temas, borde de 2 dp del color de la rareza y
 * resplandor con sombra ambiental/puntual de ese mismo color.
 */
private fun Modifier.rarityShopCard(
    rarity: ShopRarity,
    elevation: androidx.compose.ui.unit.Dp = 10.dp,
): Modifier {
    val shape = RoundedCornerShape(16.dp)
    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = rarity.color,
            spotColor = rarity.color,
        )
        .background(
            Brush.verticalGradient(
                listOf(PixelColors.ShopCardTop, PixelColors.ShopCardBottom),
            ),
            shape,
        )
        .border(2.dp, rarity.color, shape)
}

/**
 * Resplandor visible tras la carta: dos bandas translúcidas del color de
 * la rareza asoman entre el borde exterior y la carta (la sombra tintada
 * de [rarityShopCard] apenas se percibe en captura; las bandas sí).
 */
@Composable
private fun RarityGlowBox(
    rarity: ShopRarity,
    modifier: Modifier = Modifier,
    glow: androidx.compose.ui.unit.Dp = 6.dp,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(modifier = modifier) {
        Box(
            Modifier
                .matchParentSize()
                .background(rarity.color.copy(alpha = 0.20f), shape),
        )
        Box(
            Modifier
                .matchParentSize()
                .padding(glow / 3f)
                .background(rarity.color.copy(alpha = 0.32f), shape),
        )
        Box(modifier = Modifier.padding(glow)) {
            content()
        }
    }
}

/**
 * Botón de acción sobre carta oscura: mismos colores de acción del kit,
 * pero con el estado deshabilitado en tintes claros para que se siga
 * viendo la píldora (y su texto) en ambos temas.
 */
@Composable
private fun DarkCardActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color,
    contentColor: Color,
) {
    PixelColoredButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = containerColor,
        contentColor = contentColor,
        disabledContainerColor = PixelColors.ShopCardDisabledContainer,
        disabledContentColor = PixelColors.ShopCardDisabledContent,
    )
}

/**
 * Icono del objeto en blanco y sin loseta de fondo (referencia §9): los de
 * librería se tiñen con el `Icon`; los vectoriales propios se aplanan a
 * silueta blanca con el filtro de la capa gráfica (misma forma, un color).
 */
@Composable
private fun WhiteShopIcon(iconKey: String, modifier: Modifier = Modifier) {
    val libraryIcon = when (iconKey) {
        ShopCatalog.SHIELD -> R.drawable.ic_shield
        ShopCatalog.HOURGLASS -> R.drawable.ic_hourglass
        ShopCatalog.COFFEE -> R.drawable.ic_coffee
        ShopCatalog.MYSTERY_SEED -> R.drawable.ic_seed
        ShopCatalog.STREAK_UMBRELLA -> R.drawable.ic_umbrella
        ShopCatalog.LIFE_FLASK -> R.drawable.ic_flask
        ShopCatalog.CAMPING_DAY -> R.drawable.ic_tent
        ShopCatalog.DICE -> R.drawable.ic_dice
        CosmeticCatalog.BACKPACK -> R.drawable.ic_backpack
        else -> null
    }
    if (libraryIcon != null) {
        Icon(
            painter = painterResource(libraryIcon),
            contentDescription = null,
            tint = PixelColors.CardWhite,
            modifier = modifier,
        )
        return
    }
    Box(
        modifier = modifier.graphicsLayer {
            colorFilter = ColorFilter.tint(PixelColors.CardWhite, BlendMode.SrcIn)
        },
    ) {
        PixelShopIcon(iconKey = iconKey, modifier = Modifier.fillMaxSize())
    }
}

/** Chip de rareza: píldora del color de la rareza con tinta oscura. */
@Composable
private fun RarityChip(rarity: ShopRarity) {
    Surface(
        color = rarity.color,
        shape = RoundedCornerShape(percent = 50),
    ) {
        Text(
            text = rarity.label,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = PixelColors.RarityChipInk,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** Etiqueta «Nuevo»: píldora verde con el símbolo check de librería. */
@Composable
private fun NuevoPill(modifier: Modifier = Modifier) {
    Surface(
        color = PixelColors.RarityComun,
        shape = RoundedCornerShape(percent = 50),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = PixelColors.RarityChipInk,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Nuevo",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PixelColors.RarityChipInk,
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
            PixelCrossIcon(modifier = Modifier.size(20.dp), color = PixelColors.CardWhite)
        }
    }
}

/**
 * Fila ancha oscura de la tienda (objetos y ropa): icono blanco a la
 * izquierda y, a su derecha, chip de rareza, nombre y precio dorado.
 * Semántica fusionada nombre + rareza + precio (+ «Nuevo» si aplica) para
 * TalkBack; la cinta «Nuevo» va en la esquina superior derecha.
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
    RarityGlowBox(rarity = rarity, modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .rarityShopCard(rarity)
                .clip(shape)
                .semantics(mergeDescendants = true) {
                    contentDescription = rowDescription
                }
                .clickable { onClick() },
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                WhiteShopIcon(iconKey = iconKey, modifier = Modifier.size(44.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RarityChip(rarity)
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PixelColors.CardWhite,
                        maxLines = 2,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_coin),
                            contentDescription = null,
                            tint = PixelColors.ShopGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "$priceCoins monedas",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelColors.ShopGold,
                        )
                    }
                }
            }
            if (isNew) {
                NuevoPill(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 10.dp),
                )
            }
        }
    }
}

/** Insignia «<límite>/semana» del detalle de un objeto. */
@Composable
private fun WeeklyBadge(weeklyLimit: Int) {
    Surface(
        color = PixelColors.GoldAction,
        shape = RoundedCornerShape(percent = 50),
    ) {
        Text(
            text = "$weeklyLimit/semana",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = PixelColors.Ink,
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
        RarityGlowBox(
            rarity = rarity,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            glow = 6.dp,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .rarityShopCard(rarity, elevation = 14.dp),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        WhiteShopIcon(iconKey = item.iconKey, modifier = Modifier.size(56.dp))
                        RarityChip(rarity)
                        Spacer(modifier = Modifier.weight(1f))
                        if (isNew) {
                            NuevoPill()
                        }
                        CloseDetailButton(onDismiss)
                    }
                    Text(
                        text = item.title,
                        fontSize = 23.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PixelColors.CardWhite,
                    )
                    Text(
                        text = item.description,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = PixelColors.TextDarkSecondary,
                    )
                    if (errorText != null) {
                        Text(
                            text = errorText,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = PixelColors.ErrorDark,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_coin),
                            contentDescription = null,
                            tint = PixelColors.ShopGold,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "${item.priceCoins} monedas",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PixelColors.ShopGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        WeeklyBadge(weeklyLimit = item.weeklyLimit)
                        DarkCardActionButton(
                            text = "Comprar",
                            onClick = onBuy,
                            modifier = Modifier
                                .width(104.dp)
                                .height(PixelSpacing.ButtonHeight),
                            enabled = canBuy,
                            containerColor = pixelGreenActionColor(),
                            contentColor = pixelOnGreenActionColor(),
                        )
                    }
                }
            }
        }
    }
}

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
        RarityGlowBox(
            rarity = rarity,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            glow = 6.dp,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .rarityShopCard(rarity, elevation = 14.dp),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        WhiteShopIcon(iconKey = def.iconKey, modifier = Modifier.size(56.dp))
                        RarityChip(rarity)
                        Spacer(modifier = Modifier.weight(1f))
                        CloseDetailButton(onDismiss)
                    }
                    Text(
                        text = def.title,
                        fontSize = 23.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PixelColors.CardWhite,
                    )
                    Text(
                        text = def.description,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = PixelColors.TextDarkSecondary,
                    )
                    if (errorText != null) {
                        Text(
                            text = errorText,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = PixelColors.ErrorDark,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_coin),
                            contentDescription = null,
                            tint = PixelColors.ShopGold,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "${def.priceCoins} monedas",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PixelColors.ShopGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        LevelBadge(requiredLevel = def.requiredLevel)
                        when {
                            !owned -> {
                                DarkCardActionButton(
                                    text = "Comprar",
                                    onClick = onBuy,
                                    modifier = Modifier
                                        .width(104.dp)
                                        .height(PixelSpacing.ButtonHeight),
                                    enabled = canBuy,
                                    containerColor = pixelGreenActionColor(),
                                    contentColor = pixelOnGreenActionColor(),
                                )
                            }
                            equipped -> {
                                DarkCardActionButton(
                                    text = "Equipado",
                                    onClick = {},
                                    modifier = Modifier
                                        .width(104.dp)
                                        .height(PixelSpacing.ButtonHeight),
                                    enabled = false,
                                    containerColor = PixelColors.CardDarkElevated,
                                    contentColor = PixelColors.CardWhite,
                                )
                            }
                            else -> {
                                DarkCardActionButton(
                                    text = "Equipar",
                                    onClick = onEquip,
                                    modifier = Modifier
                                        .width(104.dp)
                                        .height(PixelSpacing.ButtonHeight),
                                    enabled = !cosmeticPending,
                                    containerColor = PixelColors.GoldAction,
                                    contentColor = PixelColors.Ink,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Insignia «Nivel <n>» de una tarjeta de ropa y estilo. */
@Composable
private fun LevelBadge(requiredLevel: Int) {
    Surface(
        color = PixelColors.GoldAction,
        shape = RoundedCornerShape(percent = 50),
    ) {
        Text(
            text = "Nivel $requiredLevel",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = PixelColors.Ink,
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
    // Misma carta oscura compacta, con el borde de la rareza de la clave;
    // los botones Usar/Equipar/Quitar y sus textos no cambian.
    RarityGlowBox(
        rarity = shopRarityForKey(entry.key),
        modifier = Modifier.fillMaxWidth(),
        glow = 4.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .rarityShopCard(shopRarityForKey(entry.key), elevation = 6.dp),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WhiteShopIcon(iconKey = entry.iconKey, modifier = Modifier.size(44.dp))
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
                        color = PixelColors.CardWhite,
                    )
                    if (isAdorn) {
                        Surface(
                            color = PixelColors.GoldAction,
                            shape = RoundedCornerShape(percent = 50),
                        ) {
                            Text(
                                text = "Adorno",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = PixelColors.Ink,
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
}

@Composable
private fun MarketActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    // Dorado del kit, con el deshabilitado visible sobre la carta oscura.
    DarkCardActionButton(
        text = text,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(PixelSpacing.ButtonHeight),
        enabled = enabled,
        containerColor = PixelColors.GoldAction,
        contentColor = PixelColors.Ink,
    )
}
