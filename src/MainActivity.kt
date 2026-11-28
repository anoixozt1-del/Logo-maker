package tm.logomaker

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot

// ---------- Tema ----------
private val Violet = Color(0xFF8338EC)
private val Pink = Color(0xFFFF4D8D)
private val Scheme = darkColorScheme(
    primary = Color(0xFFB69DFF), secondary = Pink,
    background = Color(0xFF0F0B1E), surface = Color(0xFF1A1530),
    onPrimary = Color(0xFF1A0B4D), onBackground = Color.White, onSurface = Color.White,
    surfaceVariant = Color(0xFF2A2250)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = isSystemInDarkTheme()
            val p = if (dark) DarkP else LightP
            CompositionLocalProvider(LocalPal provides p) {
                MaterialTheme(
                    colorScheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
                        primary = p.pri, onPrimary = p.onPri, background = p.bg, surface = p.surf,
                        onSurface = p.text, onBackground = p.text, secondaryContainer = p.cont, surfaceVariant = p.cont
                    )
                ) { App() }
            }
        }
    }
}

class Proj(val id: String, val layers: List<Layer>, val bg: Color, val time: Long)

object Store {
    private fun dir(c: Context) = File(c.filesDir, "projects").apply { mkdirs() }

    fun save(c: Context, id: String, layers: List<Layer>, bg: Color) {
        val arr = JSONArray()
        layers.forEach { l ->
            arr.put(
                JSONObject().put("id", l.id).put("k", l.kind.name).put("c", l.color.toArgb()).put("t", l.text)
                    .put("x", l.cx.toDouble()).put("y", l.cy.toDouble()).put("s", l.size.toDouble())
                    .put("r", l.rot.toDouble()).put("i", l.icon).put("f", l.font)
                    .put("c2", l.color2?.toArgb() ?: JSONObject.NULL).put("sh", l.shadow).put("o", l.opacity.toDouble()).put("h", l.hidden).put("lk", l.locked)
            )
        }
        File(dir(c), "$id.json").writeText(JSONObject().put("bg", bg.toArgb()).put("layers", arr).toString())
    }

    fun load(c: Context, id: String): Proj? = try {
        val f = File(dir(c), "$id.json")
        val j = JSONObject(f.readText())
        val a = j.getJSONArray("layers")
        Proj(id, List(a.length()) { n ->
            val o = a.getJSONObject(n)
            Layer(
                o.getInt("id"), Kind.valueOf(o.getString("k")), Color(o.getInt("c")), o.getString("t"),
                o.getDouble("x").toFloat(), o.getDouble("y").toFloat(), o.getDouble("s").toFloat(),
                o.getDouble("r").toFloat(), o.getInt("i"), o.getInt("f"),
                if (o.isNull("c2")) null else Color(o.getInt("c2")), o.getBoolean("sh"), o.getDouble("o").toFloat(),
                o.optBoolean("h"), o.optBoolean("lk")
            )
        }, Color(j.getInt("bg")), f.lastModified())
    } catch (e: Exception) { null }

    fun list(c: Context): List<Proj> =
        dir(c).listFiles()?.filter { it.extension == "json" }?.sortedByDescending { it.lastModified() }
            ?.mapNotNull { load(c, it.nameWithoutExtension) } ?: emptyList()

    fun delete(c: Context, id: String) { File(dir(c), "$id.json").delete() }
}

class Pal(val bg: Color, val surf: Color, val cont: Color, val pri: Color, val onPri: Color, val text: Color, val sub: Color)
val LightP = Pal(Color(0xFFF5F1FF), Color.White, Color(0xFFE9E1FF), Color(0xFF6C4CF1), Color.White, Color(0xFF1B1530), Color(0xFF7A7390))
val DarkP = Pal(Color(0xFF14111F), Color(0xFF211C33), Color(0xFF302848), Color(0xFFC9B8FF), Color(0xFF2A1A66), Color(0xFFF1EDFF), Color(0xFFA9A1C4))
val LocalPal = staticCompositionLocalOf { LightP }
private val Grad = Brush.linearGradient(listOf(Violet, Pink))
private val TabNames = listOf("Şablon", "Tekst", "Şekil", "Reňk", "Effekt", "Gatlak")
private val TabIcons = listOf(0, 1, 2, 4, 5, 9)

private fun lname(l: Layer) = when (l.kind) {
    Kind.TEXT -> l.text.take(6)
    Kind.ICON -> IconNames[l.icon % IconNames.size]
    Kind.CIRCLE -> "Tegelek"
    Kind.SQUARE -> "Inedördül"
    Kind.ROUND -> "Ýumşak"
    Kind.TRI -> "Üçburç"
}

private fun Modifier.soft(r: Dp, e: Dp = 12.dp) = this
    .shadow(e, RoundedCornerShape(r), ambientColor = Violet.copy(alpha = .2f), spotColor = Violet.copy(alpha = .3f))
    .clip(RoundedCornerShape(r))

