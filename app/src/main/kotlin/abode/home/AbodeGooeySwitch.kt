// The one on/off switch. A native port of "Gooey Toggle Switch" by Nicolas Jesenberger, used
// under the MIT licence in assets/notices/GOOEY-TOGGLE-SWITCH-LICENSE.txt.
package abode.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Ease
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

// The reference artwork's own units. Every shape below uses them.
private const val ART_WIDTH = 292f
private const val ART_HEIGHT = 142f
private const val AXIS = 71f

/**
 * [checked] is always the caller's state. The switch animates towards it and never changes it.
 *
 * With [onCheckedChange] the switch has its own 48 dp target. Without it the surrounding row
 * handles taps and semantics. A [pending] switch keeps its position, shows progress and ignores taps.
 */
@Composable
internal fun AbodeGooeySwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    palette: HomePalette,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    pending: Boolean = false,
    height: Dp = 22.dp,
) {
    val target =
        if (onCheckedChange == null) modifier
        else
            modifier
                .size(48.dp)
                // A second tap while waiting must neither repeat the command nor reach the card.
                .then(
                    if (pending) Modifier.pointerInput(Unit) { detectTapGestures {} } else Modifier
                )
                .semantics { if (pending) stateDescription = Relay.PENDING.label }
                .toggleable(checked, enabled, Role.Switch, onValueChange = onCheckedChange)
    // Starts in place, so a switch that appears or scrolls into view does not animate.
    val motion = remember { Motion(checked) }
    LaunchedEffect(checked) { motion.moveTo(checked) }
    Box(target, contentAlignment = Alignment.CenterEnd) {
        Box(Modifier.size(height * (ART_WIDTH / ART_HEIGHT), height)) {
            val alpha = if (enabled || pending) 1f else .45f
            // Animated values are read only while drawing, so frames never recompose or measure.
            Spacer(Modifier.fillMaxSize().drawBehind { drawSwitch(motion, palette, alpha) })
            if (pending)
                Box(
                    Modifier.size(height)
                        .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart),
                    contentAlignment = Alignment.Center,
                ) {
                    Working(if (checked) palette.active else palette.track, 12)
                }
        }
    }
}

/** The switch that ends a row. It keeps the 36 by 22 dp slot and right edge that rows allow. */
@Composable
internal fun RowSwitch(checked: Boolean, palette: HomePalette, pending: Boolean = false) =
    Box(Modifier.size(36.dp, 22.dp).wrapContentSize(Alignment.CenterEnd, unbounded = true)) {
        AbodeGooeySwitch(checked, null, palette, pending = pending, height = 20.dp)
    }

/** Progress from off to on for the three transitions of the reference, each with its own length. */
private class Motion(on: Boolean) {
    val colour = Animatable(if (on) 1f else 0f)
    val circles = Animatable(colour.value)
    val bridge = Animatable(colour.value)
    val thumb by lazy(LazyThreadSafetyMode.NONE) { Path() }

    suspend fun moveTo(on: Boolean) = coroutineScope {
        launch { colour.moveTo(on, 400) }
        launch { circles.moveTo(on, 450) }
        launch { bridge.moveTo(on, 600) }
    }

    /** Like a CSS transition, a reversal starts where it is and takes proportionally less time. */
    private suspend fun Animatable<Float, AnimationVector1D>.moveTo(on: Boolean, millis: Int) {
        val end = if (on) 1f else 0f
        if (value != end) animateTo(end, tween((millis * abs(end - value)).roundToInt(), 0, Ease))
    }
}

private val track by
    lazy(LazyThreadSafetyMode.NONE) {
        PathParser()
            .parsePathString(
                "M71 142C31.7878 142 0 110.212 0 71C0 31.7878 31.7878 0 71 0" +
                    "C110.212 0 119 30 146 30C173 30 182 0 221 0C260 0 292 31.7878 292 71" +
                    "C292 110.212 260.212 142 221 142C181.788 142 173 112 146 112" +
                    "C119 112 110.212 142 71 142Z"
            )
            .toPath()
    }
private val ring by
    lazy(LazyThreadSafetyMode.NONE) {
        Path().apply {
            fillType = PathFillType.EvenOdd
            addOval(Rect(Offset(221f, AXIS), 32f))
            addOval(Rect(Offset(221f, AXIS), 20f))
        }
    }
private val restOff by lazy(LazyThreadSafetyMode.NONE) { Path().also { Goo.trace(0f, 0f, it) } }
private val restOn by lazy(LazyThreadSafetyMode.NONE) { Path().also { Goo.trace(1f, 1f, it) } }

private fun DrawScope.drawSwitch(m: Motion, p: HomePalette, alpha: Float) {
    val c = m.colour.value
    val circles = m.circles.value
    val bridge = m.bridge.value
    val thumb =
        when {
            circles == 0f && bridge == 0f -> restOff
            circles == 1f && bridge == 1f -> restOn
            else -> m.thumb.also { Goo.trace(circles, bridge, it) }
        }
    val scale = size.height / ART_HEIGHT
    val mirror = layoutDirection == LayoutDirection.Rtl
    withTransform({
        if (mirror) scale(-1f, 1f)
        scale(scale, scale, Offset.Zero)
    }) {
        drawPath(track, mix(p.track, p.active, c), alpha)
        drawRoundRect(
            mix(p.track, p.onActive, c),
            Offset(64f, 39f),
            Size(12f, 64f),
            CornerRadius(6f),
            alpha = alpha,
        )
        drawPath(ring, mix(p.dim, p.active, c), alpha)
        drawPath(thumb, mix(Color.White, p.onActive, c))
    }
}

