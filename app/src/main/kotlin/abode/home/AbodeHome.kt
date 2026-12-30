// Native Abode dashboard, adapted from the supplied UI repair source.
package abode.home

import abode.app.R
import androidx.compose.foundation.*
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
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
    val icon: Int = R.drawable.abode_ui_plug,
    val writable: Boolean = true,
    val spoken: String = name,
)

data class Board(
    val id: String,
    val name: String,
    val icon: Int,
    val channels: List<Control>,
    val warm: Boolean = false,
)

data class Preset(val id: String, val title: String, val icon: Int)

data class Lamp(
    val control: Control,
    val percent: Int?,
    val presets: List<Preset>,
    val shade: Color = Color(0xFFFFCF88),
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
)

sealed interface HomeAction {
    object Add : HomeAction

    object Edit : HomeAction

    object Away : HomeAction

    object Layout : HomeAction

    data class BoardDetails(val id: String) : HomeAction

    object Energy : HomeAction

    object Refresh : HomeAction

    data class Schedule(val id: String) : HomeAction

    data class Open(val id: String) : HomeAction

    data class Power(val id: String, val desiredOn: Boolean) : HomeAction

    data class Level(val id: String, val percent: Int) : HomeAction

    data class Scene(val id: String, val presetId: String) : HomeAction
}

data class HomePalette(
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val dim: Color,
    val line: Color,
    val active: Color,
    val track: Color,
    val badge: Color,
    val onActive: Color = Color.White,
    val heroStart: Color = Color(0xFF103B3A),
    val heroEnd: Color = Color(0xFF236665),
    val bright: Color = Color(0xFFDCFFA3),
    val bar: Color = Color(0xFF80DACE),
)

fun abodePalette(dark: Boolean) =
    if (dark)
        HomePalette(
            Color(0xFF121718),
            Color(0xFF1F2729),
            Color(0xFFF0F6F6),
            Color(0xFFABC0C3),
            Color(0xFF323F41),
            Color(0xFF138273),
            Color(0xFF4C5B60),
            Color(0xFF163F38),
        )
    else
        HomePalette(
            Color(0xFFF0F3F5),
            Color.White,
            Color(0xFF192629),
            Color(0xFF5E7075),
            Color(0xFFECF0F1),
            Color(0xFF007E6E),
            Color(0xFFD9E0E3),
            Color(0xFFDFF6ED),
        )

// Call only when the existing app selected system/custom accents.
fun HomePalette.withAccent(c: ColorScheme) =
    copy(
        active = c.primary,
        onActive = c.onPrimary,
        badge = c.primaryContainer,
        heroStart = lerp(Color.Black, c.primary, .28f),
        heroEnd = lerp(Color.Black, c.primary, .55f),
        bright = lerp(c.tertiary, Color.White, .72f),
        bar = lerp(c.primary, Color.White, .52f),
    )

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
    var expanded by rememberSaveable { mutableStateOf(false) }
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
                    RoundButton(R.drawable.abode_ui_plus, "Add device", p.ink, p.surface) {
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
                            Heating(state, send)
                            Plugs(state.other, true, send) {}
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
                        Heating(state, send)
                        Devices(state, send)
                        val onlyPlugs =
                            state.heating.isEmpty() &&
                                state.boards.isEmpty() &&
                                state.lamps.isEmpty() &&
                                state.routines.isEmpty()
                        Plugs(state.other, expanded || onlyPlugs, send, onlyPlugs) {
                            expanded = !expanded
                        }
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
) {
    Text(
        s,
        modifier = m,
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
                if (action == null) p.dim else if (p.bg.red < .5f) mint else p.active,
            )
    }
}

@Composable private fun Rule() = Spacer(Modifier.fillMaxWidth().height(1.dp).background(p.line))

@Composable
private fun Badge(icon: Int, bg: Color, fg: Color, sz: Int = 36) {
    Box(
        Modifier.size(sz.dp).background(bg, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, fg)
    }
}

@Composable
private fun RoundButton(
    icon: Int,
    description: String,
    bg: Color,
    fg: Color,
    enabled: Boolean = true,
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
            Glyph(icon, fg, 21)
        }
    }
}

private val Control.ready: Boolean
    get() = writable && (state == Relay.ON || state == Relay.OFF)

@Composable
private fun PowerButton(c: Control, send: (HomeAction) -> Unit) {
    val on = c.state == Relay.ON
    val glyph =
        when (c.state) {
            Relay.UNKNOWN -> R.drawable.abode_ui_circle_help
            Relay.PENDING -> R.drawable.abode_ui_clock3
            Relay.OFFLINE -> R.drawable.abode_ui_wifi_off
            else -> R.drawable.abode_ui_power
        }
    RoundButton(
        glyph,
        c.name + ", " + c.state.label,
        if (on) p.active else p.bg,
        if (on) p.onActive else p.dim,
        c.ready,
    ) {
        send(HomeAction.Power(c.id, !on))
    }
}

