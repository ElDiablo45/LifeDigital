package com.dblife.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelTheme

/** Previews de iconos de misión y de la barra inferior para Android Studio. */
@Preview(showBackground = true, backgroundColor = 0xFFFFEDC2, widthDp = 420)
@Composable
private fun PixelIconsPreview() {
    PixelTheme {
        Column(
            modifier = Modifier
                .background(PixelColors.Parchment)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MissionIconCatalog.forEach { def ->
                    PixelMissionIcon(iconKey = def.key, modifier = Modifier.size(36.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                BottomDestination.entries.forEach { destination ->
                    PixelBottomIcon(
                        destination = destination,
                        selected = destination == BottomDestination.MARKET,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
        }
    }
}
