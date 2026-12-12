package com.dblife.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.BlackCoupon
import com.dblife.app.domain.BlackOffer
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.Player
import com.dblife.app.ui.components.PixelBackground
import com.dblife.app.ui.components.PixelCoin
import com.dblife.app.ui.components.PixelMissionIcon
import com.dblife.app.ui.components.PixelScene
import com.dblife.app.ui.components.PixelShopkeeper
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.dblife.app.ui.components.pixelGlassColor
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelGreenText
import com.dblife.app.ui.components.pixelGoldText
import com.dblife.app.ui.components.pixelErrorText
import com.dblife.app.ui.components.pixelSubtleBorder
import com.dblife.app.ui.components.pixelCardElevation
import com.dblife.app.ui.components.pixelSurfaceVariantColor
import com.dblife.app.ui.components.PixelActionButton
import com.dblife.app.ui.components.PixelGoldButton

/**
 * Mercado negro (Fase 3): tendero oscuro, oferta de hoy determinista y vales.
 *
 * Al abrir se genera (o se recupera) la oferta del día con
 * [GameRepository.ensureTodayBlackOffer]; si el jugador tiene 0 vidas la
 * oferta se sigue generando, pero el puesto queda cerrado hasta resucitar.
 *
 * «Comprado hoy» se decide enlazando vales y oferta: basta un vale cuyo
 * `offerId` coincida con el id de la oferta de hoy. Un solo `pending` en
 * pantalla deshabilita compra y «Marcar disfrutado» mientras hay una
 * operación en curso (nada de dobles toques). Los errores del repositorio
 * se muestran tal cual; un `false` se traduce según la causa visible
 * (cerrado sin vidas, sin monedas o límite ya alcanzado).
 */
