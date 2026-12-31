// Native Abode dashboard, adapted from the supplied UI repair source.
package abode.home

import abode.app.R
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

// View data only. Never import the sample state into a live source set.
enum class Relay(val label: String) {
    ON("On"),
    OFF("Off"),
    PENDING("Pending"),
    OFFLINE("Offline"),
    UNKNOWN("Unknown"),
}

data class Control(
    val id: String,
    val name: String,
    val state: Relay,
    val detail: String = "",
    val icon: Int? = R.drawable.abode_ui_plug, // Null when hidden.
    val writable: Boolean = true,
    val spoken: String = name,
    val on: Boolean = state == Relay.ON, // Last report, kept while a command is pending.
    val tone: String = "",
    val custom: Boolean = false, // Compact rows show an icon only when the owner chose one.
    val warning: String = "",
)

data class Board(
    val id: String,
    val name: String,
    val icon: Int?,
    val channels: List<Control>,
    val whole: Boolean = false, // One button for every visible channel.
    val tone: String = "",
)

data class Preset(val id: String, val title: String, val icon: Int)

data class Lamp(
    val control: Control,
    val percent: Int?,
    val presets: List<Preset>,
)

data class Balcony(val control: Control, val evening: String, val morning: String)

data class HomeView(
    val title: String,
    val subtitle: String,
    val today: String,
    val powerLine: String,
    val bars: List<Float?>, // Normalised 0..1. Use null for gaps and emptyList for no series.
    val heating: List<Control>,
    val boards: List<Board>,
    val hidden: Int,
    val other: List<Control>,
    val lamps: List<Lamp>,
    val routines: List<Balcony>,
    val list: Boolean = false,
    val metered: Boolean = true,
)

sealed interface HomeAction {
    object Add : HomeAction

    object Edit : HomeAction

    object Away : HomeAction

    object Layout : HomeAction

    data class BoardDetails(val id: String) : HomeAction

    data class BoardPower(val id: String, val desiredOn: Boolean) : HomeAction

    object Energy : HomeAction

    object Refresh : HomeAction

    data class Schedule(val id: String) : HomeAction

    data class Open(val id: String) : HomeAction

    data class Icon(val id: String) : HomeAction

    data class Power(val id: String, val desiredOn: Boolean) : HomeAction

    data class Level(val id: String, val percent: Int) : HomeAction

    data class Scene(val id: String, val presetId: String) : HomeAction
}

private val Palette = staticCompositionLocalOf { abodePalette(false) }
private val Drafts = staticCompositionLocalOf { mutableStateMapOf<String, Float>() }
private val Wide = staticCompositionLocalOf { false }
private val Narrow = staticCompositionLocalOf { false }
private val p: HomePalette
    @Composable get() = Palette.current

