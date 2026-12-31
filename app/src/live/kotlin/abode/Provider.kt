// Live SmartLife session, home inventory, cloud reports and account lifecycle.
package abode

import android.util.Log
import androidx.datastore.preferences.core.*
import com.thingclips.smart.android.user.api.*
import com.thingclips.smart.android.user.bean.User
import com.thingclips.smart.home.sdk.ThingHomeSdk as SDK
import com.thingclips.smart.home.sdk.api.IThingHome
import com.thingclips.smart.home.sdk.bean.*
import com.thingclips.smart.home.sdk.callback.*
import com.thingclips.smart.sdk.api.*
import com.thingclips.smart.sdk.bean.DeviceBean
import com.thingclips.smart.sdk.enums.ThingDevicePublishModeEnum
import java.time.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

class VendorError(action: String, val code: String?, step: WifiStep? = null) :
    Exception(
        if (action == "Activation" && code == "1006")
            "Pairing timed out · Tuya 1006. " +
                when (step) {
                    WifiStep.BOUND ->
                        "Tuya reported binding. Reconnect to your home network and tap Check devices before any retry."
                    WifiStep.FOUND ->
                        "Tuya reported discovery but did not confirm binding. Check devices before retrying."
                    else ->
                        (if (step == WifiStep.WAITING) "No discovery update received. " else "") +
                            "Check devices first. If missing, use AP for a slow blink or EZ for a fast blink. Follow the device manual."
                }
        else
            "$action failed · Tuya " +
                (code?.takeIf { it.matches(Regex("[-_a-zA-Z0-9]{1,28}")) } ?: "error")
    ),
    ActivationFailure {
    override val activationRestricted =
        action == "Activation" &&
            code in setOf("DEVICE_ALREADY_BIND", "GUEST_NOT_SUPPORT_STRONG_BIND")
    override val activationTimedOut = action == "Activation" && code == "1006"
}

class Reply<T>(private val action: String) {
    val result = CompletableDeferred<T>()

    fun ok(value: T) {
        result.complete(value)
    }

    fun fail(code: String?, step: WifiStep? = null) {
        result.completeExceptionally(VendorError(action, code, step))
    }
}

suspend fun <T> call(action: String, timeout: Long = 20000, start: Reply<T>.() -> Unit): T =
    withTimeout(timeout) {
        val reply = Reply<T>(action)
        reply.start()
        reply.result.await()
    }

suspend fun action(label: String, start: (IResultCallback) -> Unit) =
    call<Unit>(label) {
        start(
            object : IResultCallback {
                override fun onSuccess() = ok(Unit)

                override fun onError(code: String?, message: String?) = fail(code)
            }
        )
    }

private suspend fun homeCall(block: (IThingHomeResultCallback) -> Unit) =
    call<HomeBean>("Load home") {
        block(
            object : IThingHomeResultCallback {
                override fun onSuccess(home: HomeBean) = ok(home)

                override fun onError(code: String?, message: String?) = fail(code)
            }
        )
    }

class Provider(private val app: AbodeApp) : Transport() {
    override val demo = false
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var initialized = false
    private var generation = 0
    private val refreshMutex = Mutex()
    private val selectedKey = stringPreferencesKey("selectedHome")

    private fun scopeFor(id: Long): String {
        val owner = requireNotNull(SDK.getUserInstance().user?.uid)
        return UUID.nameUUIDFromBytes("$owner/$id".toByteArray()).toString()
    }

    private var home: IThingHome? = null
    private var info: HomeBean? = null
    private val devices = mutableMapOf<String, IThingDevice>()
    private val pairing = Pairing(app, state)

    private fun clear() {
        generation++
        cancel()
        devices.values.forEach {
            it.unRegisterDevListener()
            it.onDestroy()
        }
        devices.clear()
        home?.onDestroy()
        home = null
        info = null
        state.value = Session(stage = "Account")
    }

    override suspend fun start() {
        if (!initialized) {
            SDK.init(app)
            SDK.setDebugMode(false)
            (app as LiveApplication).attachOptimus()
            SDK.setOnNeedLoginListener {
                main.launch {
                    clear()
                    state.update { it.copy(message = "Session expired. Sign in again.") }
                }
            }
            initialized = true
        }
        state.value = Session(stage = "Account")
        if (SDK.getUserInstance().isLogin) {
            homes()
            val previous = app.settings.data.first()[selectedKey]
            state.value.homes.keys.singleOrNull { scopeFor(it) == previous }?.let { select(it) }
        }
    }

