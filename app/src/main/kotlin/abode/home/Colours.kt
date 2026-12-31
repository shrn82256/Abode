// Colour tokens for every screen: accent, neutrals, category and status tones, gradients.
package abode.home

import abode.app.R
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** Category and status colours. They never follow the accent. Light variants are derived. */
enum class Tone(internal val reference: Color) {
    WATER(Color(0xFF8BD5F5)),
    HEAT(Color(0xFFF5A98D)),
    PLUG(Color(0xFF91DDCB)),
    BEDROOM(Color(0xFFC8AEF4)),
    KITCHEN(Color(0xFFF6CA82)),
    LIGHT(Color(0xFFFFD18A)),
    ENERGY(Color(0xFFA6E8C8)),
    AUTOMATION(Color(0xFFB5ACF5)),
    SCENE(Color(0xFFC5A5F5)),
    TIMER(Color(0xFFF1B38C)),
    SUCCESS(Color(0xFF83DDB1)),
    WARNING(Color(0xFFF4C77B)),
    ERROR(Color(0xFFFF938D)),
    OFFLINE(Color(0xFF95A1A6)),
    UNKNOWN(Color(0xFFEBC681)),
}

data class HomePalette(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val raised: Color, // Inactive controls inside a card.
    val ink: Color,
    val dim: Color,
    val line: Color,
    val track: Color,
    val active: Color, // Accent fill.
    val onActive: Color,
    val badge: Color, // Selected tab or filter.
    val accent: Color, // Accent text and icons, readable on every neutral and on badge.
    val heroStart: Color,
    val heroEnd: Color,
    val bright: Color,
    val bar: Color,
) {
    val heroDim = lerp(Color.White, heroEnd, .18f)

    fun tone(t: Tone) = if (dark) t.reference else lightTones.getValue(t)
}

/** Optional icon colours. The IDs are saved in preferences. */
enum class IconColour(val id: String, val label: String, internal val reference: Color?) {
    AUTOMATIC("", "Automatic", null),
    ACCENT("accent", "System accent", null),
    BLUE("blue", "Pastel blue", Color(0xFFA9C7FA)),
    AQUA("aqua", "Aqua", Color(0xFF8ADCE6)),
    MINT("mint", "Mint", Color(0xFF9BE5CF)),
    GREEN("green", "Green", Color(0xFFA5DDA0)),
    YELLOW("yellow", "Yellow", Color(0xFFF3E08A)),
    AMBER("amber", "Amber", Color(0xFFFFD18A)),
    ORANGE("orange", "Orange", Color(0xFFFFBC8A)),
    CORAL("coral", "Coral", Color(0xFFF5A28D)),
    RED("red", "Red", Color(0xFFF79A9A)),
    PINK("pink", "Pink", Color(0xFFF7AFD2)),
    LAVENDER("lavender", "Lavender", Color(0xFFC3BDF7)),
    PURPLE("purple", "Purple", Color(0xFFD1A5F2)),
    CUSTOM("custom", "Custom", null);

    internal val light by lazy {
        reference?.let { adapt(it, lightBackground, 4.5f, false, 2.1f) }
    }
}

private val teal = Color(0xFF85E9CB)
private val tealLight = Color(0xFF007E6E)
private val lightBackground = Color(0xFFF0F3F5)
private val lightTones =
    Tone.entries.associateWith { t ->
        val boost =
            when (t) {
                Tone.OFFLINE -> 1f
                Tone.ERROR -> 1.4f // Stays coral instead of turning pure red.
                else -> 2.1f
            }
        adapt(t.reference, lightBackground, 4.5f, false, boost)
    }

/** The backdrop behind the lamp preview, which keeps white text in every theme. */
internal val stage = Color(0xFF151C1E)
internal val quiet = listOf(Color(0xFF364145), Color(0xFF1C2426))

internal fun contrast(a: Color, b: Color): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
}

private fun Color.hsv(): FloatArray {
    val max = maxOf(red, green, blue)
    val span = max - minOf(red, green, blue)
    val hue =
        when {
            span == 0f -> 0f
            max == red -> 60f * ((green - blue) / span)
            max == green -> 60f * ((blue - red) / span + 2f)
            else -> 60f * ((red - green) / span + 4f)
        }
    return floatArrayOf((hue + 360f) % 360f, if (max == 0f) 0f else span / max, max)
}

/** Lightens on dark themes or deepens on light ones until the colour reads on its backdrop. */
private fun adapt(
    c: Color,
    on: Color,
    ratio: Float,
    lighten: Boolean,
    boost: Float = 1f,
): Color {
    if (boost == 1f && contrast(c, on) >= ratio) return c
    val (h, s, v) = c.hsv()
    return (0..20)
        .map { i ->
            if (lighten) lerp(c, Color.White, i / 20f)
            else Color.hsv(h, (s * boost).coerceAtMost(1f), v * (1f - i / 20f))
        }
        .firstOrNull { contrast(it, on) >= ratio } ?: if (lighten) Color.White else Color.Black
}