/** Supply the window content bounds after Scaffold insets. No nested vertical scroll parent. */
@Composable
fun AbodeHome(
    state: HomeView,
    send: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
    palette: HomePalette = abodePalette(isSystemInDarkTheme()),
    notices: @Composable () -> Unit = {},
) {
    val scroll = rememberScrollState()
    val hinge = abode.LocalHinge.current
    val drafts =
        rememberSaveable(
            saver =
                androidx.compose.runtime.saveable.mapSaver(
                    save = { it.toMap() },
                    restore = { map ->
                        mutableStateMapOf<String, Float>().apply {
                            map.forEach { (k, v) -> put(k, v as Float) }
                        }
                    },
                )
        ) {
            mutableStateMapOf<String, Float>()
        }
    BoxWithConstraints(
        modifier.fillMaxSize().background(palette.bg),
        contentAlignment = Alignment.TopCenter,
    ) {
        val font = LocalDensity.current.fontScale
        val twin =
            (state.heating.isNotEmpty() || state.other.isNotEmpty()) &&
                (state.boards.isNotEmpty() ||
                    state.lamps.isNotEmpty() ||
                    state.routines.isNotEmpty())
        val wide = hinge != null || maxWidth >= 676.dp && maxWidth.value / font >= 580 && twin
        val gutter = hinge?.second ?: 24.dp
        val narrow = maxWidth < 348.dp || font > 1.25f || state.list
        val gap = if (wide) 15.dp else 10.dp
        val pad =
            when {
                wide -> 22.dp
                narrow -> 11.dp
                else -> 14.dp
            }
        CompositionLocalProvider(
            Palette provides palette,
            Wide provides wide,
            Narrow provides narrow,
            Drafts provides drafts,
        ) {
            Column(
                Modifier.widthIn(
                        max =
                            if (hinge != null) androidx.compose.ui.unit.Dp.Infinity
                            else if (wide) 940.dp else 560.dp
                    )
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(horizontal = pad)
                    .padding(bottom = pad)
                    .testTag("abodeHome")
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = if (wide) 84.dp else 73.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        Modifier.weight(1f).clickable(
                            role = Role.Button,
                            onClickLabel = "Refresh devices",
                        ) {
                            send(HomeAction.Refresh)
                        }
                    ) {
                        Label(state.title, if (wide) 25 else if (narrow) 20 else 23, 700)
                        Label(state.subtitle, 12, 400, p.dim)
                    }
                    RoundButton(
                        R.drawable.abode_ui_sliders_horizontal,
                        "Home settings",
                        p.surface,
                        p.ink,
                    ) {
                        send(HomeAction.Edit)
                    }
                    Spacer(Modifier.width(4.dp))
                    RoundButton(R.drawable.abode_ui_plus, "Add device", p.active, p.onActive) {
                        send(HomeAction.Add)
                    }
                }
                notices()
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gutter)) {
                        Column(
                            if (hinge == null) Modifier.weight(1f)
                            else Modifier.width(hinge.first - gutter / 2 - pad),
                            verticalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            Energy(state, send)
                            Heating(state, send)
                            Plugs(state.other, send)
                        }
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            Devices(state, send)
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        Energy(state, send)
                        Heating(state, send)
                        Devices(state, send)
                        Plugs(state.other, send)
                    }
                }
            }
        }
    }
}

@Composable
private fun Label(
    s: String,
    sz: Int = 14,
    w: Int = 600,
    color: Color = p.ink,
    m: Modifier = Modifier,
    lines: Int = Int.MAX_VALUE,
) {
    Text(
        s,
        modifier = m,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        style =
            TextStyle(
                color = color,
                fontSize = sz.sp,
                fontWeight = FontWeight(if (w in 550..650) 700 else w),
                lineHeight = (sz * 1.32f).sp,
                letterSpacing =
                    (when {
                            sz >= 30 -> -1.4f
                            sz >= 20 -> -.8f
                            sz >= 16 -> -.35f
                            else -> -.1f
                        })
                        .sp,
            ),
    )
}

@Composable
private fun Glyph(icon: Int, tint: Color, sz: Int = 19) =
    Icon(
        painterResource(icon),
        contentDescription = null,
        modifier = Modifier.size(sz.dp),
        tint = tint,
    )

@Composable
private fun Panel(m: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        m.fillMaxWidth().clip(RoundedCornerShape(21.dp)).background(p.surface),
        content = content,
    )
}

@Composable
private fun Title(name: String, status: String = "", action: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth()
            .then(
                if (action == null) Modifier
                else Modifier.clickable(role = Role.Button, onClick = action)
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(name, 17, 650, m = Modifier.weight(1f).padding(vertical = 1.dp))
        if (status.isNotEmpty())
            Label(
                status,
                12,
                if (action == null) 500 else 650,
                if (action == null) p.dim else p.accent,
            )
    }
}

@Composable private fun Rule() = Spacer(Modifier.fillMaxWidth().height(1.dp).background(p.line))

@Composable
private fun Badge(icon: Int, tone: String = "", sz: Int = 36) {
    val tint = p.tint(icon, tone)
    Box(
        Modifier.size(sz.dp).background(tint.container(), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, tint)
    }
}

