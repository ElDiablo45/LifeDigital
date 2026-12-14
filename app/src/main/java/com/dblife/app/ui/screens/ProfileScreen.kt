package com.dblife.app.ui.screens

import com.dblife.app.ui.components.pixelCardColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.R
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.CosmeticCatalog
import com.dblife.app.domain.CosmeticState
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.Player
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.ui.components.PixelHearts
import com.dblife.app.ui.components.PixelHudCoinIcon
import com.dblife.app.ui.components.PixelProgressBar
import com.dblife.app.ui.components.PixelShopIcon
import com.dblife.app.ui.components.PixelStreakSegment
import com.dblife.app.ui.components.pixelCardElevation
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelSubtleBorder
import com.dblife.app.ui.components.pixelSurfaceVariantColor
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing

/**
 * Perfil (destino nuevo de la barra inferior, spec §8): tarjeta del jugador
 * (Nivel + barra XP existente, monedas con `ic_coin`, racha con `ic_fire` y
 * bonus, corazones de librería), sección «Equipado» con el atuendo y el
 * accesorio actuales por icono+nombre, y tres botones de cristal a
 * Estadísticas, Calendario y Configuración reutilizando los destinos ya
 * existentes del shell (que ocultan la barra al abrirse, como desde Inicio).
 * Fondo plano profesional y paneles neutros `surface`.
 *
 * Los datos se leen de los flows existentes del repositorio (`player`,
 * `cosmetics`), igual que las demás pantallas. La curva de XP es la de
 * Inicio ([xpProgressInLevel]) y la semántica del HUD se conserva tal cual:
 * «Experiencia: X de Y», «Monedas: N», «Racha: N días» (+ bonus) y
 * «Vidas: X de 5».
 */
@Composable
fun ProfileScreen(
    repository: GameRepository,
    onOpenStats: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenConfig: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val player by repository.player.collectAsStateWithLifecycle(
        initialValue = Player(coins = 0, xp = 0, level = 1, lives = GameConfig.maxLives, streakDays = 0),
    )
    val cosmetics by repository.cosmetics.collectAsStateWithLifecycle(
        initialValue = CosmeticState(),
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pixelScreenColor()),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = PixelSpacing.ScreenMargin,
                end = PixelSpacing.ScreenMargin,
                top = PixelSpacing.StepLarge,
                bottom = PixelSpacing.ScrollEndPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
        ) {
            item(key = "header") {
                Text(
                    text = "Perfil",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "player-card") {
                PlayerCard(player = player)
            }

            item(key = "equipped-title") {
                Text(
                    text = "Equipado",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "equipped-card") {
                EquippedCard(cosmetics = cosmetics)
            }

            item(key = "access") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
                ) {
                    ProfileAccessButton(
                        iconRes = R.drawable.ic_lucide_chart_column,
                        text = "Estadísticas",
                        onClick = onOpenStats,
                    )
                    ProfileAccessButton(
                        iconRes = R.drawable.ic_lucide_calendar,
                        text = "Calendario",
                        onClick = onOpenCalendar,
                    )
                    ProfileAccessButton(
                        iconRes = R.drawable.ic_lucide_settings,
                        text = "Configuración",
                        onClick = onOpenConfig,
                    )
                }
            }
        }
    }
}

