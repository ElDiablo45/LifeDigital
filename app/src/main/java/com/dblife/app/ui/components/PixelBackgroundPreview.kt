package com.dblife.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dblife.app.ui.theme.PixelTheme

/** Previews del fondo de pueblo/granja (día y noche) para Android Studio. */
@Preview(showBackground = true, widthDp = 411, heightDp = 520)
@Composable
private fun PixelBackgroundsPreview() {
    PixelTheme {
        Column {
            PixelBackground(modifier = Modifier.fillMaxWidth().height(240.dp))
            PixelBackground(modifier = Modifier.fillMaxWidth().height(240.dp), dark = true)
        }
    }
}