/** Shows a command in progress. The surrounding control keeps its last reported position. */
@Composable
internal fun Working(color: Color, sz: Int) =
    CircularProgressIndicator(
        Modifier.size(sz.dp).clearAndSetSemantics {},
        color = color,
        strokeWidth = 2.dp,
        trackColor = Color.Transparent,
    )

@Composable
private fun RoundButton(
    icon: Int,
    description: String,
    bg: Color,
    fg: Color,
    enabled: Boolean = true,
    busy: Boolean = false,
    click: () -> Unit,
) {
    Box(
        Modifier.size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = click)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(44.dp).background(bg, CircleShape), contentAlignment = Alignment.Center) {
            if (busy) Working(fg, 21) else Glyph(icon, fg, 21)
        }
    }
}

private val Control.known: Boolean
    get() = state != Relay.OFFLINE && state != Relay.UNKNOWN

private val Control.ready: Boolean
    get() = writable && (state == Relay.ON || state == Relay.OFF)

@Composable
private fun PowerButton(c: Control, send: (HomeAction) -> Unit) {
    val on = c.on
    val glyph =
        when (c.state) {
            Relay.UNKNOWN -> R.drawable.abode_ui_circle_help
            Relay.OFFLINE -> R.drawable.abode_ui_wifi_off
            else -> R.drawable.abode_ui_power
        }
    RoundButton(
        glyph,
        c.name + ", " + c.state.label,
        if (on) p.active else p.raised,
        when {
            on -> p.onActive
            c.state == Relay.UNKNOWN -> p.tone(Tone.UNKNOWN)
            c.state == Relay.OFFLINE -> p.tone(Tone.OFFLINE)
            else -> p.dim
        },
        c.ready,
        c.state == Relay.PENDING,
    ) {
        send(HomeAction.Power(c.id, !on))
    }
}

@Composable
private fun Energy(s: HomeView, send: (HomeAction) -> Unit) {
    if (!s.metered) return
    val wide = Wide.current
    val colors = p
    Column(
        Modifier.testTag("energyHero")
            .fillMaxWidth()
            .clip(RoundedCornerShape(21.dp))
            .background(Brush.linearGradient(listOf(colors.heroStart, colors.heroEnd)))
            .energyWaves(colors)
            .clickable(role = Role.Button) { send(HomeAction.Energy) }
            .heightIn(min = if (wide) 146.dp else 120.dp)
            .padding(
                horizontal = if (wide) 18.dp else 16.dp,
                vertical = if (wide) 17.dp else 14.dp,
            ),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Glyph(R.drawable.abode_ui_zap, p.bright)
            Spacer(Modifier.width(7.dp))
            Label("Energy today", 14, 550, Color.White, Modifier.weight(1f))
            Glyph(R.drawable.abode_ui_arrow_up_right, Color.White)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(if (Narrow.current) 0.60f else 0.51f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Label(
                        s.today,
                        if (Narrow.current || s.today.length > 5) 28 else 35,
                        700,
                        Color.White,
                    )
                    if (s.today != "—")
                        Label(" kWh", 16, 400, p.heroDim, Modifier.padding(bottom = 5.dp))
                }
                Label(s.powerLine, 12, 450, p.heroDim)
            }
            if (LocalDensity.current.fontScale < 1.45f && s.today.length < 7)
                Canvas(
                    Modifier.weight(if (Narrow.current) 0.40f else 0.49f)
                        .height(if (wide) 70.dp else 56.dp)
                        .offset(y = (-4).dp)
                ) {
                    if (s.bars.isNotEmpty()) {
                        val step = size.width / s.bars.size
                        s.bars.forEachIndexed { i, v ->
                            if (v != null && v.isFinite() && v > 0f) {
                                val h = size.height * v.coerceIn(0f, 1f)
                                drawRoundRect(
                                    if (v >= .4f) colors.bright else colors.bar,
                                    topLeft = Offset(i * step, size.height - h),
                                    size = Size(step * .67f, h),
                                    cornerRadius = CornerRadius(step * .34f),
                                    alpha = .61f + .38f * v.coerceIn(0f, 1f),
                                )
                            }
                        }
                    }
                }
        }
    }
}

