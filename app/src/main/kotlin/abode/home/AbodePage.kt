// Native presentation from the Abode Full UI handoff, adapted for the host application.
package abode.home

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

// UI-only building blocks. The screen host supplies fresh immutable data and receives intents.
data class UiPage(
    val id: String,
    val title: String,
    val subtitle: String,
    val left: List<UiPart>,
    val right: List<UiPart>,
)

data class UiPart(
    val kind: String,
    val title: String = "",
    val detail: String = "",
    val icon: String = "",
    val action: String = "",
    val tone: String = "",
    val value: String = "",
    val children: List<UiPart> = emptyList(),
    val secondary: String = "",
    val enabled: Boolean = true,
    val busy: Boolean = false,
    val content: (@Composable () -> Unit)? = null,
)

data class UiIntent(val key: String, val value: String? = null, val finalValue: Boolean = true)

private data class Design(
    val p: HomePalette,
    val wide: Boolean,
    val narrow: Boolean,
    val send: (UiIntent) -> Unit,
) {
    val gap = if (wide) 14.dp else 10.dp

    fun tint(name: String, icon: String = "") =
        p.tint(icon.takeIf { it.isNotEmpty() }?.let(::glyphId), name)

    fun act(key: String) {
        if (key.isNotEmpty()) send(UiIntent(key))
    }
}

private val LocalDesign = staticCompositionLocalOf<Design> { error("Use AbodePage") }
private val u: Design
    @Composable get() = LocalDesign.current

private fun hexColour(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)

/** A reported bulb as #RRGGBB, followed by @percent when it reports a brightness. */
private fun bulb(value: String): Pair<Color, Float> {
    val level = value.substringAfter('@', "50").toFloatOrNull() ?: 50f
    return hexColour(value.substringBefore('@')) to (level / 100f).coerceIn(0f, 1f)
}

/** Tints the stage with the mean of the lit bulbs. An unlit lamp leaves it neutral. */
private fun Modifier.ambient(bulbs: List<Pair<Color, Float>>) = drawBehind {
    val total = bulbs.sumOf { it.second.toDouble() }.toFloat()
    if (total > 0f) {
        fun mean(channel: (Color) -> Float) =
            bulbs.sumOf { (c, level) -> (channel(c) * level).toDouble() }.toFloat() / total
        val glow = Color(mean { it.red }, mean { it.green }, mean { it.blue })
        drawRect(
            Brush.radialGradient(
                listOf(glow.copy(alpha = .05f + .15f * total / bulbs.size), Color.Transparent),
                Offset(size.width / 2, size.height * .3f),
                size.width * .7f,
            )
        )
    }
}

private val card = RoundedCornerShape(21.dp)

private fun Modifier.tap(s: Design, k: String, enabled: Boolean = true): Modifier =
    if (k.isBlank()) this else clickable(enabled = enabled, role = Role.Button) { s.act(k) }

@Composable
private fun Txt(
    text: String,
    mod: Modifier = Modifier,
    size: Int = 14,
    weight: Int = 560,
    color: Color = u.p.ink,
) = Txt(AnnotatedString(text), mod, size, weight, color)

@Composable
private fun Txt(
    text: AnnotatedString,
    mod: Modifier = Modifier,
    size: Int = 14,
    weight: Int = 560,
    color: Color = u.p.ink,
) {
    Text(
        text,
        mod,
        style =
            TextStyle(
                fontSize = size.sp,
                fontWeight = FontWeight(weight),
                color = color,
                lineHeight = (size * 1.34f).sp,
                letterSpacing = (if (size > 20) -.68f else -.11f).sp,
            ),
    )
}

@Composable
private fun G(n: String, c: Color = u.p.ink, sz: Int = 19, desc: String? = null) {
    if (n.isNotEmpty()) Icon(painterResource(glyphId(n)), desc, Modifier.size(sz.dp), tint = c)
}

