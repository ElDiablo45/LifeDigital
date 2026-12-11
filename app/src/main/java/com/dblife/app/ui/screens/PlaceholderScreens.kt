package com.dblife.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dblife.app.ui.components.PixelBackground
import com.dblife.app.ui.components.PixelShopkeeper
import com.dblife.app.ui.theme.PixelColors

/** Mercado (Fase 2): tendero diurno y puesto cerrado por ahora, sin funcionalidad falsa. */
@Composable
fun MarketScreen(modifier: Modifier = Modifier) {
    PlaceholderShopScreen(
        title = "Mercado",
        message = "El mercado abrirá en la Fase 2. " +
            "Aquí podrás comprar escudos, frascos de vida, ropa y accesorios para tu muñeco.",
        dark = false,
        modifier = modifier,
    )
}

/** Mercado negro (Fase 3): tendero oscuro y puesto cerrado por ahora. */
@Composable
fun BlackMarketScreen(modifier: Modifier = Modifier) {
    PlaceholderShopScreen(
        title = "Mercado negro",
        message = "El mercado negro abrirá en la Fase 3. " +
            "Cada día habrá un capricho especial, sin re-tiro, y lo comprado quedará como vale.",
        dark = true,
        modifier = modifier,
    )
}

@Composable
private fun PlaceholderShopScreen(
    title: String,
    message: String,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = if (dark) PixelColors.NightTop else PixelColors.Parchment
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
        ) {
            PixelBackground(modifier = Modifier.fillMaxSize(), dark = dark)
            PixelShopkeeper(
                dark = dark,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .width(128.dp)
                    .height(192.dp),
            )
            // Cartel de madera «Próximamente» sobre el puesto.
            Surface(
                color = PixelColors.WoodMid,
                border = BorderStroke(3.dp, PixelColors.WoodDark),
                shape = RectangleShape,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp),
            ) {
                Text(
                    text = "Próximamente",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Cream,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        Surface(
            color = if (dark) PixelColors.NightMid else PixelColors.CardBg,
            border = BorderStroke(
                width = 3.dp,
                color = if (dark) PixelColors.NightPurple else PixelColors.WoodDark,
            ),
            shape = RectangleShape,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (dark) PixelColors.Cream else PixelColors.Ink,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Cerrado por ahora",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (dark) PixelColors.GoldAction else PixelColors.WoodDark,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = message,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = if (dark) PixelColors.Cream else PixelColors.Ink,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Mostrador de madera del puesto (rectángulos pixel, sin funcionalidad).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .border(3.dp, PixelColors.WoodDark)
                .background(if (dark) PixelColors.NightPurpleDark else PixelColors.WoodLight)
                .height(54.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (dark) "Vuelva mañana..." else "¡Gracias por su visita!",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = PixelColors.Cream,
                textAlign = TextAlign.Center,
            )
        }
    }
}
