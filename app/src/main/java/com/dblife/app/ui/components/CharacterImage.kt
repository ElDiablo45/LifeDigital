package com.dblife.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Imagen del personaje elegida por el usuario (Task 2 Inicio/Personaje):
 * reutilizable en el hueco de Inicio y en la previsualización de
 * Configuración.
 *
 * Carga eficiente y segura: la decodificación se hace fuera del hilo
 * principal (`produceState` + `Dispatchers.IO`) con downsampling
 * (`inSampleSize` por potencias de dos hasta que el lado mayor de la
 * imagen no supere ~1024 px), para que una foto grande de la galería no
 * consuma memoria de más al pintarse en un hueco de ~168 dp.
 *
 * Sin imagen no pinta nada: si [path] es null/vacío, si el fichero ya no
 * existe o si la decodificación falla por cualquier motivo, el componente
 * queda vacío (ningún placeholder dibujado) y nunca crashea; el llamante
 * decide el espacio que reserva (en Inicio, el hueco fijo de 168 dp).
 * Cuando sí hay imagen, su descripción accesible es «Tu personaje».
 */
@Composable
fun CharacterImage(
    path: String?,
    modifier: Modifier = Modifier,
) {
    val bitmap by produceState<ImageBitmap?>(
        initialValue = null,
        path,
    ) {
        value = if (path.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                decodeCharacterBitmap(path)
            }
        }
    }
    val decoded = bitmap
    if (decoded != null) {
        Image(
            bitmap = decoded,
            contentDescription = "Tu personaje",
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
    }
}

/** Decodifica [path] con downsampling a ≤1024 px en el lado mayor; null si falla. */
private fun decodeCharacterBitmap(
    path: String,
): ImageBitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val largestSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (largestSide <= 0) {
            null
        } else {
            var sampleSize = 1
            while (largestSide / sampleSize > 1024) {
                sampleSize *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(path, options)?.asImageBitmap()
        }
    } catch (e: Exception) {
        null
    }
}