@Composable
private fun Stamp(n: UiPart) {
    if (n.icon.isBlank()) return
    val s = u
    val c = s.tint(n.tone, n.icon)
    Box(
        Modifier.size(36.dp).background(c.container(), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        G(n.icon, c)
    }
}

@Composable
private fun CircleAction(
    icon: String,
    label: String,
    key: String,
    active: Boolean = false,
    inverse: Boolean = false,
    enabled: Boolean = true,
    hero: Boolean = false,
    busy: Boolean = false,
) {
    val s = u
    Box(
        Modifier.size(48.dp).clip(CircleShape).tap(s, key, enabled),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(44.dp)
                .background(
                    when {
                        hero && active -> s.p.bright
                        inverse || active -> s.p.active
                        icon == "Power" -> s.p.raised
                        else -> s.p.surface
                    },
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            val tint =
                when {
                    hero && active -> s.p.heroStart
                    inverse || active -> s.p.onActive
                    else -> s.p.ink
                }
            if (busy)
                Box(
                    Modifier.semantics {
                        contentDescription = label
                        stateDescription = "Pending"
                    }
                ) {
                    Working(tint, 21)
                }
            else G(icon, tint, 21, label)
        }
    }
}

@Composable
private fun Pill(
    n: UiPart,
    mod: Modifier = Modifier,
    inside: Boolean = false,
    selected: Boolean = false,
) {
    val s = u
    val p = s.p
    val bg =
        when {
            selected -> p.badge
            n.tone == "primary" -> p.active
            n.tone == "danger" -> s.tint("rose").copy(alpha = .12f)
            inside -> p.raised
            else -> p.surface
        }
    val fg =
        when {
            selected -> p.accent
            n.tone == "primary" -> p.onActive
            n.tone == "danger" -> s.tint("rose")
            else -> p.ink
        }
    val shape = RoundedCornerShape(15.dp)
    Row(
        mod.clip(shape)
            .background(bg)
            .then(if (selected) Modifier.border(1.dp, fg, shape) else Modifier)
            .tap(s, n.action, n.enabled)
            .heightIn(min = 48.dp)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
    ) {
        G(n.icon, if (n.tone == "soft") s.tint("", n.icon) else fg, 17)
        Txt(n.title, size = if (n.kind == "option" || inside) 12 else 14, color = fg)
    }
}

@Composable
private fun Lever(on: Boolean, busy: Boolean = false) {
    val p = u.p
    Box(
        Modifier.size(36.dp, 22.dp)
            .clip(CircleShape)
            .background(if (on) p.active else p.track)
            .padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier.size(16.dp).background(if (on) p.onActive else Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) Working(if (on) p.active else p.track, 12)
        }
    }
}

@Composable
private fun CardBlock(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clip(card)
            .background(u.p.surface)
            .padding(horizontal = 13.dp, vertical = 4.dp),
        content = content,
    )
}

@Composable
private fun DividerLine() {
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(u.p.line))
}

@Composable
private fun Info(n: UiPart) {
    Column {
        Txt(n.title, weight = 620)
        if (n.detail.isNotEmpty())
            Txt(u.p.status(n.detail), size = 12, weight = 430, color = u.p.dim)
    }
}