@Composable
fun App() {
    val p = LocalPal.current
    var page by rememberSaveable { mutableIntStateOf(0) }
    var tpl by rememberSaveable { mutableIntStateOf(-1) }
    var pid by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(page != 0) { page = 0 }
    Surface(Modifier.fillMaxSize(), color = p.bg, contentColor = p.text) {
        when (page) {
            0 -> Home({ tpl = it; pid = null; page = 1 }, { page = 2 })
            1 -> Maker(tpl, pid) { page = 0 }
            else -> Library({ pid = it; tpl = -1; page = 1 }, { pid = null; tpl = -1; page = 1 }, { page = 0 })
        }
    }
}

private fun DrawScope.pathIcon(i: Int, c: Color, px: Float, o: Offset = Offset.Zero) {
    val pt = Path().apply { addPath(IconPaths[i]) }
    val m = Matrix()
    m.translate(o.x, o.y)
    m.scale(px / 100f, px / 100f)
    pt.transform(m)
    drawPath(pt, c)
}

@Composable
private fun TabIcon(i: Int, c: Color) = Canvas(Modifier.size(24.dp)) {
    val u = size.width
    when (i) {
        0 -> for (x in 0..1) for (y in 0..1)
            drawRoundRect(c, Offset(u * (.08f + x * .48f), u * (.08f + y * .48f)), Size(u * .36f, u * .36f), CornerRadius(u * .1f))
        1 -> {
            drawRoundRect(c, Offset(u * .1f, u * .1f), Size(u * .8f, u * .2f), CornerRadius(u * .08f))
            drawRoundRect(c, Offset(u * .4f, u * .1f), Size(u * .2f, u * .8f), CornerRadius(u * .08f))
        }
        2 -> {
            drawCircle(c, u * .26f, Offset(u * .35f, u * .38f))
            drawRoundRect(c, Offset(u * .45f, u * .48f), Size(u * .42f, u * .42f), CornerRadius(u * .1f), style = Stroke(u * .1f))
        }
        3 -> pathIcon(0, c, u)
        4 -> { drawCircle(c, u * .4f, style = Stroke(u * .1f)); drawCircle(c, u * .15f) }
        5 -> pathIcon(2, c, u)
        7 -> {
            drawRoundRect(c, Offset(u * .08f, u * .28f), Size(u * .84f, u * .62f), CornerRadius(u * .12f))
            drawRoundRect(c, Offset(u * .08f, u * .12f), Size(u * .4f, u * .24f), CornerRadius(u * .06f))
        }
        9 -> {
            drawRoundRect(c, Offset(u * .22f, u * .08f), Size(u * .56f, u * .36f), CornerRadius(u * .08f))
            drawRoundRect(c, Offset(u * .08f, u * .5f), Size(u * .84f, u * .4f), CornerRadius(u * .08f))
        }
        else -> pathIcon(8, c, u)
    }
}

@Composable
private fun FloatNav(content: @Composable RowScope.() -> Unit) {
    val p = LocalPal.current
    Row(
        Modifier.navigationBarsPadding().padding(horizontal = 10.dp, vertical = 10.dp).fillMaxWidth()
            .soft(32.dp, 16.dp).background(p.surf).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, content = content
    )
}

@Composable
private fun NavPill(icon: Int, label: String, on: Boolean, onClick: () -> Unit) {
    val p = LocalPal.current
    Row(
        Modifier.clip(CircleShape).background(if (on) p.cont else Color.Transparent).clickable(onClick = onClick)
            .padding(horizontal = if (on) 12.dp else 10.dp, vertical = 12.dp).animateContentSize(),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        TabIcon(icon, if (on) p.pri else p.sub)
        if (on) Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.pri, maxLines = 1)
    }
}

@Composable
private fun MiniChip(t: String, onClick: () -> Unit) {
    val p = LocalPal.current
    Box(Modifier.soft(20.dp, 4.dp).background(p.surf).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(t, fontSize = 12.sp, color = p.pri, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TplCard(t: Template, tm: TextMeasurer, size: Dp, onClick: () -> Unit) {
    val p = LocalPal.current
    Column(Modifier.width(size).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(size).soft(22.dp, 8.dp)) { render(t.layers, t.bg, tm) }
        Spacer(Modifier.height(8.dp))
        Text(t.name, fontSize = 12.sp, color = p.sub, maxLines = 1)
    }
}

@Composable
private fun Tile(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val p = LocalPal.current
    Column(
        Modifier.clip(RoundedCornerShape(20.dp)).background(p.cont).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp).width(60.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { content() }
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 10.sp, maxLines = 1, color = p.sub)
    }
}

@Composable
private fun Feature(idx: Int, title: String, desc: String, m: Modifier) {
    val p = LocalPal.current
    Row(m.soft(22.dp, 6.dp).background(p.surf).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(p.cont), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(18.dp)) { pathIcon(idx, p.pri, size.width) }
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.text)
            Text(desc, fontSize = 11.sp, color = p.sub, maxLines = 1)
        }
    }
}