/** System colours are the default. An explicit teal or custom choice always wins. */
internal fun usesSystemColours(prefs: Map<String, String>, sdk: Int) =
    sdk >= 31 && (prefs["dynamic"]?.toBoolean() ?: ("accent" !in prefs))

/** Uses the device palette when supplied, then a custom accent, then Abode teal. */
fun abodePalette(
    dark: Boolean,
    amoled: Boolean = false,
    system: ColorScheme? = null,
    custom: Color? = null,
): HomePalette {
    val bg =
        when {
            dark && amoled -> Color.Black
            system != null -> lerp(system.background, system.onBackground, if (dark) 0f else .05f)
            dark -> Color(0xFF101415)
            else -> lightBackground
        }
    val surface =
        when {
            system != null && dark ->
                if (amoled) system.surfaceContainerLow else system.surfaceContainer
            system != null -> system.surfaceContainerLowest
            dark -> Color(0xFF14191A)
            else -> Color.White
        }
    val raised =
        when {
            !dark -> bg
            system != null -> system.surfaceContainerHighest
            else -> Color(0xFF1C2223)
        }
    val ink = system?.onSurface ?: if (dark) Color(0xFFF3F6F6) else Color(0xFF192629)
    val seed = system?.primary ?: custom
    val active =
        when {
            seed == null -> if (dark) teal else tealLight
            dark -> adapt(seed, surface, 6f, true)
            else -> adapt(seed, bg, 4.5f, false)
        }
    val badge = active.copy(alpha = if (dark) .18f else .11f).compositeOver(surface)
    val (hue, saturation) = (seed ?: teal).hsv()
    val depth = (saturation * 1.8f).coerceAtMost(.72f)
    val start = if (seed == null) Color(0xFF0B292D) else Color.hsv(hue, depth, .18f)
    val end = if (seed == null) Color(0xFF174550) else Color.hsv(hue, depth * .95f, .33f)
    val glow = if (seed == null) teal else adapt(seed, end, 6f, true)
    return HomePalette(
        dark = dark,
        bg = bg,
        surface = surface,
        raised = raised,
        ink = ink,
        dim = system?.onSurfaceVariant ?: if (dark) Color(0xFFADBABC) else Color(0xFF5B6D72),
        line =
            when {
                system != null -> lerp(surface, ink, .12f)
                dark -> Color(0xFF2C3435)
                else -> Color(0xFFECF0F1)
            },
        track = if (dark) Color(0xFF4C5B60) else Color(0xFFD9E0E3),
        active = active,
        onActive =
            listOf(Color.White, lerp(active, Color.Black, .82f)).maxBy { contrast(it, active) },
        badge = badge,
        accent = adapt(active, badge, 4.5f, dark),
        heroStart = start,
        heroEnd = end,
        bright = lerp(glow, Color.White, .3f),
        bar = lerp(glow, end, .28f),
    )
}

/** Material roles for the standard components, so that none falls back to a stock colour. */
fun HomePalette.scheme(base: ColorScheme? = null) =
    (base ?: if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = active,
        onPrimary = onActive,
        primaryContainer = badge,
        onPrimaryContainer = accent,
        secondary = accent,
        onSecondary = surface,
        secondaryContainer = badge,
        onSecondaryContainer = accent,
        tertiary = accent,
        onTertiary = surface,
        background = bg,
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceVariant = raised,
        onSurfaceVariant = dim,
        surfaceTint = active,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = if (dark) raised else surface,
        surfaceContainerHighest = raised,
        outlineVariant = line,
        error = tone(Tone.ERROR),
        onError = surface,
    )

private val iconTones =
    mapOf(
        R.drawable.abode_ui_shower_head to Tone.WATER,
        R.drawable.abode_ui_droplets to Tone.WATER,
        R.drawable.abode_ui_bath to Tone.WATER,
        R.drawable.abode_ui_heater to Tone.HEAT,
        R.drawable.abode_ui_plug to Tone.PLUG,
        R.drawable.abode_ui_toggle_right to Tone.PLUG,
        R.drawable.abode_ui_bed_double to Tone.BEDROOM,
        R.drawable.abode_ui_bed to Tone.BEDROOM,
        R.drawable.abode_ui_cooking_pot to Tone.KITCHEN,
        R.drawable.abode_ui_lightbulb to Tone.LIGHT,
        R.drawable.abode_ui_lamp_floor to Tone.LIGHT,
        R.drawable.abode_ui_sunset to Tone.LIGHT,
        R.drawable.abode_ui_sunrise to Tone.LIGHT,
        R.drawable.abode_ui_zap to Tone.ENERGY,
        R.drawable.abode_ui_chart_column to Tone.ENERGY,
        R.drawable.abode_ui_chart_no_axes_column to Tone.ENERGY,
        R.drawable.abode_ui_chart_spline to Tone.ENERGY,
        R.drawable.abode_ui_calendar_clock to Tone.AUTOMATION,
        R.drawable.abode_ui_repeat to Tone.AUTOMATION,
        R.drawable.abode_ui_layers to Tone.SCENE,
        R.drawable.abode_ui_sparkles to Tone.SCENE,
        R.drawable.abode_ui_book_open to Tone.SCENE,
        R.drawable.abode_ui_moon to Tone.SCENE,
        R.drawable.abode_ui_timer to Tone.TIMER,
        R.drawable.abode_ui_timer_off to Tone.TIMER,
        R.drawable.abode_ui_clock3 to Tone.TIMER,
        R.drawable.abode_ui_circle_check to Tone.SUCCESS,
        R.drawable.abode_ui_circle_alert to Tone.WARNING,
        R.drawable.abode_ui_triangle_alert to Tone.WARNING,
        R.drawable.abode_ui_wifi_off to Tone.OFFLINE,
        R.drawable.abode_ui_cloud_off to Tone.OFFLINE,
        R.drawable.abode_ui_circle_help to Tone.UNKNOWN,
    )