    private suspend fun homes() {
        val g = generation
        val all =
            call<List<HomeBean>>("List homes") {
                SDK.getHomeManagerInstance()
                    .queryHomeList(
                        object : IThingGetHomeListCallback {
                            override fun onSuccess(list: List<HomeBean>) = ok(list)

                            override fun onError(code: String?, message: String?) = fail(code)
                        }
                    )
            }
        if (g == generation)
            state.value = Session("Homes", homes = all.associate { it.homeId to it.name.orEmpty() })
    }

    override suspend fun account(action: String, email: String, password: String, code: String) {
        val user = SDK.getUserInstance()
        when (action) {
            "Sign out" -> {
                call<Unit>("Sign out") {
                    user.logout(
                        object : ILogoutCallback {
                            override fun onSuccess() = ok(Unit)

                            override fun onError(code: String?, message: String?) = fail(code)
                        }
                    )
                }
                clear()
                app.settings.edit { it.remove(selectedKey) }
                return
            }
            "Homes" -> {
                clear()
                homes()
                return
            }
            "Delete account" -> {
                action("Delete account") { user.cancelAccount(it) }
                clear()
                app.settings.edit { it.remove(selectedKey) }
                return
            }
            "Send reset code" -> {
                action(action) { user.sendVerifyCodeWithUserName(email, "", "91", 3, it) }
                return
            }
            "Verify reset",
            "Verify registration" -> {
                action(action) {
                    user.checkCodeWithUserName(
                        email,
                        "",
                        "91",
                        code,
                        if (action == "Verify reset") 3 else 1,
                        it,
                    )
                }
                return
            }
            "Reset password" -> {
                call<Unit>(action) {
                    user.resetEmailPassword(
                        "91",
                        email,
                        code,
                        password,
                        object : IResetPasswordCallback {
                            override fun onSuccess() = ok(Unit)

                            override fun onError(code: String?, message: String?) = fail(code)
                        },
                    )
                }
                state.update { it.copy(message = "Password updated. Sign in again.") }
                return
            }
            "Send code" -> {
                action("Send registration code") {
                    user.sendVerifyCodeWithUserName(email, "", "91", 1, it)
                }
                state.update { it.copy(message = "Check your email for the registration code.") }
                return
            }
            "Register" ->
                call<Unit>("Register") {
                    user.registerAccountWithEmail(
                        "91",
                        email,
                        password,
                        code,
                        object : IRegisterCallback {
                            override fun onSuccess(user: User) = ok(Unit)

                            override fun onError(code: String?, message: String?) = fail(code)
                        },
                    )
                }
            "Sign in" ->
                call<Unit>("Sign in") {
                    user.loginWithEmail(
                        "91",
                        email,
                        password,
                        object : ILoginCallback {
                            override fun onSuccess(user: User) = ok(Unit)

                            override fun onError(code: String?, message: String?) = fail(code)
                        },
                    )
                }
            else -> error("Unsupported account request")
        }
        homes()
    }

    override suspend fun create(name: String, city: String, lat: Double, lon: Double) {
        require(
            name.isNotBlank() && city.isNotBlank() && lat in -90.0..90.0 && lon in -180.0..180.0
        )
        val bean = homeCall {
            SDK.getHomeManagerInstance().createHome(name, lon, lat, city, emptyList(), it)
        }
        select(bean.homeId)
    }

    override suspend fun select(id: Long) {
        val choices = state.value.homes
        clear()
        state.value = Session("Homes", homes = choices)
        home = SDK.newHomeInstance(id)
        refresh()
        if (state.value.stage == "Home") app.settings.edit { it[selectedKey] = state.value.scope }
    }

    override suspend fun refresh(): Unit =
        refreshMutex.withLock {
            val active = home ?: return
            val g = generation
            val bean =
                try {
                    homeCall { active.getHomeDetail(it) }.also { check(it.deviceList != null) }
                } catch (e: Exception) {
                    if (g == generation)
                        state.update { s ->
                            s.copy(
                                inventoryFailed = true,
                                controls = s.controls.map { it.copy(online = false) },
                            )
                        }
                    throw e
                }
            if (g != generation || bean.homeId != info?.homeId && info != null) return
            info = bean
            val scope = scopeFor(bean.homeId)
            val inventory = bean.deviceList.orEmpty()
            val ids = inventory.map { it.devId }.toSet()
            (devices.keys - ids).forEach {
                devices.remove(it)?.apply {
                    unRegisterDevListener()
                    onDestroy()
                }
            }
            val old = state.value.controls.associateBy(Control::key)
            val controls =
                inventory.flatMap { d ->
                    val room =
                        SDK.getDataInstance()
                            .getRoomBeanByHomeInDevice(bean.homeId, d.devId)
                            ?.name
                            .orEmpty()
                    parseDevice(d, room).map { c ->
                        c.copy(reports = merge(old[c.key]?.reports.orEmpty(), c.reports))
                    }
                }
            state.value =
                Session(
                    "Home",
                    scope,
                    bean.name.orEmpty(),
                    controls = controls,
                    rooms = bean.rooms.orEmpty().associate { it.roomId to it.name.orEmpty() },
                    city = bean.geoName.orEmpty(),
                    latitude = bean.lat,
                    longitude = bean.lon,
                    refresh = System.currentTimeMillis(),
                )
            inventory.forEach { d ->
                if (d.devId !in devices) {
                    val handle = SDK.newDeviceInstance(d.devId)
                    devices[d.devId] = handle
                    handle.registerDevListener(listener(d.devId, g))
                }
            }
        }

