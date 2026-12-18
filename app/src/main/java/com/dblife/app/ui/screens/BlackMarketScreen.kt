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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.R
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.BlackCoupon
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.BlackOffer
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.Player
import com.dblife.app.ui.components.ObsidianCard
import com.dblife.app.ui.components.PixelBannerSurface
import com.dblife.app.ui.components.PixelCheckIcon
import com.dblife.app.ui.components.PixelHudCoinIcon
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
            ObsidianCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PixelSpacing.ScreenMargin),
                contentPadding = 16.dp,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(PixelColors.GoldSoft, RoundedCornerShape(12.dp))
                                .border(
                                    1.dp,
                                    PixelColors.PriceGold.copy(alpha = 0.28f),
                                    RoundedCornerShape(12.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lucide_moon),
                                contentDescription = null,
                                tint = PixelColors.PriceGold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Text(
                            text = "Contrabando",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = pixelPrimaryText(),
                            modifier = Modifier
                                .weight(1f)
                                .semantics { heading() },
                        )
                        Surface(
                            color = PixelColors.SurfaceElevated,
                            border = BorderStroke(1.dp, PixelColors.BorderStrong),
                            shape = RoundedCornerShape(percent = 50),
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = 10.dp,
                                    vertical = 6.dp,
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                PixelHudCoinIcon(
                                    modifier = Modifier.size(18.dp),
                                    tint = PixelColors.PriceGold,
                                )
                                Text(
                                    text = "Monedas: ${player.coins}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pixelPrimaryText(),
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    Text(
                        text = "Una oferta única al día · sin segundas tiradas",
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = pixelSecondaryText(),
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PixelSpacing.ScreenMargin, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(PixelColors.Border),
                )
                Icon(
                    painter = painterResource(R.drawable.ic_lucide_moon),
                    contentDescription = null,
                    tint = PixelColors.TextMuted,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (closed) "Vuelva cuando resucite..." else "Vuelva mañana...",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = pixelSecondaryText(),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(PixelColors.Border),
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
    // Tarjeta destacada del capricho del día: lavado dorado sutil con borde
    // dorado suave, insignia «OFERTA DEL DÍA», loseta de 68 dp, precio
    // amarillo y botón azul; el botón conserva su estado real.
    ObsidianCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = PixelColors.GoldSoft,
        borderColor = PixelColors.PriceGold.copy(alpha = 0.28f),
        contentPadding = 16.dp,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                color = PixelColors.PriceGold.copy(alpha = 0.16f),
                border = BorderStroke(
                    1.dp,
                    PixelColors.PriceGold.copy(alpha = 0.35f),
                ),
                shape = RoundedCornerShape(percent = 50),
            ) {
                Text(
                    text = "OFERTA DEL DÍA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PixelColors.PriceGold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .background(PixelColors.SurfaceElevated, RoundedCornerShape(16.dp))
                        .border(
                            1.dp,
                            PixelColors.PriceGold.copy(alpha = 0.35f),
                            RoundedCornerShape(16.dp),
                        )
                        .padding(12.dp),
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
                        fontWeight = FontWeight.ExtraBold,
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
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                    Surface(
                        color = PixelColors.SurfaceElevated,
                        border = BorderStroke(1.dp, PixelColors.BorderStrong),
                        shape = RoundedCornerShape(percent = 50),
                    ) {
                        Text(
                            text = if (offer.limitType == BlackLimitType.MONTHLY) {
                                "1 por mes"
                            } else {
                                "1 por semana"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PixelColors.TextSecondary,
                            modifier = Modifier.padding(
                                horizontal = 8.dp,
                                vertical = 3.dp,
                            ),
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
    ObsidianCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = 12.dp,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(PixelColors.SurfaceElevated, RoundedCornerShape(14.dp))
                        .border(1.dp, PixelColors.BorderStrong, RoundedCornerShape(14.dp))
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
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
            if (coupon.pending) {
                Surface(
                    color = PixelColors.AccentSoft,
                    border = BorderStroke(
                        1.dp,
                        PixelColors.Accent.copy(alpha = 0.35f),
                    ),
                    shape = RoundedCornerShape(percent = 50),
                ) {
                    Text(
                        text = "Vale pendiente",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.AccentText,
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
                Surface(
                    color = PixelColors.SuccessSoft,
                    border = BorderStroke(
                        1.dp,
                        PixelColors.Success.copy(alpha = 0.35f),
                    ),
                    shape = RoundedCornerShape(percent = 50),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PixelCheckIcon(
                            modifier = Modifier.size(14.dp),
                            color = PixelColors.Success,
                        )
                        Text(
                            text = "Disfrutado",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelColors.Success,
                        )
                    }
                }
            }
        }
    }
}
