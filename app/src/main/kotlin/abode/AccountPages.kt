// Consent, account recovery, home management and privacy. Credentials live only in memory.
package abode

import abode.app.BuildConfig
import abode.home.UiPart
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.CancellationSignal
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext

private fun Parts.brand(text: String) = part(UiPart("brand", "Abode", text, "Brand"))

@Composable
internal fun Onboarding() {
    val m = vm
    val s = home
    val activity = LocalActivity.current
    val ctx = LocalContext.current
    val exit: () -> Unit = { activity?.finish() }
    val privacy: () -> Unit = {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.tuya.com/privacy")))
    }
    when (s.stage) {
        "Consent" ->
            Screen(
                "welcome",
                "Connect your home",
                back = exit,
                left = {
                    brand("SmartLife for India")
                    note(
                        "Abode uses Tuya to authenticate you, manage homes, connect devices and send cloud commands. Tuya processes app, account, device, network and usage data. Pairing can share Wi-Fi credentials with the device. Home coordinates are used for local solar times."
                    )
                    note(
                        "Device names, preferences and energy records are stored privately on this phone. No Abode analytics or location tracking."
                    )
                },
                right = {
                    button("Agree and continue", "Check", !m.busy) { m.consent() }
                    soft("Tuya privacy information", run = privacy)
                },
            )
        "Account" ->
            AccountForm(
                if (s.message.startsWith("Session expired")) "expired" else "signin",
                exit,
                privacy,
            )
        "Homes" -> {
            var creating by rememberSaveable { mutableStateOf(false) }
            if (creating) HomeEditor(true) { creating = false }
            else
                Screen(
                    if (s.homes.isEmpty()) "nohome" else "homes",
                    if (s.homes.isEmpty()) "No home" else "Choose home",
                    back = exit,
                    left = {
                        if (s.homes.isEmpty())
                            banner(
                                "Set up your home",
                                "Create your first home to start adding devices.",
                                "House",
                            )
                        else title("Your homes")
                        s.homes.forEach { (key, label) ->
                            row(label, icon = "House", enabled = !m.busy) {
                                m.run("Load home") { m.api.select(key) }
                            }
                        }
                    },
                    right = {
                        button("Create home", "Plus", !m.busy) { creating = true }
                        soft("Sign out", "LogOut", !m.busy) {
                            m.run("Sign out") { m.api.account("Sign out", "", "", "") }
                        }
                    },
                )
        }
        else ->
            Screen(
                "loading",
                "Syncing home",
                back = exit,
                left = {
                    banner(
                        "Checking devices",
                        "Loading your home and saved preferences.",
                        "Loader",
                        "mint",
                    )
                },
            )
    }
}

@Composable
private fun HomeEditor(create: Boolean, location: Boolean = false, back: () -> Unit) {
    val s = home
    val m = vm
    val open = LocalOpen.current
    var name by rememberSaveable { mutableStateOf(if (create) "My home" else s.name) }
    var city by rememberSaveable { mutableStateOf(s.city) }
    var lat by remember { mutableStateOf(s.latitude?.toString().orEmpty()) }
    var lon by remember { mutableStateOf(s.longitude?.toString().orEmpty()) }
    val ctx = LocalContext.current
    var request by remember { mutableStateOf<CancellationSignal?>(null) }
    var issue by remember { mutableStateOf("") }
    DisposableEffect(Unit) { onDispose { request?.cancel() } }
    fun locate() {
        val signal = CancellationSignal()
        request = signal
        issue = "Finding your location…"
        requestHomeLocation(ctx, signal) { point ->
            request = null
            if (point == null) issue = "No location available. Enter coordinates manually."
            else {
                lat = point.latitude.toString()
                lon = point.longitude.toString()
                issue = "Review the city and coordinates before saving."
            }
        }
    }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
            if (allowed) locate()
            else issue = "Location permission denied. Enter coordinates manually."
        }
    var explain by rememberSaveable { mutableStateOf(false) }
    val x = lat.toDoubleOrNull() ?: Double.NaN
    val y = lon.toDoubleOrNull() ?: Double.NaN
    val label = if (create) "Create home" else if (location) "Home location" else "Home details"
    if (explain)
        Screen(
            "permission",
            "Use location",
            back = { explain = false },
            left = {
                banner(
                    "Set your home city",
                    "Abode can request your approximate location once. Saving the home shares the coordinates with Tuya for solar schedules. You can also enter city coordinates manually.",
                    "MapPin",
                )
            },
            right = {
                if (!m.demo)
                    button("Use current location", "LocateFixed") {
                        explain = false
                        permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                soft("Enter manually") { explain = false }
            },
        )
    else
        Screen(
            if (create) "createhome" else if (location) "location" else "managehome",
            label,
            back = back,
            left = {
                if (location) hero(city.ifBlank { "Home location" }, m.zone.id, "MapPin")
                panel {
                    if (!location) field("Home name", name) { name = it.take(64) }
                    field("City", city) { city = it.take(100) }
                    field("City latitude", lat) { lat = it.take(24) }
                    field("City longitude", lon) { lon = it.take(24) }
                    if (!create) link("Time zone", "Clock3", "Zone", open, m.zone.id)
                    else row("Time zone", "Asia/Kolkata · editable in home settings", "Clock3")
                }
                row("Use location", icon = "LocateFixed", enabled = request == null) {
                    explain = true
                }
                note(issue)
                note(
                    "The city sets the solar schedule even while you travel. Review existing automations after changing it."
                )
            },
            right = {
                button(
                    if (create) label else "Save home",
                    "Check",
                    !m.busy &&
                        request == null &&
                        name.isNotBlank() &&
                        city.isNotBlank() &&
                        x in -90.0..90.0 &&
                        y in -180.0..180.0,
                ) {
                    m.run(label) {
                        if (create) m.api.create(name.trim(), city.trim(), x, y)
                        else {
                            m.api.updateHome(name.trim(), city.trim(), x, y)
                            back()
                        }
                    }
                }
                if (!create && !m.demo)
                    row("Switch home", icon = "House") {
                        m.run("Homes") { m.api.account("Homes", "", "", "") }
                    }
            },
        )
}

