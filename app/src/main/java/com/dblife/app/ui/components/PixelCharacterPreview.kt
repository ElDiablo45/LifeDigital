package com.dblife.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelTheme

/** Previews del muñeco (ánimos por vidas) y los tenderos para Android Studio. */
@Preview(showBackground = true, backgroundColor = 0xFFFFEDC2, widthDp = 420)
@Composable
private fun PixelCharactersPreview() {
    PixelTheme {
        Row(
            modifier = Modifier
                .background(PixelColors.Parchment)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            PixelCharacter(lives = 5, celebrateKey = 0, modifier = Modifier.size(110.dp))
            PixelCharacter(lives = 2, celebrateKey = 0, modifier = Modifier.size(110.dp))
            PixelCharacter(lives = 0, celebrateKey = 0, modifier = Modifier.size(110.dp))
            PixelShopkeeper(dark = false, modifier = Modifier.size(110.dp))
            PixelShopkeeper(dark = true, modifier = Modifier.size(110.dp))
        }
    }
}