// Names that the pages pass. Rose and water override the icon, the rest only fill a gap.
private val namedTones =
    mapOf(
        "rose" to Tone.ERROR,
        "danger" to Tone.ERROR,
        "water" to Tone.WATER,
        "gold" to Tone.LIGHT,
        "lamp" to Tone.LIGHT,
        "sky" to Tone.WATER,
        "lilac" to Tone.SCENE,
    )

/** A device's own icon colour as "colour:<id>", "tone:<name>" or #RRGGBB, or null for the rest. */
private fun HomePalette.chosen(name: String): Color? =
    when {
        name.startsWith("colour:") -> {
            val colour = IconColour.entries.find { it.id == name.substringAfter(':') }
            if (colour == IconColour.ACCENT) accent
            else if (dark) colour?.reference else colour?.light
        }
        name.startsWith("tone:") ->
            Tone.entries.find { it.name == name.substringAfter(':') }?.let(::tone)
        name.startsWith("#") ->
            abode.hex(name)?.let { adapt(it, if (dark) surface else lightBackground, 4.5f, dark) }
        else -> null
    }

/** The category colour of an icon. Falls back to the accent. */
fun HomePalette.tint(icon: Int?, name: String = ""): Color {
    chosen(name)?.let {
        return it
    }
    val named = namedTones[name]
    val tone = if (name in listOf("rose", "danger", "water")) named else iconTones[icon] ?: named
    return if (tone == null) accent else tone(tone)
}

/** The low-opacity container behind a category icon. */
fun Color.container() = copy(alpha = .14f)

/** Colours the known status words of a line. The wording always carries the meaning. */
fun HomePalette.status(text: String): AnnotatedString = buildAnnotatedString {
    text.split(" · ").forEachIndexed { i, part ->
        if (i > 0) append(" · ")
        val tone =
            when {
                part.startsWith("Conflicting ") -> Tone.ERROR
                part == "Offline" -> Tone.OFFLINE
                part.equals("unknown", true) || countUnknown.matches(part) -> Tone.UNKNOWN
                part.equals("unconfirmed", true) ||
                    part == "Partial coverage" ||
                    part == "Missing intervals" -> Tone.WARNING
                part == "Online" || part == "Reported" -> Tone.SUCCESS
                else -> null
            }
        val from = length
        append(part)
        if (tone != null) addStyle(SpanStyle(tone(tone)), from, length)
    }
}

private val countUnknown = Regex("[1-9][0-9]* unknown")

/** Decorative lines on the right of an energy card. They carry no readings. */
internal fun Modifier.energyWaves(p: HomePalette) = drawWithCache {
    val left = size.width * .4f
    val lines =
        List(5) { n ->
            Path().apply {
                for (step in 0..40) {
                    val f = step / 40f
                    val y =
                        size.height * (.2f + n * .09f - f * .12f) +
                            size.height * .08f * sin(f * 1.6f * PI.toFloat() + n * .35f)
                    val x = left + (size.width - left) * f
                    if (step == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
        }
    val brush =
        Brush.horizontalGradient(
            listOf(Color.Transparent, p.bright.copy(alpha = .1f)),
            left,
            size.width,
        )
    onDrawBehind { lines.forEach { drawPath(it, brush, style = Stroke(1.dp.toPx())) } }
}

/** Sky colours for the sunrise and sunset previews. The glow stays clear of the text. */
internal fun Modifier.sky(sunrise: Boolean) = drawWithCache {
    val sky =
        Brush.verticalGradient(
            if (sunrise) listOf(Color(0xFF24507A), Color(0xFF456F96), Color(0xFF86697A))
            else listOf(Color(0xFF1E2545), Color(0xFF4A3D63), Color(0xFF85525E))
        )
    val sun = if (sunrise) Color(0xFFF4BE9C) else Color(0xFFE8935C)
    val glow =
        Brush.radialGradient(
            listOf(sun.copy(alpha = .7f), sun.copy(alpha = .22f), Color.Transparent),
            Offset(size.width * .86f, size.height * .9f),
            (size.width * .42f).coerceAtLeast(1f),
        )
    onDrawBehind {
        drawRect(sky)
        drawRect(glow)
    }
}