@Composable
internal fun AccountPages(page: String) {
    val m = vm
    val s = home
    val open = LocalOpen.current
    val back = LocalBack.current
    val ctx = LocalContext.current
    val source = if (m.demo) "Demo session" else "SmartLife SDK ${BuildConfig.SMART_LIFE_VERSION}"
    var expanded by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    when (page) {
        "Manage",
        "Location" -> HomeEditor(false, page == "Location", back)
        "Privacy" ->
            if (deleting) DeleteAccountPage { deleting = false }
            else
                Screen(
                    "privacy",
                    "Privacy & data",
                    left = {
                        banner(
                            "Your household data",
                            if (m.demo) "Local demo data only. No live account is connected."
                            else
                                "Tuya handles your cloud account, devices and network access. Saved Wi-Fi is encrypted on this phone.",
                            "ShieldCheck",
                            "mint",
                        )
                        panel {
                            link("Location", "MapPin", "Location", open, s.city)
                            link("Notifications", "Bell", "Notifications", open)
                        }
                    },
                    right = {
                        link("Export energy readings", "FileDown", "Energy", open, id = "export")
                        row("App permissions", icon = "Settings2") {
                            ctx.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:" + ctx.packageName),
                                )
                            )
                        }
                        if (!m.demo)
                            row("Delete account", icon = "UserMinus", tone = "rose") {
                                deleting = true
                            }
                    },
                )
        "SignOut" ->
            ConfirmPage(
                "signout",
                "Sign out?",
                "You’ll need to sign in to access this home again.",
                "Sign out",
                back,
            ) {
                m.run("Sign out") { m.api.account("Sign out", "", "", "") }
            }
        "About" ->
            Screen(
                "about",
                "About Abode",
                left = { brand("Your home, together") },
                right = {
                    panel {
                        row(
                            "Build",
                            BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")",
                            "Smartphone",
                        )
                        row("Icon library", "Lucide · ISC", "Shapes")
                        link("Your privacy", "ShieldCheck", "Privacy", open)
                    }
                },
            )
        "Help" ->
            Screen(
                "troubleshoot",
                "Pairing help",
                left = {
                    banner(
                        "Check your device",
                        "Use AP for a slow blink or EZ for a fast blink. Follow the device manual. Check devices before retrying.",
                        "CircleHelp",
                        "sky",
                    )
                    row("Home Wi-Fi", "Use a compatible 2.4 GHz network.", "Wifi")
                    row("Bluetooth", "Allow nearby access and scan again.", "Bluetooth")
                },
                right = { button("Add device", "Plus") { open("Add", "") } },
            )
        "Diagnostics" ->
            Screen(
                "diagnostics",
                "Diagnostics",
                left = {
                    hero(source, s.name, "Activity")
                    panel {
                        row(
                            "Inventory",
                            "${m.controls.distinctBy{it.device}.size} devices",
                            "Database",
                        )
                        row("Data source", source, "Cloud")
                        row(
                            "Energy history",
                            m.historyError.ifBlank { "${m.history.size} records" },
                            "ChartColumn",
                        )
                    }
                },
                right = {
                    title("Support")
                    panel {
                        link("Pairing help", "CircleHelp", "Help", open)
                        row("Last sync", time(s.refresh, m.zone), "RefreshCw") { m.refresh() }
                        link("About Abode", "Info", "About", open)
                    }
                    note("Never include passwords, device keys or access tokens in a report.")
                    row("Device schemas & tools", icon = "Settings2") { expanded = !expanded }
                    if (expanded) native { Diagnostics() }
                },
            )
        else ->
            Screen(
                "account",
                "Account",
                left = {
                    hero(s.name, source, "UserRound")
                    panel {
                        link("Manage homes", "House", "Manage", open)
                        link("Privacy & data", "ShieldCheck", "Privacy", open)
                        link("Notification preferences", "Bell", "Notifications", open)
                    }
                },
                right = {
                    title("Support")
                    panel {
                        link("Diagnostics", "Activity", "Diagnostics", open)
                        link("About Abode", "Info", "About", open)
                    }
                    if (!m.demo) button("Sign out", "LogOut", "danger") { open("SignOut", "") }
                },
            )
    }
}