// ---------- Baş sahypa ----------
@Composable
fun Home(onStart: (Int) -> Unit, onLibrary: () -> Unit) {
    val p = LocalPal.current
    val tm = rememberTextMeasurer()
    val dark = p === DarkP
    Box(Modifier.fillMaxSize().background(p.bg)) {
        Canvas(Modifier.fillMaxSize()) {
            val r1 = size.width * .8f; val r2 = size.width * .7f
            drawCircle(Brush.radialGradient(listOf(Violet.copy(alpha = .22f), Color.Transparent), Offset(size.width, 0f), r1), r1, Offset(size.width, 0f))
            drawCircle(Brush.radialGradient(listOf(Pink.copy(alpha = .16f), Color.Transparent), Offset(0f, size.height * .7f), r2), r2, Offset(0f, size.height * .7f))
        }
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(42.dp)) {
                        drawRoundRect(Grad, cornerRadius = CornerRadius(size.width * .32f))
                        drawCircle(Color.White, size.width * .2f, Offset(size.width * .42f, size.width * .42f))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Logo Maker", fontSize = 20.sp, fontWeight = FontWeight.Black, color = p.text)
                        Text("Mugt, internetsiz", fontSize = 11.sp, color = p.sub)
                    }
                    Box(Modifier.clip(CircleShape).background(p.cont).padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text("Offline", fontSize = 12.sp, color = p.pri, fontWeight = FontWeight.SemiBold)
                    }
                }
                Box(
                    Modifier.fillMaxWidth().soft(32.dp, 18.dp).background(
                        Brush.linearGradient(
                            if (dark) listOf(Color(0xFF3A2F66), Color(0xFF4A2A52))
                            else listOf(Color(0xFFEDE4FF), Color(0xFFFFE3EC))
                        )
                    )
                ) {
                    Canvas(Modifier.size(130.dp).align(Alignment.CenterEnd)) {
                        val u = size.width
                        drawCircle(Violet.copy(alpha = .85f), u * .28f, Offset(u * .62f, u * .3f))
                        drawRoundRect(Pink.copy(alpha = .9f), Offset(u * .2f, u * .5f), Size(u * .4f, u * .4f), CornerRadius(u * .12f))
                        drawPath(Path().apply {
                            moveTo(u * .78f, u * .52f); lineTo(u * .98f, u * .9f); lineTo(u * .58f, u * .9f); close()
                        }, Color(0xFFFFC857))
                    }
                    Column(Modifier.fillMaxWidth(.66f).padding(24.dp)) {
                        Text("Öz logoňy\nözüň döret", fontSize = 28.sp, fontWeight = FontWeight.Black, lineHeight = 32.sp, color = p.text)
                        Spacer(Modifier.height(8.dp))
                        Text("Gatlaklar, gradient, kölege we SVG. Mugt, internetsiz.", fontSize = 13.sp, color = p.sub)
                        Spacer(Modifier.height(18.dp))
                        Box(
                            Modifier.clip(CircleShape).background(p.pri).clickable { onStart(-1) }
                                .padding(horizontal = 28.dp, vertical = 14.dp)
                        ) { Text("DÖRET", color = p.onPri, fontWeight = FontWeight.Black, letterSpacing = 3.sp) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Şablonlar", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = p.text, modifier = Modifier.weight(1f))
                    Text("Hemmesi redaktirlenýär", fontSize = 12.sp, color = p.sub)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(Templates.size) { i -> TplCard(Templates[i], tm, 112.dp) { onStart(i) } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Feature(3, "Gatlaklar", "Her element aýratyn", Modifier.weight(1f))
                    Feature(9, "Gradient", "Iki reňkli", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Feature(2, "PNG + SVG", "Aýdyň fonly", Modifier.weight(1f))
                    Feature(4, "Offline", "Internet ýok", Modifier.weight(1f))
                }
            }
            FloatNav {
                NavPill(6, "Baş", true) {}
                Box(
                    Modifier.clip(CircleShape).background(Grad).clickable { onStart(-1) }
                        .padding(horizontal = 32.dp, vertical = 14.dp)
                ) { Text("DÖRET", color = Color.White, fontWeight = FontWeight.Black, letterSpacing = 2.sp) }
                NavPill(7, "Taslama", false, onLibrary)
            }
        }
    }
}

// ---------- Model we çyzgy ----------
enum class Kind { TEXT, CIRCLE, SQUARE, ROUND, TRI, ICON }

data class Layer(
    val id: Int, val kind: Kind, val color: Color, val text: String = "",
    val cx: Float = .5f, val cy: Float = .5f, val size: Float = .4f, val rot: Float = 0f,
    val icon: Int = 0, val font: Int = 0,
    val color2: Color? = null, val shadow: Boolean = false, val opacity: Float = 1f,
    val hidden: Boolean = false, val locked: Boolean = false
)

