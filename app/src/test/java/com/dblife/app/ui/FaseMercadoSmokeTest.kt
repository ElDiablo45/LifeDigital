package com.dblife.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.dblife.app.LifeDigitalApp
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.CustomShopItemDraft
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.domain.ShopEffectType
import com.dblife.app.domain.ShopRarity
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream

/**
 * Prueba de humo del Mercado (tienda) sin emulador ni móvil físico
 * (Robolectric, mismo patrón directo por semántica que Fase 1/2): crea y
 * completa 3 misiones diarias hasta reunir 30 monedas y abre el Mercado
 * vacío (guía a Configuración, sin ningún objeto de serie ni «Ropa y
 * estilo»). Después siembra vía repositorio (modo inicial: aplica al
 * instante) un objeto PROPIO «PRUEBA café propio» (25, Común, doble XP
 * hoy), comprueba que es lo único listado, lo compra desde su detalle
 * (con el límite semanal), lo activa desde el Inventario (rejilla de
 * solo iconos: el nombre se afirma por semántica en la loseta y visible
 * en el detalle) y verifica la tira de efectos («Café activo»).
 * Capturas mercado-*.png e inventario-*.png. Otro test fija la rejilla
 * del Inventario a 320 dp de ancho (loseta ≥ 48 dp, sin contador visible
 * en la rejilla; la cantidad se afirma en el detalle con «Tienes N»).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class FaseMercadoSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        composeRule.activity.setContent {
            PixelTheme {
                CompositionLocalProvider(
                    LocalPixelBreathing provides false,
                    // Humo heredado: ejercita las pantallas en modo inicial
                    // libre sin pasar por la puerta de onboarding (ver
                    // LocalOnboardingBypass en LifeDigitalShell).
                    LocalOnboardingBypass provides true,
                ) {
                    LifeDigitalShell()
                }
            }
        }
        pump()
        pump()
    }

    // ---------- Acceso directo a la semántica (sin esperar a idle) ----------

    private fun windowViews(): List<View> {
        val decor = composeRule.activity.window.decorView
        return try {
            val clazz = Class.forName("android.view.WindowManagerGlobal")
            val instance = clazz.getMethod("getInstance").invoke(null)
            val field = clazz.getDeclaredField("mViews")
            field.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            val views = field.get(instance) as? List<View>
            views?.takeIf { it.isNotEmpty() } ?: listOf(decor)
        } catch (e: Throwable) {
            println("Semántica: WindowManagerGlobal.mViews no disponible (${e.javaClass.simpleName}: ${e.message}); solo decor")
            listOf(decor)
        }
    }

    private fun composeViews(): List<View> {
        val out = mutableListOf<View>()
        fun visit(v: View) {
            if (v.javaClass.simpleName == "AndroidComposeView") out.add(v)
            if (v is ViewGroup) for (i in 0 until v.childCount) visit(v.getChildAt(i))
        }
        windowViews().forEach(::visit)
        return out
    }

    private fun semanticsOwners(): List<SemanticsOwner> {
        val out = mutableListOf<SemanticsOwner>()
        for (view in composeViews()) {
            for (method in listOf("getMergedSemanticsOwner", "getSemanticsOwner")) {
                try {
                    val owner = view.javaClass.getMethod(method).invoke(view) as? SemanticsOwner
                    if (owner != null) {
                        out.add(owner)
                        break
                    }
                } catch (e: Throwable) {
                    println("Semántica: getter $method no disponible (${e.javaClass.simpleName}: ${e.message})")
                }
            }
        }
        return out
    }

    private fun allNodes(): List<SemanticsNode> {
        val out = mutableListOf<SemanticsNode>()
        fun walk(n: SemanticsNode) {
            out.add(n)
            n.children.forEach(::walk)
        }
        semanticsOwners().forEach { it.rootSemanticsNode?.let(::walk) }
        return out
    }

    private fun textosDe(n: SemanticsNode): List<String> =
        if (n.config.contains(SemanticsProperties.Text)) {
            n.config[SemanticsProperties.Text].map { it.text }
        } else {
            emptyList()
        }

    private fun descDe(n: SemanticsNode): List<String> =
        if (n.config.contains(SemanticsProperties.ContentDescription)) {
            n.config[SemanticsProperties.ContentDescription]
        } else {
            emptyList()
        }

    private fun pump() {
        ShadowLooper.idleMainLooper()
        composeRule.mainClock.advanceTimeByFrame()
        ShadowLooper.idleMainLooper()
    }

    private fun esperar(condicion: () -> Boolean, descripcion: String) {
        repeat(80) {
            pump()
            if (condicion()) return
            Thread.sleep(30)
        }
        assertTrue("Timeout esperando: $descripcion", condicion())
    }

    private fun existeTexto(texto: String): Boolean =
        allNodes().any { textosDe(it).contains(texto) }

    private fun hayMonedas(cantidad: Int): Boolean =
        allNodes().any { descDe(it).contains("Monedas: $cantidad") }

    private fun existeDescripcion(descripcion: String): Boolean =
        allNodes().any { descDe(it).contains(descripcion) }

    /**
     * Siembra un objeto propio vía repositorio (modo inicial, sin setup:
     * aplica al instante, patrón de FasePersonajeContadoresSmokeTest).
     * Devuelve su clave y afirma el prefijo `custom_` del repo.
     */
    private fun sembrarObjetoPropio(
        titulo: String,
        descripcion: String,
        precio: Int,
        rareza: ShopRarity,
        efecto: ShopEffectType,
        icono: String = "coffee",
        limite: Int = 2,
    ): String {
        val repository =
            (composeRule.activity.applicationContext as LifeDigitalApp).container.repository
        val key = runBlocking {
            repository.createCustomShopItem(
                CustomShopItemDraft(
                    title = titulo,
                    description = descripcion,
                    priceCoins = precio,
                    limitType = BlackLimitType.WEEKLY,
                    limitCount = limite,
                    rarity = rareza,
                    iconKey = icono,
                    effectType = efecto,
                ),
            )
        }
        assertTrue("la clave propia debe empezar por custom_: $key", key.startsWith("custom_"))
        pump()
        return key
    }

    private fun clickPorTexto(texto: String): Boolean {
        pump()
        var actual: SemanticsNode? = allNodes().firstOrNull { textosDe(it).contains(texto) }
            ?: return false
        while (actual != null) {
            if (actual.config.contains(SemanticsProperties.Disabled)) return false
            if (actual.config.contains(SemanticsActions.OnClick)) {
                val handled = actual.config[SemanticsActions.OnClick].action?.invoke() ?: false
                pump()
                return handled
            }
            actual = actual.parent
        }
        return false
    }

    /** Clic por `contentDescription` exacto (barra inferior solo iconos). */
    private fun clickPorDescripcion(descripcion: String): Boolean {
        pump()
        var actual: SemanticsNode? = allNodes().firstOrNull { descDe(it).contains(descripcion) }
            ?: return false
        while (actual != null) {
            if (actual.config.contains(SemanticsProperties.Disabled)) return false
            if (actual.config.contains(SemanticsActions.OnClick)) {
                val handled = actual.config[SemanticsActions.OnClick].action?.invoke() ?: false
                pump()
                return handled
            }
            actual = actual.parent
        }
        return false
    }

    /** Pulsa el primer nodo con [texto] que no esté deshabilitado. */
    private fun clickPrimerHabilitadoPorTexto(texto: String): Boolean {
        pump()
        for (nodoTexto in allNodes().filter { textosDe(it).contains(texto) }) {
            var actual: SemanticsNode? = nodoTexto
            var deshabilitado = false
            while (actual != null) {
                if (actual.config.contains(SemanticsProperties.Disabled)) {
                    deshabilitado = true
                    break
                }
                if (actual.config.contains(SemanticsActions.OnClick)) {
                    val handled = actual.config[SemanticsActions.OnClick].action?.invoke() ?: false
                    pump()
                    return handled
                }
                actual = actual.parent
            }
            if (!deshabilitado) return false
        }
        return false
    }

    /** Primer nodo «Comprar» tras el título dado en el orden del árbol. */
    private fun nodoComprarTrasTitulo(titulo: String): SemanticsNode? {
        pump()
        val nodes = allNodes()
        val indiceTitulo = nodes.indexOfFirst { textosDe(it).contains(titulo) }
        if (indiceTitulo < 0) return null
        return (indiceTitulo + 1 until nodes.size)
            .asSequence()
            .map { nodes[it] }
            .firstOrNull { textosDe(it).contains("Comprar") }
    }

    private fun estaDeshabilitado(nodo: SemanticsNode): Boolean {
        var actual: SemanticsNode? = nodo
        while (actual != null) {
            if (actual.config.contains(SemanticsProperties.Disabled)) return true
            actual = actual.parent
        }
        return false
    }

    private fun clickNodo(nodo: SemanticsNode): Boolean {
        var actual: SemanticsNode? = nodo
        while (actual != null) {
            if (actual.config.contains(SemanticsProperties.Disabled)) return false
            if (actual.config.contains(SemanticsActions.OnClick)) {
                val handled = actual.config[SemanticsActions.OnClick].action?.invoke() ?: false
                pump()
                return handled
            }
            actual = actual.parent
        }
        return false
    }

    private fun escribirEnCampo(texto: String): Boolean {
        pump()
        val node = allNodes().firstOrNull {
            it.config.contains(SemanticsActions.SetText) &&
                !it.config.contains(SemanticsProperties.Disabled)
        } ?: return false
        val handled = node.config[SemanticsActions.SetText].action
            ?.invoke(androidx.compose.ui.text.AnnotatedString(texto)) ?: false
        pump()
        return handled
    }

    /** Desplaza la columna visible por semántica (como en Fase 3). */
    private fun desplazar(deltaYPx: Float) {
        pump()
        val node = allNodes().firstOrNull {
            it.config.contains(SemanticsActions.ScrollBy)
        }
        if (node == null) {
            println("Semántica: ningún nodo con ScrollBy")
            return
        }
        val handled = node.config[SemanticsActions.ScrollBy].action
            ?.invoke(0f, deltaYPx) ?: false
        println("Semántica: ScrollBy($deltaYPx) manejado=$handled")
        repeat(50) { pump() }
    }

    private fun captura(nombre: String) {
        val dir = File(System.getProperty("user.dir"), "build/test-screenshots")
        dir.mkdirs()
        val out = File(dir, "$nombre.png")
        val decor = composeRule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(
            decor.width.coerceAtLeast(1),
            decor.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        decor.draw(canvas)
        for (view in windowViews()) {
            if (view === decor) continue
            val loc = IntArray(2)
            view.getLocationOnScreen(loc)
            val save = canvas.save()
            canvas.translate(loc[0].toFloat(), loc[1].toFloat())
            view.draw(canvas)
            canvas.restoreToCount(save)
        }
        FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("Captura guardada: ${out.absolutePath}")
    }

    /**
     * Deja tiempo a la decodificación en IO de la imagen propia (mismo
     * patrón que FasePersonajeContadoresSmokeTest): la semántica
     * «Tu personaje» es igual para defecto y propia, así que solo la
     * captura delata si ya se asentó la nueva.
     */
    private fun asentarDecodificacion() {
        repeat(40) {
            pump()
            Thread.sleep(25)
        }
        pump()
    }

    /**
     * Siembra una imagen PROPIA vertical (120×240: cabeza amarilla arriba,
     * cuerpo azul abajo) vía `setCharacterImagePath` y afirma la ruta en
     * el Flow (patrón de FasePersonajeContadoresSmokeTest, sin tocar la
     * galería del sistema).
     */
    private fun sembrarImagenPropiaRetrato() {
        val activity = composeRule.activity
        val repository =
            (activity.applicationContext as LifeDigitalApp).container.repository
        val imagen = File(activity.filesDir, "character_image_inventario.png")
        val bitmap = Bitmap.createBitmap(120, 240, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val piel = Paint().apply { color = android.graphics.Color.rgb(250, 220, 120) }
        canvas.drawCircle(60f, 52f, 34f, piel)
        val ropa = Paint().apply { color = android.graphics.Color.rgb(60, 110, 220) }
        canvas.drawRect(26f, 96f, 94f, 224f, ropa)
        FileOutputStream(imagen).use { out ->
            assertTrue(
                "el PNG temporal se escribe",
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out),
            )
        }
        runBlocking {
            repository.setCharacterImagePath(imagen.absolutePath)
            org.junit.Assert.assertEquals(
                imagen.absolutePath,
                repository.characterImagePath.first(),
            )
        }
        pump()
    }

    /**
     * Siembra REJILLA LLENA vía repositorio (sin pasar por la Tienda):
     * 4 mensuales (+800) financian los 9 objetos de serie (×1/×2), 10
     * objetos PROPIOS de las 5 rarezas comprados ×3/×2/×1/×3/×1 y
     * ×2/×1/×1/×2/×1 (precio 10, límite semanal 5) y la mochila
     * cosmética poseída. Total 20 entradas = 4 filas completas de 5,
     * como la foto de referencia. Las compras devuelven true o el
     * test falla en el origen.
     */
    private fun sembrarRejillaLlena() {
        val repository =
            (composeRule.activity.applicationContext as LifeDigitalApp).container.repository
        val comprasPropias = mutableListOf<Pair<String, Int>>()
        runBlocking {
            repeat(4) { indice ->
                val resultado = repository.createMission(
                    name = "PRUEBA mensual rejilla $indice",
                    iconKey = "moon",
                    frequency = MissionFrequency.MONTHLY,
                    targetQty = 1,
                )
                val id = resultado.missionId
                    ?: error("La misión mensual $indice debía crearse de inmediato")
                repository.addProgress(id, 1)
            }
        }
        pump()
        fun comprar(clave: String, veces: Int) {
            runBlocking {
                repeat(veces) {
                    assertTrue(
                        "compra de $clave (${it + 1}/$veces)",
                        repository.buyItem(clave),
                    )
                }
            }
            pump()
        }
        // Serie en orden de catálogo: Básico ×2/×2, Común ×1/×2,
        // Rara ×1/×2, Épica ×1/×1 y Legendaria ×1.
        comprar(ShopCatalog.DICE, 2)
        comprar(ShopCatalog.HOURGLASS, 2)
        comprar(ShopCatalog.COFFEE, 1)
        comprar(ShopCatalog.LIGHT_BOOTS, 2)
        comprar(ShopCatalog.MYSTERY_SEED, 1)
        comprar(ShopCatalog.SHIELD, 2)
        comprar(ShopCatalog.STREAK_UMBRELLA, 1)
        comprar(ShopCatalog.LIFE_FLASK, 1)
        comprar(ShopCatalog.CAMPING_DAY, 1)
        // Propios: una de cada rareza, cantidades variadas (la gema ×3
        // es la loseta de mayor cantidad a 320 dp).
        comprasPropias += sembrarObjetoPropio(
            titulo = "PRUEBA gema común",
            descripcion = "Gema propia de prueba para la rejilla llena.",
            precio = 10,
            rareza = ShopRarity.COMUN,
            efecto = ShopEffectType.DOUBLE_XP_TODAY,
            icono = "gem",
            limite = 5,
        ) to 3
        comprasPropias += sembrarObjetoPropio(
            titulo = "PRUEBA estrella rara",
            descripcion = "Estrella propia de prueba para la rejilla llena.",
            precio = 10,
            rareza = ShopRarity.RARA,
            efecto = ShopEffectType.DOUBLE_COINS_TODAY,
            icono = "star",
            limite = 5,
        ) to 2
        comprasPropias += sembrarObjetoPropio(
            titulo = "PRUEBA llave épica",
            descripcion = "Llave propia de prueba para la rejilla llena.",
            precio = 10,
            rareza = ShopRarity.EPICA,
            efecto = ShopEffectType.PLANT_SEED,
            icono = "key",
            limite = 5,
        ) to 1
        comprasPropias += sembrarObjetoPropio(
            titulo = "PRUEBA regalo legendaria",
            descripcion = "Regalo propio de prueba para la rejilla llena.",
            precio = 10,
            rareza = ShopRarity.LEGENDARIA,
            efecto = ShopEffectType.PROTECT_STREAK,
            icono = "gift",
            limite = 5,
        ) to 3
        comprasPropias += sembrarObjetoPropio(
            titulo = "PRUEBA hoja básica",
            descripcion = "Hoja propia de prueba para la rejilla llena.",
            precio = 10,
            rareza = ShopRarity.BASICO,
            efecto = ShopEffectType.REST_TOMORROW,
            icono = "leaf",
            limite = 5,
        ) to 1
        comprasPropias += sembrarObjetoPropio(
            titulo = "PRUEBA sol épica",
            descripcion = "Sol propio de prueba para la rejilla llena.",
            precio = 10,
            rareza = ShopRarity.EPICA,
            efecto = ShopEffectType.DOUBLE_COINS_TODAY,
            icono = "sun",
            limite = 5,
        ) to 2
        comprasPropias += sembrarObjetoPropio(
            titulo = "PRUEBA libro rara",
            descripcion = "Libro propio de prueba para la rejilla llena.",
            precio = 10,
            rareza = ShopRarity.RARA,
            efecto = ShopEffectType.COMPLETE_TODAY_NO_REWARD,
            icono = "book",
            limite = 5,
        ) to 1
        comprasPropias += sembrarObjetoPropio(
            titulo = "PRUEBA corazón legendaria",
            descripcion = "Corazón propio de prueba para la rejilla llena.",
            precio = 10,
            rareza = ShopRarity.LEGENDARIA,
            efecto = ShopEffectType.LIFE_OR_ANNUL,
            icono = "heart",
            limite = 5,
        ) to 1
        comprasPropias += sembrarObjetoPropio(
            titulo = "PRUEBA agua básica",
            descripcion = "Agua propia de prueba para la rejilla llena.",
            precio = 10,
            rareza = ShopRarity.BASICO,
            efecto = ShopEffectType.EXTEND_DEADLINE_24H,
            icono = "water",
            limite = 5,
        ) to 2
        comprasPropias += sembrarObjetoPropio(
            titulo = "PRUEBA espada común",
            descripcion = "Espada propia de prueba para la rejilla llena.",
            precio = 10,
            rareza = ShopRarity.COMUN,
            efecto = ShopEffectType.HALVE_PUNISHMENT,
            icono = "sword",
            limite = 5,
        ) to 1
        comprasPropias.forEach { (clave, veces) -> comprar(clave, veces) }
        // Cosmético poseído (mochila, nivel 2): la 20ª loseta.
        runBlocking {
            assertTrue(
                "compra de la mochila cosmética",
                repository.buyCosmetic(com.dblife.app.domain.CosmeticCatalog.BACKPACK),
            )
        }
        pump()
    }

    /** Afirma por semántica las 20 losetas de la rejilla llena (sin nombres visibles). */
    private fun afirmarRejillaLlena() {
        val esperadas = listOf(
            "Dado del destino, Básico, ×2",
            "Reloj de arena, Básico, ×2",
            "Café del granjero, Común, ×1",
            "Botas ligeras, Común, ×2",
            "Semilla misteriosa, Rara, ×1",
            "Escudo, Rara, ×2",
            "Paraguas de racha, Épica, ×1",
            "Frasco de vida, Épica, ×1",
            "Día de acampada, Legendaria, ×1",
            "PRUEBA gema común, Común, ×3",
            "PRUEBA estrella rara, Rara, ×2",
            "PRUEBA llave épica, Épica, ×1",
            "PRUEBA regalo legendaria, Legendaria, ×3",
            "PRUEBA hoja básica, Básico, ×1",
            "PRUEBA sol épica, Épica, ×2",
            "PRUEBA libro rara, Rara, ×1",
            "PRUEBA corazón legendaria, Legendaria, ×1",
            "PRUEBA agua básica, Básico, ×2",
            "PRUEBA espada común, Común, ×1",
            "Mochila, Rara, ×1",
        )
        esperadas.forEach { descripcion ->
            esperar(
                { existeDescripcion(descripcion) },
                "que la loseta «$descripcion» aparezca en la rejilla",
            )
        }
        assertTrue(
            "en la rejilla los nombres NO se muestran visibles (solo iconos)",
            listOf("PRUEBA gema común", "Escudo", "Mochila").none { existeTexto(it) },
        )
        assertTrue(
            "en la rejilla el contador «×N» NO se muestra visible " +
                "(loseta limpia, solo icono centrado; la cantidad va en el detalle)",
            listOf("×1", "×2", "×3").none { existeTexto(it) },
        )
    }

    // ---------- Flujo Mercado ----------

    private fun crearYCompletarDiaria(nombre: String, monedasEsperadas: Int) {
        assertTrue("click en Nueva misión para $nombre", clickPorTexto("+ Nueva misión"))
        esperar({ existeTexto("Guardar") }, "que se abra el diálogo de nueva misión")
        assertTrue("escribir $nombre", escribirEnCampo(nombre))
        assertTrue("click en Guardar ($nombre)", clickPorTexto("Guardar"))
        // La lista de Inicio es LazyColumn: la tarjeta nueva puede quedar
        // fuera del viewport sin componerse; se desplaza hasta el final.
        desplazar(2400f)
        esperar({ existeTexto(nombre) }, "que la misión $nombre aparezca en Inicio")
        assertTrue(
            "click en Completar ($nombre)",
            clickPrimerHabilitadoPorTexto("Completar"),
        )
        esperar(
            { hayMonedas(monedasEsperadas) },
            "que el contador pase a $monedasEsperadas monedas",
        )
    }

    /**
     * La fila del título muestra [precio] y el chip de [rareza] en su
     * semántica fusionada «<título>, <rareza>, <precio> monedas» (el
     * límite semanal se comprueba en el detalle, al tocar la fila).
     */
    private fun verificarTarjeta(titulo: String, precio: String, rareza: String) {
        pump()
        assertTrue("debe existir la fila «$titulo»", existeTexto(titulo))
        assertTrue(
            "«$titulo» debe ser la fila «$titulo, $rareza, $precio»",
            allNodes().any { nodo ->
                descDe(nodo).any { it.contains("$titulo, $rareza, $precio") }
            },
        )
    }

    @Test
    fun comprarCafePropioYActivarloMuestraEfecto() {
        pump()

        // 3 diarias completadas (+10 cada una) = 30 monedas para el café
        // propio (25) que se siembra más abajo.
        crearYCompletarDiaria("PRUEBA-uno", 10)
        crearYCompletarDiaria("PRUEBA-dos", 20)
        crearYCompletarDiaria("PRUEBA-tres", 30)

        // Tienda SIN propios: estado vacío guía a Configuración, ningún
        // objeto de serie («Dado del destino») y sin «Ropa y estilo».
        assertTrue("click en Mercado", clickPorDescripcion("Mercado"))
        esperar({ existeTexto("Tienda del pueblo") }, "que se abra la nueva tienda")
        esperar(
            {
                existeTexto(
                    "Todavía no tienes objetos en la tienda. " +
                        "Crea los tuyos en Configuración → Objetos de la tienda.",
                )
            },
            "que la tienda vacía guíe a Configuración → Objetos de la tienda",
        )
        // Esperar a que el HUD pinte el saldo real (30) antes de afirmar
        // ausencias/capturar: las aserciones de «sin serie» deben correr
        // con el catálogo ya emitido, no con el initialValue vacío.
        esperar({ hayMonedas(30) }, "que el HUD del Mercado pinte Monedas: 30")
        assertTrue(
            "«Dado del destino» (serie) NO debe aparecer en la tienda",
            allNodes().none { textosDe(it).contains("Dado del destino") },
        )
        assertTrue(
            "«Ropa y estilo» NO debe aparecer en la tienda",
            allNodes().none { textosDe(it).contains("Ropa y estilo") },
        )
        captura("mercado-0-tienda-vacia")

        // Sembrar el objeto propio vía repo (inicial: aplica al instante).
        sembrarObjetoPropio(
            titulo = "PRUEBA café propio",
            descripcion = "Objeto propio de prueba con doble XP hasta el fin del día.",
            precio = 25,
            rareza = ShopRarity.COMUN,
            efecto = ShopEffectType.DOUBLE_XP_TODAY,
        )
        esperar(
            { existeDescripcion("PRUEBA café propio, Común, 25 monedas") },
            "que la fila del objeto propio aparezca en la tienda",
        )
        // Con el propio ya visible, la serie sigue sin aparecer.
        assertTrue(
            "«Dado del destino» (serie) NO debe aparecer con el propio listado",
            allNodes().none { textosDe(it).contains("Dado del destino") },
        )
        assertTrue(
            "«Ropa y estilo» NO debe aparecer con el propio listado",
            allNodes().none { textosDe(it).contains("Ropa y estilo") },
        )
        verificarTarjeta("PRUEBA café propio", "25 monedas", "Común")
        captura("mercado-1-tienda-propia")

        // Tocar la fila abre el detalle (misma carta grande): descripción
        // propia, límite semanal y el «Comprar» dentro (30 monedas).
        assertTrue(
            "click en la fila del café propio",
            clickPorDescripcion("PRUEBA café propio, Común, 25 monedas"),
        )
        esperar(
            { existeTexto("Objeto propio de prueba con doble XP hasta el fin del día.") },
            "que se abra el detalle del café propio con su descripción",
        )
        esperar(
            { existeTexto("2/semana") },
            "que el detalle del café propio muestre su límite semanal",
        )
        captura("mercado-1b-detalle-cafe-propio")
        val botonCafe = nodoComprarTrasTitulo("PRUEBA café propio")
        assertTrue("debe localizarse el «Comprar» del detalle del café propio", botonCafe != null)
        assertTrue(
            "el «Comprar» del detalle del café propio NO debe estar deshabilitado",
            !estaDeshabilitado(botonCafe!!),
        )

        assertTrue("click en Comprar del café propio", clickNodo(botonCafe))
        esperar({ existeTexto("Monedas: 5") }, "que el contador baje a 5 monedas")
        esperar(
            { existeTexto("Compra realizada: PRUEBA café propio.") },
            "que se confirme la compra del café propio",
        )
        // Al comprar desde el detalle, el detalle se cierra (su
        // descripción, solo presente ahí dentro, abandona el árbol).
        esperar(
            { !existeTexto("Objeto propio de prueba con doble XP hasta el fin del día.") },
            "que el detalle del café propio se cierre tras la compra",
        )
        // El inventario vive en su pestaña: rejilla de solo iconos. El
        // nombre NO se ve en la rejilla; la loseta se afirma por su
        // semántica «<nombre>, <rareza>, ×1» y el contador ×1 NO se ve
        // en la rejilla (loseta limpia; la cantidad va en el detalle).
        assertTrue("click en Inventario", clickPorDescripcion("Inventario"))
        esperar(
            { existeDescripcion("PRUEBA café propio, Común, ×1") },
            "que la loseta del café propio aparezca en el inventario (semántica)",
        )
        assertTrue(
            "en la rejilla el nombre NO se muestra visible (solo iconos)",
            !existeTexto("PRUEBA café propio"),
        )
        assertTrue(
            "en la rejilla el contador ×1 NO se muestra visible (loseta limpia)",
            !existeTexto("×1"),
        )
        captura("inventario-1-rejilla")

        // Al tocar la loseta se abre el detalle: ahí SÍ se ve el nombre y
        // se muestra «Tienes 1».
        assertTrue(
            "click en la loseta del café propio",
            clickPorDescripcion("PRUEBA café propio, Común, ×1"),
        )
        esperar(
            { existeTexto("PRUEBA café propio") },
            "que el detalle del inventario muestre el nombre del objeto",
        )
        esperar(
            { existeTexto("Tienes 1") },
            "que el detalle del café propio muestre «Tienes 1»",
        )
        captura("inventario-2-detalle-cafe")

        assertTrue(
            "click en «Activar hoy» del café propio",
            clickPrimerHabilitadoPorTexto("Activar hoy"),
        )
        // Al agotar el stock el detalle se cierra (vuelve la rejilla).
        esperar(
            { !existeTexto("Tienes 1") },
            "que el detalle se cierre al agotar el stock",
        )

        // La tira de efectos sigue viviendo en el Mercado.
        assertTrue("click en Mercado", clickPorDescripcion("Mercado"))
        esperar(
            { existeTexto("Café activo: XP doble hoy") },
            "que la tira de efectos muestre el café activo",
        )

        desplazar(-20000f)
        captura("mercado-2-efecto")

        val fallo = allNodes().flatMap { textosDe(it) }.distinct()
        if (fallo.isEmpty()) fail("La app no muestra ningún texto")
    }

    /**
     * Rejilla del Inventario a 320 dp: siembra una mensual vía repo (+200),
     * un objeto propio de 25 y lo compra dos veces (×2). A ese ancho la
     * loseta de 5 columnas mide (320 − 32 − 4·8) / 5 = 51,2 dp (≥ 48 dp);
     * la captura fija la loseta limpia sin contador visible (solo icono
     * centrado), que el nombre no se ve en la rejilla y que al tocar la
     * loseta el detalle muestra la cantidad («Tienes 2»).
     */
    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h891dp-xhdpi")
    fun inventario320RejillaCincoColumnasSinContadorVisible() {
        pump()
        val repository =
            (composeRule.activity.applicationContext as LifeDigitalApp).container.repository
        val keyPropia = sembrarObjetoPropio(
            titulo = "PRUEBA estrecha",
            descripcion = "Objeto propio para la rejilla estrecha.",
            precio = 25,
            rareza = ShopRarity.COMUN,
            efecto = ShopEffectType.DOUBLE_XP_TODAY,
        )
        runBlocking {
            val resultado = repository.createMission(
                name = "PRUEBA mensual estrecha",
                iconKey = "moon",
                frequency = MissionFrequency.MONTHLY,
                targetQty = 1,
            )
            val id = resultado.missionId
                ?: error("La misión mensual debía crearse de inmediato")
            repository.addProgress(id, 1)
            assertTrue("primera compra del objeto propio", repository.buyItem(keyPropia))
            assertTrue("segunda compra del objeto propio", repository.buyItem(keyPropia))
        }
        pump()

        assertTrue("click en Inventario", clickPorDescripcion("Inventario"))
        esperar({ existeTexto("Inventario") }, "que se abra el Inventario a 320 dp")
        esperar(
            { existeDescripcion("PRUEBA estrecha, Común, ×2") },
            "que la loseta aparezca por su semántica con ×2",
        )
        assertTrue(
            "en la rejilla el contador ×2 NO se muestra visible a 320 dp (loseta limpia)",
            !existeTexto("×2"),
        )
        // Medir la loseta: a 320dp debe seguir ≥48dp (objetivo táctil).
        val loseta = allNodes().first { descDe(it).contains("PRUEBA estrecha, Común, ×2") }
        val densidad = composeRule.activity.resources.displayMetrics.density
        assertTrue(
            "la loseta a 320dp mide ≥48dp " +
                "(anchoPx=${loseta.boundsInWindow.width}, densidad=$densidad)",
            loseta.boundsInWindow.width >= 48f * densidad - 1f,
        )
        assertTrue(
            "a 320 dp el nombre NO se muestra visible en la rejilla",
            !existeTexto("PRUEBA estrecha"),
        )
        captura("inventario-320-rejilla")

        // Al tocar la loseta, la cantidad SÍ se ve dentro del detalle.
        assertTrue(
            "click en la loseta estrecha",
            clickPorDescripcion("PRUEBA estrecha, Común, ×2"),
        )
        esperar(
            { existeTexto("Tienes 2") },
            "que el detalle a 320 dp muestre «Tienes 2»",
        )
        captura("inventario-320-detalle")
    }

    /**
     * Rejilla LLENA a 411 dp con imagen PROPIA del personaje: siembra los
     * 20 objetos (series + propios de las 5 rarezas ×1/×2/×3 + mochila),
     * fija una imagen vertical propia vía repo y captura para comparar
     * campo a campo con la foto de referencia (avatar entero sin marco,
     * título, losetas cuadradas limpias con solo el icono centrado).
     */
    @Test
    fun inventario411RejillaLlenaConImagenPropia() {
        pump()
        sembrarRejillaLlena()
        sembrarImagenPropiaRetrato()

        assertTrue("click en Inventario", clickPorDescripcion("Inventario"))
        esperar({ existeTexto("Inventario") }, "que se abra el Inventario a 411 dp")
        afirmarRejillaLlena()
        esperar(
            { existeDescripcion("Tu personaje") },
            "que el Inventario pinte la imagen propia sembrada",
        )
        asentarDecodificacion()
        captura("inventario-411-rejilla-llena")
    }

    /**
     * Rejilla LLENA a 320 dp: misma siembra; la loseta de la gema (×3)
     * debe seguir midiendo ≥ 48 dp y la captura fija la loseta limpia
     * sin contador visible (la ausencia de «×N» visible se afirma en
     * `afirmarRejillaLlena`).
     */
    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h891dp-xhdpi")
    fun inventario320RejillaLlenaSinContadorVisible() {
        pump()
        sembrarRejillaLlena()

        assertTrue("click en Inventario", clickPorDescripcion("Inventario"))
        esperar({ existeTexto("Inventario") }, "que se abra el Inventario a 320 dp")
        afirmarRejillaLlena()
        val loseta = allNodes().first { descDe(it).contains("PRUEBA gema común, Común, ×3") }
        val densidad = composeRule.activity.resources.displayMetrics.density
        assertTrue(
            "la loseta a 320dp mide ≥48dp " +
                "(anchoPx=${loseta.boundsInWindow.width}, densidad=$densidad)",
            loseta.boundsInWindow.width >= 48f * densidad - 1f,
        )
        asentarDecodificacion()
        captura("inventario-320-rejilla-llena")
    }
}