    private fun listener(device: String, g: Int) =
        object : IDevListener {
            private fun updateDevice(transform: (Control) -> Control) {
                main.launch {
                    if (g == generation)
                        state.update { s ->
                            s.copy(
                                controls =
                                    s.controls.map {
                                        if (it.device == device) transform(it) else it
                                    }
                            )
                        }
                }
            }

            // IDeviceListener renames DP IDs to schema codes. This listener keeps the original IDs.
            override fun onDpUpdate(id: String, dps: String?) {
                if (id != device) return
                val received = System.currentTimeMillis()
                val bean = SDK.getDataInstance().getDeviceBean(id) ?: return
                val delta =
                    try {
                        sdkReports(dps.orEmpty(), bean.getDpsTime().orEmpty(), received)
                    } catch (e: org.json.JSONException) {
                        Log.w("Abode", "Skipping unreadable device report")
                        return
                    }
                updateDevice { c ->
                    c.copy(reports = merge(c.reports, delta), online = bean.isCloudOnline)
                }
            }

            override fun onRemoved(id: String) {
                main.launch {
                    if (g == generation) {
                        devices.remove(id)?.apply {
                            unRegisterDevListener()
                            onDestroy()
                        }
                        state.update { s ->
                            s.copy(
                                controls = s.controls.filterNot { it.device == id },
                                message = "Device removed. Review affected groups and rules.",
                            )
                        }
                    }
                }
            }

            override fun onStatusChanged(id: String, online: Boolean) {
                updateDevice {
                    it.copy(
                        online =
                            online && SDK.getDataInstance().getDeviceBean(id)?.isCloudOnline == true
                    )
                }
                if (online) reload()
            }

            override fun onNetworkStatusChanged(id: String, online: Boolean) {
                reload()
            }

            override fun onDevInfoUpdate(id: String) {
                reload()
            }

            private fun reload() {
                main.launch {
                    if (g != generation) return@launch
                    try {
                        refresh()
                    } catch (e: Exception) {
                        Log.w("Abode", "Inventory refresh failed (${e.javaClass.simpleName})")
                        state.update {
                            it.copy(
                                message = "Cloud refresh failed. Check internet access and retry."
                            )
                        }
                    }
                }
            }
        }

    override suspend fun publish(c: Control, target: Map<String, Any>) {
        check(state.value.controls.any { it.key == c.key && it.online && it.schema == c.schema })
        val handle = devices.getValue(c.device)
        action("Cloud command") {
            handle.publishDps(
                JSONObject(target).toString(),
                ThingDevicePublishModeEnum.ThingDevicePublishModeInternet,
                it,
            )
        }
    }

    override suspend fun removeDevice(c: Control) {
        require(state.value.controls.any { it.key == c.key })
        action("Remove device") { devices.getValue(c.device).removeDevice(it) }
        refresh()
    }

    override suspend fun updateHome(name: String, city: String, lat: Double, lon: Double) {
        action("Save home") { requireNotNull(home).updateHome(name, lon, lat, city, it) }
        refresh()
    }

    override suspend fun room(name: String) {
        call<Unit>("Create room") {
            requireNotNull(home)
                .addRoom(
                    name,
                    object : IThingRoomResultCallback {
                        override fun onSuccess(bean: RoomBean) = ok(Unit)

                        override fun onError(code: String?, message: String?) = fail(code)
                    },
                )
        }
        refresh()
    }

    override suspend fun editRoom(id: Long, name: String?) {
        require(id in state.value.rooms)
        if (name == null) action("Delete room") { requireNotNull(home).removeRoom(id, it) }
        else action("Rename room") { SDK.newRoomInstance(id).updateRoom(name, it) }
        refresh()
    }

    override suspend fun assign(c: Control, room: Long) {
        action("Assign room") { SDK.newRoomInstance(room).addDevice(c.device, it) }
        refresh()
    }

    override fun cancel() = pairing.cancel()

    override val discovery: NearbySearch
        get() = pairing.discovery

    override fun wifiFrequency() = pairing.wifiFrequency()

    override suspend fun prepareAp() = pairing.prepareAp(requireNotNull(info).homeId)