fun DrawScope.render(layers: List<Layer>, bg: Color, tm: TextMeasurer) {
    drawRect(bg)
    for (l in layers) {
        if (l.hidden) continue
        val c = Offset(l.cx * size.width, l.cy * size.height)
        val s = l.size * size.width
        val h = Offset(s / 2, s / 2)
        fun fill(o: Offset, shadow: Boolean) {
            val c2 = l.color2
            val b: Brush = if (shadow) SolidColor(Color.Black)
            else if (c2 != null) Brush.linearGradient(listOf(l.color, c2), c - h + o, c + h + o)
            else SolidColor(l.color)
            val a = if (shadow) .35f * l.opacity else l.opacity
            val ct = c + o
            when (l.kind) {
                Kind.CIRCLE -> drawCircle(b, s / 2, ct, alpha = a)
                Kind.SQUARE -> drawRect(b, ct - h, Size(s, s), alpha = a)
                Kind.ROUND -> drawRoundRect(b, ct - h, Size(s, s), CornerRadius(s / 4), alpha = a)
                Kind.TRI -> drawPath(Path().apply {
                    moveTo(ct.x, ct.y - h.y); lineTo(ct.x + h.x, ct.y + h.y)
                    lineTo(ct.x - h.x, ct.y + h.y); close()
                }, b, alpha = a)
                Kind.ICON -> {
                    val p = Path().apply { addPath(IconPaths[l.icon % IconPaths.size]) }
                    val m = Matrix()
                    m.translate(ct.x - h.x, ct.y - h.y)
                    m.scale(s / 100f, s / 100f)
                    p.transform(m)
                    drawPath(p, b, alpha = a)
                }
                Kind.TEXT -> {
                    val r = tm.measure(
                        AnnotatedString(l.text),
                        TextStyle(
                            brush = b, alpha = a, fontSize = (s * 0.35f).toSp(),
                            fontWeight = FontWeight.Black, fontFamily = Fonts[l.font % Fonts.size]
                        ),
                        softWrap = false, maxLines = 1
                    )
                    drawText(r, topLeft = ct - Offset(r.size.width / 2f, r.size.height / 2f))
                }
            }
        }
        rotate(l.rot, c) {
            if (l.shadow) fill(Offset(s * .04f, s * .04f), true)
            fill(Offset.Zero, false)
        }
    }
}

private fun hex(c: Color) = "#%06X".format(c.toArgb() and 0xFFFFFF)
private val SvgFonts = listOf("sans-serif", "sans-serif", "serif", "monospace", "cursive")
private fun esc(t: String) = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

fun toSvg(layers: List<Layer>, bg: Color): String {
    val w = 1024f
    val sb = StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"1024\" height=\"1024\" viewBox=\"0 0 1024 1024\">")
    if (bg.alpha > 0f) sb.append("<rect width=\"1024\" height=\"1024\" fill=\"${hex(bg)}\"/>")
    for (l in layers) {
        if (l.hidden) continue
        val cx = l.cx * w; val cy = l.cy * w; val s = l.size * w
        val x0 = cx - s / 2; val y0 = cy - s / 2
        val c2 = l.color2
        val fill = if (c2 != null) {
            sb.append("<defs><linearGradient id=\"g${l.id}\" gradientUnits=\"userSpaceOnUse\" x1=\"$x0\" y1=\"$y0\" x2=\"${x0 + s}\" y2=\"${y0 + s}\">")
            sb.append("<stop offset=\"0\" stop-color=\"${hex(l.color)}\"/><stop offset=\"1\" stop-color=\"${hex(c2)}\"/></linearGradient></defs>")
            "url(#g${l.id})"
        } else hex(l.color)
        fun shape(f: String, o: Float, op: Float): String {
            val a = "fill=\"$f\" fill-opacity=\"$op\""
            val x = x0 + o; val y = y0 + o
            return when (l.kind) {
                Kind.CIRCLE -> "<circle cx=\"${cx + o}\" cy=\"${cy + o}\" r=\"${s / 2}\" $a/>"
                Kind.SQUARE -> "<rect x=\"$x\" y=\"$y\" width=\"$s\" height=\"$s\" $a/>"
                Kind.ROUND -> "<rect x=\"$x\" y=\"$y\" width=\"$s\" height=\"$s\" rx=\"${s / 4}\" $a/>"
                Kind.TRI -> "<path d=\"M${cx + o} $y L${x + s} ${y + s} L$x ${y + s} Z\" $a/>"
                Kind.ICON -> "<path d=\"${IconData[l.icon % IconData.size]}\" transform=\"translate($x $y) scale(${s / 100f})\" $a/>"
                Kind.TEXT -> "<text x=\"${cx + o}\" y=\"${cy + o}\" text-anchor=\"middle\" dominant-baseline=\"central\" font-size=\"${s * .35f}\" font-weight=\"900\" font-family=\"${SvgFonts[l.font % 5]}\" $a>${esc(l.text)}</text>"
            }
        }
        sb.append("<g transform=\"rotate(${l.rot} $cx $cy)\">")
        if (l.shadow) sb.append(shape("#000000", s * .04f, .35f * l.opacity))
        sb.append(shape(fill, 0f, l.opacity)).append("</g>")
    }
    return sb.append("</svg>").toString()
}

fun exportSvg(ctx: Context, svg: String): Boolean {
    val v = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, "logo_${System.currentTimeMillis()}.svg")
        put(MediaStore.Downloads.MIME_TYPE, "image/svg+xml")
        put(MediaStore.Downloads.RELATIVE_PATH, "Download/LogoMaker")
    }
    val u = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: return false
    ctx.contentResolver.openOutputStream(u)?.use { it.write(svg.toByteArray()) }
    return true
}

