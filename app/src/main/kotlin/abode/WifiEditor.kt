// Edit Wi-Fi details without saving plaintext to activity state or exposing the screen in Recents.
package abode

import android.util.Log
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal class WifiDraft {
    var ssid by mutableStateOf("")
    var password by mutableStateOf("")
    var loaded by mutableStateOf(false)
    var saved by mutableStateOf(false)
    var writing by mutableStateOf(false)
    var notice by mutableStateOf("")
    var visible by mutableStateOf(true)
}

@Composable
internal fun ProtectCredentials() {
    val window = LocalActivity.current?.window
    DisposableEffect(window) {
        val flag = WindowManager.LayoutParams.FLAG_SECURE
        val added = window != null && window.attributes.flags and flag == 0
        if (added) window?.addFlags(flag)
        onDispose { if (added) window?.clearFlags(flag) }
    }
}

@Composable
internal fun WifiEditor(store: HomeWifi, draft: WifiDraft, busy: Boolean) {
    ProtectCredentials()
    val tasks = rememberCoroutineScope()
    LaunchedEffect(store, draft) {
        if (!draft.loaded) {
            try {
                store.load()?.let {
                    draft.ssid = it.ssid
                    draft.password = it.password
                    draft.saved = true
                    draft.notice = "Saved on this phone for this home."
                }
                draft.loaded = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Abode", "Read saved Wi-Fi failed (${e.javaClass.simpleName})")
                draft.notice = "Could not read saved Wi-Fi. Enter it again or forget it."
                draft.saved = true
                draft.loaded = true
            }
        }
    }
    if (!draft.loaded) {
        Note("Checking saved Wi-Fi…")
        return
    }
    fun write(forget: Boolean) {
        if (draft.writing) return
        draft.writing = true
        tasks.launch {
            try {
                if (forget) {
                    store.forget()
                    draft.ssid = ""
                    draft.password = ""
                    draft.saved = false
                    draft.notice = "Saved Wi-Fi removed from this phone."
                } else {
                    store.save(WifiDetails(draft.ssid, draft.password))
                    draft.saved = true
                    draft.notice = "Saved on this phone for this home."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Abode", "Update saved Wi-Fi failed (${e.javaClass.simpleName})")
                draft.notice =
                    if (forget) "Could not forget Wi-Fi. Try again."
                    else "Could not save Wi-Fi. You can still pair manually."
            } finally {
                draft.writing = false
            }
        }
    }
    val editable = !draft.writing && !busy
    OutlinedTextField(
        draft.ssid,
        onValueChange = {
            if (draft.saved && it != draft.ssid) draft.password = ""
            draft.ssid = it.take(128)
            draft.notice = ""
        },
        enabled = editable,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Home Wi-Fi name") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
    )
    OutlinedTextField(
        draft.password,
        onValueChange = {
            draft.password = it.take(128)
            draft.notice = ""
        },
        enabled = editable,
        modifier = Modifier.fillMaxWidth().semantics { password() },
        label = { Text("Wi-Fi password") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions =
            KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        visualTransformation =
            if (draft.visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            TextButton(onClick = { draft.visible = !draft.visible }) {
                Text(if (draft.visible) "Hide" else "Show")
            }
        },
    )
    Wrap {
        Act(
            if (draft.saved) "Update saved Wi-Fi" else "Save for this home",
            enabled = editable && draft.ssid.isNotBlank(),
        ) {
            write(false)
        }
        if (draft.saved) Act("Forget Wi-Fi", enabled = editable) { write(true) }
    }
    Note(
        draft.notice.ifBlank {
            "Saving is optional. Abode encrypts these details on this phone and fills them in for this home."
        }
    )
}
