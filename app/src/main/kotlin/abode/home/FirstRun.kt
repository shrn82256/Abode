// Shared setup components, confirmed empty home and pairing recovery.
package abode.home

import abode.app.R
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class SetupRoom(val id: String, val name: String, val icon: Int = R.drawable.abode_ui_house)

data class SetupHome(
    val title: String,
    val rooms: List<SetupRoom>,
    val lastChecked: String,
    val refreshing: Boolean = false,
)

sealed interface SetupAction {
    object Add : SetupAction

    object Settings : SetupAction

    object Refresh : SetupAction

    object CreateRoom : SetupAction

    data class Room(val id: String) : SetupAction

    object Groups : SetupAction

    object Away : SetupAction
}

internal val mint = Color(0xFF86E7CB)
internal val gold = Color(0xFFFFCE84)
internal val lilac = Color(0xFFCAB6FF)
internal val ocean = Color(0xFF93CAFF)

@Composable
internal fun Copy(
    label: String,
    tint: Color,
    size: Int = 14,
    weight: Int = 550,
    m: Modifier = Modifier,
) {
    Text(
        label,
        m,
        style =
            TextStyle(
                fontSize = size.sp,
                lineHeight = (size * 1.35f).sp,
                color = tint,
                fontWeight = FontWeight(if (weight in 550..650) 700 else weight),
                letterSpacing = if (size >= 20) (-0.65).sp else (-0.1).sp,
            ),
    )
}

@Composable
internal fun ActionCircle(
    image: Int,
    name: String,
    p: HomePalette,
    enabled: Boolean = true,
    act: () -> Unit,
) {
    Box(
        Modifier.size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = act),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(44.dp).background(p.surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(image), name, Modifier.size(20.dp), if (enabled) p.ink else p.dim)
        }
    }
}

@Composable
internal fun Capsule(
    label: String,
    fill: Color,
    ink: Color,
    icon: Int? = null,
    enabled: Boolean = true,
    m: Modifier = Modifier,
    act: () -> Unit,
) {
    Row(
        m.clip(RoundedCornerShape(30.dp))
            .background(if (enabled) fill else fill.copy(alpha = .38f))
            .clickable(enabled = enabled, role = Role.Button, onClick = act)
            .heightIn(min = 48.dp)
            .padding(horizontal = 17.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(18.dp), ink)
            Spacer(Modifier.width(6.dp))
        }
        Copy(label, ink, 14, 650)
    }
}

@Composable
private fun Welcome(p: HomePalette, add: () -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(21.dp))
            .background(Brush.linearGradient(listOf(p.heroStart, p.heroEnd)))
            .testTag("setupWelcome")
    ) {
        val showArt = maxWidth >= 330.dp && LocalDensity.current.fontScale <= 1.14f
        if (showArt)
            Image(
                painterResource(R.drawable.abode_ui_welcome),
                null,
                Modifier.width(143.dp).aspectRatio(164f / 156).align(Alignment.BottomEnd),
            )
        Column(
            Modifier.padding(
                start = 18.dp,
                end = if (showArt) 138.dp else 18.dp,
                top = 21.dp,
                bottom = 21.dp,
            )
        ) {
            Copy("Welcome home", Color.White, 21, 700)
            Spacer(Modifier.height(5.dp))
            Copy("Start with a smart plug, switch, or bulb.", Color(0xFFE0F4EF), 14, 400)
            Spacer(Modifier.height(21.dp))
            Capsule("Add device", p.bright, Color(0xFF133632), R.drawable.abode_ui_plus, act = add)
        }
    }
}

internal fun setupBadge(tint: Color): Color {
    val ink =
        when (tint) {
            mint -> Color(0xFF007E6E)
            gold -> Color(0xFFA35A00)
            ocean -> Color(0xFF1D64A6)
            else -> Color(0xFF7450B1)
        }
    return ink.copy(alpha = .14f).compositeOver(Color.White)
}

@Composable
fun AbodeSetupRow(
    p: HomePalette,
    icon: Int,
    title: String,
    tint: Color,
    subtitle: String = "",
    divider: Boolean = false,
    tail: Int = R.drawable.abode_ui_chevron_right,
    act: () -> Unit,
) {
    if (divider)
        Spacer(
            Modifier.padding(start = 62.dp, end = 14.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(p.line)
        )
    Row(
        Modifier.fillMaxWidth()
            .clickable(role = Role.Button, onClick = act)
            .heightIn(min = if (divider) 59.dp else 60.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val dark = p.ink.red > p.bg.red
        Box(
            Modifier.size(36.dp)
                .background(
                    if (dark) tint.copy(alpha = .15f) else setupBadge(tint),
                    RoundedCornerShape(12.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(icon),
                null,
                Modifier.size(19.dp),
                if (dark) tint
                else
                    when (tint) {
                        mint -> Color(0xFF007E6E)
                        gold -> Color(0xFFA35A00)
                        ocean -> Color(0xFF1D64A6)
                        else -> Color(0xFF7450B1)
                    },
            )
        }
        Column(Modifier.padding(horizontal = 12.dp).weight(1f)) {
            Copy(
                title,
                p.ink,
                if (LocalConfiguration.current.screenWidthDp < 348 && title.length > 28) 13 else 14,
            )
            if (subtitle.isNotBlank()) Copy(subtitle, p.dim, 12, 400)
        }
        Icon(
            painterResource(tail),
            null,
            Modifier.size(18.dp),
            if (tail == R.drawable.abode_ui_circle_check) if (dark) mint else p.active else p.dim,
        )
    }
}

@Composable
private fun RoomBlock(s: SetupHome, p: HomePalette, send: (SetupAction) -> Unit) {
    Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Copy("Rooms", p.ink, 17, 650, Modifier.weight(1f))
        Box(
            Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) {
                send(SetupAction.CreateRoom)
            },
            contentAlignment = Alignment.Center,
        ) {
            Copy("+ Add room", if (p.bg.red < .5f) mint else p.active, 12, 650)
        }
    }
    if (s.rooms.isNotEmpty())
        Column(Modifier.clip(RoundedCornerShape(21.dp)).background(p.surface)) {
            s.rooms.forEachIndexed { i, r ->
                AbodeSetupRow(
                    p,
                    r.icon,
                    r.name,
                    when (r.icon) {
                        R.drawable.abode_ui_cooking_pot -> gold
                        R.drawable.abode_ui_bed_double -> lilac
                        else -> mint
                    },
                    divider = i > 0,
                ) {
                    send(SetupAction.Room(r.id))
                }
            }
        }
}

@Composable
private fun Shortcuts(p: HomePalette, send: (SetupAction) -> Unit) {
    Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
        Copy("Shortcuts", p.ink, 17, 650)
    }
    Column(Modifier.clip(RoundedCornerShape(21.dp)).background(p.surface)) {
        AbodeSetupRow(p, R.drawable.abode_ui_layers, "Groups & scenes", ocean) {
            send(SetupAction.Groups)
        }
        AbodeSetupRow(p, R.drawable.abode_ui_shield_check, "Away check", mint, divider = true) {
            send(SetupAction.Away)
        }
    }
}

