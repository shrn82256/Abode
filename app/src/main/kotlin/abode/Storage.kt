// Account-scoped preferences, daily meter observations and owned automation records.
package abode

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.*
import org.json.JSONObject

val Context.settings by preferencesDataStore("preferences")

typealias Options = Map<String, String>

@Entity(primaryKeys = ["scope", "device", "day", "zone", "source"])
data class Bucket(
    val scope: String,
    val device: String,
    val day: String,
    val zone: String,
    val source: String,
    val value: String?,
    val quality: String,
    val fetched: Long,
    val startUtc: Long,
    val endUtc: Long,
    val unit: String = "kWh",
    val interval: String = "day",
)

fun bucket(
    scope: String,
    key: String,
    date: LocalDate,
    zone: ZoneId,
    source: String,
    value: BigDecimal?,
    fetched: Long,
    quality: String = if (value == null) "Missing" else "Measured",
) =
    Bucket(
        scope,
        key,
        date.toString(),
        zone.id,
        source,
        value?.toPlainString(),
        quality,
        fetched,
        date.atStartOfDay(zone).toInstant().toEpochMilli(),
        date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
    )

@Entity(primaryKeys = ["scope", "device", "event"])
data class Owned(
    val scope: String,
    val device: String,
    val event: String,
    val onState: Boolean,
    val minutes: Int,
    val enabled: Boolean,
    val days: String,
    val providerId: String,
) {
    fun rule() = Rule(device, event, onState, minutes, enabled, days, providerId)
}

fun Rule.record(scope: String) = Owned(scope, key, event, on, offset, enabled, days, providerId)

@Dao
interface Archive {
    @Query("SELECT * FROM Bucket WHERE scope = :scope ORDER BY day")
    fun history(scope: String): Flow<List<Bucket>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun store(rows: List<Bucket>)

    @Query("SELECT * FROM Owned WHERE scope = :scope") fun rules(scope: String): Flow<List<Owned>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(rules: List<Owned>)

    @Delete suspend fun delete(rule: Owned)

    @Query("DELETE FROM Bucket WHERE scope = :scope") suspend fun evict(scope: String)
}

@Database(entities = [Bucket::class, Owned::class], version = 2, exportSchema = true)
abstract class DatabaseFile : RoomDatabase() {
    abstract fun archive(): Archive

    companion object {
        val upgrade =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS Owned (scope TEXT NOT NULL, device TEXT NOT NULL, event TEXT NOT NULL, onState INTEGER NOT NULL, minutes INTEGER NOT NULL, enabled INTEGER NOT NULL, days TEXT NOT NULL, providerId TEXT NOT NULL, PRIMARY KEY(scope,device,event))"
                    )
                }
            }
    }
}

open class AbodeApp : Application() {
    val db by lazy {
        Room.databaseBuilder(this, DatabaseFile::class.java, "abode.db")
            .addMigrations(DatabaseFile.upgrade)
            .build()
    }
    val provider by lazy { Provider(this) }
}

data class Session(
    val stage: String = "Consent",
    val scope: String = "",
    val name: String = "Abode",
    val homes: Map<Long, String> = emptyMap(),
    val controls: List<Control> = emptyList(),
    val rooms: Map<Long, String> = emptyMap(),
    val city: String = "",
    val message: String = "",
    val inventoryFailed: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val pairingProgress: String = "",
    val pairing: Boolean = false,
    val refresh: Long = 0,
)

abstract class Transport {
    val state = MutableStateFlow(Session())
    abstract val demo: Boolean
    open val demoBars: List<Float?> = emptyList()

    abstract suspend fun start()

    abstract suspend fun account(action: String, email: String, password: String, code: String)

    abstract suspend fun select(id: Long)

    abstract suspend fun create(name: String, city: String, lat: Double, lon: Double)

    abstract suspend fun refresh()

    abstract suspend fun publish(c: Control, target: Map<String, Any>)

    abstract suspend fun history(zone: ZoneId, today: LocalDate): List<Bucket>

    open fun wifiFrequency(): Int? = null

    open suspend fun prepareAp(): ApTicket = error("AP setup is unavailable in the demo")

    abstract suspend fun pair(
        method: String,
        ssid: String,
        password: String,
        index: Int,
        ticket: ApTicket?,
    ): String

    abstract suspend fun renameDevice(c: Control, name: String)

    abstract fun cancel()

    open val discovery: NearbySearch? = null

