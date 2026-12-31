// Searchable icon and icon colour picker for one device, switch channel or group.
@file:OptIn(ExperimentalLayoutApi::class)

package abode

import abode.home.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val ALL = "All"
private const val FREQUENT = "Frequently used"

/** Position of the search field in the single-column grid. */
private const val SEARCH_ROW = 3

/** The thing being customised. [glyph] is its automatic icon. */
private class Subject(
    val name: String,
    val glyph: String,
    val relay: Relay,
    val on: Boolean,
    val suggested: List<String>,
)

private val LIGHTS =
    listOf("bulb", "ceiling-light", "downlight", "cove-light", "led-strip", "floor-lamp") +
        listOf("table-lamp", "pendant-light", "decorative-lights", "outdoor-light")

private fun suggestions(c: Control, board: Boolean) =
    when {
        board -> listOf("switchboard", "bedroom", "kitchen", "living-room", "bathroom", "study")
        c.kind == Kind.LAMP || c.balcony -> LIGHTS
        c.kind == Kind.BOARD ->
            listOf("switch", "ceiling-light", "downlight", "cove-light", "ceiling-fan") +
                listOf("exhaust-fan", "power-socket", "tube-light")
        c.heating -> listOf("geyser", "water-heater", "shower", "hot-water", "room-heater", "radiator")
        else ->
            listOf("smart-plug", "power-socket", "television", "computer", "air-conditioner") +
                listOf("charger", "router", "generic")
    }

private fun subject(m: HomeModel, target: String): Subject? {
    fun power(items: List<Control>): Pair<Relay, Boolean> {
        val on = items.any { it.current == true }
        return when {
            items.any { it.key in m.pending } -> Relay.PENDING
            on -> Relay.ON
            items.none { it.online } -> Relay.OFFLINE
            items.any { it.current == null } -> Relay.UNKNOWN
            else -> Relay.OFF
        } to on
    }
    val channels = m.controls.filter { it.device == target && it.kind == Kind.BOARD }
    val one = m.controls.find { it.key == target }
    val group =
        if (target == FLOWER) m.lamps
        else m.prefs[target]?.split(",")?.let { keys -> m.controls.filter { it.key in keys } }
    return when {
        one != null ->
            power(listOf(one)).let { (state, on) ->
                Subject(one.title, one.glyph, state, on, suggestions(one, false))
            }
        channels.isNotEmpty() -> {
            val c = channels.first()
            val (state, on) = power(channels.filterNot { it.hidden }.ifEmpty { channels })
            val name = c.board.ifBlank { c.room }
            Subject(name.ifBlank { "Switchboard" }, roomGlyph(name), state, on, suggestions(c, true))
        }
        group != null && (target == FLOWER && group.isNotEmpty() || target.startsWith("group:")) -> {
            val (state, on) = power(group)
            Subject(
                if (target == FLOWER) "Flower Lamp" else target.substringAfter(':'),
                if (target == FLOWER) "LampFloor" else "Layers",
                state,
                on,
                listOf("layers") + LIGHTS,
            )
        }
        else -> null
    }
}

/** One selectable cell. A device match borrows that device's icon and shows its name. */
private class Cell(val icon: DeviceIcon, val label: String = icon.label)

private class Section(val title: String, val cells: List<Cell>)

private fun sections(m: HomeModel, s: Subject, query: String, filter: String): List<Section> {
    fun of(title: String, icons: List<DeviceIcon>) = Section(title, icons.map { Cell(it) })
    if (query.isNotBlank()) {
        // Name matches show what each device uses now and imply nothing about what it is.
        val named =
            m.controls
                .filter { it.title.contains(query.trim(), true) }
                .mapNotNull { c ->
                    val res = m.prefs.look(c).res ?: glyphId(c.glyph)
                    IconLibrary.of(res)?.let { Cell(it, c.title) }
                }
        return listOf(
            Section("Your devices", named),
            of("Icons", IconLibrary.search(query)),
        )
    }
    val frequent =
        listOf(
            of("Recently used", m.prefs.recentIcons),
            of("Recommended", IconLibrary.recommended(s.name, s.suggested)),
        )
    fun category(name: String) = of(name, IconLibrary.all.filter { it.category == name })
    return when (filter) {
        ALL -> frequent + IconLibrary.categories.map(::category)
        FREQUENT -> frequent
        else -> listOf(category(filter))
    }
}

