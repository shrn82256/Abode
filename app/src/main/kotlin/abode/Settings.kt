// Advanced drag ordering, local Wi-Fi management and schema diagnostics.
@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package abode

import abode.app.BuildConfig
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import java.time.*

@Composable
fun EditControls() {
    val m = vm
    val open = LocalOpen.current
    Title("Visible switches")
    Note(
        "Hold the grip and drag, or use arrows to reorder. Hiding a channel will not disable it or its cloud rules. Review automations first."
    )
    m.controls
        .sortedBy { it.kind != Kind.BOARD }
        .groupBy { it.board.ifBlank { if (it.kind == Kind.LAMP) "Bulbs" else "Appliances" } }
        .forEach { (name, group) ->
            Panel {
                Title(name)
                group.forEachIndexed { index, c ->
                    key(c.key) {
                        var edit by rememberSaveable { mutableStateOf(false) }
                        var title by rememberSaveable { mutableStateOf(c.title) }
                        HorizontalDivider()
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                icons.DragHandle,
                                "Drag " + c.title,
                                Modifier.size(48.dp)
                                    .pointerInput(c.key, index) {
                                        var offset = 0f
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { offset = 0f }
                                        ) { change, delta ->
                                            change.consume()
                                            offset += delta.y
                                            if (kotlin.math.abs(offset) > 40.dp.toPx()) {
                                                m.move(c, if (offset > 0) 1 else -1)
                                                offset = 0f
                                            }
                                        }
                                    }
                                    .padding(12.dp),
                            )
                            Column(
                                Modifier.weight(1f).heightIn(min = 48.dp).clickable {
                                    edit = !edit
                                },
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Strong(c.title)
                                Note(if (c.hidden) "Hidden" else "Visible")
                            }
                            IconButton({ m.set("hide:" + c.key, (!c.hidden).toString()) }) {
                                Icon(
                                    if (c.hidden) icons.VisibilityOff else icons.Visibility,
                                    (if (c.hidden) "Restore " else "Hide ") + name + " " + c.title,
                                )
                            }
                            IconButton({ edit = !edit }) { Icon(icons.Edit, "Edit " + c.title) }
                        }
                        if (edit) {
                            Field("Name", title) { title = it }
                            Wrap {
                                Act("Save", enabled = title.isNotBlank()) {
                                    m.set("name:" + c.key, title.trim())
                                    edit = false
                                }
                                Act("Move up", enabled = index > 0) { m.move(c, -1) }
                                Act("Move down", enabled = index < group.lastIndex) { m.move(c, 1) }
                                Act("Details") { open("Device", c.key) }
                            }
                        }
                    }
                }
            }
        }
    val back = LocalBack.current
    Act("Done", true) { back() }
}

@Composable
fun Diagnostics() {
    val m = vm
    val ctx = LocalContext.current
    val scope = home.scope
    var confirmForget by remember(scope) { mutableStateOf(false) }
    Title("Account")
    Panel {
        Strong(
            if (m.demo) "Abode Demo · offline"
            else "SmartLife SDK ${BuildConfig.SMART_LIFE_VERSION} · India (+91)"
        )
        Note("Inventory · " + time(home.refresh, m.zone) + " · ${home.city}")
        if (!m.demo)
            Wrap {
                Act("Forget saved Wi-Fi", enabled = !m.busy && scope.isNotBlank()) {
                    confirmForget = true
                }
            }
        else {
            Note("Simulate a device condition for this session.")
            Wrap {
                listOf(
                        "Normal",
                        "Idle",
                        "Offline plug",
                        "No report",
                        "Offline Right",
                        "White-only Left",
                        "Sunrise failure",
                    )
                    .forEach { name -> Act(name) { m.api.scenario(name) } }
            }
        }
    }
    if (confirmForget) {
        AlertDialog(
            onDismissRequest = { confirmForget = false },
            title = { Text("Forget this home’s Wi-Fi?") },
            text = {
                Text(
                    "Removes saved Wi-Fi details from Abode on this phone. Paired devices stay connected."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmForget = false
                        m.run("Forget saved Wi-Fi") {
                            HomeWifi(ctx, scope).forget()
                            m.message = "Saved Wi-Fi removed for this home."
                        }
                    }
                ) {
                    Text("Forget")
                }
            },
            dismissButton = { TextButton(onClick = { confirmForget = false }) { Text("Cancel") } },
        )
    }
    m.controls
        .distinctBy { it.device }
        .forEach { c ->
            Panel {
                Strong(c.board.ifBlank { c.title })
                Note(c.status(m.now) + " · " + time(c.last?.at ?: 0, m.zone))
                Note(
                    c.schema.values
                        .joinToString { it.code + " " + it.mode }
                        .ifEmpty { "No compatible schema" }
                )
            }
        }
}
