// Resizable single activity, palette, hinge-aware viewport and navigation.
@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package abode

import abode.home.*
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import androidx.window.layout.*
import java.time.*

class MainActivity : ComponentActivity() {
    private val model: HomeModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by model.session.collectAsStateWithLifecycle()
            val features = remember { WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this) }
            val layout by features.collectAsStateWithLifecycle(null)
            val hinge =
                layout?.displayFeatures?.filterIsInstance<FoldingFeature>()?.firstOrNull {
                    it.isSeparating || it.occlusionType == FoldingFeature.OcclusionType.FULL
                }
            val prefs = model.prefs
            val theme = prefs["theme"] ?: "System"
            val dark =
                theme == "Dark" || theme == "AMOLED" || theme == "System" && isSystemInDarkTheme()
            val dynamic = Build.VERSION.SDK_INT >= 31 && prefs["dynamic"] == "true"
            val palette =
                when {
                    dynamic && Build.VERSION.SDK_INT >= 31 ->
                        if (dark) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
                    dark ->
                        darkColorScheme(
                            primary = Color(0xff65dbc6),
                            background = Color(0xff111819),
                            surface = Color(0xff202829),
                            onSurface = Color(0xffedf5f5),
                            onBackground = Color(0xffedf5f5),
                            onSurfaceVariant = Color(0xffb4c6cb),
                            outlineVariant = Color(0xff344244),
                        )
                    else ->
                        lightColorScheme(
                            primary = Color(0xff007d70),
                            background = Color(0xffeff3f5),
                            surface = Color.White,
                            onSurface = Color(0xff172629),
                            onBackground = Color(0xff172629),
                            onSurfaceVariant = Color(0xff50666e),
                            outlineVariant = Color(0xffe1e8eb),
                        )
                }
            val accent =
                if (dynamic) palette.primary else hex(prefs["accent"].orEmpty()) ?: palette.primary
            val primary =
                if (dark && accent.luminance() < 0.25f) lerp(accent, Color.White, .55f)
                else if (!dark && accent.luminance() > .18f) lerp(accent, Color.Black, .60f)
                else accent
            val baseScheme =
                palette.copy(
                    primary = primary,
                    onPrimary = if (primary.luminance() > .18f) Color.Black else Color.White,
                    background =
                        when {
                            theme == "AMOLED" -> Color.Black
                            dynamic ->
                                lerp(
                                    palette.background,
                                    palette.onBackground,
                                    if (dark) .01f else .05f,
                                )
                            else -> palette.background
                        },
                    surface =
                        when {
                            theme == "AMOLED" -> Color(0xff101414)
                            dynamic && dark -> palette.surfaceContainerHigh
                            dynamic -> palette.surfaceContainerLowest
                            else -> palette.surface
                        },
                    outlineVariant = lerp(palette.surface, palette.onSurface, .12f),
                )
            val original = abodePalette(dark)
            val adjusted =
                if (dynamic || "accent" in prefs) original.withAccent(baseScheme) else original
            val design =
                adjusted.copy(
                    bg = if (dynamic || theme == "AMOLED") baseScheme.background else original.bg,
                    surface =
                        if (dynamic || theme == "AMOLED") baseScheme.surface else original.surface,
                    dim = if (dynamic) baseScheme.onSurfaceVariant else original.dim,
                    ink = if (dynamic) baseScheme.onSurface else original.ink,
                    line = if (dynamic) baseScheme.outlineVariant else original.line,
                )
            val scheme =
                baseScheme.copy(
                    background = design.bg,
                    surface = design.surface,
                    onSurface = design.ink,
                    onBackground = design.ink,
                    onSurfaceVariant = design.dim,
                    outlineVariant = design.line,
                    primary =
                        if (dark && !dynamic && "accent" !in prefs) Color(0xff86e7cb)
                        else design.active,
                    onPrimary =
                        if (dark && !dynamic && "accent" !in prefs) Color(0xff143932)
                        else design.onActive,
                )
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView)
                    .isAppearanceLightStatusBars = !dark
            }
            LifecycleResumeEffect(Unit) {
                model.refresh()
                onPauseOrDispose {}
            }
            MaterialTheme(colorScheme = scheme) {
                CompositionLocalProvider(
                    LocalModel provides model,
                    LocalSession provides state,
                    LocalDesign provides design,
                ) {
                    Surface(Modifier.fillMaxSize(), color = scheme.background) {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val density = LocalDensity.current
                            val bounds = hinge?.bounds
                            val vertical = hinge?.orientation == FoldingFeature.Orientation.VERTICAL
                            val split =
                                if (vertical && bounds != null)
                                    with(density) { bounds.centerX().toDp() }
                                else null
                            val top =
                                if (!vertical && bounds != null)
                                    with(density) { bounds.bottom.toDp() }
                                else 0.dp
                            val side =
                                if (split != null && split > maxWidth / 2) 0.dp
                                else if (split != null) with(density) { bounds!!.right.toDp() }
                                else 0.dp
                            val end =
                                if (side == 0.dp && split != null)
                                    maxWidth - with(density) { bounds!!.left.toDp() }
                                else 0.dp
                            val posture = currentWindowAdaptiveInfo().windowPosture
                            val showBoth =
                                !posture.isTabletop &&
                                    split != null &&
                                    state.stage == "Home" &&
                                    model.loaded &&
                                    split >= 340.dp &&
                                    maxWidth - split >= 340.dp &&
                                    density.fontScale <= 1.2f
                            val gap =
                                if (showBoth) with(density) { bounds!!.width().toDp() + 20.dp }
                                else 0.dp
                            val modifier =
                                if (showBoth) Modifier
                                else Modifier.absolutePadding(left = side, right = end, top = top)
                            Box(
                                modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                                    .imePadding(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                CompositionLocalProvider(
                                    LocalHinge provides if (showBoth) (split!! to gap) else null
                                ) {
                                    key(state.scope) {
                                        if (state.stage == "Home" && model.loaded) AppNavigation()
                                        else Onboarding()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

val LocalDesign = staticCompositionLocalOf { abodePalette(false) }
val LocalModel = staticCompositionLocalOf<HomeModel> { error("No model") }
val LocalSession = compositionLocalOf<Session> { error("No session") }
val LocalHinge = compositionLocalOf<Pair<DpUnit, DpUnit>?> { null }

typealias DpUnit = androidx.compose.ui.unit.Dp

val LocalOpen =
    staticCompositionLocalOf<(String, String) -> Unit> { { _, _ -> error("No navigation") } }
val LocalBack = staticCompositionLocalOf<() -> Unit> { { error("No navigation") } }
val vm
    @Composable get() = LocalModel.current
val home
    @Composable get() = LocalSession.current
val colors
    @Composable get() = MaterialTheme.colorScheme
val icons
    get() = Icons.Outlined

fun hex(value: String): Color? =
    value
        .removePrefix("#")
        .takeIf { it.matches(Regex("[0-9a-fA-F]{6}")) }
        ?.let { Color(0xff000000L + it.toLong(16)) }

@Composable
private fun AppNavigation() {
    val nav = rememberNavController()
    val m = vm
    val open: (String, String) -> Unit = { page, key ->
        if (page == "Home") {
            nav.popBackStack("Home/-", false)
        } else {
            val item = key.ifBlank { "-" }
            val current = nav.currentBackStackEntry
            // Keep the list on the stack when a detail uses the same route pattern.
            if (
                current?.destination?.route != "$page/{item}" ||
                    current.arguments?.getString("item") != item
            ) {
                if (page == "Add") m.enterPairing() else if (m.pairing != null) m.exitPairing()
                nav.navigate("$page/" + android.net.Uri.encode(item))
            }
        }
    }
    CompositionLocalProvider(
        LocalOpen provides open,
        LocalBack provides
            {
                if (m.pairing != null) m.exitPairing()
                nav.popBackStack()
                Unit
            },
    ) {
        NavHost(navController = nav, startDestination = "Home/-") {
            listOf(
                    "Home",
                    "Settings",
                    "Device",
                    "Energy",
                    "Lamp",
                    "Schedule",
                    "Add",
                    "Groups",
                    "Appearance",
                    "Account",
                    "Switches",
                    "Away",
                    "Rooms",
                    "Zone",
                    "Alerts",
                    "Threshold",
                    "Choose",
                    "All",
                    "Channel",
                    "DeviceSettings",
                    "Details",
                    "Widgets",
                    "Diagnostics",
                    "Privacy",
                    "About",
                    "Manage",
                    "SignOut",
                    "Notifications",
                    "Location",
                    "Help",
                    "Advanced",
                    "Results",
                    "Confirm",
                    "Recovery",
                )
                .forEach { page ->
                    composable("$page/{item}") { entry ->
                        val key = entry.arguments?.getString("item").orEmpty()
                        val device = m.controls.find { it.key == key }
                        if (page == "Home") Dashboard()
                        else if (page == "Add") {
                            val flow = m.pairing
                            if (flow != null) key(flow.sessionId) { AddDevice(flow) }
                            else
                                LaunchedEffect(entry) {
                                    if (nav.currentBackStackEntry == entry) m.enterPairing()
                                }
                        } else FeaturePage(page, key, device)
                    }
                }
        }
    }
}

@Composable
fun Notices(showOutcomes: Boolean = true) {
    val m = vm
    if (m.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    val notice = m.message.ifBlank { home.message }
    if (notice.isNotBlank())
        Panel {
            Text(notice)
            TextButton(onClick = m::dismiss) { Text("Dismiss") }
        }
    if (showOutcomes && m.outcomes.any { it.value != "Reported" })
        Panel {
            m.outcomes
                .filterValues { it != "Reported" }
                .forEach { (key, reason) ->
                    Text(
                        (m.controls.find { it.key == key }?.title ?: "Missing device") +
                            " · " +
                            reason,
                        color = colors.error,
                    )
                }
            Wrap {
                if (m.failed.isNotEmpty()) Act("Retry failed") { m.retry() }
                Act("Clear") { m.outcomes.clear() }
            }
        }
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(21.dp))
            .background(colors.surface)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        content = content,
    )
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, fontSize = 13.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant)

@Composable
fun Title(text: String, side: String = "") {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            Modifier.weight(1f).semantics { heading() },
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
        )
        if (side.isNotEmpty()) Note(side, Modifier.widthIn(max = 132.dp))
    }
}

@Composable
fun Strong(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 19.sp)

@Composable
fun Round(
    icon: ImageVector,
    desc: String,
    bg: Color,
    fg: Color,
    enabled: Boolean = true,
    click: () -> Unit,
) {
    IconButton(
        onClick = click,
        enabled = enabled,
        modifier = Modifier.size(48.dp).background(bg, CircleShape),
    ) {
        Icon(icon, desc, tint = fg, modifier = Modifier.size(23.dp))
    }
}

@Composable
fun Wrap(content: @Composable FlowRowScope.() -> Unit) =
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )

@Composable
fun Act(text: String, selected: Boolean = false, enabled: Boolean = true, click: () -> Unit) {
    if (selected)
        Button(
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = LocalDesign.current.active,
                    contentColor = LocalDesign.current.onActive,
                ),
            onClick = click,
            enabled = enabled,
            contentPadding = PaddingValues(horizontal = 15.dp),
        ) {
            Text(text)
        }
    else
        OutlinedButton(
            onClick = click,
            enabled = enabled,
            contentPadding = PaddingValues(horizontal = 14.dp),
        ) {
            Text(text)
        }
}

@Composable
fun Field(label: String, value: String, secret: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value,
        onValueChange = { onChange(it.take(128)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        visualTransformation =
            if (secret) PasswordVisualTransformation() else VisualTransformation.None,
    )
}

@Composable
fun Check(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Box(
            Modifier.size(36.dp, 22.dp)
                .background(
                    if (value) LocalDesign.current.active else LocalDesign.current.track,
                    CircleShape,
                )
                .padding(3.dp),
            contentAlignment = if (value) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(Modifier.size(16.dp).background(Color.White, CircleShape))
        }
    }
}
