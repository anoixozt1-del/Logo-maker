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
import androidx.compose.foundation.Canvas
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
        setContent { MaterialTheme(colorScheme = Scheme) { App() } }
    }
}

@Composable
fun App() {
    var page by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(page == 1) { page = 0 }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (page == 0) Home { page = 1 } else Maker()
    }
}

// ---------- Baş sahypa ----------
@Composable
fun Home(onStart: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF34207A), Color(0xFF0F0B1E)))
        )
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Canvas(Modifier.size(150.dp)) {
                drawRoundRect(
                    Brush.linearGradient(listOf(Violet, Pink)),
                    cornerRadius = CornerRadius(size.width / 3.5f)
                )
                drawCircle(Color.White, size.width * 0.2f, Offset(size.width * 0.42f, size.height * 0.42f))
                val t = Path().apply {
                    moveTo(size.width * 0.62f, size.height * 0.3f)
                    lineTo(size.width * 0.82f, size.height * 0.8f)
                    lineTo(size.width * 0.38f, size.height * 0.8f); close()
                }
                drawPath(t, Color.White.copy(alpha = .55f))
            }
            Spacer(Modifier.height(28.dp))
            Text("Logo Maker", fontSize = 40.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(8.dp))
            Text(
                "Öz logoňy özüň döret. Hemme zat mugt, internetsiz we watermarksyz.",
                textAlign = TextAlign.Center, color = Color.White.copy(alpha = .75f)
            )
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("100% Offline", "Mugt", "PNG 2048px").forEach {
                    AssistChip(onClick = {}, label = { Text(it) })
                }
            }
            Spacer(Modifier.height(48.dp))
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().height(64.dp),
                shape = RoundedCornerShape(32.dp)
            ) { Text("DÖRET", fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp) }
        }
    }
}

// ---------- Model we çyzgy ----------
enum class Kind { TEXT, CIRCLE, SQUARE, ROUND, TRI, ICON }

data class Layer(
    val id: Int, val kind: Kind, val color: Color, val text: String = "",
    val cx: Float = .5f, val cy: Float = .5f, val size: Float = .4f, val rot: Float = 0f,
    val icon: Int = 0, val font: Int = 0,
    val color2: Color? = null, val shadow: Boolean = false, val opacity: Float = 1f
)