    override suspend fun pair(
        method: String,
        ssid: String,
        password: String,
        index: Int,
        ticket: ApTicket?,
    ): String {
        val active = requireNotNull(info)
        val owner = state.value.scope
        val d = pairing.activate(active.homeId, method, ssid, password, index, ticket)
        check(active.homeId == info?.homeId)
        val bound = requireNotNull(d.devId).also { require(it.isNotBlank()) }
        try {
            refresh()
        } catch (e: Exception) {
            if (e is CancellationException && e !is TimeoutCancellationException) throw e
            Log.w(
                "Abode",
                "Could not refresh the home after activation (${e.javaClass.simpleName})",
            )
            state.update { if (it.scope == owner) it.copy(inventoryFailed = true) else it }
        }
        return bound
    }

    override suspend fun renameDevice(c: Control, name: String) {
        require(name.isNotBlank() && state.value.controls.any { it.key == c.key })
        val device = devices.getValue(c.device)
        action("Rename paired device") { device.renameDevice(name, it) }
        refresh()
    }

    override suspend fun history(zone: ZoneId, today: LocalDate) =
        statistics(state.value, zone, today)

    override suspend fun save(rule: Rule, control: Control, zone: ZoneId) =
        saveCloudRule(requireNotNull(info), control, rule, zone)

    override suspend fun delete(rule: Rule) = deleteCloudRule(requireNotNull(info), rule)
}

/** Parse a raw SDK report keyed by DP ID, the same key used by schemas, times and commands. */
internal fun sdkReports(dps: String, times: Map<String, Long>, received: Long) =
    JSONObject(dps).let { json ->
        json
            .keys()
            .asSequence()
            .filterNot(json::isNull)
            .associateWith { sdkReading(times[it] ?: 0L, json.get(it), "Report", received) }
    }

internal fun sdkReading(raw: Long, value: Any, origin: String, received: Long): Reading {
    val time = if (raw in 1..9999999999L) raw * 1000 else raw
    // Tuya also sends whole seconds expressed in milliseconds. The unit does not imply precision.
    val wholeSeconds = time > 0 && time % 1000 == 0L
    val stamp = time.takeIf { it in 1..(received + 5000) } ?: 0L
    return Reading(value, stamp, if (stamp == 0L) "Cache" else origin, received, wholeSeconds)
}

private fun parseDevice(d: DeviceBean, room: String): List<Control> {
    val schema =
        d.getSchemaMap()
            .orEmpty()
            .values
            .mapNotNull { entry ->
                val id = entry.id?.takeIf { it.toIntOrNull() != null } ?: return@mapNotNull null
                val p =
                    try {
                        JSONObject(entry.property?.takeIf { it.isNotBlank() } ?: "{}")
                    } catch (e: org.json.JSONException) {
                        Log.w("Abode", "Skipping invalid device schema property")
                        return@mapNotNull null
                    }
                val type = p.optString("type", entry.type.orEmpty())
                val range = p.optJSONArray("range")
                Dp(
                    id,
                    entry.code.orEmpty(),
                    type,
                    entry.mode.orEmpty(),
                    p.optInt("min"),
                    p.optInt("max"),
                    p.optInt("step", 1),
                    p.optInt("scale"),
                    p.optString("unit"),
                    List(range?.length() ?: 0) { requireNotNull(range).getString(it) }.toSet(),
                )
            }
            .associateBy(Dp::id)
    val received = System.currentTimeMillis()
    val times = d.getDpsTime().orEmpty()
    val values =
        d.getDps().orEmpty().mapValues { (id, v) ->
            sdkReading(times[id] ?: 0L, v, "Cloud", received)
        }
    val relays =
        schema.values.filter {
            it.type == "bool" && "r" in it.mode && it.code.matches(Regex("switch(_[1-4]|_led)?"))
        }
    val name = d.getName().orEmpty().ifBlank { "Unnamed device" }
    val board = relays.count { it.code.matches(Regex("switch_[1-4]")) } > 1
    return relays
        .filter { !board || it.code.startsWith("switch_") && it.code != "switch_led" }
        .sortedBy { it.code }
        .ifEmpty { listOf(Dp("unknown", "", "", "")) }
        .map { dp ->
            val kind =
                when {
                    dp.id == "unknown" -> Kind.UNKNOWN
                    board -> Kind.BOARD
                    dp.code == "switch_led" -> Kind.LAMP
                    else -> Kind.PLUG
                }
            Control(
                d.devId,
                if (board) "Switch " + dp.code.substringAfterLast('_') else name,
                kind,
                dp.id,
                schema,
                values,
                d.isCloudOnline,
                room,
                if (board) name else "",
                product = d.getProductVer().orEmpty(),
            )
        }
}