@Composable
private fun Heating(s: HomeView, send: (HomeAction) -> Unit) {
    if (s.heating.isEmpty()) return
    val wide = Wide.current
    Title("Geysers & heater", "${s.heating.count{it.on}} of ${s.heating.size} on") {
        send(HomeAction.Away)
    }
    if (!Narrow.current) {
        Tiles(s.heating, Modifier.testTag("heatingRows")) { HeatingCard(it, send) }
        return
    }
    Panel(Modifier.testTag("heatingRows")) {
        s.heating.forEachIndexed { i, c ->
            if (i > 0) Rule()
            Row(
                Modifier.fillMaxWidth()
                    .clickable(role = Role.Button) { send(HomeAction.Open(c.id)) }
                    .padding(horizontal = if (wide) 14.dp else 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeviceBadge(c, send)
                Column(Modifier.weight(1f)) {
                    Label(c.name, 14, lines = 2)
                    Warning(c)
                }
                HeatingSwitch(c, send)
            }
        }
    }
}

/** Icon, switch and name. Anything outside the switch opens the device. */
@Composable
private fun HeatingCard(c: Control, send: (HomeAction) -> Unit) {
    val named = c.icon == null
    Column(
        Modifier.fillMaxSize()
            .clickable(role = Role.Button) { send(HomeAction.Open(c.id)) }
            .testTag("card-" + c.id)
            .padding(start = 13.dp, end = 13.dp, top = 6.dp, bottom = 12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DeviceBadge(c, send)
            // Without an icon the name moves up beside the switch.
            if (named) Label(c.name, 14, m = Modifier.weight(1f).padding(end = 6.dp), lines = 2)
            else Spacer(Modifier.weight(1f))
            HeatingSwitch(c, send)
        }
        if (!named) Label(c.name, 14, m = Modifier.padding(top = 3.dp), lines = 2)
        Warning(c)
    }
}

/** Holding the icon opens the icon picker. A tap opens the device, like the rest of the card. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DeviceBadge(c: Control, send: (HomeAction) -> Unit) {
    if (c.icon == null) return
    Box(
        Modifier.size(48.dp)
            .combinedClickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onLongClickLabel = "Change icon",
                onLongClick = { send(HomeAction.Icon(c.id)) },
                onClick = { send(HomeAction.Open(c.id)) },
            )
            .semantics { contentDescription = c.name + " icon" },
        contentAlignment = Alignment.CenterStart,
    ) {
        Badge(c.icon, c.tone)
    }
}

/** Offline and unknown devices show their state in words, never a switch position. */
@Composable
private fun HeatingSwitch(c: Control, send: (HomeAction) -> Unit) {
    if (c.known) {
        Toggle(c, send)
        return
    }
    val offline = c.state == Relay.OFFLINE
    val tint = p.tone(if (offline) Tone.OFFLINE else Tone.UNKNOWN)
    Row(
        Modifier.background(tint.container(), CircleShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Glyph(if (offline) R.drawable.abode_ui_wifi_off else R.drawable.abode_ui_circle_help, tint, 14)
        Label(c.state.label, 12, 600, tint)
    }
}

@Composable
private fun Warning(c: Control) {
    if (c.warning.isEmpty()) return
    val tint = p.tone(Tone.ERROR)
    Row(
        Modifier.padding(top = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.padding(top = 1.dp)) { Glyph(R.drawable.abode_ui_triangle_alert, tint, 14) }
        Label(c.warning, 12, 500, tint)
    }
}

/** The card exactly as Home draws it, without any action. */
@Composable
internal fun CardPreview(c: Control, palette: HomePalette, modifier: Modifier = Modifier) {
    CompositionLocalProvider(Palette provides palette) {
        Box(modifier.clearAndSetSemantics { contentDescription = "Preview of ${c.name}" }) {
            Panel(Modifier.height(IntrinsicSize.Min)) { HeatingCard(c) {} }
            // Covers the card so that its controls cannot be used here.
            Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures {} })
        }
    }
}

