package com.dblife.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.dblife.app.ui.LifeDigitalShell
import com.dblife.app.ui.theme.PixelTheme

/** Activity única (vertical, según el manifiesto): host de Compose de dbLife. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PixelTheme {
                LifeDigitalShell()
            }
        }
    }
}