@Composable
internal fun IconPage(target: String) {
    val m = vm
    val s = subject(m, target)
    if (s == null) {
        Unavailable()
        return
    }
    val leave = LocalBack.current
    val p = LocalDesign.current
    val saved = remember(target) { m.prefs.iconChoice(target) }
    var icon by rememberSaveable(target) { mutableStateOf(saved.icon) }
    var hidden by rememberSaveable(target) { mutableStateOf(saved.hidden) }
    var colour by rememberSaveable(target) { mutableStateOf(saved.colour) }
    var hex by rememberSaveable(target) { mutableStateOf(saved.hex) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(ALL) }
    val choice = IconChoice(icon, hidden, colour, hex)
    val look = choice.look(s.glyph)
    val invalid = colour == IconColour.CUSTOM.id && hex(hex) == null
    val groups = sections(m, s, query, filter).filter { it.cells.isNotEmpty() }
    fun pick(id: String) {
        icon = id
        hidden = false
    }
    val preview: @Composable () -> Unit = {
        CardPreview(
            abode.home.Control(
                target,
                s.name,
                s.relay,
                icon = look.res,
                on = s.on,
                tone = look.tone,
            ),
            p,
            Modifier.widthIn(max = 220.dp).testTag("iconPreview"),
        )
    }
    val modes: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val automatic = !hidden && icon.isEmpty() && colour.isEmpty()
            Choice("Reset to automatic", automatic, p, Modifier.weight(1f)) {
                pick("")
                colour = ""
                hex = ""
            }
            Choice("Hide icon", hidden, p, Modifier.weight(1f)) { hidden = !hidden }
        }
    }
    val colours: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Heading("Icon colour", IconColour.entries.first { it.id == colour }.label, p)
            FlowRow {
                IconColour.entries.forEach { c ->
                    // Shows each colour as this icon would draw it in the current theme.
                    val sample = IconChoice(icon, false, c.id, hex).look(s.glyph)
                    Swatch(c, p.tint(sample.res, sample.tone), c.id == colour, p) { colour = c.id }
                }
            }
            if (colour == IconColour.CUSTOM.id)
                OutlinedTextField(
                    hex,
                    { v -> hex = "#" + v.filter { it.isLetterOrDigit() }.take(6).uppercase() },
                    Modifier.fillMaxWidth(),
                    label = { Text("Custom colour · #RRGGBB") },
                    isError = invalid,
                    singleLine = true,
                    shape = RoundedCornerShape(15.dp),
                )
        }
    }
    val scroll = rememberLazyGridState()
    var searching by remember { mutableStateOf(false) }
    val search: @Composable () -> Unit = {
        OutlinedTextField(
            query,
            { query = it.take(40) },
            Modifier.fillMaxWidth().testTag("iconSearch").onFocusChanged {
                searching = it.isFocused
            },
            placeholder = { Text("Search icons") },
            leadingIcon = { Icon(painterResource(glyphId("Search")), null, Modifier.size(19.dp)) },
            singleLine = true,
            shape = RoundedCornerShape(15.dp),
        )
    }
    val filters: @Composable () -> Unit = {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(ALL, FREQUENT) + IconLibrary.categories) { name ->
                Choice(name, query.isBlank() && name == filter, p) {
                    filter = name
                    query = ""
                }
            }
        }
    }
    val actions: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Capsule("Cancel", p.surface, p.ink, m = Modifier.weight(1f), act = leave)
            Capsule("Save", p.active, p.onActive, enabled = !invalid, m = Modifier.weight(1f)) {
                val recent = if (hidden || icon.isEmpty()) emptyMap() else m.prefs.withRecent(icon)
                m.change(choice.entries(target) + recent)
                leave()
            }
        }
    }
    fun LazyGridScope.grid() {
        if (groups.isEmpty())
            item(span = { GridItemSpan(maxLineSpan) }) {
                Copy(
                    if (query.isBlank()) "Nothing here yet." else "No icons match “$query”.",
                    p.dim,
                    13,
                    450,
                    Modifier.padding(vertical = 12.dp),
                )
            }
        groups.forEach { group ->
            item(key = group.title, span = { GridItemSpan(maxLineSpan) }) {
                Heading(group.title, "", p)
            }
            items(group.cells) { cell ->
                IconCell(cell, !hidden && look.icon == cell.icon.id, p) { pick(cell.icon.id) }
            }
        }
    }
    BackHandler { leave() }
    val hinge = LocalHinge.current
    BoxWithConstraints(
        Modifier.fillMaxSize().background(p.bg),
        contentAlignment = Alignment.TopCenter,
    ) {
        val height = maxHeight
        val wide =
            hinge != null ||
                maxWidth >= 676.dp && maxWidth.value / LocalDensity.current.fontScale >= 580f
        val pad = if (wide) 22.dp else if (maxWidth < 348.dp) 11.dp else 14.dp
        val cells = GridCells.Adaptive(78.dp)
        val gap = Arrangement.spacedBy(8.dp)
        Column(
            Modifier.then(if (hinge == null) Modifier.widthIn(max = 944.dp) else Modifier)
                .fillMaxSize()
                .padding(horizontal = pad)
                .testTag("iconPicker")
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = if (wide) 84.dp else 73.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                ActionCircle(glyphId("ArrowLeft"), "Back", p, act = leave)
                Column(Modifier.weight(1f)) {
                    Copy("Device icon", p.ink, 21, 680)
                    Copy(s.name, p.dim, 12, 440)
                }
            }
            if (wide)
                Row(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(hinge?.second ?: 24.dp),
                ) {
                    Column(
                        if (hinge == null) Modifier.weight(.8f)
                        else Modifier.width(hinge.first - hinge.second / 2 - pad)
                    ) {
                        Column(
                            Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            preview()
                            modes()
                            colours()
                        }
                        actions()
                    }
                    Column(Modifier.weight(1f), verticalArrangement = gap) {
                        search()
                        filters()
                        LazyVerticalGrid(
                            cells,
                            Modifier.weight(1f).testTag("iconGrid"),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            horizontalArrangement = gap,
                            verticalArrangement = gap,
                        ) {
                            grid()
                        }
                    }
                }
            else {
                // Keeps the results above the keyboard instead of below the colour choices.
                LaunchedEffect(searching, query, height) {
                    if (searching) scroll.animateScrollToItem(SEARCH_ROW)
                }
                LazyVerticalGrid(
                    cells,
                    Modifier.weight(1f).testTag("iconGrid"),
                    scroll,
                    horizontalArrangement = gap,
                    verticalArrangement = gap,
                ) {
                    listOf(preview, modes, colours, search, filters).forEachIndexed { i, block ->
                        item(key = i, span = { GridItemSpan(maxLineSpan) }) { Box { block() } }
                    }
                    grid()
                }
                actions()
            }
        }
    }
}

