// Offline household and controllable failures, compiled only into the demo application.
package abode

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.update
import org.json.JSONObject

class Provider(private val app: AbodeApp) : Transport() {
    override val demo = true
    override val demoBars =
        listOf(
                5,
                5,
                6,
                6,
                5,
                6,
                7,
                11,
                12,
                22,
                44,
                51,
                46,
                16,
                10,
                8,
                9,
                13,
                30,
                28,
                15,
                12,
                9,
                8,
                9,
                10,
                7,
                8,
                7,
                12,
                14,
                10,
                9,
                16,
                20,
                20,
                26,
                41,
                55,
                53,
                57,
            )
            .map { it / 64f }
    private val data by lazy {
        JSONObject(app.assets.open("home.json").bufferedReader().use { it.readText() })
    }
    private val lamps
        get() = data.getJSONObject("lighting")

    private val relay = Dp("1", "switch_1", "bool", "rw")
    private val timer = Dp("9", "countdown_1", "value", "rw", 0, 86400, unit = "s")
    private val meter = Dp("19", "cur_power", "value", "ro", 0, 50000, unit = "W")
    private val light =
        listOf(
            Dp("20", "switch_led", "bool", "rw"),
            Dp("21", "work_mode", "enum", "rw", options = setOf("colour", "white")),
            Dp("22", "bright_value_v2", "value", "rw", 0, 100),
            Dp("23", "temp_value_v2", "value", "rw", 0, 100),
            Dp("24", "colour_data_v2", "string", "rw"),
        )
    private var fault = ""
    var dispatchCount = 0
        private set

    private val timers = mutableMapOf<String, Job>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private fun objects(o: JSONObject, k: String) =
        o.getJSONArray(k).let { a -> List(a.length()) { a.getJSONObject(it) } }

    private fun reading(v: Any) = Reading(v, System.currentTimeMillis(), "Demo")

    private fun plug(o: JSONObject, heat: Boolean = false, solar: Boolean = false): Control {
        val s = listOfNotNull(relay, timer, meter.takeIf { heat }).associateBy { it.id }
        val values = mutableMapOf("1" to reading(o.getBoolean("relay")))
        if (heat) values["19"] = reading(o.getInt("watts"))
        return Control(
            o.getString("id"),
            o.getString("name"),
            Kind.PLUG,
            "1",
            s,
            values,
            true,
            room =
                when {
                    solar -> "Balcony"
                    o.getString("name").contains("Kitchen") -> "Kitchen"
                    else -> "Home"
                },
            amps = o.optInt("plugAmps").takeIf { it > 0 },
            heating = heat,
            balcony = solar,
            quick = heat,
            approved = true,
        )
    }

    override suspend fun start() {
        if (state.value.scope.isNotEmpty()) return
        val items = buildList {
            objects(data, "heating").forEach { add(plug(it, true)) }
            objects(data, "boards").forEach { board ->
                val name = board.getString("name")
                objects(board, "channels").forEach {
                    val n = it.getInt("channel").toString()
                    add(
                        Control(
                            board.getString("id"),
                            it.getString("label"),
                            Kind.BOARD,
                            n,
                            mapOf(n to relay.copy(id = n, code = "switch_$n")),
                            mapOf(n to reading(it.getBoolean("on"))),
                            true,
                            name,
                            name,
                            hidden = it.getBoolean("hidden"),
                            approved = true,
                        )
                    )
                }
            }
            objects(lamps, "members").forEach {
                add(
                    Control(
                        it.getString("id"),
                        it.getString("name"),
                        Kind.LAMP,
                        "20",
                        light.associateBy(Dp::id),
                        mapOf(
                            "20" to reading(true),
                            "21" to reading("white"),
                            "22" to reading(it.getInt("brightnessPercent")),
                            "23" to reading(15),
                        ),
                        true,
                        "Living Room",
                        approved = true,
                    )
                )
            }
            add(plug(data.getJSONObject("balcony"), solar = true))
            objects(data, "otherPlugs").forEach { add(plug(it)) }
        }
        state.value =
            Session(
                "Home",
                "demo",
                data.getString("displayName"),
                controls = items,
                rooms =
                    items
                        .map { it.room }
                        .distinct()
                        .mapIndexed { i, s -> i.toLong() + 1 to s }
                        .toMap(),
                city = "Demo city",
                refresh = System.currentTimeMillis(),
            )
    }

    override val presets
        get() =
            lamps.getJSONObject("presets").let { p ->
                p.keys().asSequence().associateWith { name ->
                    objects(lamps, "members")
                        .mapIndexed { i, l ->
                            val setting = p.getJSONArray(name).getJSONArray(i)
                            val level = setting.getInt(1)
                            val cmd =
                                when (setting.getString(0)) {
                                    "off" -> IntentValue(false)
                                    "pink" -> IntentValue(true, level, hue = 325, saturation = 65)
                                    "coral" -> IntentValue(true, level, hue = 12, saturation = 72)
                                    "neutral-white" -> IntentValue(true, level, 50)
                                    else -> IntentValue(true, level, 15)
                                }
                            l.getString("id") + "/20" to cmd
                        }
                        .toMap()
                }
            }

    override val initialRules
        get() =
            objects(data.getJSONObject("balcony"), "rules").map {
                Rule(
                    "balcony/1",
                    it.getString("event"),
                    it.getString("set") == "on",
                    providerId = it.getString("event"),
                )
            }

