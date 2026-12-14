package eu.rj.birthdays.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import eu.rj.birthdays.data.Entry
import eu.rj.birthdays.data.Kind
import eu.rj.birthdays.data.Repository
import eu.rj.birthdays.data.formatDecimal
import eu.rj.birthdays.ui.theme.AvatarGradients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

// ------------------------------------------------------------------ Shared-Element-Übergänge

val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

@Composable
fun Modifier.sharedBounds(key: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val nav = LocalNavScope.current ?: return this
    return with(shared) {
        this@sharedBounds.sharedElement(rememberSharedContentState(key), nav)
    }
}

// ------------------------------------------------------------------ Formen

fun kindPolygon(kind: Kind): RoundedPolygon = when (kind) {
    Kind.HUMAN -> MaterialShapes.Cookie9Sided
    Kind.CAT -> MaterialShapes.Flower
    Kind.DOG -> MaterialShapes.Clover4Leaf
    Kind.PET -> MaterialShapes.Sunny
}

/** Shape, die zwischen zwei Material-Formen morpht (Expressive-Stil). */
class MorphShape(private val morph: Morph, private val progress: Float, private val rotation: Float = 0f) : Shape {
    private val matrix = Matrix()
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = morph.toPath(progress, Path())
        matrix.reset()
        matrix.translate(size.width / 2, size.height / 2)
        matrix.rotateZ(rotation)
        matrix.translate(-size.width / 2, -size.height / 2)
        matrix.scale(size.width, size.height)
        path.transform(matrix)
        return Outline.Generic(path)
    }
}

/** Unendlich morphende und rotierende Form – für Hero-Elemente. */
@Composable
fun rememberBreathingShape(from: RoundedPolygon, to: RoundedPolygon, periodMs: Int = 2600): Shape {
    val morph = remember(from, to) { Morph(from, to) }
    val t = rememberInfiniteTransition(label = "breath")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs), RepeatMode.Reverse), label = "p")
    val r by t.animateFloat(0f, 360f, infiniteRepeatable(tween(periodMs * 8, easing = LinearEasing)), label = "r")
    return MorphShape(morph, p, r)
}

// ------------------------------------------------------------------ Fotos

private val bitmapCache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.byteCount
}

@Composable
fun rememberPhoto(fileName: String?): Bitmap? {
    val context = LocalContext.current
    val state by produceState(initialValue = fileName?.let { bitmapCache.get(it) }, fileName) {
        if (fileName == null) { value = null; return@produceState }
        bitmapCache.get(fileName)?.let { value = it; return@produceState }
        value = withContext(Dispatchers.IO) {
            Repository.get(context).photo(fileName)?.let { f -> BitmapFactory.decodeFile(f.absolutePath) }
        }?.also { bitmapCache.put(fileName, it) }
    }
    return state
}

@Composable
fun Avatar(
    entry: Entry,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = kindPolygon(entry.kind).toShape(),
    photoOverride: String? = entry.photoFile,
) {
    val bitmap = rememberPhoto(photoOverride)
    val gradient = AvatarGradients[abs(entry.accent + entry.name.hashCode()) % AvatarGradients.size]
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(gradient.first, gradient.second))),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(entry.displayEmoji, fontSize = (size.value * 0.42f).sp)
        }
    }
}

// ------------------------------------------------------------------ Interaktion

/** Leichtes „Eindrücken“ beim Antippen – wie bei Expressive-Komponenten. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
fun PressableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape: Shape = MaterialTheme.shapes.large,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.pressScale(interaction),
        shape = shape,
        color = color,
        interactionSource = interaction,
    ) { Column(content = content) }
}

@Composable
fun SectionCard(
    title: String,
    emoji: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(MaterialShapes.Cookie6Sided.toShape()).background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Text(emoji, fontSize = 20.sp) }
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                action?.invoke()
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
fun EmojiBadge(emoji: String, container: Color, size: Dp = 44.dp, polygon: RoundedPolygon = MaterialShapes.Cookie4Sided) {
    Box(Modifier.size(size).clip(polygon.toShape()).background(container), contentAlignment = Alignment.Center) {
        Text(emoji, fontSize = (size.value * 0.46f).sp)
    }
}

// ------------------------------------------------------------------ Konfetti

private data class Particle(
    var x: Float, var y: Float, var vx: Float, var vy: Float,
    var rot: Float, val vr: Float, val color: Color, val w: Float, val h: Float, val circle: Boolean, var life: Float,
)

private val ConfettiColors = listOf(
    Color(0xFFFF5C9E), Color(0xFFFFC94D), Color(0xFF7CC3FF), Color(0xFF9D7BFF),
    Color(0xFF6FD39A), Color(0xFFFF8A65), Color(0xFFFFFFFF), Color(0xFFE040FB),
)

/** Physikbasiertes Konfetti. Jede Änderung von [trigger] (> 0) löst eine neue Salve aus. */
@Composable
fun ConfettiOverlay(trigger: Int, modifier: Modifier = Modifier) {
    val particles = remember { mutableStateListOf<Particle>() }
    var frame by remember { mutableLongStateOf(0L) }
    val density = LocalDensity.current.density
    var canvasSize by remember { mutableStateOf(Size.Zero) }

    LaunchedEffect(trigger) {
        if (trigger <= 0) return@LaunchedEffect
        // Warten, bis die Größe bekannt ist
        var waited = 0
        while (canvasSize == Size.Zero && waited++ < 120) withFrameNanos { }
        if (canvasSize == Size.Zero) return@LaunchedEffect
        val w = canvasSize.width
        repeat(160) {
            val fromLeft = it % 2 == 0
            val angle = Math.toRadians(if (fromLeft) Random.nextDouble(-80.0, -45.0) else Random.nextDouble(-135.0, -100.0))
            val speed = Random.nextDouble(14.0, 26.0).toFloat() * density
            particles += Particle(
                x = if (fromLeft) w * 0.05f else w * 0.95f,
                y = canvasSize.height * 0.75f,
                vx = (cos(angle) * speed).toFloat(),
                vy = (sin(angle) * speed).toFloat(),
                rot = Random.nextFloat() * 360f,
                vr = Random.nextFloat() * 14f - 7f,
                color = ConfettiColors.random(),
                w = (Random.nextFloat() * 6f + 6f) * density,
                h = (Random.nextFloat() * 4f + 4f) * density,
                circle = Random.nextFloat() < 0.25f,
                life = 1f,
            )
        }
        var last = 0L
        while (particles.isNotEmpty()) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 1f else ((now - last) / 16_666_667f).coerceIn(0.2f, 3f)
                last = now
                val iter = particles.listIterator()
                while (iter.hasNext()) {
                    val p = iter.next()
                    p.vy += 0.45f * density * dt
                    p.vx *= 0.985f
                    p.vy *= 0.985f
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.rot += p.vr * dt
                    if (p.vy > 0) p.life -= 0.006f * dt
                    if (p.y > canvasSize.height + 40 || p.life <= 0f) iter.remove()
                }
                frame = now
            }
        }
    }

    Canvas(modifier.fillMaxSize().onSizeChanged { canvasSize = Size(it.width.toFloat(), it.height.toFloat()) }) {
        if (particles.isEmpty()) return@Canvas
        frame // liest den State, damit jedes Frame neu gezeichnet wird
        particles.forEach { p ->
            rotate(p.rot, Offset(p.x, p.y)) {
                if (p.circle) drawCircle(p.color.copy(alpha = p.life.coerceIn(0f, 1f)), p.w / 2.5f, Offset(p.x, p.y))
                else drawRect(p.color.copy(alpha = p.life.coerceIn(0f, 1f)), Offset(p.x - p.w / 2, p.y - p.h / 2), Size(p.w, p.h))
            }
        }
    }
}