/** Tarjeta del jugador: Nivel/XP, monedas y racha, corazones y versión de la app. */
@Composable
private fun PlayerCard(player: Player) {
    val (xpInLevel, xpNeeded) = xpProgressInLevel(player)
    // Versión instalada visible (sistema de versiones, spec §1): leída del
    // PackageManager —BuildConfig no se genera en este proyecto (AGP 8.13
    // sin `buildFeatures.buildConfig`)—; si no se puede leer, la línea se
    // omite sin tocar nada más de la tarjeta.
    val context = LocalContext.current
    val installedVersion = remember(context) {
        try {
            val packageInfo =
                context.packageManager.getPackageInfo(context.packageName, 0)
            Pair(
                packageInfo.versionName.orEmpty(),
                PackageInfoCompat.getLongVersionCode(packageInfo).toInt(),
            )
        } catch (e: Exception) {
            null
        }
    }
    Surface(
        color = pixelCardColor(),
        border = pixelSubtleBorder(),
        shape = RoundedCornerShape(16.dp),
        shadowElevation = pixelCardElevation(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(PixelSpacing.StepLarge),
            verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
        ) {
            // Nombre del jugador encabezando la tarjeta (configuración
            // inicial guiada) solo si hay nombre guardado; «Nivel X» y su
            // semántica «Experiencia: X de Y» se conservan debajo tal cual.
            if (player.displayName.isNotBlank()) {
                Text(
                    text = player.displayName.trim(),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = pixelPrimaryText(),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                text = "Nivel ${player.level}",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pixelPrimaryText(),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            // Misma barra XP y semántica que el HUD de Inicio.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PixelSpacing.HudChipHeight)
                    .semantics {
                        contentDescription = "Experiencia: $xpInLevel de $xpNeeded"
                    },
                contentAlignment = Alignment.Center,
            ) {
                PixelProgressBar(
                    currentQty = xpInLevel,
                    targetQty = xpNeeded,
                    completed = false,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.semantics {
                        contentDescription = "Monedas: ${player.coins}"
                    },
                ) {
                    PixelHudCoinIcon(modifier = Modifier.size(20.dp))
                    Text(
                        text = player.coins.toString(),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Fuego de librería + días (+ bonus si aplica) con la
                // semántica completa «Racha: N días» del HUD de Inicio.
                PixelStreakSegment(streakDays = player.streakDays, fontSize = 16.sp)
            }
            Box(
                modifier = Modifier.semantics {
                    contentDescription = "Vidas: ${player.lives} de ${GameConfig.maxLives}"
                },
            ) {
                PixelHearts(
                    lives = player.lives,
                    maxLives = GameConfig.maxLives,
                    heartSize = 22.dp,
                )
            }
            // Pie de la tarjeta: versión visible de la app instalada.
            val version = installedVersion
            if (version != null && version.first.isNotBlank()) {
                Text(
                    text = "dbLife v${version.first} · código ${version.second}",
                    fontSize = 14.sp,
                    color = pixelSecondaryText(),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Sección «Equipado»: atuendo con icono de línea fina (`ic_lucide_shirt`,
 * o `ic_lucide_hard_hat` para el caballero, la misma imagen que en Tienda)
 * y accesorio por clave. */
@Composable
private fun EquippedCard(cosmetics: CosmeticState) {
    val outfitTitle = CosmeticCatalog.item(cosmetics.equippedClothes)?.title
        ?: CosmeticCatalog.equippableDef(cosmetics.equippedClothes)?.title
        ?: cosmetics.equippedClothes
    val accessoryKey = cosmetics.equippedAccessory
    val accessoryTitle = accessoryKey?.let { key ->
        CosmeticCatalog.equippableDef(key)?.title ?: key
    }

    Surface(
        color = pixelCardColor(),
        border = pixelSubtleBorder(),
        shape = RoundedCornerShape(16.dp),
        shadowElevation = pixelCardElevation(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(PixelSpacing.StepLarge),
            verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
            ) {
                EquippedIconTile {
                    Icon(
                        painter = painterResource(
                            if (cosmetics.equippedClothes == CosmeticCatalog.KNIGHT) {
                                R.drawable.ic_lucide_hard_hat
                            } else {
                                R.drawable.ic_lucide_shirt
                            },
                        ),
                        contentDescription = null,
                        tint = pixelPrimaryText(),
                        modifier = Modifier.size(26.dp),
                    )
                }
                Text(
                    text = outfitTitle,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                    modifier = Modifier.weight(1f),
                )
            }
            if (accessoryKey == null || accessoryTitle == null) {
                Text(
                    text = "Sin accesorio equipado",
                    fontSize = 15.sp,
                    color = pixelSecondaryText(),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
                ) {
                    EquippedIconTile {
                        AccessoryIcon(
                            accessoryKey = accessoryKey,
                            iconKey = CosmeticCatalog.equippableDef(accessoryKey)?.iconKey
                                ?: accessoryKey,
                        )
                    }
                    Text(
                        text = accessoryTitle,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Loseta de una fila de «Equipado» (48 dp, mismo hueco en ambas filas). */
@Composable
private fun EquippedIconTile(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(
                color = pixelSurfaceVariantColor(),
                shape = RoundedCornerShape(12.dp),
            )
            .border(1.dp, PixelColors.Border, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Icono del accesorio por clave: mochila a su drawable de librería, la
 * maceta de la flor a `ic_lucide_sprout` y cualquier otro accesorio —incluido el
 * sombrero (`hat`)— a su icono de tienda existente ([PixelShopIcon] con su
 * `iconKey`, el sombrero de ala ancha vectorial del Mercado).
 */
@Composable
private fun AccessoryIcon(accessoryKey: String, iconKey: String) {
    when (accessoryKey) {
        CosmeticCatalog.BACKPACK -> Icon(
            painter = painterResource(R.drawable.ic_lucide_backpack),
            contentDescription = null,
            tint = pixelPrimaryText(),
            modifier = Modifier.size(26.dp),
        )
        ShopCatalog.FLOWER_POT -> Icon(
            painter = painterResource(R.drawable.ic_lucide_sprout),
            contentDescription = null,
            tint = pixelPrimaryText(),
            modifier = Modifier.size(26.dp),
        )
        else -> PixelShopIcon(iconKey = iconKey, modifier = Modifier.size(26.dp))
    }
}

/** Botón de cristal con icono de librería + texto a una pantalla existente. */
@Composable
private fun ProfileAccessButton(iconRes: Int, text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        border = pixelSubtleBorder(),
        colors = ButtonDefaults.buttonColors(
            containerColor = pixelCardColor(),
            contentColor = pixelPrimaryText(),
        ),
        contentPadding = PaddingValues(horizontal = PixelSpacing.StepLarge, vertical = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(PixelSpacing.ButtonHeight),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = pixelPrimaryText(),
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(PixelSpacing.StepMedium))
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painter = painterResource(R.drawable.ic_lucide_chevron_right),
            contentDescription = null,
            tint = pixelSecondaryText(),
            modifier = Modifier.size(20.dp),
        )
    }
}