@Composable
fun BlackMarketScreen(
    repository: GameRepository,
    modifier: Modifier = Modifier,
) {
    val player by repository.player.collectAsStateWithLifecycle(
        initialValue = Player(
            coins = 0, xp = 0, level = 1, lives = GameConfig.maxLives, streakDays = 0,
        ),
    )
    val offer by repository.blackOffer.collectAsStateWithLifecycle(
        initialValue = null,
    )
    val coupons by repository.blackCoupons.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val blackItemDefs by repository.blackItemDefs.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )

    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var purchaseKey by remember { mutableIntStateOf(0) }

    // La oferta de hoy se genera una sola vez al abrir (idempotente en el repo).
    LaunchedEffect(Unit) {
        try {
            repository.ensureTodayBlackOffer()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = e.message?.takeIf { it.isNotBlank() }
                ?: "No se pudo preparar la oferta de hoy."
        }
    }

    fun buyCurrentOffer() {
        val currentOffer = offer ?: return
        if (pending) return
        pending = true
        errorMessage = null
        message = null
        scope.launch {
            try {
                val bought = repository.buyBlackOffer(currentOffer.id)
                if (bought) {
                    purchaseKey++
                    message = "Compra realizada: ${currentOffer.itemName}."
                } else {
                    // Primero el hecho exacto (ya comprada hoy); el resto,
                    // genérico honesto en vez de atribuir un motivo probable.
                    errorMessage = when {
                        coupons.any { it.offerId == currentOffer.id } ->
                            "No se pudo comprar: la oferta de hoy ya está comprada."
                        player.lives <= 0 ->
                            "No se pudo comprar: el mercado negro está cerrado hasta resucitar."
                        player.coins < currentOffer.priceCoins ->
                            "No se pudo comprar: no tienes monedas suficientes."
                        else ->
                            "No se pudo comprar la oferta de hoy."
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo comprar el capricho."
            } finally {
                pending = false
            }
        }
    }

    fun markEnjoyed(coupon: BlackCoupon) {
        if (pending) return
        pending = true
        errorMessage = null
        message = null
        scope.launch {
            try {
                val done = repository.markCouponEnjoyed(coupon.id)
                if (done) {
                    message = "Vale marcado como disfrutado."
                } else {
                    errorMessage = "No se pudo marcar el vale como disfrutado."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo marcar el vale como disfrutado."
            } finally {
                pending = false
            }
        }
    }

    val closed = player.lives <= 0
    val currentOffer = offer
    val boughtToday = currentOffer != null &&
        coupons.any { it.offerId == currentOffer.id }
    // El repositorio devuelve los vales de más reciente a más antiguo; en
    // pantalla van primero los pendientes y debajo los disfrutados.
    val pendingCoupons = coupons.filter { it.pending }
    val enjoyedCoupons = coupons.filter { !it.pending }

    // Saltito finito del tendero oscuro al comprar (sin bucle infinito).
    val shopkeeperJump = remember { Animatable(0f) }
    LaunchedEffect(purchaseKey) {
        if (purchaseKey > 0) {
            shopkeeperJump.animateTo(-1f, animationSpec = tween(durationMillis = 160))
            shopkeeperJump.animateTo(0f, animationSpec = tween(durationMillis = 180))
        }
    }

    // Escena ALLEY siempre nocturna («Aldea viva»), también en tema claro:
    // el tendero y la píldora dorada flotan sobre el callejón y el resto va
    // en paneles de cristal legibles sobre la noche.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pixelScreenColor()),
    ) {
        PixelBackground(
            scene = PixelScene.ALLEY,
            modifier = Modifier.fillMaxSize(),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = PixelSpacing.ScrollEndPadding),
        verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
    ) {
        // Tendero oscuro sobre el puesto nocturno (reutiliza el placeholder).
        item(key = "tendero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp),
            ) {
                // Tendero a escala reducida: queda aire entre la píldora del
                // título (arriba) y su cabeza, ya no se tocan.
                PixelShopkeeper(
                    dark = true,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(84.dp)
                        .height(126.dp)
                        .graphicsLayer {
                            translationY = shopkeeperJump.value * 10.dp.toPx()
                        },
                )
                Surface(
                    color = PixelColors.GoldAction,
                    shape = RoundedCornerShape(percent = 50),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = PixelSpacing.StepLarge),
                ) {
                    Text(
                        text = if (closed) "Cerrado hasta resucitar" else "Mercado negro",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    )
                }
            }
        }

        item(key = "cabecera") {
            Surface(
                color = pixelGlassColor(),
                border = pixelSubtleBorder(),
                shape = RoundedCornerShape(24.dp),
                shadowElevation = pixelCardElevation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PixelSpacing.ScreenMargin),
            ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Mercado negro",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Monedas: ${player.coins}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelGoldText(),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (closed) {
                    Text(
                        text = "Cerrado hasta resucitar",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelGoldText(),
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
                            color = pixelGreenText(),
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
            }
        }

        item(key = "oferta") {
            if (currentOffer == null) {
                Surface(
                    color = pixelGlassColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PixelSpacing.ScreenMargin),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Hoy no hay capricho",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = if (blackItemDefs.isEmpty()) {
                                "Configura caprichos en Configuración"
                            } else {
                                "Todos tus caprichos alcanzaron su límite"
                            },
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = pixelSecondaryText(),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                OfferCard(
                    offer = currentOffer,
                    boughtToday = boughtToday,
                    canBuy = !pending && !closed && !boughtToday &&
                        player.coins >= currentOffer.priceCoins,
                    onBuy = { buyCurrentOffer() },
                    modifier = Modifier.padding(horizontal = PixelSpacing.ScreenMargin),
                )
            }
        }

        item(key = "vales-header") {
            Text(
                text = "Mis vales",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = pixelPrimaryText(),
                modifier = Modifier
                    .padding(horizontal = PixelSpacing.ScreenMargin)
                    .background(pixelGlassColor(), RoundedCornerShape(percent = 50))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }

        if (coupons.isEmpty()) {
            item(key = "vales-vacio") {
                Surface(
                    color = pixelGlassColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PixelSpacing.ScreenMargin),
                ) {
                    Text(
                        text = "Todavía no tienes vales",
                        fontSize = 15.sp,
                        color = pixelSecondaryText(),
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        } else {
            items(
                items = pendingCoupons,
                key = { "vale-pendiente-${it.id}" },
            ) { coupon ->
                CouponCard(
                    coupon = coupon,
                    pendingOperation = pending,
                    onMarkEnjoyed = { markEnjoyed(coupon) },
                    modifier = Modifier.padding(horizontal = PixelSpacing.ScreenMargin),
                )
            }
            items(
                items = enjoyedCoupons,
                key = { "vale-disfrutado-${it.id}" },
            ) { coupon ->
                CouponCard(
                    coupon = coupon,
                    pendingOperation = pending,
                    onMarkEnjoyed = { markEnjoyed(coupon) },
                    modifier = Modifier.padding(horizontal = PixelSpacing.ScreenMargin),
                )
            }
        }

        item(key = "mostrador") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PixelSpacing.ScreenMargin)
                    .background(
                        pixelGlassColor(),
                        RoundedCornerShape(16.dp),
                    )
                    .border(1.5.dp, PixelColors.GoldAction, RoundedCornerShape(16.dp))
                    .height(54.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (closed) "Vuelva cuando resucite..." else "Vuelva mañana...",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                    textAlign = TextAlign.Center,
                )
            }
        }
        }
    }
}