    abstract suspend fun save(rule: Rule, control: Control, zone: ZoneId): Rule

    abstract suspend fun delete(rule: Rule)

    abstract suspend fun removeDevice(c: Control)

    abstract suspend fun updateHome(name: String, city: String, lat: Double, lon: Double)

    abstract suspend fun room(name: String)

    abstract suspend fun editRoom(id: Long, name: String?)

    abstract suspend fun assign(c: Control, room: Long)

    open fun scenario(name: String) {
        error("Diagnostic simulations are unavailable")
    }

    open val presets: Map<String, Map<String, IntentValue>> = emptyMap()
    open val initialRules: List<Rule> = emptyList()
}

fun decorate(list: List<Control>, prefs: Options) =
    list
        .map { c ->
            val k = c.key
            c.copy(
                title = prefs["name:$k"] ?: c.title,
                hidden = prefs["hide:$k"]?.toBoolean() ?: c.hidden,
                room = prefs["room:$k"] ?: c.room,
                heating = prefs["heat:$k"]?.toBoolean() ?: c.heating,
                balcony = prefs["solar:$k"]?.toBoolean() ?: c.balcony,
                quick = prefs["quick:$k"]?.toBoolean() ?: c.quick,
                approved = prefs["allow:$k"]?.toBoolean() ?: c.approved,
            )
        }
        .sortedBy {
            prefs["order:" + it.key]?.toIntOrNull()
                ?: list.indexOfFirst { item -> item.key == it.key }
        }

fun sceneValue(i: IntentValue) =
    JSONObject().apply {
        put("p", i.power)
        put("b", i.brightness)
        put("t", i.temperature)
        put("h", i.hue)
        put("s", i.saturation)
    }

fun JSONObject.intent() =
    IntentValue(
        if (has("p")) getBoolean("p") else null,
        optInt("b", -1).takeIf { it >= 0 },
        optInt("t", -1).takeIf { it >= 0 },
        optInt("h", -1).takeIf { it >= 0 },
        optInt("s", 100),
    )

fun Control.snapshot() =
    IntentValue(
        last?.value as? Boolean,
        brightness,
        if (!colourMode) white?.let { dp -> number(dp)?.let(dp::percent) } else null,
        if (colourMode) hsv?.take(4)?.toInt(16) else null,
        hsv?.substring(4, 8)?.toInt(16)?.div(10) ?: 100,
    )

fun List<Bucket>.coverage(keys: List<String>, dates: List<LocalDate>): Coverage {
    val entries = filter { it.quality == "Measured" }.associateBy { it.device to it.day }
    return total(
        keys.flatMap { key ->
            dates.map { entries[key to it.toString()]?.value?.toBigDecimalOrNull() }
        }
    )
}

fun csv(rows: List<Bucket>, controls: List<Control>): String = buildString {
    appendLine("Device,Day,Zone,kWh,Source,Quality,Retrieved UTC")
    rows.forEach { row ->
        val name = controls.find { it.key == row.device }?.title ?: "Unavailable"
        val safe =
            name.replace("\"", "\"\"").replace(Regex("[\\r\\n]"), " ").let {
                if (it.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'$it" else it
            }
        appendLine(
            "\"$safe\",${row.day},${row.zone},${row.value.orEmpty()},${row.source},${row.quality},${java.time.Instant.ofEpochMilli(row.fetched)}"
        )
    }
}

fun parseStatistics(
    raw: String,
    scope: String,
    key: String,
    start: LocalDate,
    today: LocalDate,
    zone: ZoneId,
    unit: String,
    scale: Int,
): List<Bucket> {
    val json = JSONObject(raw)
    check(json.optBoolean("success", true))
    val result = json.optJSONObject("result") ?: json
    val series = result.optJSONObject("result") ?: result
    val now = System.currentTimeMillis()
    return generateSequence(start) { it.plusDays(1) }
        .takeWhile { it <= today }
        .map { date ->
            val n =
                series
                    .optString(date.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE))
                    .toBigDecimalOrNull()
                    ?.takeIf { it.signum() >= 0 }
            val value =
                when (unit) {
                    "kWh" -> n
                    "Wh" -> n?.movePointLeft(3)
                    "raw-kWh" -> n?.movePointLeft(scale)
                    else -> error("Unknown statistics unit")
                }
            bucket(scope, key, date, zone, "Tuya", value, now)
        }
        .toList()
}