fun export(ctx: Context, layers: List<Layer>, bg: Color, tm: TextMeasurer, d: Density): Boolean {
    val px = 2048
    val bmp = ImageBitmap(px, px)
    CanvasDrawScope().draw(d, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(bmp), Size(px.toFloat(), px.toFloat())) {
        render(layers, bg, tm)
    }
    val v = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "logo_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LogoMaker")
    }
    val u = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return false
    ctx.contentResolver.openOutputStream(u)?.use { bmp.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    return true
}

private val Palette = listOf(
    0xFF111111, 0xFFFFFFFF, 0xFFFF4D6D, 0xFFFF9F1C, 0xFFFFD60A,
    0xFF2EC4B6, 0xFF3A86FF, 0xFF8338EC, 0xFFFB5607, 0xFF06D6A0
).map { Color(it) }

val Fonts = listOf(FontFamily.Default, FontFamily.SansSerif, FontFamily.Serif, FontFamily.Monospace, FontFamily.Cursive)

val IconNames = listOf("Ýyldyz", "Ýürek", "Ýyldyrym", "Göwher", "Galkan", "Aý", "Täç", "Ýaprak", "Öý", "Ot")
private val IconData = listOf(
    "M50 5 L61 38 L96 38 L68 59 L79 93 L50 72 L21 93 L32 59 L4 38 L39 38 Z",
    "M50 90 C10 60 5 35 25 20 C38 10 50 22 50 30 C50 22 62 10 75 20 C95 35 90 60 50 90 Z",
    "M58 4 L20 55 L45 55 L38 96 L80 40 L54 40 Z",
    "M50 5 L92 38 L50 95 L8 38 Z",
    "M50 5 L88 18 L88 50 C88 72 70 88 50 96 C30 88 12 72 12 50 L12 18 Z",
    "M65 8 C30 12 15 40 25 68 C35 92 65 98 90 80 C60 80 45 55 55 30 C58 22 62 14 65 8 Z",
    "M8 75 L12 28 L35 52 L50 20 L65 52 L88 28 L92 75 Z",
    "M15 85 C10 40 40 10 90 10 C90 60 60 90 15 85 Z",
    "M50 8 L94 48 L82 48 L82 90 L58 90 L58 62 L42 62 L42 90 L18 90 L18 48 L6 48 Z",
    "M50 4 C58 28 80 38 80 62 C80 82 66 96 50 96 C34 96 20 82 20 62 C20 48 30 40 36 30 C38 42 44 44 46 40 C50 30 46 18 50 4 Z"
)
val IconPaths: List<Path> by lazy { IconData.map { PathParser().parsePathString(it).toPath() } }

class Template(val name: String, val bg: Color, val layers: List<Layer>)

private fun L(k: Kind, c: Long, x: Float, y: Float, sz: Float, t: String = "", i: Int = 0) =
    Layer(0, k, Color(c), t, x, y, sz, 0f, i)

val Templates = listOf(
    Template("Kafe", Color(0xFFFFF3E0), listOf(
        L(Kind.CIRCLE, 0xFF6D4C41, .5f, .42f, .62f), L(Kind.ICON, 0xFFFFFFFF, .5f, .4f, .3f, i = 7),
        L(Kind.TEXT, 0xFF3E2723, .5f, .85f, .5f, "KAFE"))),
    Template("Sport", Color(0xFF111111), listOf(
        L(Kind.ICON, 0xFFFFD60A, .5f, .38f, .5f, i = 2), L(Kind.TEXT, 0xFFFFFFFF, .5f, .78f, .6f, "SPORT"))),
    Template("Tehnologiýa", Color.White, listOf(
        L(Kind.ROUND, 0xFF3A86FF, .5f, .4f, .55f), L(Kind.ICON, 0xFFFFFFFF, .5f, .4f, .3f, i = 3),
        L(Kind.TEXT, 0xFF111111, .5f, .82f, .5f, "TECH"))),
    Template("Gaming", Color(0xFF1A0B4D), listOf(
        L(Kind.ICON, 0xFF8338EC, .5f, .42f, .6f, i = 4), L(Kind.ICON, 0xFFFFD60A, .5f, .42f, .26f, i = 0),
        L(Kind.TEXT, 0xFFFF4D6D, .5f, .84f, .5f, "GAME"))),
    Template("Emläk", Color(0xFFE8FBF8), listOf(
        L(Kind.ICON, 0xFF2EC4B6, .5f, .4f, .5f, i = 8), L(Kind.TEXT, 0xFF111111, .5f, .8f, .5f, "EMLÄK")))
)