@Composable
private fun OfferCard(
    offer: BlackOffer,
    boughtToday: Boolean,
    canBuy: Boolean,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Tarjeta grande de cristal centrada del capricho del día: icono grande
    // y textos centrados sobre el callejón; el botón conserva su estado real.
    Surface(
        color = pixelGlassColor(),
        border = pixelSubtleBorder(),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = pixelCardElevation(),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .background(pixelSurfaceVariantColor(), RoundedCornerShape(20.dp))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    PixelMissionIcon(
                        iconKey = offer.iconKey,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = offer.itemName,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PixelCoin(modifier = Modifier.size(20.dp))
                        Text(
                            text = "${offer.priceCoins} monedas",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelGoldText(),
                        )
                    }
                }
            }
            Text(
                text = "Oferta de hoy · Cambia cada día, no se puede elegir otra",
                fontSize = 14.sp,
                lineHeight = 19.sp,
                color = pixelSecondaryText(),
                textAlign = TextAlign.Center,
            )
            PixelActionButton(
                text = if (boughtToday) "Comprado hoy" else "Comprar",
                onClick = onBuy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PixelSpacing.ButtonHeight),
                enabled = canBuy,
            )
        }
    }
}

@Composable
private fun CouponCard(
    coupon: BlackCoupon,
    pendingOperation: Boolean,
    onMarkEnjoyed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = pixelGlassColor(),
        border = pixelSubtleBorder(),
        shape = RoundedCornerShape(20.dp),
        shadowElevation = pixelCardElevation(),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                        iconKey = coupon.iconKey,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = coupon.itemName,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
                        maxLines = 2,
                    )
                    Text(
                        text = "${coupon.priceCoins} monedas",
                        fontSize = 14.sp,
                        color = pixelGoldText(),
                    )
                }
            }
            if (coupon.pending) {
                Surface(
                    color = PixelColors.GoldAction,
                    shape = RoundedCornerShape(percent = 50),
                ) {
                    Text(
                        text = "Vale pendiente",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                PixelGoldButton(
                    text = "Marcar disfrutado",
                    onClick = onMarkEnjoyed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PixelSpacing.ButtonHeight),
                    enabled = !pendingOperation,
                )
            } else {
                Text(
                    text = "Disfrutado",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelGreenText(),
                )
            }
        }
    }
}
