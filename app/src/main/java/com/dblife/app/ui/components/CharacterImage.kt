package com.dblife.app.ui.components

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.dblife.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Imagen del personaje: reutilizable en el hueco de Inicio y en la
 * previsualización de Configuración.
 *
 * Precedencia de visualización:
 * 1. **Ruta guardada** ([path] no nulo): la imagen propia elegida por el
 *    usuario, decodificada desde su fichero. Si el fichero falta o la
 *    decodificación falla, no se pinta nada (hueco vacío): el defecto NO
 *    enmascara un error de la imagen propia.
 * 2. **Imagen por defecto** del recurso (`R.drawable.character_default`,
 *    personaje incluido en el repo): solo cuando [path] es null (el
 *    usuario no ha elegido imagen propia o la quitó).
 * 3. Nada, si ni lo uno ni lo otro se puede decodificar (nunca crashea).
 *
 * Carga eficiente y segura: la decodificación se hace fuera del hilo
 * principal (`produceState` + `Dispatchers.IO`) con downsampling
 * (`inSampleSize` por potencias de dos hasta que el lado mayor de la
 * imagen no supere ~1024 px), para que una foto grande de la galería no
 * consuma memoria de más al pintarse en un hueco de ~168 dp. El recurso
 * por defecto ya viene a 768 px de alto, así que su downsampling es 1.
 * Cuando se pinta imagen (propia o por defecto), su descripción accesible
 * es «Tu personaje».
 */
@Composable
fun CharacterImage(
    path: String?,
    modifier: Modifier = Modifier,
) {
    val resources = LocalContext.current.resources
    val bitmap by produceState<ImageBitmap?>(
        initialValue = null,
        path,
    ) {
        value = withContext(Dispatchers.IO) {
            if (path.isNullOrBlank()) {
                decodeDefaultCharacterBitmap(resources)
            } else {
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

/**
 * Decodifica la imagen por defecto del recurso con el mismo downsampling
 * prudente (≤1024 px en el lado mayor; el recurso mide 600×768, así que
 * el factor es 1). Null si falla, dejando el hueco vacío.
 */
private fun decodeDefaultCharacterBitmap(resources: Resources): ImageBitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(resources, R.drawable.character_default, bounds)
        val largestSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (largestSide <= 0) {
            null
        } else {
            var sampleSize = 1
            while (largestSide / sampleSize > 1024) {
                sampleSize *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeResource(resources, R.drawable.character_default, options)
                ?.asImageBitmap()
        }
    } catch (e: Exception) {
        null
    }
}