/** Browsers blend transition colours in sRGB. */
private fun mix(a: Color, b: Color, t: Float) =
    Color(
        a.red + (b.red - a.red) * t,
        a.green + (b.green - a.green) * t,
        a.blue + (b.blue - a.blue) * t,
    )

/**
 * The outline that the reference's "goo" filter gives the thumb: two circles and a bridge, blurred
 * and cut at a fixed opacity.
 *
 * All three shapes are symmetric about one horizontal axis. Each column of their union is therefore
 * a single span, its blur has a closed form in y, and the outline is one height per column. Tracing
 * that height gives the filter's edge as a plain path, without a blur or an offscreen buffer.
 *
 * Drawing happens on one thread, so all switches share the scratch arrays.
 */
internal object Goo {
    private const val SIGMA = 10f // feGaussianBlur stdDeviation
    private const val CUT = 7.5f / 18f // Where the feColorMatrix alpha, 18a - 7, reaches one half.
    private const val STEP = 2f
    private const val REACH = 15 // Three standard deviations, in steps.
    private const val COLUMNS = 56
    private const val PHI_SCALE = 512f
    private const val PHI_LIMIT = 4f

    private val spans = FloatArray((ART_WIDTH / STEP).toInt() + 1)
    private val weights = FloatArray(2 * REACH + 2)
    private val xs = FloatArray(COLUMNS + 1)
    private val ys = FloatArray(COLUMNS + 1)
    private val cosines = FloatArray(COLUMNS + 1) { cos(PI * it / COLUMNS).toFloat() }
    private var first = 0
    private var count = 0

    /** The cumulative normal distribution. */
    private val phi =
        FloatArray((2 * PHI_LIMIT * PHI_SCALE).toInt() + 1).also { table ->
            val dx = 1.0 / PHI_SCALE
            var sum = 0.0
            for (i in table.indices) {
                val z = i * dx - PHI_LIMIT
                sum += exp(-z * z / 2) * dx / sqrt(2 * PI)
                table[i] = sum.toFloat()
            }
        }

    private fun phi(z: Float) =
        when {
            z <= -PHI_LIMIT -> 0f
            z >= PHI_LIMIT -> 1f
            else -> phi[((z + PHI_LIMIT) * PHI_SCALE).toInt()]
        }

    private fun arc(d: Float, r: Float) = if (abs(d) < r) sqrt(r * r - d * d) else 0f

    /** Both circles scale about the middle of the artwork, so they also travel as they scale. */
    fun shape(circles: Float, bridge: Float) {
        val left = 1f - circles
        val start = 13f + 150f * bridge
        for (i in spans.indices) {
            val x = i * STEP
            val body = x - x.coerceIn(start + 29f, start + 87f)
            spans[i] =
                maxOf(
                    arc(x - (146f - 75f * left), 57f * left),
                    arc(x - (146f + 75f * circles), 57f * circles),
                    arc(body, 29f),
                )
        }
    }

    private fun column(x: Float) {
        first = ((x / STEP).toInt() - REACH).coerceAtLeast(0)
        count = minOf(spans.size, (x / STEP).toInt() + REACH + 2) - first
        for (i in 0 until count) {
            val z = ((first + i) * STEP - x) / SIGMA
            weights[i] = exp(-z * z / 2) * (STEP / SIGMA * .39894228f)
        }
    }

    private fun covered(y: Float): Boolean {
        var sum = 0f
        for (i in 0 until count) {
            val h = spans[first + i]
            if (h > 0f) sum += weights[i] * (phi((h - y) / SIGMA) + phi((h + y) / SIGMA) - 1f)
        }
        return sum > CUT
    }

    private fun inside(x: Float): Boolean {
        column(x)
        return covered(0f)
    }

    /** Half the height of the outline at [x], or 0 outside it. Call [shape] first. */
    fun height(x: Float): Float {
        column(x)
        var low = 0f
        var high = AXIS
        repeat(11) {
            val y = (low + high) / 2
            if (covered(y)) low = y else high = y
        }
        return if (low == 0f) 0f else (low + high) / 2
    }

    private fun edge(outside: Float, within: Float): Float {
        var a = outside
        var b = within
        repeat(8) {
            val x = (a + b) / 2
            if (inside(x)) b = x else a = x
        }
        return b
    }

    /** Usually one blob. A droplet that has not merged yet becomes a second one. */
    fun trace(circles: Float, bridge: Float, path: Path) {
        shape(circles, bridge)
        path.rewind()
        val stride = 4f
        var x = 0f
        while (x <= ART_WIDTH) {
            if (inside(x)) {
                val start = edge(x - stride, x)
                while (x <= ART_WIDTH && inside(x)) x += stride
                blob(start, edge(x, x - stride), path)
            }
            x += stride
        }
    }

    /** Columns crowd towards both ends, where the outline is steepest. */
    private fun blob(start: Float, end: Float, path: Path) {
        val middle = (start + end) / 2
        val half = (end - start) / 2
        for (i in 0..COLUMNS) {
            xs[i] = middle - half * cosines[i]
            ys[i] = if (i == 0 || i == COLUMNS) 0f else height(xs[i])
        }
        path.moveTo(xs[0], AXIS)
        for (i in 1..COLUMNS) path.lineTo(xs[i], AXIS - ys[i])
        for (i in COLUMNS - 1 downTo 1) path.lineTo(xs[i], AXIS + ys[i])
        path.close()
    }
}