@Composable
private fun Heading(title: String, side: String, p: HomePalette) =
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Copy(title, p.ink, 15, 660, Modifier.weight(1f).semantics { heading() })
        if (side.isNotEmpty()) Copy(side, p.dim, 12, 450)
    }

@Composable
private fun Choice(
    label: String,
    selected: Boolean,
    p: HomePalette,
    modifier: Modifier = Modifier,
    click: () -> Unit,
) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) p.badge else p.surface)
            .then(if (selected) Modifier.border(1.dp, p.accent, shape) else Modifier)
            .selectable(selected, role = Role.RadioButton, onClick = click)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Copy(label, if (selected) p.accent else p.ink, 13, 560)
    }
}

@Composable
private fun Swatch(
    c: IconColour,
    colour: Color,
    selected: Boolean,
    p: HomePalette,
    click: () -> Unit,
) {
    Box(
        Modifier.size(48.dp)
            .clip(CircleShape)
            .selectable(selected, role = Role.RadioButton, onClick = click)
            .semantics { contentDescription = c.label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(38.dp)
                .then(if (selected) Modifier.border(2.dp, p.accent, CircleShape) else Modifier)
                .padding(5.dp)
                .background(colour.container(), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val mark =
                when (c) {
                    IconColour.AUTOMATIC -> "Sparkles"
                    IconColour.ACCENT -> "Smartphone"
                    IconColour.CUSTOM -> "Pipette"
                    else -> ""
                }
            if (mark.isEmpty()) Box(Modifier.size(20.dp).background(colour, CircleShape))
            else Icon(painterResource(glyphId(mark)), null, Modifier.size(17.dp), colour)
        }
    }
}

@Composable
private fun IconCell(cell: Cell, selected: Boolean, p: HomePalette, click: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    val ink = if (selected) p.accent else p.ink
    Column(
        Modifier.fillMaxWidth()
            .height(48.dp + with(LocalDensity.current) { 28.sp.toDp() })
            .clip(shape)
            .background(if (selected) p.badge else p.surface)
            .then(if (selected) Modifier.border(1.5.dp, p.accent, shape) else Modifier)
            .selectable(selected, role = Role.RadioButton, onClick = click)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Icon(painterResource(cell.icon.res), null, Modifier.size(24.dp), ink)
        Text(
            cell.label,
            color = if (selected) p.accent else p.dim,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