fun DrawScope.render(layers: List<Layer>, bg: Color, tm: TextMeasurer) {
    drawRect(bg)
    for (l in layers) {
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
    sb.append("<rect width=\"1024\" height=\"1024\" fill=\"${hex(bg)}\"/>")
    for (l in layers) {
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
fun Maker() {
    val ctx = LocalContext.current
    val tm = rememberTextMeasurer()
    val d = LocalDensity.current
    val layers = remember { mutableStateListOf<Layer>() }
    val hist = remember { mutableStateListOf<List<Layer>>() }
    var bg by remember { mutableStateOf(Color.White) }
    var sel by remember { mutableStateOf<Int?>(null) }
    var next by remember { mutableIntStateOf(1) }
    var ask by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var tgt by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("LOGO") }

    fun snap() { hist.add(layers.toList()) }
    fun add(make: (Int) -> Layer) { snap(); val l = make(next++); layers.add(l); sel = l.id }
    fun upd(f: (Layer) -> Layer) {
        val i = layers.indexOfFirst { it.id == sel }
        if (i >= 0) layers[i] = f(layers[i])
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Logo Maker", fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                if (hist.isNotEmpty()) { val p = hist.removeAt(hist.lastIndex); layers.clear(); layers.addAll(p); sel = null }
            }) { Text("Yza") }
            TextButton(onClick = {
                val ok = exportSvg(ctx, toSvg(layers.toList(), bg))
                Toast.makeText(ctx, if (ok) "SVG saklandy: Download/LogoMaker" else "Ýalňyşlyk", Toast.LENGTH_SHORT).show()
            }) { Text("SVG") }
            Button(onClick = {
                val ok = export(ctx, layers.toList(), bg, tm, d)
                Toast.makeText(ctx, if (ok) "Saklandy: Pictures/LogoMaker" else "Ýalňyşlyk", Toast.LENGTH_SHORT).show()
            }) { Text("Sakla PNG") }
        }

        Canvas(
            Modifier.fillMaxWidth(.85f).align(Alignment.CenterHorizontally).aspectRatio(1f).clip(RoundedCornerShape(20.dp))
                .pointerInput(Unit) {
                    detectTapGestures { p ->
                        sel = layers.lastOrNull {
                            hypot(it.cx * size.width - p.x, it.cy * size.height - p.y) < it.size * size.width * 0.6f
                        }?.id
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, rot ->
                        upd {
                            it.copy(
                                cx = it.cx + pan.x / size.width, cy = it.cy + pan.y / size.height,
                                size = (it.size * zoom).coerceIn(.05f, 1.5f), rot = it.rot + rot
                            )
                        }
                    }
                }
        ) {
            render(layers, bg, tm)
            layers.firstOrNull { it.id == sel }?.let { l ->
                drawCircle(
                    Violet, l.size * size.width * .6f, Offset(l.cx * size.width, l.cy * size.height),
                    style = Stroke(4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f)))
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = tgt == 0, onClick = { tgt = 0 }, label = { Text("Element") })
            FilterChip(selected = tgt == 1, onClick = { tgt = 1 }, label = { Text("Fon") })
            FilterChip(selected = tgt == 2, onClick = { tgt = 2 }, label = { Text("Gradient") })
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(Palette) { c ->
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(c)
                        .border(2.dp, Color.White.copy(alpha = .5f), CircleShape)
                        .clickable {
                            when (tgt) {
                                1 -> bg = c
                                2 -> { snap(); upd { it.copy(color2 = c) } }
                                else -> { snap(); upd { it.copy(color = c) } }
                            }
                        }
                )
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = { ask = true }, modifier = Modifier.weight(1f)) { Text("Tekst") }
            Box(Modifier.weight(1f)) {
                FilledTonalButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) { Text("Şekil") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    listOf(
                        "Tegelek" to Kind.CIRCLE, "Inedördül" to Kind.SQUARE,
                        "Ýumşak inedördül" to Kind.ROUND, "Üçburç" to Kind.TRI
                    ).forEach { (n, k) ->
                        DropdownMenuItem(text = { Text(n) }, onClick = {
                            menu = false; add { id -> Layer(id, k, Violet) }
                        })
                    }
                }
            }
            OutlinedButton(
                onClick = { sel?.let { id -> snap(); layers.removeAll { it.id == id }; sel = null } },
                modifier = Modifier.weight(1f)
            ) { Text("Poz") }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            var im by remember { mutableStateOf(false) }
            var tmn by remember { mutableStateOf(false) }
            Box(Modifier.weight(1f)) {
                FilledTonalButton(onClick = { im = true }, modifier = Modifier.fillMaxWidth()) { Text("Ikon") }
                DropdownMenu(expanded = im, onDismissRequest = { im = false }) {
                    IconNames.forEachIndexed { i, n ->
                        DropdownMenuItem(text = { Text(n) }, onClick = {
                            im = false; add { id -> Layer(id, Kind.ICON, Violet, size = .35f, icon = i) }
                        })
                    }
                }
            }
            Box(Modifier.weight(1f)) {
                FilledTonalButton(onClick = { tmn = true }, modifier = Modifier.fillMaxWidth()) { Text("Şablon") }
                DropdownMenu(expanded = tmn, onDismissRequest = { tmn = false }) {
                    Templates.forEach { t ->
                        DropdownMenuItem(text = { Text(t.name) }, onClick = {
                            tmn = false; snap(); layers.clear()
                            var n = next
                            t.layers.forEach { layers.add(it.copy(id = n++)) }
                            next = n; bg = t.bg; sel = null
                        })
                    }
                }
            }
            OutlinedButton(
                onClick = { snap(); upd { if (it.kind == Kind.TEXT) it.copy(font = (it.font + 1) % Fonts.size) else it } },
                modifier = Modifier.weight(1f)
            ) { Text("Şrift") }
        }

        val cur = layers.firstOrNull { it.id == sel }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { snap(); upd { it.copy(shadow = !it.shadow) } }, modifier = Modifier.weight(1f)
            ) { Text("Kölege") }
            OutlinedButton(
                onClick = {
                    val on = cur?.color2 == null
                    snap(); upd { it.copy(color2 = if (on) Pink else null) }
                    tgt = if (on) 2 else 0
                }, modifier = Modifier.weight(1f)
            ) { Text("Gradient") }
        }
        Text("Aýdyňlyk", fontSize = 12.sp, color = Color.White.copy(alpha = .6f))
        Slider(
            value = cur?.opacity ?: 1f, onValueChange = { v -> upd { it.copy(opacity = v) } },
            valueRange = .1f..1f, enabled = cur != null
        )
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