/** Two cards per row at equal heights. An odd last card takes the full width. */
@Composable
private fun Tiles(list: List<Control>, m: Modifier, content: @Composable (Control) -> Unit) {
    val gap = if (Wide.current) 10.dp else 8.dp
    Column(m.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
        list.chunked(2).forEach { pair ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                pair.forEach { c ->
                    key(c.id) { Panel(Modifier.weight(1f).fillMaxHeight()) { content(c) } }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Description(
    name: String,
    detail: String,
    click: () -> Unit,
) {
    Column(
        Modifier.weight(1f)
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = click)
            .padding(end = 4.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Label(name, if (Narrow.current) 13 else 14)
        if (detail.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            val accent = p.accent
            val line = p.status(detail)
            Text(
                buildAnnotatedString {
                    append(line)
                    if (detail.startsWith("On ·") && !detail.contains("routine"))
                        addStyle(SpanStyle(accent, fontWeight = FontWeight.Bold), 0, 2)
                },
                style =
                    TextStyle(
                        color = p.dim,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        letterSpacing = (-.1).sp,
                    ),
            )
        }
    }
}

@Composable
private fun Devices(s: HomeView, send: (HomeAction) -> Unit) {
    if (s.boards.isNotEmpty()) {
        Title("Switches", if (s.hidden > 0) "${s.hidden} hidden" else "All visible") {
            send(HomeAction.Layout)
        }
        s.boards.chunked(if (Narrow.current) 1 else 2).forEach { pair ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (Wide.current) 10.dp else 8.dp),
            ) {
                pair.forEach { b ->
                    Panel(Modifier.weight(1f).testTag("board-" + b.id)) {
                        val wide = Wide.current
                        val inline = Narrow.current || b.icon == null
                        Column(
                            Modifier.padding(horizontal = if (wide) 14.dp else 11.dp)
                                .padding(
                                    top = if (wide) 17.dp else 10.dp,
                                    bottom = if (wide) 11.dp else 2.dp,
                                )
                        ) {
                            Row(
                                Modifier.fillMaxWidth().clickable(role = Role.Button) {
                                    send(HomeAction.BoardDetails(b.id))
                                },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (b.icon != null) Badge(b.icon, b.tone)
                                if (inline)
                                    Label(
                                        b.name,
                                        14,
                                        m =
                                            Modifier.weight(1f)
                                                .padding(
                                                    start = if (b.icon == null) 0.dp else 8.dp,
                                                    end = 8.dp,
                                                ),
                                    )
                                else Spacer(Modifier.weight(1f))
                                Label(
                                    b.channels.count { it.on }.toString() +
                                        (if (b.whole) " of ${b.channels.size}" else "") +
                                        " on",
                                    12,
                                    450,
                                    if (b.channels.any { it.on }) p.accent else p.dim,
                                )
                            }
                            if (!inline)
                                Label(
                                    b.name,
                                    if (wide) 14 else 13,
                                    700,
                                    m =
                                        Modifier.fillMaxWidth()
                                            .clickable(role = Role.Button) {
                                                send(HomeAction.BoardDetails(b.id))
                                            }
                                            .padding(top = 9.dp, bottom = if (wide) 12.dp else 6.dp),
                                )
                            else Spacer(Modifier.height(8.dp))
                            if (b.channels.isEmpty())
                                TextButton(onClick = { send(HomeAction.Edit) }) { Text("Restore") }
                            if (b.whole && b.channels.isNotEmpty()) WholeButton(b, send)
                            else
                                b.channels.forEach { c ->
                                    key(c.id) {
                                        Rule()
                                        ToggleRow(c, false, send)
                                    }
                                }
                        }
                    }
                }
            }
        }
    }
    if (s.lamps.isNotEmpty() || s.routines.isNotEmpty()) Title("Lighting")
    s.lamps.forEach { lamp -> key(lamp.control.id) { LampPanel(lamp, send) } }
    s.routines.forEach { b ->
        val c = b.control
        Panel(Modifier.testTag("balcony-" + c.id)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 11.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (c.icon != null) {
                        Badge(c.icon, c.tone)
                        Spacer(Modifier.width(10.dp))
                    }
                    Description(c.name, c.detail) { send(HomeAction.Open(c.id)) }
                    PowerButton(c, send)
                }
                Spacer(Modifier.height(6.dp))
                Rule()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) {
                        send(HomeAction.Schedule(c.id))
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Glyph(R.drawable.abode_ui_sunset, p.tint(R.drawable.abode_ui_sunset), 16)
                    Label(b.evening, 12, 450, p.dim, Modifier.weight(1f).padding(start = 5.dp))
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Glyph(R.drawable.abode_ui_sunrise, p.tint(R.drawable.abode_ui_sunrise), 16)
                        Label(b.morning, 12, 450, p.dim, Modifier.padding(start = 5.dp))
                    }
                }
            }
        }
    }
}

