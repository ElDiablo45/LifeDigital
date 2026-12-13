package com.dblife.app.ui.screens

import com.dblife.app.ui.components.pixelCardElevatedColor
import com.dblife.app.ui.components.pixelCardColor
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.R
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.BlackCoupon
import com.dblife.app.domain.BlackOffer
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.Player
import com.dblife.app.ui.components.PixelMissionIcon
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelGreenText
import com.dblife.app.ui.components.pixelErrorText
import com.dblife.app.ui.components.pixelSubtleBorder
import com.dblife.app.ui.components.pixelCardElevation
import com.dblife.app.ui.components.PixelPrimaryButton

/**
 * Contrabando (Fase 3): oferta de hoy determinista
 * y vales, en paneles neutros profesionales con icono Lucide de luna.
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
                    message = "Compra realizada: ${currentOffer.itemName}."
                } else {
                    // Primero el hecho exacto (ya comprada hoy); el resto,
                    // genérico honesto en vez de atribuir un motivo probable.
                    errorMessage = when {
                        coupons.any { it.offerId == currentOffer.id } ->
                            "No se pudo comprar: la oferta de hoy ya está comprada."
                        player.lives <= 0 ->
                            "No se pudo comprar: el contrabando está cerrado hasta resucitar."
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

    // Fondo plano profesional: mismos paneles neutros para cabecera,
    // capricho del día y vales (sin callejón ni personaje ilustrado).
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pixelScreenColor()),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = PixelSpacing.StepLarge, bottom = PixelSpacing.ScrollEndPadding),
        verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
    ) {
        item(key = "cabecera") {
            Surface(
                color = pixelCardColor(),
                border = pixelSubtleBorder(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PixelSpacing.ScreenMargin),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(pixelCardElevatedColor(), RoundedCornerShape(12.dp))
                                .border(1.dp, PixelColors.Border, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lucide_moon),
                                contentDescription = null,
                                tint = PixelColors.TextPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Text(
                            text = "Contrabando",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        text = "Monedas: ${player.coins}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelSecondaryText(),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (closed) {
                        Text(
                            text = "Cerrado hasta resucitar",
                            fontSize = 16.sp,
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
                    if (errorMessage != null) {
                        Surface(
                            color = pixelCardElevatedColor(),
                            border = BorderStroke(1.dp, pixelErrorText()),
                            shape = RoundedCornerShape(16.dp),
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
                            color = pixelCardElevatedColor(),
                            border = BorderStroke(1.dp, pixelGreenText()),
                            shape = RoundedCornerShape(16.dp),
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
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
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
                modifier = Modifier.padding(horizontal = PixelSpacing.ScreenMargin),
            )
        }

        if (coupons.isEmpty()) {
            item(key = "vales-vacio") {
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(16.dp),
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
                        pixelCardColor(),
                        RoundedCornerShape(16.dp),
                    )
                    .border(1.dp, PixelColors.Border, RoundedCornerShape(16.dp))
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
    // Tarjeta neutra del capricho del día: icono de línea sobre loseta
    // elevada, nombre, precio amarillo con moneda Lucide y botón azul; el
    // botón conserva su estado real (comprado hoy / sin saldo / cerrado).
    Surface(
        color = pixelCardColor(),
        border = pixelSubtleBorder(),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(pixelCardElevatedColor(), RoundedCornerShape(14.dp))
                        .border(1.dp, PixelColors.Border, RoundedCornerShape(14.dp))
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
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = offer.itemName,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
                        maxLines = 2,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_lucide_circle_dollar_sign),
                            contentDescription = null,
                            tint = PixelColors.PriceGold,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "${offer.priceCoins} monedas",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelColors.PriceGold,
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
                modifier = Modifier.fillMaxWidth(),
            )
            PixelPrimaryButton(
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
        color = pixelCardColor(),
        border = pixelSubtleBorder(),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(pixelCardElevatedColor(), RoundedCornerShape(14.dp))
                        .border(1.dp, PixelColors.Border, RoundedCornerShape(14.dp))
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
                            text = "${coupon.priceCoins} monedas",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelColors.PriceGold,
                        )
                    }
                }
            }
            if (coupon.pending) {
                Surface(
                    color = pixelCardElevatedColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(percent = 50),
                ) {
                    Text(
                        text = "Vale pendiente",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                PixelPrimaryButton(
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