// ---------- Logo Maker sahypasy ----------
@Composable
fun Maker(initTpl: Int, projId: String?, onBack: () -> Unit) {
    val pl = LocalPal.current
    val ctx = LocalContext.current
    val tm = rememberTextMeasurer()
    val d = LocalDensity.current
    val pid = remember { projId ?: System.currentTimeMillis().toString() }
    val loaded = remember { projId?.let { Store.load(ctx, it) } }
    val layers = remember {
        mutableStateListOf<Layer>().apply {
            if (loaded != null) addAll(loaded.layers) else if (initTpl >= 0) addAll(Templates[initTpl].layers.mapIndexed { i, l -> l.copy(id = i + 1) })
        }
    }
    val hist = remember { mutableStateListOf<List<Layer>>() }
    var bg by remember { mutableStateOf(loaded?.bg ?: if (initTpl >= 0) Templates[initTpl].bg else Color.White) }
    var sel by remember { mutableStateOf<Int?>(null) }
    var next by remember { mutableIntStateOf((layers.maxOfOrNull { it.id } ?: 0) + 1) }
    var tab by remember { mutableIntStateOf(if (initTpl >= 0 || loaded != null) 1 else 0) }
    var ask by remember { mutableStateOf(false) }
    var exp by remember { mutableStateOf(false) }
    var tgt by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("LOGO") }

    fun snap() { hist.add(layers.toList()) }
    fun add(make: (Int) -> Layer) { snap(); val l = make(next++); layers.add(l); sel = l.id }
    fun upd(f: (Layer) -> Layer) {
        val i = layers.indexOfFirst { it.id == sel }
        if (i >= 0) layers[i] = f(layers[i])
    }
    fun move(dir: Int) {
        val i = layers.indexOfFirst { it.id == sel }
        val j = i + dir
        if (i >= 0 && j in layers.indices) { snap(); val l = layers.removeAt(i); layers.add(j, l) }
    }
    val cur = layers.firstOrNull { it.id == sel }

    LaunchedEffect(Unit) {
        snapshotFlow { layers.toList() to bg }.drop(1).collectLatest { (l, b) ->
            delay(500)
            if (l.isNotEmpty()) Store.save(ctx, pid, l, b)
        }
    }
    DisposableEffect(Unit) { onDispose { if (layers.isNotEmpty()) Store.save(ctx, pid, layers.toList(), bg) } }

    Column(Modifier.fillMaxSize().background(pl.bg)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(42.dp).soft(21.dp, 4.dp).background(pl.surf).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(16.dp)) {
                    val u = size.width
                    drawLine(pl.text, Offset(u * .7f, u * .08f), Offset(u * .25f, u * .5f), strokeWidth = 5f, cap = StrokeCap.Round)
                    drawLine(pl.text, Offset(u * .25f, u * .5f), Offset(u * .7f, u * .92f), strokeWidth = 5f, cap = StrokeCap.Round)
                }
            }
            Text("Logo Maker", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = pl.text, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            MiniChip("Yza") {
                if (hist.isNotEmpty()) { val q = hist.removeAt(hist.lastIndex); layers.clear(); layers.addAll(q); sel = null }
            }
            Box {
                Box(Modifier.clip(CircleShape).background(Grad).clickable { exp = true }.padding(horizontal = 18.dp, vertical = 10.dp)) {
                    Text("Eksport", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                }
                DropdownMenu(expanded = exp, onDismissRequest = { exp = false }) {
                    DropdownMenuItem(text = { Text("PNG (2048px)") }, onClick = {
                        exp = false
                        val ok = export(ctx, layers.toList(), bg, tm, d)
                        Toast.makeText(ctx, if (ok) "Saklandy: Pictures/LogoMaker" else "Ýalňyşlyk", Toast.LENGTH_SHORT).show()
                    })
                    DropdownMenuItem(text = { Text("SVG (wektor)") }, onClick = {
                        exp = false
                        val ok = exportSvg(ctx, toSvg(layers.toList(), bg))
                        Toast.makeText(ctx, if (ok) "Saklandy: Download/LogoMaker" else "Ýalňyşlyk", Toast.LENGTH_SHORT).show()
                    })
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.padding(18.dp).aspectRatio(1f).soft(24.dp, 20.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { pt ->
                            sel = layers.lastOrNull {
                                !it.hidden && hypot(it.cx * size.width - pt.x, it.cy * size.height - pt.y) < it.size * size.width * 0.6f
                            }?.id
                        }
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, rot ->
                            if (layers.firstOrNull { it.id == sel }?.locked != true) upd {
                                it.copy(
                                    cx = it.cx + pan.x / size.width, cy = it.cy + pan.y / size.height,
                                    size = (it.size * zoom).coerceIn(.05f, 1.5f), rot = it.rot + rot
                                )
                            }
                        }
                    }
            ) {
                if (bg.alpha == 0f) {
                    drawRect(Color.White)
                    val t = size.width / 16
                    for (x in 0 until 16) for (y in 0 until 16)
                        if ((x + y) % 2 == 0) drawRect(Color(0xFFDDD6EE), Offset(x * t, y * t), Size(t, t))
                }
                render(layers, bg, tm)
                layers.firstOrNull { it.id == sel }?.let { l ->
                    drawCircle(
                        Violet, l.size * size.width * .6f, Offset(l.cx * size.width, l.cy * size.height),
                        style = Stroke(4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f)))
                    )
                }
            }
        }

        if (cur != null) Row(
            Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            MiniChip("Poz") { snap(); layers.removeAll { it.id == cur.id }; sel = null }
            MiniChip("Köpelt") {
                add { id -> cur.copy(id = id, cx = (cur.cx + .05f).coerceAtMost(1f), cy = (cur.cy + .05f).coerceAtMost(1f)) }
            }
            if (cur.kind == Kind.TEXT) MiniChip("Şrift") { snap(); upd { it.copy(font = (it.font + 1) % Fonts.size) } }
        }

        Column(
            Modifier.padding(horizontal = 12.dp).fillMaxWidth().soft(28.dp, 14.dp).background(pl.surf).padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(TabNames[tab], fontWeight = FontWeight.Bold, fontSize = 14.sp, color = pl.text, modifier = Modifier.padding(horizontal = 18.dp))
            Box(Modifier.heightIn(min = 104.dp).fillMaxWidth()) {
                val pad = PaddingValues(horizontal = 16.dp)
                val gap = Arrangement.spacedBy(12.dp)
                when (tab) {
                    0 -> LazyRow(contentPadding = pad, horizontalArrangement = gap) {
                        items(Templates.size) { i ->
                            TplCard(Templates[i], tm, 92.dp) {
                                snap(); layers.clear()
                                var n = next
                                Templates[i].layers.forEach { layers.add(it.copy(id = n++)) }
                                next = n; bg = Templates[i].bg; sel = null
                            }
                        }
                    }
                    1 -> Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            Modifier.fillMaxWidth().height(46.dp).clip(CircleShape).background(Grad).clickable { ask = true },
                            contentAlignment = Alignment.Center
                        ) { Text("Tekst goş", fontWeight = FontWeight.Bold, color = Color.White) }
                        LazyRow(horizontalArrangement = gap) {
                            items(Fonts.size) { i ->
                                Tile(listOf("Esasy", "Sans", "Serif", "Mono", "El ýazgy")[i], {
                                    snap(); upd { if (it.kind == Kind.TEXT) it.copy(font = i) else it }
                                }) { Text("Aa", fontFamily = Fonts[i], fontSize = 22.sp, fontWeight = FontWeight.Black, color = pl.pri) }
                            }
                        }
                    }
                    2 -> LazyRow(contentPadding = pad, horizontalArrangement = gap) {
                        val names = listOf("Tegelek", "Inedördül", "Ýumşak", "Üçburç")
                        val kinds = listOf(Kind.CIRCLE, Kind.SQUARE, Kind.ROUND, Kind.TRI)
                        items(4) { i ->
                            Tile(names[i], { add { id -> Layer(id, kinds[i], Violet) } }) {
                                Canvas(Modifier.size(30.dp)) {
                                    val u = size.width
                                    when (kinds[i]) {
                                        Kind.CIRCLE -> drawCircle(pl.pri, u / 2)
                                        Kind.SQUARE -> drawRect(pl.pri, Offset(u * .1f, u * .1f), Size(u * .8f, u * .8f))
                                        Kind.ROUND -> drawRoundRect(pl.pri, Offset(u * .1f, u * .1f), Size(u * .8f, u * .8f), CornerRadius(u * .25f))
                                        else -> drawPath(Path().apply { moveTo(u / 2, 0f); lineTo(u, u); lineTo(0f, u); close() }, pl.pri)
                                    }
                                }
                            }
                        }
                        items(IconNames.size) { i ->
                            Tile(IconNames[i], { add { id -> Layer(id, Kind.ICON, Violet, size = .35f, icon = i) } }) {
                                Canvas(Modifier.size(30.dp)) { pathIcon(i, pl.pri, size.width) }
                            }
                        }
                    }
                    3 -> Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = tgt == 0, onClick = { tgt = 0 }, label = { Text("Element") })
                            FilterChip(selected = tgt == 1, onClick = { tgt = 1 }, label = { Text("Fon") })
                            FilterChip(selected = tgt == 2, onClick = { tgt = 2 }, label = { Text("Gradient") })
                            FilterChip(
                                selected = bg.alpha == 0f,
                                onClick = { bg = if (bg.alpha == 0f) Color.White else Color.Transparent },
                                label = { Text("Fon ýok") }
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                            items(Palette) { col ->
                                Box(
                                    Modifier.size(38.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(col)
                                        .border(2.dp, pl.surf, CircleShape)
                                        .clickable {
                                            when (tgt) {
                                                1 -> bg = col
                                                2 -> { snap(); upd { it.copy(color2 = col) } }
                                                else -> { snap(); upd { it.copy(color = col) } }
                                            }
                                        }
                                )
                            }
                        }
                    }
                    5 -> Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (layers.isEmpty()) Text("Entek element ýok. Şekil, tekst ýa-da ikon goş.", fontSize = 12.sp, color = pl.sub)
                        else LazyRow(horizontalArrangement = gap) {
                            items(layers.size) { n ->
                                val l = layers[layers.size - 1 - n]
                                Box(
                                    Modifier.border(2.dp, if (l.id == sel) pl.pri else Color.Transparent, RoundedCornerShape(20.dp))
                                        .alpha(if (l.hidden) .4f else 1f)
                                ) {
                                    Tile(lname(l), { sel = l.id }) {
                                        Canvas(Modifier.size(36.dp)) {
                                            render(listOf(l.copy(cx = .5f, cy = .5f, rot = 0f, size = .7f, hidden = false)), Color.Transparent, tm)
                                        }
                                    }
                                }
                            }
                        }
                        if (cur != null) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniChip("Ýokary") { move(1) }
                            MiniChip("Aşak") { move(-1) }
                            MiniChip(if (cur.locked) "Gulpy aç" else "Gulpla") { snap(); upd { it.copy(locked = !it.locked) } }
                            MiniChip(if (cur.hidden) "Görkez" else "Gizle") { snap(); upd { it.copy(hidden = !it.hidden) } }
                        }
                    }
                    else -> Column(Modifier.padding(horizontal = 16.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = cur?.shadow == true,
                                onClick = { snap(); upd { it.copy(shadow = !it.shadow) } }, label = { Text("Kölege") }
                            )
                            FilterChip(
                                selected = cur?.color2 != null,
                                onClick = {
                                    val on = cur?.color2 == null
                                    snap(); upd { it.copy(color2 = if (on) Pink else null) }
                                    if (on) { tgt = 2; tab = 3 }
                                }, label = { Text("Gradient") }
                            )
                        }
                        Text("Aýdyňlyk", fontSize = 12.sp, color = pl.sub)
                        Slider(
                            value = cur?.opacity ?: 1f, onValueChange = { v -> upd { it.copy(opacity = v) } },
                            valueRange = .1f..1f, enabled = cur != null
                        )
                    }
                }
            }
        }
        FloatNav { TabNames.forEachIndexed { i, n -> NavPill(TabIcons[i], n, tab == i) { tab = i } } }
    }

    if (ask) AlertDialog(
        onDismissRequest = { ask = false },
        title = { Text("Tekst goş") },
        text = { OutlinedTextField(input, { input = it }, singleLine = true) },
        confirmButton = {
            TextButton(onClick = {
                ask = false
                if (input.isNotBlank()) add { id -> Layer(id, Kind.TEXT, Color(0xFF111111), input, size = .5f) }
            }) { Text("Goş") }
        },
        dismissButton = { TextButton(onClick = { ask = false }) { Text("Ýatyr") } }
    )
}