/** Turns every visible channel off if any is on, otherwise turns them all on. */
@Composable
private fun WholeButton(b: Board, send: (HomeAction) -> Unit) {
    val on = b.channels.any { it.on }
    val busy = b.channels.any { it.state == Relay.PENDING }
    val ready = !busy && b.channels.any { it.ready }
    val offline = b.channels.all { it.state == Relay.OFFLINE }
    val ink = if (on) p.onActive else p.ink
    Row(
        Modifier.fillMaxWidth()
            .padding(bottom = 8.dp)
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (on) p.active else p.raised)
            .clickable(enabled = ready, role = Role.Button) {
                send(HomeAction.BoardPower(b.id, !on))
            }
            .semantics(mergeDescendants = true) {
                contentDescription = b.name + ", all switches"
                if (busy) stateDescription = Relay.PENDING.label
            }
            .testTag("whole-" + b.id)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            if (busy) Working(ink, 18)
            else
                Glyph(
                    if (offline) R.drawable.abode_ui_wifi_off else R.drawable.abode_ui_power,
                    ink,
                    18,
                )
        }
        Spacer(Modifier.width(8.dp))
        Label(
            when {
                offline -> "Offline"
                on -> "Turn all off"
                else -> "Turn all on"
            },
            13,
            650,
            ink,
        )
    }
}

/** The one switch used by plugs, channels and heating. */
@Composable
private fun Toggle(c: Control, send: (HomeAction) -> Unit) {
    val on = c.on
    val busy = c.state == Relay.PENDING
    Box(
        Modifier.size(48.dp)
            // A second tap while waiting must neither repeat the command nor reach the card.
            .then(if (busy) Modifier.pointerInput(Unit) { detectTapGestures {} } else Modifier)
            .semantics {
                contentDescription = c.spoken
                if (busy) stateDescription = Relay.PENDING.label
            }
            .toggleable(value = on, enabled = c.ready, role = Role.Switch) {
                send(HomeAction.Power(c.id, it))
            },
        contentAlignment = Alignment.CenterEnd,
    ) {
        Box(
            Modifier.size(36.dp, 22.dp)
                .background(
                    (if (on) p.active else p.track).copy(alpha = if (c.ready || busy) 1f else .45f),
                    CircleShape,
                )
                .padding(3.dp),
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                Modifier.size(16.dp)
                    .shadow(1.dp, CircleShape)
                    .background(if (on) p.onActive else Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (busy) Working(if (on) p.active else p.track, 12)
            }
        }
    }
}

