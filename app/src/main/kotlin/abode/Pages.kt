// Build immutable native pages and bind each control to its actual, scoped callback.
package abode

import abode.home.AbodePage
import abode.home.UiIntent
import abode.home.UiPage
import abode.home.UiPart
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

internal class Parts(val events: MutableMap<String, (UiIntent) -> Unit>) {
    val items = mutableListOf<UiPart>()

    private fun key(block: (UiIntent) -> Unit): String =
        "intent-${events.size}".also { events[it] = block }

    fun click(fn: (() -> Unit)?): String = if (fn == null) "" else key { fn() }

    fun part(n: UiPart) {
        items.add(n)
    }

    fun native(content: @Composable () -> Unit) = part(UiPart("native", content = content))

    fun panel(body: Parts.() -> Unit) = group("panel", body = body)

    fun group(kind: String, value: String = "", body: Parts.() -> Unit) {
        val list = Parts(events).apply(body).items
        if (list.isNotEmpty()) part(UiPart(kind, value = value, children = list))
    }

    fun title(t: String, d: String = "", run: (() -> Unit)? = null) =
        part(UiPart("title", t, d, action = click(run)))

    fun note(t: String) {
        if (t.isNotBlank()) part(UiPart("note", t))
    }

    fun row(
        t: String,
        d: String = "",
        icon: String = "",
        tone: String = "",
        value: String = "",
        enabled: Boolean = true,
        run: (() -> Unit)? = null,
    ) = part(UiPart("row", t, d, icon, click(run), tone, value, enabled = enabled))

    fun choice(
        t: String,
        d: String = "",
        icon: String = "",
        tone: String = "",
        on: Boolean? = false, // Null when there is no current report.
        enabled: Boolean = true,
        kind: String = "check",
        busy: Boolean = false,
        run: () -> Unit,
    ) =
        part(
            UiPart(
                kind,
                t,
                d,
                icon,
                click(run),
                tone,
                if (on == null) "" else if (on) "1" else "0",
                enabled = enabled,
                busy = busy,
            )
        )

    fun button(
        t: String,
        icon: String = "",
        tone: String = "primary",
        enabled: Boolean = true,
        run: () -> Unit,
    ) = part(UiPart("button", t, icon = icon, action = click(run), tone = tone, enabled = enabled))

    fun button(t: String, icon: String, active: Boolean, run: () -> Unit) =
        button(t, icon, "primary", active, run)

    fun soft(t: String, icon: String = "", enabled: Boolean = true, run: () -> Unit) =
        button(t, icon, "soft", enabled, run)

    fun banner(
        t: String,
        d: String,
        icon: String = "CircleAlert",
        tone: String = "gold",
        label: String = "",
        enabled: Boolean = true,
        run: (() -> Unit)? = null,
    ) = part(UiPart("banner", t, d, icon, click(run), tone, label, enabled = enabled))

    fun hero(
        t: String,
        d: String,
        icon: String,
        tone: String = "",
        enabled: Boolean = true,
        busy: Boolean = false,
        run: (() -> Unit)? = null,
    ) =
        part(
            UiPart(
                "hero",
                t,
                d,
                icon,
                click(run),
                tone,
                if (run == null) "" else "Power",
                enabled = enabled,
                busy = busy,
            )
        )

    fun field(
        label: String,
        value: String,
        tone: String = "",
        enabled: Boolean = true,
        changed: (String) -> Unit,
    ) =
        part(
            UiPart(
                "field",
                label,
                action = key { changed(it.value.orEmpty()) },
                tone = tone,
                value = value,
                enabled = enabled,
            )
        )

    fun options(labels: List<String>, selected: Int, kind: String = "tabs", choose: (Int) -> Unit) =
        group(kind, selected.toString()) {
            labels.forEachIndexed { i, t ->
                part(UiPart("option", t, action = click { choose(i) }, value = i.toString()))
            }
        }

    fun slider(
        t: String,
        value: Int,
        unit: String,
        icon: String = "",
        tone: String = "",
        enabled: Boolean = true,
        commit: (Int) -> Unit,
    ) =
        part(
            UiPart(
                "slider",
                t,
                unit,
                icon,
                key { i -> i.value?.toIntOrNull()?.let(commit) },
                tone,
                value.toString(),
                enabled = enabled,
            )
        )

    fun spectrum(value: String, select: (String) -> Unit) =
        part(UiPart("colour", action = key { it.value?.let(select) }, value = value))

    fun stat(value: String, label: String, icon: String, tone: String = "") =
        part(UiPart("stat", value, label, icon, tone = tone))

    fun link(
        text: String,
        icon: String,
        page: String,
        open: (String, String) -> Unit,
        detail: String = "",
        tone: String = "",
        id: String = "",
    ) = row(text, detail, icon, tone) { open(page, id) }

    fun dual(
        kind: String,
        text: String,
        detail: String,
        icon: String,
        on: Boolean,
        primary: () -> Unit,
        tone: String = "mint",
        secondary: () -> Unit,
    ) =
        part(
            UiPart(
                kind,
                text,
                detail,
                icon,
                click(primary),
                tone,
                if (on) "1" else "0",
                secondary = click(secondary),
            )
        )

    fun power(
        c: Control,
        m: HomeModel,
        detail: String,
        open: () -> Unit,
    ) {
        val on = c.current
        val busy = c.key in m.pending
        val look = m.prefs.look(c)
        if (on == null || c.schema[c.relay]?.writable != true)
            row(c.title, c.status(m.now), look.icon, look.tone, run = open)
        else
            part(
                UiPart(
                    "power",
                    c.title,
                    detail,
                    look.icon,
                    click(open),
                    look.tone,
                    if (on) "1" else "0",
                    secondary = click { m.send(c, IntentValue(!on)) },
                    enabled = !busy,
                    busy = busy,
                )
            )
    }
}

@Composable
internal fun Screen(
    id: String,
    title: String,
    subtitle: String = "",
    back: () -> Unit = LocalBack.current,
    left: Parts.() -> Unit,
    right: Parts.() -> Unit = {},
) {
    val m = vm
    val s = home
    val events = mutableMapOf<String, (UiIntent) -> Unit>("back" to { back() })
    val first = Parts(events)
    val showOutcomes = id != "partial" && id != "result" && id != "unconfirmed"
    if (
        m.busy ||
            m.message.isNotBlank() ||
            s.message.isNotBlank() && !m.demo ||
            showOutcomes && m.outcomes.any { it.value != "Reported" }
    )
        first.native { Notices(showOutcomes) }
    first.left()
    val page = UiPage(id, title, subtitle, first.items, Parts(events).apply(right).items)
    BackHandler { back() }
    AbodePage(
        page,
        { event -> events[event.key]?.invoke(event) ?: error("Unbound page action") },
        modifier = if (id == "timeout") Modifier.testTag("pairingRecovery") else Modifier,
        palette = LocalDesign.current,
        demo = m.demo,
    )
}
