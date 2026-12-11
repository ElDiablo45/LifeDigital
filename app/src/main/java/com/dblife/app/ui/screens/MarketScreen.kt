package com.dblife.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.Player
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.domain.ShopItem
import com.dblife.app.ui.components.PixelBackground
import com.dblife.app.ui.components.PixelShopkeeper
import com.dblife.app.ui.theme.PixelColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Mercado (Fase 2): tendero pixel diurno, Escudo y Frasco de vida del
 * [ShopCatalog], sección de inventario usable y cartel de cierre a 0 vidas.
 *
 * Un solo `pending` global deshabilita compras y usos mientras hay una
 * operación en curso (nada de doble compra por doble toque). Los errores
 * del repositorio se muestran tal cual; los `false` se traducen a un texto
 * en español según la causa visible (sin vidas, sin monedas, sin stock…).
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

    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var purchaseKey by remember { mutableIntStateOf(0) }

    fun quantityOf(itemKey: String): Int =
        inventory.firstOrNull { it.itemKey == itemKey }?.quantity ?: 0

    fun buy(item: ShopItem) {
        if (pending) return
        pending = true
        errorMessage = null
        message = null
        scope.launch {
            try {
                val bought = repository.buyItem(item.key)
                if (bought) {
                    purchaseKey++
                    message = "Compra realizada: ${item.title}."
                } else {
                    errorMessage = when {
                        player.lives <= 0 ->
                            "El mercado está cerrado hasta resucitar."
                        player.coins < item.priceCoins ->
                            "No tienes monedas suficientes para comprar ${item.title}."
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
                pending = false
            }
        }
    }

    fun useShield() {
        val first = punishments.firstOrNull() ?: return
        if (pending) return
        pending = true
        errorMessage = null
        message = null
        scope.launch {
            try {
                val done = repository.useShieldOnPunishment(first.id)
                if (done) {
                    message = "Castigo anulado con escudo."
                } else {
                    errorMessage = "No se pudo anular el castigo con escudo."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo anular el castigo con escudo."
            } finally {
                pending = false
            }
        }
    }

    fun useFlaskForLife() {
        if (pending) return
        pending = true
        errorMessage = null
        message = null
        scope.launch {
            try {
                val done = repository.useLifeFlaskForLife()
                if (done) {
                    message = "Frasco usado: +1 vida."
                } else {
                    errorMessage = when {
                        player.lives <= 0 ->
                            "Con 0 vidas manda la misión de resurrección."
                        player.lives >= GameConfig.maxLives ->
                            "Ya tienes el máximo de vidas."
                        else ->
                            "No se pudo usar el frasco de vida."
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo usar el frasco de vida."
            } finally {
                pending = false
            }
        }
    }

    fun useFlaskOnPunishment() {
        val first = punishments.firstOrNull() ?: return
        if (pending) return
        pending = true
        errorMessage = null
        message = null
        scope.launch {
            try {
                val done = repository.useLifeFlaskOnPunishment(first.id)
                if (done) {
                    message = "Castigo anulado con frasco de vida."
                } else {
                    errorMessage = "No se pudo anular el castigo con el frasco."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo anular el castigo con el frasco."
            } finally {
                pending = false
            }
        }
    }

    val closed = player.lives <= 0
    val firstPunishment = punishments.firstOrNull()

    // Saltito finito del tendero al comprar (sin bucle infinito).
    val shopkeeperJump = remember { Animatable(0f) }
    LaunchedEffect(purchaseKey) {
        if (purchaseKey > 0) {
            shopkeeperJump.animateTo(-1f, animationSpec = tween(durationMillis = 160))
            shopkeeperJump.animateTo(0f, animationSpec = tween(durationMillis = 180))
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PixelColors.Parchment),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Tendero pixel sobre el puesto (mismo dibujo que el placeholder).
        item(key = "tendero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp),
            ) {
                PixelBackground(modifier = Modifier.fillMaxSize(), dark = false)
                // Al comprar, el tendero salta un poco (animación de compra).
                PixelShopkeeper(
                    dark = false,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(100.dp)
                        .height(150.dp)
                        .graphicsLayer {
                            translationY = shopkeeperJump.value * 10.dp.toPx()
                        },
                )
                Surface(
                    color = PixelColors.WoodMid,
                    border = BorderStroke(3.dp, PixelColors.WoodDark),
                    shape = RectangleShape,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp),
                ) {
                    Text(
                        text = if (closed) "Cerrado hasta resucitar" else "Mercado",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Cream,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }

        item(key = "cabecera") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Mercado",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Monedas: ${player.coins}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.WoodDark,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (closed) {
                    Text(
                        text = "Cerrado hasta resucitar",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.ErrorRed,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Los mercados están cerrados hasta que resucites " +
                            "con la misión de resurrección.",
                        fontSize = 14.sp,
                        color = PixelColors.WoodDark,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (errorMessage != null) {
                    Surface(
                        color = PixelColors.Cream,
                        border = BorderStroke(2.dp, PixelColors.ErrorRed),
                        shape = RectangleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            fontSize = 14.sp,
                            color = PixelColors.ErrorRed,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                if (message != null) {
                    Surface(
                        color = PixelColors.Cream,
                        border = BorderStroke(2.dp, PixelColors.GreenDark),
                        shape = RectangleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = message.orEmpty(),
                            fontSize = 14.sp,
                            color = PixelColors.GreenDark,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        }

        items(
            items = ShopCatalog.items,
            key = { it.key },
        ) { item ->
            ShopItemCard(
                item = item,
                canBuy = !pending && !closed && player.coins >= item.priceCoins,
                onBuy = { buy(item) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        item(key = "inventario-header") {
            Text(
                text = "Inventario",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = PixelColors.Ink,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        items(
            items = ShopCatalog.items,
            key = { "inv-${it.key}" },
        ) { item ->
            val quantity = quantityOf(item.key)
            InventoryRow(
                item = item,
                quantity = quantity,
                lives = player.lives,
                hasPunishments = firstPunishment != null,
                pending = pending,
                onUseShield = { useShield() },
                onUseFlaskForLife = { useFlaskForLife() },
                onUseFlaskOnPunishment = { useFlaskOnPunishment() },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        item(key = "mostrador") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .border(3.dp, PixelColors.WoodDark)
                    .background(PixelColors.WoodLight)
                    .height(54.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (closed) "Vuelva cuando resucite..." else "¡Gracias por su visita!",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Cream,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ShopItemCard(
    item: ShopItem,
    canBuy: Boolean,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = PixelColors.CardBg,
        border = BorderStroke(3.dp, PixelColors.WoodDark),
        shape = RectangleShape,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = item.title,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = PixelColors.Ink,
            )
            Text(
                text = item.description,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                color = PixelColors.WoodDark,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "${item.priceCoins} monedas",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.CoinDark,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onBuy,
                    enabled = canBuy,
                    shape = RectangleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PixelColors.GreenAction,
                        contentColor = PixelColors.Cream,
                        disabledContainerColor = PixelColors.DisabledBg,
                        disabledContentColor = PixelColors.DisabledInk,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(text = "Comprar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun InventoryRow(
    item: ShopItem,
    quantity: Int,
    lives: Int,
    hasPunishments: Boolean,
    pending: Boolean,
    onUseShield: () -> Unit,
    onUseFlaskForLife: () -> Unit,
    onUseFlaskOnPunishment: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = PixelColors.CardBg,
        border = BorderStroke(2.dp, PixelColors.WoodMid),
        shape = RectangleShape,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "${item.title}: $quantity",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = PixelColors.Ink,
            )
            if (item.key == ShopCatalog.SHIELD && quantity > 0 && hasPunishments) {
                MarketActionButton(
                    text = "Anular castigo más próximo",
                    enabled = !pending,
                    onClick = onUseShield,
                )
            }
            if (item.key == ShopCatalog.LIFE_FLASK && quantity > 0) {
                MarketActionButton(
                    text = "+1 vida",
                    enabled = !pending && lives in 1 until GameConfig.maxLives,
                    onClick = onUseFlaskForLife,
                )
                if (hasPunishments) {
                    MarketActionButton(
                        text = "Anular castigo",
                        enabled = !pending,
                        onClick = onUseFlaskOnPunishment,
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
        shape = RectangleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = PixelColors.GoldAction,
            contentColor = PixelColors.Ink,
            disabledContainerColor = PixelColors.DisabledBg,
            disabledContentColor = PixelColors.DisabledInk,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}