@Composable
private fun Heating(s: HomeView, send: (HomeAction) -> Unit) {
    if (s.heating.isEmpty()) return
    val wide = Wide.current
    val colors = p
    Column(
        Modifier.testTag("heatingHero")
            .fillMaxWidth()
            .clip(RoundedCornerShape(21.dp))
            .background(Brush.linearGradient(listOf(colors.heroStart, colors.heroEnd)))
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color(0x0c07242b), Color(0xbd0c262c))
                )
            )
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
            Label("Heating today", 14, 550, Color.White, Modifier.weight(1f))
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
                        Label(" kWh", 16, 400, Color(0xFFC8E1DA), Modifier.padding(bottom = 5.dp))
                }
                Label(s.powerLine, 12, 450, Color(0xFFBED9D6))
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
    Title("Geysers & heater", "${s.heating.count{it.state==Relay.ON}} of ${s.heating.size} on") {
        send(HomeAction.Away)
    }
    Panel(Modifier.testTag("heatingRows")) {
        Column(
            Modifier.padding(
                horizontal = if (wide) 14.dp else 12.dp,
                vertical = if (wide) 4.dp else 4.dp,
            )
        ) {
            s.heating.forEachIndexed { i, c ->
                if (i > 0) Rule()
                Row(
                    Modifier.heightIn(min = if (wide) 67.dp else 58.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!Narrow.current) {
                        Badge(
                            c.icon,
                            if (c.state == Relay.ON) p.badge else p.bg,
                            if (c.state == Relay.ON) if (p.bg.red < .5f) mint else p.active
                            else p.dim,
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Description(
                        c.name,
                        listOf(c.state.label, c.detail)
                            .filter { it.isNotEmpty() }
                            .joinToString(" · "),
                    ) {
                        send(HomeAction.Open(c.id))
                    }
                    PowerButton(c, send)
                }
            }
        }
    }
}

@Composable
private fun RowScope.Description(name: String, detail: String, click: () -> Unit) {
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
            val accent = if (p.bg.red < .5f) mint else p.active
            Text(
                buildAnnotatedString {
                    append(detail)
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
                                Badge(
                                    b.icon,
                                    if (b.warm)
                                        if (p.bg.red < .5f) Color(0xFF523F28) else Color(0xFFFFF0D9)
                                    else if (p.bg.red < .5f) Color(0xFF453A55)
                                    else Color(0xFFF1EBFF),
                                    if (b.warm) if (p.bg.red < .5f) gold else Color(0xFFAD6205)
                                    else if (p.bg.red < .5f) lilac else Color(0xFF7758B8),
                                    36,
                                )
                                if (Narrow.current)
                                    Label(
                                        b.name,
                                        14,
                                        m = Modifier.weight(1f).padding(horizontal = 8.dp),
                                    )
                                else Spacer(Modifier.weight(1f))
                                Label("${b.channels.count{it.state==Relay.ON}} on", 12, 450, p.dim)
                            }
                            if (!Narrow.current)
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
                    Badge(
                        R.drawable.abode_ui_sunset,
                        if (p.bg.red < .5f) Color(0xFF523F28) else Color(0xFFFFF0D9),
                        if (p.bg.red < .5f) gold else Color(0xFFAD6205),
                    )
                    Spacer(Modifier.width(10.dp))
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
                    Glyph(R.drawable.abode_ui_sunset, p.dim, 16)
                    Label(b.evening, 12, 450, p.dim, Modifier.weight(1f).padding(start = 5.dp))
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Glyph(R.drawable.abode_ui_sunrise, p.dim, 16)
                        Label(b.morning, 12, 450, p.dim, Modifier.padding(start = 5.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(c: Control, plug: Boolean, send: (HomeAction) -> Unit) {
    val on = c.state == Relay.ON
    val known = c.state == Relay.ON || c.state == Relay.OFF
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
            if (plug) {
                Glyph(R.drawable.abode_ui_plug, p.dim, 17)
                Spacer(Modifier.width(7.dp))
            }
            Label(
                c.name,
                if (Narrow.current) 14 else 13,
                if (plug) 700 else 400,
                m = Modifier.weight(1f),
            )
        }
        if (known)
            Box(
                Modifier.size(48.dp)
                    .semantics { contentDescription = c.spoken }
                    .toggleable(value = on, enabled = c.ready, role = Role.Switch) {
                        send(HomeAction.Power(c.id, it))
                    },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    Modifier.size(36.dp, 22.dp)
                        .background(
                            (if (on) p.active else p.track).copy(alpha = if (c.ready) 1f else .45f),
                            CircleShape,
                        )
                        .padding(3.dp),
                    contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Box(
                        Modifier.size(16.dp)
                            .shadow(1.dp, CircleShape)
                            .background(if (on) p.onActive else Color.White, CircleShape)
                    )
                }
            }
        else Label(c.state.label, 12, 500, p.dim, Modifier.widthIn(max = 78.dp))
    }
}

@Composable
private fun Plugs(
    list: List<Control>,
    expanded: Boolean,
    send: (HomeAction) -> Unit,
    only: Boolean = false,
    expand: () -> Unit,
) {
    if (list.isEmpty()) return
    if (Wide.current || only) Title("Other plugs", "${list.size} devices")
    else
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(15.dp))
                .background(p.surface)
                .clickable(role = Role.Button, onClick = expand)
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label("Other plugs (${list.size})", 13, 550, m = Modifier.weight(1f))
            Glyph(
                if (expanded) R.drawable.abode_ui_chevron_up else R.drawable.abode_ui_chevron_down,
                p.ink,
            )
        }
    if (expanded)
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
                Badge(R.drawable.abode_ui_lamp_floor, l.shade, Color(0xFF37291E))
                Spacer(Modifier.width(10.dp))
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
                                .background(p.bg)
                                .clickable(enabled = c.ready, role = Role.Button) {
                                    send(HomeAction.Scene(c.id, preset.id))
                                }
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Glyph(preset.icon, if (p.bg.red < .5f) mint else p.active, 16)
                            Spacer(Modifier.width(5.dp))
                            Label(preset.title, 12, 550)
                        }
                    }
                }
            }
        }
    }
}