    override suspend fun history(zone: ZoneId, today: LocalDate): List<Bucket> =
        objects(data, "heating").flatMap { o ->
            val one = o.get("todayKWh").toString().toBigDecimal()
            val seven = o.get("sevenDaysKWh").toString().toBigDecimal()
            val month = o.get("thirtyDaysKWh").toString().toBigDecimal()
            fun split(amount: BigDecimal, n: Int): List<BigDecimal> {
                val weights =
                    List(n) { i ->
                        listOf(
                            14,
                            9,
                            6,
                            4,
                            7,
                            12,
                            19,
                            16,
                            9,
                            4,
                            3,
                            2,
                            6,
                            7,
                            4,
                            14,
                            8,
                            3,
                            5,
                            9,
                            21,
                            17,
                            8,
                        )[i]
                    }
                val sum = weights.sum().toBigDecimal()
                val days =
                    weights.dropLast(1).map {
                        amount.multiply(it.toBigDecimal()).divide(sum, 2, RoundingMode.DOWN)
                    }
                return days + (amount - days.reduce(BigDecimal::add))
            }
            (listOf(one) + split(seven - one, 6) + split(month - seven, 23)).mapIndexed { i, value
                ->
                bucket(
                    "demo",
                    o.getString("id") + "/1",
                    today.minusDays(i.toLong()),
                    zone,
                    "Demo",
                    value,
                    System.currentTimeMillis(),
                )
            }
        }

    internal var afterReport: suspend () -> Unit = {}

    override suspend fun publish(c: Control, target: Map<String, Any>) {
        dispatchCount++
        delay(300)
        if (fault == "No report") return
        val changes = target.toMutableMap()
        if (c.heating && target["1"] != null) changes["19"] = if (target["1"] == true) 1984 else 0
        state.update { s ->
            s.copy(
                controls =
                    s.controls.map {
                        if (it.key == c.key)
                            it.copy(
                                reports =
                                    merge(
                                        it.reports,
                                        changes.mapValues { entry -> reading(entry.value) },
                                    )
                            )
                        else it
                    }
            )
        }
        if (target["9"] != null || target["1"] != null) timers.remove(c.key)?.cancel()
        (target["9"] as? Int)
            ?.takeIf { it > 0 }
            ?.let { seconds ->
                timers[c.key] =
                    scope.launch {
                        delay(seconds * 1000L)
                        publish(c, mapOf("1" to false))
                    }
            }
        afterReport()
    }

    override fun scenario(name: String) {
        fault = name
        state.update { s ->
            s.copy(
                controls =
                    s.controls.map { c ->
                        when (c.device) {
                            "bath" ->
                                c.copy(
                                    online = name != "Offline plug",
                                    reports =
                                        c.reports +
                                            mapOf(
                                                "1" to reading(true),
                                                "19" to reading(if (name == "Idle") 0 else 1984),
                                            ),
                                )
                            "bulb-2" -> c.copy(online = name != "Offline Right")
                            "bulb-1" ->
                                c.copy(
                                    schema =
                                        light
                                            .filterNot {
                                                it.id == "24" && name == "White-only Left"
                                            }
                                            .associateBy(Dp::id)
                                )
                            else -> c
                        }
                    },
                message = "Demo · $name",
            )
        }
    }

    internal var beforeRefresh: suspend () -> Unit = {}

    override suspend fun refresh() {
        beforeRefresh()
        state.update { it.copy(refresh = System.currentTimeMillis()) }
    }

    override suspend fun removeDevice(c: Control) {
        state.update { s -> s.copy(controls = s.controls.filterNot { it.device == c.device }) }
    }

    override suspend fun updateHome(name: String, city: String, lat: Double, lon: Double) {
        state.update { it.copy(name = name, city = city, latitude = lat, longitude = lon) }
    }

    override suspend fun room(name: String) {
        state.update {
            it.copy(rooms = it.rooms + ((it.rooms.keys.maxOrNull() ?: 0L) + 1L to name))
        }
    }

    override suspend fun editRoom(id: Long, name: String?) {
        state.update { s ->
            val old = s.rooms.getValue(id)
            s.copy(
                rooms = if (name == null) s.rooms - id else s.rooms + (id to name),
                controls =
                    s.controls.map { if (it.room == old) it.copy(room = name.orEmpty()) else it },
            )
        }
    }

    override suspend fun assign(c: Control, room: Long) {
        state.update { s ->
            s.copy(
                controls =
                    s.controls.map {
                        if (it.device == c.device) it.copy(room = s.rooms.getValue(room)) else it
                    }
            )
        }
    }

    override suspend fun pair(
        method: String,
        ssid: String,
        password: String,
        index: Int,
        ticket: ApTicket?,
    ): String {
        val id = "example-" + java.util.UUID.randomUUID()
        val c = plug(JSONObject().put("name", "Sample plug").put("id", id).put("relay", false))
        state.update { it.copy(controls = it.controls + c) }
        return id
    }

    override suspend fun renameDevice(c: Control, name: String) {
        state.update { s ->
            s.copy(
                controls =
                    s.controls.map { if (it.device == c.device) it.copy(title = name) else it }
            )
        }
    }

    override suspend fun save(rule: Rule, control: Control, zone: ZoneId): Rule {
        if (fault == "Sunrise failure" && rule.event == "sunrise")
            error("Simulated sunrise failure")
        return rule.copy(providerId = rule.event)
    }

    override suspend fun delete(rule: Rule) = Unit

    override fun cancel() = Unit

    override suspend fun account(action: String, email: String, password: String, code: String) =
        error("Offline demo has no account")

    override suspend fun select(id: Long) = error("Only the sample home is available")

    override suspend fun create(name: String, city: String, lat: Double, lon: Double) =
        error("Only the sample home is available")
}
