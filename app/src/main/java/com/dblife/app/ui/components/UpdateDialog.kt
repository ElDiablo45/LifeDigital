package com.dblife.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dblife.app.R
import com.dblife.app.system.update.UpdateInfo
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing

/**
 * Diálogo centrado «Nueva versión disponible» (sistema de versiones,
 * spec §4): icono de actualización Lucide (`refresh-cw`) en loseta,
 * título, línea `v<latestVersionName>`, notas de la versión tal cual
 * (texto plano del manifiesto, scrolleable si son largas) y dos
 * botones de 48 dp: «Más tarde» (el llamante guarda el descartado) y
 * «Actualizar» (el llamante actúa: el shell abre la URL de descarga en
 * el navegador y Configuración descarga e instala dentro de la app).
 * Sin botón forzoso:
 * cerrar con el Atrás del sistema equivale a «Más tarde».
 */
@Composable
fun UpdateDialog(
    info: UpdateInfo,
    onLater: () -> Unit,
    onUpdate: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onLater,
        containerColor = pixelCardElevatedColor(),
        shape = RoundedCornerShape(16.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(pixelAccentSoftColor(), RoundedCornerShape(16.dp))
                    .border(1.dp, PixelColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .semantics {
                        contentDescription = "Nueva versión disponible"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_lucide_refresh_cw),
                    contentDescription = null,
                    tint = PixelColors.AccentText,
                    modifier = Modifier.size(26.dp),
                )
            }
        },
        title = {
            Text(
                text = "Nueva versión disponible",
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pixelPrimaryText(),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
            ) {
                Surface(
                    color = pixelAccentSoftColor(),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        PixelColors.Accent.copy(alpha = 0.4f),
                    ),
                    shape = RoundedCornerShape(percent = 50),
                ) {
                    Text(
                        text = "v${info.latestVersionName}",
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelAccentText(),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
                Surface(
                    color = pixelCardColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = info.releaseNotes,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = pixelSecondaryText(),
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        },
        confirmButton = {
            PixelActionButton(
                text = "Actualizar",
                onClick = onUpdate,
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            )
        },
        dismissButton = {
            PixelTonalButton(
                text = "Más tarde",
                onClick = onLater,
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            )
        },
    )
}