// Only for a confirmed empty inventory in the selected home. A failed fetch is never empty.
@Composable
fun AbodeFirstRun(
    s: SetupHome,
    send: (SetupAction) -> Unit,
    modifier: Modifier = Modifier,
    p: HomePalette = abodePalette(isSystemInDarkTheme()),
    notices: @Composable () -> Unit = {},
) {
    val hinge = abode.LocalHinge.current
    val scroll = rememberScrollState()
    BoxWithConstraints(
        modifier.fillMaxSize().background(p.bg),
        contentAlignment = Alignment.TopCenter,
    ) {
        val narrow = maxWidth < 348.dp
        val wide =
            hinge != null ||
                maxWidth >= 676.dp && maxWidth.value / LocalDensity.current.fontScale >= 580
        val pad = if (wide) 22.dp else if (maxWidth < 348.dp) 11.dp else 14.dp
        Column(
            Modifier.widthIn(
                    max = if (hinge == null) 940.dp else androidx.compose.ui.unit.Dp.Infinity
                )
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(horizontal = pad)
                .padding(bottom = 22.dp)
                .testTag("emptyHome")
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = if (wide) 84.dp else 73.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Copy(s.title, p.ink, if (wide) 25 else if (narrow) 20 else 23, 700)
                    Copy(
                        if (s.refreshing) "Checking devices…" else "No devices added",
                        p.dim,
                        12,
                        400,
                    )
                }
                ActionCircle(R.drawable.abode_ui_sliders_horizontal, "Home settings", p) {
                    send(SetupAction.Settings)
                }
                Spacer(Modifier.width(4.dp))
                ActionCircle(R.drawable.abode_ui_refresh_cw, "Refresh devices", p, !s.refreshing) {
                    send(SetupAction.Refresh)
                }
            }
            notices()
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(hinge?.second ?: 24.dp)) {
                    Column(
                        if (hinge == null) Modifier.weight(1f)
                        else Modifier.width(hinge.first - hinge.second / 2 - pad)
                    ) {
                        Welcome(p) { send(SetupAction.Add) }
                        Shortcuts(p, send)
                    }
                    Column(Modifier.weight(1f)) { RoomBlock(s, p, send) }
                }
            } else {
                Welcome(p) { send(SetupAction.Add) }
                RoomBlock(s, p, send)
                Shortcuts(p, send)
            }
            if (s.lastChecked.isNotBlank())
                Copy(s.lastChecked, p.dim, 12, 400, Modifier.padding(top = 16.dp))
        }
    }
}

// Render only inside the current pairing session. The host owns navigation and SDK calls.
@Composable
fun PairingRecovery(
    checking: Boolean,
    checkDevices: () -> Unit,
    showDetails: () -> Unit,
    modifier: Modifier = Modifier,
    p: HomePalette = abodePalette(isSystemInDarkTheme()),
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(21.dp))
            .background(p.surface)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
            .testTag("pairingRecovery")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        ) {
            Icon(
                painterResource(R.drawable.abode_ui_clock3),
                null,
                Modifier.size(21.dp),
                if (p.ink.red > p.bg.red) gold else Color(0xFF934B00),
            )
            Spacer(Modifier.width(9.dp))
            Copy("Pairing timed out", p.ink, 17, 650)
        }
        Spacer(Modifier.height(7.dp))
        Copy(
            "The device may already be connected. Check your devices before trying again.",
            p.dim,
            14,
            400,
            Modifier.heightIn(min = 40.dp),
        )
        Spacer(Modifier.height(13.dp))
        Capsule(
            if (checking) "Checking devices…" else "Check devices",
            p.active,
            p.onActive,
            R.drawable.abode_ui_refresh_cw,
            !checking,
            Modifier.fillMaxWidth(),
            checkDevices,
        )
        Box(
            Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = showDetails),
            contentAlignment = Alignment.Center,
        ) {
            Copy("Troubleshooting", p.dim, 13, 600)
        }
    }
}