@Composable
private fun ItemRow(n: UiPart) {
    val s = u
    val p = s.p
    val on = n.value == "1"
    val two = n.kind in listOf("power", "rule", "visibility", "mini")
    val key = n.action.substringAfter(':')
    val m =
        Modifier.fillMaxWidth()
            .then(
                when {
                    n.kind == "toggle" || n.kind == "switch" ->
                        Modifier.toggleable(on, n.enabled, Role.Switch) { s.act(n.action) }
                    !two -> Modifier.tap(s, n.action, n.enabled)
                    else -> Modifier
                }
            )
            .heightIn(
                min =
                    if (n.kind in listOf("mini", "switch")) 48.dp else if (s.wide) 66.dp else 58.dp
            )
    Row(
        m,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .then(if (two) Modifier.tap(s, n.action, n.enabled) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (n.kind == "mini") G(n.icon, s.tint(n.tone, n.icon), 17)
            else if (n.kind != "visibility" && !(n.kind == "power" && s.narrow)) Stamp(n)
            Column(Modifier.weight(1f)) { Info(n) }
        }
        when (n.kind) {
            "power" ->
                CircleAction(
                    "Power",
                    n.title + if (on) " on" else " off",
                    n.secondary.ifBlank { if (n.action == "lamp") "lampPower" else "power:" + key },
                    active = on,
                    enabled = n.enabled,
                    busy = n.busy,
                )
            "rule",
            "mini" ->
                Box(
                    Modifier.size(48.dp)
                        .tap(
                            s,
                            n.secondary.ifBlank {
                                (if (n.kind == "rule") "enable:" else "power:") + key
                            },
                            n.enabled,
                        )
                        .semantics {
                            contentDescription = n.title
                            stateDescription = if (on) "On" else "Off"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Lever(on)
                }
            "visibility" ->
                Row(
                    Modifier.heightIn(min = 48.dp)
                        .tap(s, n.secondary.ifBlank { "visibility:" + key }, n.enabled),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Txt(if (on) "Visible" else "Hidden", size = 12, color = p.accent)
                    G(n.icon, p.accent, 17)
                }
            "toggle",
            "switch" ->
                Box(
                    Modifier.semantics {
                        stateDescription = if (n.busy) "Pending" else if (on) "On" else "Off"
                    }
                ) {
                    Lever(on, n.busy)
                }
            "check" ->
                Box(
                    Modifier.size(22.dp)
                        .semantics { selected = on }
                        .clip(CircleShape)
                        .then(
                            if (on) Modifier.background(p.active)
                            else Modifier.border(1.5.dp, p.track, CircleShape)
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (on) G("Check", p.onActive, 16)
                }
            else ->
                when {
                    n.value == "Play" -> G("Play", p.dim)
                    n.value.isNotBlank() -> Txt(n.value, size = 13)
                    n.action.isNotBlank() -> G("ChevronRight", p.dim, 17)
                }
        }
    }
}

@Composable
private fun HeroBlock(n: UiPart) {
    val s = u
    val p = s.p
    val backdrop =
        when {
            n.tone == "sunrise" || n.tone == "sunset" -> Modifier.sky(n.tone == "sunrise")
            n.tone == "muted" -> Modifier.background(Brush.verticalGradient(quiet))
            else -> Modifier.background(Brush.linearGradient(listOf(p.heroStart, p.heroEnd)))
        }
    Column(
        Modifier.fillMaxWidth()
            .clip(card)
            .then(backdrop)
            .then(if (n.kind == "meter") Modifier.energyWaves(p) else Modifier)
            .then(if (n.value != "Power") Modifier.tap(s, n.action, n.enabled) else Modifier)
            .heightIn(min = if (n.kind == "meter") if (s.wide) 146.dp else 121.dp else 162.dp)
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (n.kind == "brand")
                Image(
                    painterResource(glyphId("Brand")),
                    null,
                    Modifier.size(62.dp).clip(RoundedCornerShape(18.dp)),
                )
            else if (n.kind == "meter") G(n.icon, p.bright, 19)
            else if (n.icon.isNotEmpty())
                Box(
                    Modifier.size(41.dp)
                        .background(Color.White.copy(alpha = .15f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    G(n.icon, Color.White, 21)
                }
            Txt(if (n.kind == "meter") n.title else "", Modifier.weight(1f), color = Color.White)
            if (n.value == "Power")
                CircleAction(
                    "Power",
                    "Power",
                    n.action,
                    n.title == "On",
                    enabled = n.enabled,
                    hero = true,
                    busy = n.busy,
                )
            else if (n.action.isNotBlank()) G("ArrowUpRight", Color.White)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                if (n.kind == "meter")
                    Row(verticalAlignment = Alignment.Bottom) {
                        Txt(
                            n.value,
                            size = if (s.narrow) 26 else 32,
                            weight = 650,
                            color = Color.White,
                        )
                        Txt(" kWh", Modifier.padding(bottom = 5.dp), size = 14, color = Color.White)
                    }
                else Txt(n.title, size = 26, weight = 650, color = Color.White)
                Txt(
                    n.detail,
                    Modifier.padding(top = 4.dp),
                    size = 13,
                    weight = 430,
                    color = if (n.tone == "sunrise" || n.tone == "sunset") Color.White else p.heroDim,
                )
            }
            if (n.kind == "meter") {
                val values = n.tone.split(',').map { it.toFloatOrNull() ?: 0f }
                Canvas(
                    Modifier.weight(if (s.narrow) .57f else .87f).height(59.dp).semantics {
                        contentDescription = n.title + " · " + n.value + " kWh. " + n.detail
                    }
                ) {
                    val w = minOf(size.width / values.size, 12.dp.toPx())
                    values.forEachIndexed { j, f ->
                        val h = size.height * (f / 64f).coerceIn(0f, 1f)
                        if (h > 0f)
                            drawRoundRect(
                                if (f > 24) p.bright else p.bar,
                                Offset(size.width - w * (values.size - j), size.height - h),
                                Size(.68f * w, h),
                                androidx.compose.ui.geometry.CornerRadius(2f),
                            )
                    }
                }
            }
        }
    }
}

@Composable
private fun LampArt(n: UiPart) {
    val bulbs = n.tone.split(',').map(::bulb)
    Column(
        Modifier.fillMaxWidth()
            .clip(card)
            .background(stage)
            .ambient(bulbs)
            .padding(horizontal = 17.dp, vertical = 12.dp)
    ) {
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            bulbs.take(3).forEachIndexed { j, (c, level) ->
                val pos =
                    Offset(
                        size.width * listOf(.5f, .24f, .76f)[j],
                        size.height * listOf(.3f, .52f, .64f)[j],
                    )
                val r = 19.dp.toPx()
                drawLine(Color.LightGray, Offset(pos.x, 0f), pos, 1.5.dp.toPx())
                drawCircle(
                    Brush.radialGradient(
                        listOf(c.copy(alpha = .2f + .4f * level), Color.Transparent),
                        pos,
                        r * 3.7f,
                    ),
                    r * 3.7f,
                    pos,
                )
                drawRect(
                    Color(0xFFD5AD70),
                    Offset(pos.x - .35f * r, pos.y - r * 1.45f),
                    Size(.7f * r, .7f * r),
                )
                drawCircle(
                    Brush.radialGradient(listOf(lerp(c, Color.White, .7f), c), pos, r),
                    r,
                    pos,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Txt(n.title, size = 17, color = Color.White)
                Txt(n.detail, size = 12, color = Color.LightGray)
            }
            CircleAction(
                "Power",
                n.title,
                n.action,
                n.value == "1",
                enabled = n.enabled,
                busy = n.busy,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Adjust(n: UiPart) {
    val s = u
    val min =
        if (
            n.tone == "brightness" ||
                n.tone == "duration" ||
                n.action == "brightness" ||
                n.action == "homeLight"
        )
            1f
        else 0f
    val max = if (n.tone == "duration" || n.tone == "offset") 120f else 100f
    var drag by remember(n.action) { mutableStateOf<Float?>(null) }
    val v = drag ?: (n.value.toFloatOrNull() ?: min).coerceIn(min, max)
    Column(Modifier.fillMaxWidth()) {
        if (n.title.isNotBlank()) Txt(n.title, Modifier.padding(top = 10.dp), size = 13)
        Row(verticalAlignment = Alignment.CenterVertically) {
            G(n.icon)
            Slider(
                value = v,
                onValueChange = { drag = it },
                onValueChangeFinished = {
                    drag?.let { s.send(UiIntent(n.action, it.roundToInt().toString())) }
                    drag = null
                },
                enabled = n.enabled,
                valueRange = min..max,
                modifier =
                    Modifier.weight(1f).padding(horizontal = 6.dp).semantics {
                        contentDescription = n.title.ifEmpty { "Brightness" }
                    },
                thumb = {
                    Box(
                        Modifier.size(20.dp)
                            .shadow(3.dp, CircleShape)
                            .background(s.p.surface, CircleShape)
                            .padding(3.dp)
                            .background(
                                if (n.tone == "white") Color(0xffffc37b) else s.p.active,
                                CircleShape,
                            )
                    )
                },
                track = {
                    Box(
                        Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(s.p.track)
                    ) {
                        if (n.tone == "white")
                            Box(
                                Modifier.fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFFFFC57A),
                                                Color(0xFFFFF2D6),
                                                Color(0xFFB0DFFF),
                                            )
                                        )
                                    )
                            )
                        else
                            Box(
                                Modifier.fillMaxHeight()
                                    .fillMaxWidth(((v - min) / (max - min)).coerceIn(0f, 1f))
                                    .background(s.p.active)
                            )
                    }
                },
                colors =
                    SliderDefaults.colors(
                        thumbColor = s.p.active,
                        activeTrackColor = s.p.active,
                        inactiveTrackColor = s.p.track,
                    ),
            )
            Txt(v.roundToInt().toString() + n.detail, size = 13)
        }
    }
}

@Composable
private fun PartView(n: UiPart, inside: Boolean = false) {
    val s = u
    val p = s.p
    val full = Modifier.fillMaxWidth()
    when (n.kind) {
        "native" -> n.content?.invoke()
        "title" ->
            Row(full, verticalAlignment = Alignment.CenterVertically) {
                Txt(n.title, Modifier.weight(1f), 17, 660)
                if (n.detail.isNotEmpty())
                    Txt(
                        n.detail,
                        Modifier.tap(s, n.action).padding(vertical = 4.dp),
                        12,
                        520,
                        if (n.action.isEmpty()) p.dim else p.accent,
                    )
            }
        "note" -> Txt(n.title, full.padding(horizontal = 4.dp, vertical = 2.dp), 12, 450, p.dim)
        "panel" ->
            CardBlock {
                n.children.forEachIndexed { j, child ->
                    if (
                        j > 0 &&
                            child.kind in
                                listOf(
                                    "row",
                                    "power",
                                    "check",
                                    "visibility",
                                    "toggle",
                                    "mini",
                                    "rule",
                                    "solar",
                                    "switch",
                                    "progress",
                                )
                    )
                        DividerLine()
                    PartView(child, true)
                }
            }
        "brand",
        "meter",
        "hero" -> HeroBlock(n)
        "welcome" ->
            Box(full.clip(card).background(Brush.linearGradient(listOf(p.heroStart, p.heroEnd)))) {
                if (!s.narrow)
                    Image(
                        painterResource(glyphId("Welcome")),
                        null,
                        Modifier.width(136.dp).aspectRatio(164f / 156).align(Alignment.BottomEnd),
                    )
                Column(
                    Modifier.padding(
                        start = 17.dp,
                        top = 18.dp,
                        bottom = 18.dp,
                        end = if (s.narrow) 17.dp else 134.dp,
                    )
                ) {
                    Txt(n.title, size = 21, color = Color.White)
                    Txt(n.detail, size = 14, weight = 420, color = Color.White)
                    Spacer(Modifier.height(17.dp))
                    Row(
                        Modifier.clip(CircleShape)
                            .background(p.bright)
                            .tap(s, n.action)
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        G("Plus", p.heroStart)
                        Txt(" Add device", color = p.heroStart)
                    }
                }
            }
        "banner" ->
            CardBlock {
                Column(
                    Modifier.padding(6.dp, 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Stamp(n)
                    Txt(n.title, size = 18, weight = 670)
                    Txt(n.detail, weight = 420, color = p.dim)
                    if (n.action.isNotEmpty())
                        Pill(
                            UiPart(
                                "button",
                                n.value,
                                action = n.action,
                                tone = "primary",
                                enabled = n.enabled,
                            ),
                            full,
                        )
                }
            }
        "button",
        "option" -> Pill(n, full, inside)
        "row",
        "power",
        "check",
        "visibility",
        "toggle",
        "mini",
        "rule",
        "switch" -> if (inside) ItemRow(n) else CardBlock { ItemRow(n) }
        "slider" -> Adjust(n)
        "field" ->
            OutlinedTextField(
                value = n.value,
                onValueChange = { s.send(UiIntent(n.action, it, false)) },
                singleLine = true,
                enabled = n.enabled,
                label = { Text(n.title) },
                shape = RoundedCornerShape(15.dp),
                visualTransformation =
                    if (n.tone == "secret") PasswordVisualTransformation()
                    else VisualTransformation.None,
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType =
                            when (n.tone) {
                                "number" -> KeyboardType.Decimal
                                "secret" -> KeyboardType.Password
                                "email" -> KeyboardType.Email
                                else -> KeyboardType.Text
                            }
                    ),
                modifier = full.padding(vertical = 9.dp),
            )
        "stat" ->
            CardBlock {
                Column(
                    Modifier.padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    G(n.icon, s.tint(n.tone, n.icon))
                    Txt(n.title, size = 19, weight = 650)
                    Txt(n.detail, size = 12, weight = 440, color = p.dim)
                }
            }
        "solar" ->
            Row(
                full.tap(s, n.action).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                n.title.split('|').forEachIndexed { j, t ->
                    if (j == 0) G("Sunset", s.tint("", "Sunset"), 16)
                    else G("Sunrise", s.tint("", "Sunrise"), 16)
                    Txt(t, Modifier.weight(1f), 12, 450, p.dim)
                }
            }
        "board" ->
            CardBlock {
                Column(full.tap(s, n.action).padding(vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Stamp(n)
                        Spacer(Modifier.weight(1f))
                        Txt(n.detail, size = 12, color = p.dim)
                    }
                    Txt(n.title, Modifier.padding(top = 8.dp), 14, 640)
                }
                if (n.children.isEmpty())
                    Pill(UiPart("button", "Show switches", action = "edit"), full, true)
                n.children.forEach {
                    DividerLine()
                    PartView(it, true)
                }
            }
        "boards",
        "split",
        "tabs",
        "range",
        "stack" -> {
            val slots =
                when {
                    n.kind == "stack" || n.kind == "boards" && s.narrow -> 1
                    LocalDensity.current.fontScale >= 1.6f -> if (s.narrow) 1 else 2
                    n.kind == "tabs" && n.children.size > 4 -> 3
                    n.kind == "range" ->
                        if (s.narrow) 3 else if (n.children.size <= 5) n.children.size else 3
                    n.kind == "split" && s.narrow && n.children.size > 2 -> 1
                    else -> n.children.size.coerceAtLeast(1)
                }
            Column(
                full.padding(vertical = if (inside) 7.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                n.children.chunked(slots).forEach { group ->
                    Row(full, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        group.forEach { child ->
                            Column(Modifier.weight(1f)) {
                                if (child.kind == "option")
                                    Pill(child, full, inside, child.value == n.value)
                                else PartView(child, inside)
                            }
                        }
                    }
                }
            }
        }
        "collapse" ->
            Column(full, verticalArrangement = Arrangement.spacedBy(s.gap)) {
                if (s.wide) Txt(n.title, size = 17, weight = 660)
                else Pill(n.copy(icon = if (n.value == "1") "ChevronUp" else "ChevronDown"), full)
                if (s.wide || n.value == "1") n.children.forEach { PartView(it) }
            }
        "days" ->
            Row(full, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { j, t ->
                    Pill(
                        UiPart("option", t, action = "day:" + j),
                        Modifier.weight(1f),
                        selected = n.value.getOrNull(j) == '1',
                    )
                }
            }
        "lamp" -> LampArt(n)
        "swatches" ->
            Column {
                n.tone.split(',').chunked(if (s.narrow) 5 else 7).forEach { cols ->
                    Row(full, horizontalArrangement = Arrangement.SpaceEvenly) {
                        cols.forEach { hex ->
                            Box(
                                Modifier.weight(1f)
                                    .height(49.dp)
                                    .tap(s, n.action + ":" + hex, n.enabled)
                                    .semantics { contentDescription = hex },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier.size(36.dp)
                                        .then(
                                            if (n.value == hex)
                                                Modifier.border(2.dp, p.accent, CircleShape)
                                            else Modifier
                                        )
                                        .padding(4.dp)
                                        .background(hexColour(hex), CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        "colour" -> {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(
                runCatching { android.graphics.Color.parseColor(n.value) }.getOrDefault(0),
                hsv,
            )
            Canvas(
                full
                    .padding(vertical = 12.dp)
                    .height(145.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .semantics {
                        contentDescription = "Colour spectrum. Use the HEX field for exact entry."
                    }
                    .pointerInput(s.send, n.action) {
                        detectTapGestures { point ->
                            val h = (360f * point.x / size.width).coerceIn(0f, 359.99f)
                            val sat = (1f - point.y / size.height).coerceIn(0f, 1f)
                            val rgb = android.graphics.Color.HSVToColor(floatArrayOf(h, sat, 1f))
                            s.send(
                                UiIntent(
                                    n.action,
                                    "#" + (rgb and 0xFFFFFF).toString(16).padStart(6, '0'),
                                )
                            )
                        }
                    }
            ) {
                drawRect(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Red,
                            Color.Yellow,
                            Color.Green,
                            Color.Cyan,
                            Color.Blue,
                            Color.Magenta,
                            Color.Red,
                        )
                    )
                )
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.White)))
                val center = Offset(size.width * hsv[0] / 360f, size.height * (1f - hsv[1]))
                drawCircle(Color.White, 11.dp.toPx(), center)
                drawCircle(hexColour(n.value), 8.dp.toPx(), center)
            }
        }
        "progress" ->
            CardBlock {
                Column(Modifier.padding(vertical = 9.dp)) {
                    Row {
                        Txt(n.title, Modifier.weight(1f))
                        Txt(n.detail, size = 13)
                    }
                    Box(
                        full.padding(top = 8.dp).height(9.dp).clip(CircleShape).background(p.line)
                    ) {
                        Box(
                            Modifier.fillMaxHeight()
                                .fillMaxWidth(
                                    ((n.value.toFloatOrNull() ?: 0f) / 100f).coerceIn(0f, 1f)
                                )
                                .background(s.tint(n.tone))
                        )
                    }
                }
            }
        "widget" ->
            Box(full, contentAlignment = Alignment.Center) {
                Column(
                    if (n.value == "0") Modifier.widthIn(max = 186.dp) else Modifier.fillMaxWidth()
                ) {
                    CardBlock {
                        Row(
                            Modifier.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Stamp(n)
                                Info(n)
                            }
                            CircleAction(
                                "Power",
                                n.title,
                                n.action,
                                n.detail.startsWith("On"),
                                enabled = n.enabled,
                            )
                        }
                    }
                }
            }
        "code" -> CardBlock { Txt(n.title, Modifier.padding(18.dp), 24, 650) }
    }
}

/** Place inside the app's inset-aware scaffold. Pass one stable route ID per back stack entry. */
@Composable
fun AbodePage(
    page: UiPage,
    onIntent: (UiIntent) -> Unit,
    modifier: Modifier = Modifier,
    palette: HomePalette = abodePalette(isSystemInDarkTheme()),
    demo: Boolean = false,
) {
    val scroll = key(page.id) { rememberScrollState() }
    BoxWithConstraints(
        modifier.fillMaxSize().background(palette.bg),
        contentAlignment = Alignment.TopCenter,
    ) {
        val scale = LocalDensity.current.fontScale
        val hinge = abode.LocalHinge.current
        val wide = hinge != null || maxWidth >= 676.dp && maxWidth.value / scale >= 580f
        val s = Design(palette, wide, maxWidth < 348.dp || scale > 1.25f, onIntent)
        val pad = if (wide) 22.dp else if (s.narrow) 11.dp else 14.dp
        val home = page.id == "home" || page.id == "empty"
        CompositionLocalProvider(LocalDesign provides s) {
            Column(
                Modifier.widthIn(
                        max = if (hinge == null) 944.dp else androidx.compose.ui.unit.Dp.Infinity
                    )
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(horizontal = pad)
                    .padding(bottom = 22.dp)
                    .testTag("abode-" + page.id)
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = if (wide) 84.dp else 73.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (!home) CircleAction("ArrowLeft", "Back", "back")
                    Column(Modifier.weight(1f)) {
                        Txt(
                            page.title,
                            size = if (home && wide) 25 else if (home) 23 else 21,
                            weight = 680,
                        )
                        if (page.subtitle.isNotEmpty())
                            Txt(page.subtitle, size = 12, weight = 440, color = palette.dim)
                    }
                    if (home) {
                        CircleAction("SlidersHorizontal", "Settings", "settings")
                        if (page.id == "empty") CircleAction("RefreshCw", "Refresh", "refresh")
                        else CircleAction("Plus", "Add device", "add", inverse = true)
                    } else if (demo) Txt("DEMO", size = 10, color = palette.dim)
                }
                if (wide && (page.right.isNotEmpty() || hinge != null)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(hinge?.second ?: 24.dp),
                    ) {
                        listOf(page.left, page.right).forEachIndexed { idx, pane ->
                            Column(
                                if (idx == 0 && hinge != null)
                                    Modifier.width(hinge.first - hinge.second / 2 - pad)
                                else Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(s.gap),
                            ) {
                                pane.forEach { PartView(it) }
                            }
                        }
                    }
                } else {
                    val blocks =
                        page.left.filterNot { it.kind == "collapse" } +
                            page.right +
                            page.left.filter { it.kind == "collapse" }
                    Column(
                        Modifier.widthIn(max = 620.dp)
                            .fillMaxWidth()
                            .align(Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(s.gap),
                    ) {
                        blocks.forEach { PartView(it) }
                    }
                }
            }
        }
    }
}