// ------------------------------------------------------------------ Verlaufsdiagramm

data class ChartPoint(val date: LocalDate, val value: Double)

@Composable
fun TrendChart(
    points: List<ChartPoint>,
    unit: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(points) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(1100))
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val valueStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = color)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    val fmt = DateTimeFormatter.ofPattern("dd.MM.yy")

    Canvas(modifier.fillMaxWidth().height(200.dp)) {
        if (points.isEmpty()) return@Canvas
        val left = 8.dp.toPx(); val right = size.width - 8.dp.toPx()
        val top = 34.dp.toPx(); val bottom = size.height - 22.dp.toPx()
        val minV = points.minOf { it.value }; val maxV = points.maxOf { it.value }
        val span = max(maxV - minV, max(0.1, maxV * 0.05))
        val lo = minV - span * 0.25; val hi = maxV + span * 0.25
        val firstDay = points.first().date.toEpochDay().toFloat()
        val daySpan = max(1f, points.last().date.toEpochDay() - firstDay)
        fun px(p: ChartPoint): Offset {
            val x = if (points.size == 1) (left + right) / 2 else left + (p.date.toEpochDay() - firstDay) / daySpan * (right - left)
            val y = bottom - ((p.value - lo) / (hi - lo)).toFloat() * (bottom - top)
            return Offset(x, y)
        }
        // Hilfslinien
        repeat(3) { i ->
            val y = top + (bottom - top) * i / 2f
            drawLine(grid, Offset(left, y), Offset(right, y), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        }
        val offsets = points.map(::px)
        val line = Path().apply {
            offsets.forEachIndexed { i, o ->
                if (i == 0) moveTo(o.x, o.y) else {
                    val prev = offsets[i - 1]
                    val cx = (prev.x + o.x) / 2
                    cubicTo(cx, prev.y, cx, o.y, o.x, o.y)
                }
            }
        }
        val clipRight = left + (right - left) * reveal.value + 12.dp.toPx()
        val area = Path().apply {
            addPath(line)
            lineTo(offsets.last().x, bottom); lineTo(offsets.first().x, bottom); close()
        }
        clipRect(right = clipRight) {
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0.02f)), top, bottom))
            drawPath(line, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            offsets.forEachIndexed { i, o ->
                drawCircle(surface, 6.dp.toPx(), o)
                drawCircle(color, 4.dp.toPx(), o)
                if (i == offsets.lastIndex || offsets.size <= 6 || i == 0) {
                    val txt = formatDecimal(points[i].value, 2) + " " + unit
                    val layout = measurer.measure(txt, valueStyle)
                    val tx = (o.x - layout.size.width / 2).coerceIn(0f, size.width - layout.size.width)
                    drawText(layout, topLeft = Offset(tx, o.y - layout.size.height - 6.dp.toPx()))
                }
            }
        }
        val startLabel = measurer.measure(points.first().date.format(fmt), labelStyle)
        drawText(startLabel, topLeft = Offset(left, size.height - startLabel.size.height))
        if (points.size > 1) {
            val endLabel = measurer.measure(points.last().date.format(fmt), labelStyle)
            drawText(endLabel, topLeft = Offset(right - endLabel.size.width, size.height - endLabel.size.height))
        }
    }
}

@Composable
fun Pill(text: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Box(modifier.clip(CircleShape).background(container).padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text(text, color = content, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun KeyValueRow(label: String, value: String, emoji: String? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (emoji != null) Text(emoji, fontSize = 20.sp)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1.4f))
    }
}

@Composable
fun ClickableRow(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick)) { content() }
}
