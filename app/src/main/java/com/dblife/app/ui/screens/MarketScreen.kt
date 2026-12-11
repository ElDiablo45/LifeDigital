package com.dblife.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.dblife.app.domain.ShopItem
import com.dblife.app.ui.components.PixelCoin
import com.dblife.app.ui.components.PixelHearts
import com.dblife.app.ui.components.PixelShopIcon
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Morado de la tienda (patrón propio de tienda de juego, arte original). */
private val ShopPurpleTop = Color(0xFF6C2BD9)
private val ShopPurpleBottom = Color(0xFF4C1D95)
private val ShopPillDark = Color(0xFF2A0E5C)
private val ShopGoldDark = Color(0xFFB8860B)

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
 * Mercado rehecho como tienda de juego (rediseño 2026-12-11): fondo morado
 * degradado, píldoras con vidas/racha/monedas, cinta dorada «Tienda del
 * pueblo», banner verde destacado del Escudo (no se duplica en la rejilla),
 * rejilla de 2 columnas con los otros 8 objetos del [ShopCatalog], tira de
 * efectos activos, sección «Ropa y estilo» (Fase 5, cosméticos comprables
 * sin límite semanal) e Inventario con la acción de uso de cada objeto y
 * equipar/quitar de los cosméticos poseídos.
 *
 * Raíz con scroll vertical clásico (`Column` + `verticalScroll`), sin
 * `LazyColumn`: los 9 objetos se componen siempre (las pruebas de humo no
 * dependen de desplazar la lista para encontrarlos).
 *
 * «Comprar» se deshabilita por objeto sin saldo, a 0 vidas (cartel «Cerrado
 * hasta resucitar»), con el límite semanal alcanzado según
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

    val shieldItem = ShopCatalog.items.first { it.key == ShopCatalog.SHIELD }
    val gridItems = ShopCatalog.items.filter { it.key != ShopCatalog.SHIELD }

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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ShopPurpleTop, ShopPurpleBottom),
                ),
            ),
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
            // Píldoras oscuras: vidas y monedas en una fila; la racha debajo
            // a todo ancho para que el texto nunca se corte a 411 dp.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = ShopPillDark,
                    border = BorderStroke(2.dp, ShopGoldDark),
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
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        PixelHearts(lives = player.lives, heartSize = 18.dp)
                    }
                }
                Surface(
                    color = ShopPillDark,
                    border = BorderStroke(2.dp, ShopGoldDark),
                    shape = RoundedCornerShape(percent = 50),
                    modifier = Modifier
                        .height(PixelSpacing.HudPillHeight)
                        .semantics {
                            contentDescription = "Monedas: ${player.coins}"
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = PixelSpacing.StepMedium),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PixelCoin(modifier = Modifier.size(20.dp))
                        Text(
                            text = "Monedas: ${player.coins}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelColors.Cream,
                        )
                    }
                }
            }
            Surface(
                color = ShopPillDark,
                border = BorderStroke(2.dp, ShopGoldDark),
                shape = RoundedCornerShape(percent = 50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PixelSpacing.HudPillHeight),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (player.streakDays == 1) {
                            "Racha: 1 día"
                        } else {
                            "Racha: ${player.streakDays} días"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Cream,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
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
                    color = PixelColors.CardWhite,
                    border = BorderStroke(2.dp, PixelColors.ErrorRed),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 3.dp,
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
                            color = PixelColors.ErrorRed,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Los mercados están cerrados hasta que resucites " +
                                "con la misión de resurrección.",
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = PixelColors.WoodDark,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Surface(
                    color = PixelColors.CardWhite,
                    border = BorderStroke(2.dp, PixelColors.ErrorRed),
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = PixelColors.ErrorRed,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            if (message != null) {
                Surface(
                    color = PixelColors.CardWhite,
                    border = BorderStroke(2.dp, PixelColors.GreenDark),
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = message.orEmpty(),
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = PixelColors.GreenDark,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Banner destacado verde del Escudo (no se duplica en la rejilla):
            // degradado verde con brillo diagonal y esquinas redondeadas.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                PixelColors.ShopGreenTop,
                                PixelColors.GreenAction,
                                PixelColors.GreenDark,
                            ),
                        ),
                        shape = RoundedCornerShape(24.dp),
                    )
                    .border(2.dp, PixelColors.GreenDark, RoundedCornerShape(24.dp)),
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val shine = Path().apply {
                        moveTo(size.width * 0.42f, 0f)
                        lineTo(size.width * 0.78f, 0f)
                        lineTo(size.width * 0.48f, size.height)
                        lineTo(size.width * 0.16f, size.height)
                        close()
                    }
                    drawPath(shine, Color.White.copy(alpha = 0.14f))
                }
                Column(
                    modifier = Modifier.padding(PixelSpacing.StepLarge),
                    verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .background(PixelColors.CardWhite, RoundedCornerShape(20.dp))
                                .padding(10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            PixelShopIcon(
                                iconKey = shieldItem.iconKey,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = shieldItem.title,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = PixelColors.Cream,
                            )
                            Text(
                                text = shieldItem.description,
                                fontSize = 14.sp,
                                lineHeight = 19.sp,
                                color = PixelColors.Cream,
                            )
                            WeeklyBadge(weeklyLimit = shieldItem.weeklyLimit)
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PixelCoin(modifier = Modifier.size(22.dp))
                        Text(
                            text = "${shieldItem.priceCoins} monedas",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelColors.Cream,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { buy(shieldItem) },
                            enabled = canBuy(shieldItem),
                            shape = RoundedCornerShape(percent = 50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PixelColors.GoldAction,
                                contentColor = PixelColors.Ink,
                                disabledContainerColor = PixelColors.DisabledBg,
                                disabledContentColor = PixelColors.DisabledInk,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier
                                .width(132.dp)
                                .height(PixelSpacing.ButtonHeight),
                        ) {
                            Text(text = "Comprar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Tira de efectos activos (solo los que aplican).
            if (activeEffects.isNotEmpty()) {
                Surface(
                    color = ShopPillDark.copy(alpha = 0.85f),
                    border = BorderStroke(1.5.dp, PixelColors.GoldAction),
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 3.dp,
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
                                color = PixelColors.Cream,
                            )
                        }
                    }
                }
            }

            // Rejilla de 2 columnas con los 8 objetos restantes del catálogo.
            gridItems.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
                ) {
                    rowItems.forEach { item ->
                        ShopGridCard(
                            item = item,
                            canBuy = canBuy(item),
                            onBuy = { buy(item) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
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
                    color = PixelColors.Cream,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .background(PixelColors.GoldAction),
                )
            }
            CosmeticCatalog.purchasableItems.forEach { def ->
                CosmeticCard(
                    def = def,
                    owned = isCosmeticOwned(def),
                    equipped = isCosmeticEquipped(def),
                    canBuy = canBuyCosmetic(def),
                    cosmeticPending = cosmeticPending,
                    onBuy = { buyCosmeticItem(def) },
                    onEquip = { equipCosmeticItem(def) },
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
                    color = PixelColors.Cream,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .background(PixelColors.GoldAction),
                )
            }
            if (inventoryEntries.isEmpty()) {
                Text(
                    text = "Todavía no tienes objetos en el inventario.",
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    color = PixelColors.Cream,
                )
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
        drawPath(path, ShopGoldDark)
    }
}

/** Color suave de la loseta del icono de cada objeto de la tienda. */
private fun shopTileColor(iconKey: String): Color = when (iconKey) {
    "dice" -> Color(0xFFFFF0C9)
    "hourglass" -> Color(0xFFFFE8D9)
    "coffee" -> Color(0xFFF6E3D3)
    "light_boots" -> Color(0xFFD9F2EE)
    "mystery_seed" -> Color(0xFFE3F4DC)
    "shield" -> Color(0xFFDFF2FF)
    "streak_umbrella" -> Color(0xFFDFF2FF)
    "life_flask" -> Color(0xFFFFE3E8)
    "camping_day" -> Color(0xFFFFEFD9)
    "flower_pot" -> Color(0xFFFFE9F0)
    "backpack" -> Color(0xFFEAF3D9)
    "hat" -> Color(0xFFFFF0D9)
    "rogue" -> Color(0xFFDFF2E3)
    "knight" -> Color(0xFFE3EBF7)
    "barbarian" -> Color(0xFFFFE8D9)
    "mage" -> Color(0xFFE9E4FF)
    else -> Color(0xFFFFF3C4)
}

/** Insignia «<límite>/semana» de una tarjeta o del banner. */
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
private fun ShopGridCard(
    item: ShopItem,
    canBuy: Boolean,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isNew = item.key == ShopCatalog.DICE || item.key == ShopCatalog.CAMPING_DAY
    Surface(
        color = PixelColors.CardWhite,
        border = BorderStroke(1.5.dp, Color(0xFFEFE3CE)),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxHeight(),
    ) {
        Box(modifier = Modifier.fillMaxHeight()) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(PixelSpacing.StepMedium),
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                // Reserva superior uniforme para la cinta «¡NUEVO!» en TODAS
                // las tarjetas de la fila: los iconos quedan alineados entre
                // sí y la cinta (con 8 dp de inset) nunca pisa la loseta.
                Spacer(modifier = Modifier.height(26.dp))
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(64.dp)
                        .background(shopTileColor(item.iconKey), RoundedCornerShape(18.dp))
                        .padding(9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    PixelShopIcon(iconKey = item.iconKey, modifier = Modifier.fillMaxSize())
                }
                // Título con reserva de 2 líneas (mínimo, no fijo): el ritmo
                // vertical no baila entre tarjetas de 1 y 2 líneas.
                Text(
                    text = item.title,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp),
                )
                // Descripción con altura mínima de 3 líneas: si una descripción
                // necesita 4 (p. ej. la acampada), la tarjeta crece y el
                // Spacer antes de la insignia sigue alineando la fila.
                Text(
                    text = item.description,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    color = PixelColors.WoodDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 57.dp),
                )
                Spacer(modifier = Modifier.weight(1f))
                WeeklyBadge(weeklyLimit = item.weeklyLimit)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PixelCoin(modifier = Modifier.size(20.dp))
                    Text(
                        text = "${item.priceCoins} monedas",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.CoinDark,
                    )
                }
                Button(
                    onClick = onBuy,
                    enabled = canBuy,
                    shape = RoundedCornerShape(percent = 50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PixelColors.ShopGreenBottom,
                        contentColor = PixelColors.Cream,
                        disabledContainerColor = PixelColors.DisabledBg,
                        disabledContentColor = PixelColors.DisabledInk,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PixelSpacing.ButtonHeight),
                ) {
                    Text(text = "Comprar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (isNew) {
                Surface(
                    color = PixelColors.HeartRed,
                    shape = RoundedCornerShape(percent = 50),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(
                            top = PixelSpacing.StepSmall,
                            end = PixelSpacing.StepSmall,
                        ),
                ) {
                    Text(
                        text = "¡NUEVO!",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Cream,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    )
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

/**
 * Tarjeta de un cosmético comprable (Fase 5): icono, título, descripción,
 * insignia «Nivel <n>» y precio «<p> monedas». El botón depende del estado:
 * no poseído → «Comprar» (deshabilitado sin nivel, saldo, a 0 vidas o con
 * una acción de estilo en curso); poseído y equipado → «Equipado»
 * deshabilitado; poseído no equipado → «Equipar».
 */
@Composable
private fun CosmeticCard(
    def: CosmeticDef,
    owned: Boolean,
    equipped: Boolean,
    canBuy: Boolean,
    cosmeticPending: Boolean,
    onBuy: () -> Unit,
    onEquip: () -> Unit,
) {
    Surface(
        color = PixelColors.CardWhite,
        border = BorderStroke(1.5.dp, Color(0xFFEFE3CE)),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(PixelSpacing.StepMedium),
            verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(shopTileColor(def.iconKey), RoundedCornerShape(18.dp))
                        .padding(9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    PixelShopIcon(iconKey = def.iconKey, modifier = Modifier.fillMaxSize())
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = def.title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                    )
                    Text(
                        text = def.description,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = PixelColors.WoodDark,
                    )
                    LevelBadge(requiredLevel = def.requiredLevel)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PixelCoin(modifier = Modifier.size(22.dp))
                Text(
                    text = "${def.priceCoins} monedas",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.CoinDark,
                    modifier = Modifier.weight(1f),
                )
                when {
                    !owned -> {
                        Button(
                            onClick = onBuy,
                            enabled = canBuy,
                            shape = RoundedCornerShape(percent = 50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PixelColors.ShopGreenBottom,
                                contentColor = PixelColors.Cream,
                                disabledContainerColor = PixelColors.DisabledBg,
                                disabledContentColor = PixelColors.DisabledInk,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier
                                .width(132.dp)
                                .height(PixelSpacing.ButtonHeight),
                        ) {
                            Text(text = "Comprar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    equipped -> {
                        Button(
                            onClick = {},
                            enabled = false,
                            shape = RoundedCornerShape(percent = 50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PixelColors.DisabledBg,
                                contentColor = PixelColors.DisabledInk,
                                disabledContainerColor = PixelColors.DisabledBg,
                                disabledContentColor = PixelColors.DisabledInk,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier
                                .width(132.dp)
                                .height(PixelSpacing.ButtonHeight),
                        ) {
                            Text(text = "Equipado", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    else -> {
                        Button(
                            onClick = onEquip,
                            enabled = !cosmeticPending,
                            shape = RoundedCornerShape(percent = 50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PixelColors.GoldAction,
                                contentColor = PixelColors.Ink,
                                disabledContainerColor = PixelColors.DisabledBg,
                                disabledContentColor = PixelColors.DisabledInk,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier
                                .width(132.dp)
                                .height(PixelSpacing.ButtonHeight),
                        ) {
                            Text(text = "Equipar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryRow(
    entry: InventoryEntry,
    actions: List<InventoryAction>,
    isAdorn: Boolean,
) {
    Surface(
        color = PixelColors.CardWhite,
        border = BorderStroke(1.5.dp, Color(0xFFEFE3CE)),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(shopTileColor(entry.iconKey), RoundedCornerShape(16.dp))
                    .padding(7.dp),
                contentAlignment = Alignment.Center,
            ) {
                PixelShopIcon(iconKey = entry.iconKey, modifier = Modifier.fillMaxSize())
            }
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
                    color = PixelColors.Ink,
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

@Composable
private fun MarketActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(percent = 50),
        colors = ButtonDefaults.buttonColors(
            containerColor = PixelColors.GoldAction,
            contentColor = PixelColors.Ink,
            disabledContainerColor = PixelColors.DisabledBg,
            disabledContentColor = PixelColors.DisabledInk,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(PixelSpacing.ButtonHeight),
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}
