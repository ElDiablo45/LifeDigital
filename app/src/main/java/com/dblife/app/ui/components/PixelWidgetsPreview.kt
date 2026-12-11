package com.dblife.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelTheme

/** Previews para ver los widgets pixel en Android Studio (panel Preview, sin ejecutar la app). */
@Preview(showBackground = true, backgroundColor = 0xFFFFEDC2, widthDp = 360)
@Composable
private fun PixelWidgetsPreview() {
    PixelTheme {
        Column(
            modifier = Modifier
                .background(PixelColors.Parchment)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PixelHearts(lives = 3)
            PixelCoin(modifier = Modifier.size(36.dp))
            PixelProgressBar(currentQty = 2, targetQty = 5, completed = false)
            PixelProgressBar(currentQty = 5, targetQty = 5, completed = true)
        }
    }
}