// ---------- Taslamalar kitaphanasy ----------
@Composable
fun Library(onOpen: (String) -> Unit, onNew: () -> Unit, onBack: () -> Unit) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val tm = rememberTextMeasurer()
    var projs by remember { mutableStateOf(Store.list(ctx)) }
    var del by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.size(42.dp).soft(21.dp, 4.dp).background(p.surf).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(16.dp)) {
                    val u = size.width
                    drawLine(p.text, Offset(u * .7f, u * .08f), Offset(u * .25f, u * .5f), strokeWidth = 5f, cap = StrokeCap.Round)
                    drawLine(p.text, Offset(u * .25f, u * .5f), Offset(u * .7f, u * .92f), strokeWidth = 5f, cap = StrokeCap.Round)
                }
            }
            Column(Modifier.weight(1f)) {
                Text("Taslamalarym", fontSize = 20.sp, fontWeight = FontWeight.Black, color = p.text)
                Text("${projs.size} sany logo, telefonda saklanýar", fontSize = 11.sp, color = p.sub)
            }
            Box(Modifier.clip(CircleShape).background(Grad).clickable(onClick = onNew).padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text("Täze", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
            }
        }
        if (projs.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Canvas(Modifier.size(96.dp)) {
                        val u = size.width
                        drawCircle(Violet.copy(alpha = .85f), u * .28f, Offset(u * .62f, u * .3f))
                        drawRoundRect(Pink.copy(alpha = .9f), Offset(u * .12f, u * .5f), Size(u * .42f, u * .42f), CornerRadius(u * .12f))
                    }
                    Text("Entek taslama ýok", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = p.text)
                    Text("Logo döretseň, ol şu ýerde awtomatiki saklanýar.", fontSize = 13.sp, color = p.sub, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.clip(CircleShape).background(p.pri).clickable(onClick = onNew).padding(horizontal = 32.dp, vertical = 14.dp)) {
                        Text("DÖRET", color = p.onPri, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                    }
                }
            }
        } else LazyVerticalGrid(
            GridCells.Fixed(2), Modifier.weight(1f), contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            gridItems(projs, key = { it.id }) { pr ->
                Column {
                    Canvas(Modifier.fillMaxWidth().aspectRatio(1f).soft(22.dp, 8.dp).clickable { onOpen(pr.id) }) {
                        if (pr.bg.alpha == 0f) drawRect(Color(0xFFEDE8FA))
                        render(pr.layers, pr.bg, tm)
                    }
                    Row(Modifier.padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            java.text.SimpleDateFormat("dd.MM HH:mm", java.util.Locale.getDefault()).format(java.util.Date(pr.time)),
                            fontSize = 12.sp, color = p.sub, modifier = Modifier.weight(1f)
                        )
                        MiniChip("Poz") { del = pr.id }
                    }
                }
            }
        }
    }
    del?.let { id ->
        AlertDialog(
            onDismissRequest = { del = null },
            title = { Text("Taslamany poz?") },
            text = { Text("Bu logo hemişelik pozular.") },
            confirmButton = { TextButton(onClick = { Store.delete(ctx, id); projs = Store.list(ctx); del = null }) { Text("Poz") } },
            dismissButton = { TextButton(onClick = { del = null }) { Text("Ýatyr") } }
        )
    }
}