@Composable
private fun ToggleRow(c: Control, plug: Boolean, send: (HomeAction) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (!plug && Wide.current) 49.dp else 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button) {
                send(HomeAction.Open(c.id))
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (c.icon != null && (c.custom || plug && Narrow.current)) {
                Glyph(c.icon, p.tint(c.icon, c.tone), 17)
                Spacer(Modifier.width(7.dp))
            }
            Label(
                c.name,
                if (Narrow.current) 14 else 13,
                if (plug) 700 else 400,
                m = Modifier.weight(1f).padding(vertical = if (c.custom) 6.dp else 0.dp),
            )
        }
        if (c.known) Toggle(c, send)
        else
            Label(
                c.state.label,
                12,
                500,
                p.tone(if (c.state == Relay.OFFLINE) Tone.OFFLINE else Tone.UNKNOWN),
                Modifier.widthIn(max = 78.dp),
            )
    }
}

@Composable
private fun Plugs(list: List<Control>, send: (HomeAction) -> Unit) {
    if (list.isEmpty()) return
    Title("Other plugs", if (list.size == 1) "1 device" else "${list.size} devices")
    if (!Narrow.current) {
        Tiles(list, Modifier.testTag("otherPlugs")) { c ->
            Column(
                Modifier.fillMaxHeight().padding(horizontal = 13.dp, vertical = 3.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                ToggleRow(c, true, send)
            }
        }
        return
    }
    Panel(Modifier.testTag("otherPlugs")) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) {
            list.forEachIndexed { i, c ->
                if (i > 0) Rule()
                ToggleRow(c, true, send)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LampPanel(l: Lamp, send: (HomeAction) -> Unit) {
    val c = l.control
    Panel(Modifier.testTag("lamp-" + c.id)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (c.icon != null) {
                    Badge(c.icon, c.tone)
                    Spacer(Modifier.width(10.dp))
                }
                Description(c.name, c.detail) { send(HomeAction.Open(c.id)) }
                PowerButton(c, send)
            }
            val reported = l.percent
            if (reported != null) {
                val drafts = Drafts.current
                val drag = drafts[c.id]
                val v = drag ?: reported.toFloat().coerceIn(1f, 100f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Glyph(R.drawable.abode_ui_sun, p.ink)
                    Slider(
                        value = v,
                        onValueChange = { drafts[c.id] = it },
                        enabled = c.ready,
                        modifier =
                            Modifier.weight(1f).padding(horizontal = 10.dp).semantics {
                                contentDescription = c.name + " brightness"
                            },
                        valueRange = 1f..100f,
                        onValueChangeFinished = {
                            val target = drafts.remove(c.id)
                            if (c.ready && target != null)
                                send(HomeAction.Level(c.id, target.roundToInt()))
                        },
                        thumb = {
                            Box(
                                Modifier.size(20.dp)
                                    .shadow(3.dp, CircleShape)
                                    .background(p.surface, CircleShape)
                                    .padding(3.dp)
                                    .background(p.active, CircleShape)
                            )
                        },
                        track = {
                            Box(
                                Modifier.fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(p.track)
                            ) {
                                Box(
                                    Modifier.fillMaxHeight()
                                        .fillMaxWidth((v - 1f) / 99f)
                                        .background(p.active)
                                )
                            }
                        },
                    )
                    Label("${v.roundToInt()}%", 13)
                }
            }
            l.presets.chunked(if (LocalDensity.current.fontScale > 1.35f) 1 else 3).forEach { group
                ->
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    group.forEach { preset ->
                        Row(
                            Modifier.weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(p.raised)
                                .clickable(enabled = c.ready, role = Role.Button) {
                                    send(HomeAction.Scene(c.id, preset.id))
                                }
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Glyph(preset.icon, p.tint(preset.icon), 16)
                            Spacer(Modifier.width(5.dp))
                            Label(preset.title, 12, 550)
                        }
                    }
                }
            }
        }
    }
}