@Composable
internal fun AccountForm(initial: String, exit: () -> Unit, privacy: () -> Unit) {
    val m = vm
    ProtectCredentials()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var step by remember { mutableStateOf(initial) }
    var reset by remember { mutableStateOf(false) }
    fun go(next: String) {
        password = ""
        repeat = ""
        if (next != "password") code = ""
        step = next
    }
    val back: () -> Unit = { if (step == "signin") exit() else if (!m.busy) go("signin") }
    val valid = android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() && !m.busy
    fun submit(action: String, next: String) {
        val secret = password
        val token = code
        val address = email.trim()
        password = ""
        repeat = ""
        m.run(action) {
            m.api.account(action, address, secret, token)
            go(next)
        }
    }
    fun send() {
        submit(if (reset) "Send reset code" else "Send code", "verify")
    }
    val label =
        when (step) {
            "expired" -> "Session expired"
            "register" -> "Create an account"
            "forgot" -> "Reset password"
            "verify" -> "Verify email"
            "password" -> "Set password"
            else -> "Sign in"
        }
    Screen(
        step,
        label,
        back = back,
        left = {
            when (step) {
                "expired" ->
                    banner("Sign in again", "Your previous session has ended.", "LockKeyhole")
                "verify" -> {
                    banner(
                        "Check your inbox",
                        "Enter the code sent to your email address.",
                        "Mail",
                        "sky",
                    )
                    panel {
                        field("Verification code", code, "secret", !m.busy) {
                            code = it.filter(Char::isDigit).take(12)
                        }
                    }
                }
                "password" ->
                    panel {
                        field("New password", password, "secret", !m.busy) {
                            password = it.take(128)
                        }
                        field("Confirm password", repeat, "secret", !m.busy) {
                            repeat = it.take(128)
                        }
                        if (repeat.isNotEmpty() && repeat != password)
                            note("Passwords do not match.")
                    }
                else -> {
                    if (step == "forgot")
                        banner(
                            "Recover your account",
                            "We’ll send a verification code to your email.",
                            "Mail",
                        )
                    else brand("Your home, together")
                    panel {
                        row("Country or region", "India (+91)", "Globe")
                        field("Email", email, "email", !m.busy) { email = it.take(254) }
                        if (step == "signin")
                            field("Password", password, "secret", !m.busy) {
                                password = it.take(128)
                            }
                    }
                    note("Use your Abode account. Keep your developer credentials separate.")
                }
            }
        },
        right = {
            when (step) {
                "expired" ->
                    button("Sign in") {
                        m.dismiss()
                        go("signin")
                    }
                "verify" -> {
                    button("Verify code", "Check", code.length >= 4 && !m.busy) {
                        submit(if (reset) "Verify reset" else "Verify registration", "password")
                    }
                    soft("Resend code", enabled = !m.busy) { send() }
                }
                "password" ->
                    button(
                        "Continue",
                        "ArrowRight",
                        password.isNotBlank() && password == repeat && !m.busy,
                    ) {
                        submit(if (reset) "Reset password" else "Register", "signin")
                    }
                "signin" -> {
                    button("Sign in", "ArrowRight", valid && password.isNotEmpty()) {
                        submit("Sign in", "signin")
                    }
                    soft("Forgot password?", enabled = !m.busy) {
                        reset = true
                        go("forgot")
                    }
                    soft("Create an account", enabled = !m.busy) {
                        reset = false
                        go("register")
                    }
                }
                else -> {
                    button("Send code", "Mail", valid) { send() }
                    soft("Sign in", enabled = !m.busy) { go("signin") }
                }
            }
            row("Privacy & data", icon = "ShieldCheck", run = privacy)
        },
    )
}

@Composable
internal fun DeleteAccountPage(cancel: () -> Unit) {
    val m = vm
    var understood by remember { mutableStateOf(false) }
    Screen(
        "deleteaccount",
        "Delete account?",
        back = cancel,
        left = {
            banner(
                "Delete account?",
                "This requests deletion of your Abode account through Tuya. You could lose access to all homes and devices. Review any shared access first.",
                "UserMinus",
                "rose",
            )
            choice("I understand and want to delete this account", on = understood) {
                understood = !understood
            }
            button("Delete account", "Trash2", "danger", understood && !m.busy && !m.demo) {
                m.run("Delete account") { m.api.account("Delete account", "", "", "") }
            }
            soft("Cancel", run = cancel)
        },
    )
}
