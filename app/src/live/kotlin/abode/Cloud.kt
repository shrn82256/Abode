// SmartLife-owned solar and weekly scenes and daily energy statistics.
package abode

import android.util.Log
import com.thingclips.businessapiextensionkit.ThingSmartBusinessRequest
import com.thingclips.smart.home.sdk.ThingHomeSdk as SDK
import com.thingclips.smart.home.sdk.bean.HomeBean
import com.thingclips.smart.home.sdk.bean.scene.*
import com.thingclips.smart.home.sdk.bean.scene.condition.rule.SunSetRiseRule
import com.thingclips.smart.home.sdk.bean.scene.condition.rule.TimerRule
import com.thingclips.smart.home.sdk.callback.IThingResultCallback
import com.thingclips.smart.sdk.api.IThingDataCallback
import java.time.*
import java.time.format.DateTimeFormatter.BASIC_ISO_DATE
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay

private suspend fun <T> scene(block: (IThingResultCallback<T>) -> Unit) =
    call<T>("Cloud rule") {
        block(
            object : IThingResultCallback<T> {
                override fun onSuccess(value: T) = ok(value)

                override fun onError(code: String?, message: String?) = fail(code)
            }
        )
    }

private fun tag(home: HomeBean, r: Rule) =
    "Abode " +
        r.event +
        " " +
        UUID.nameUUIDFromBytes("${home.homeId}/${r.key}/${r.event}".toByteArray())
            .toString()
            .take(12)

private suspend fun owned(home: HomeBean, r: Rule): SceneBean? {
    val api = SDK.getSceneManagerInstance()
    val list = scene<List<SceneBean>> { api.getSceneList(home.homeId, it) }
    val matching = list.filter { it.name == tag(home, r) }
    check(matching.size <= 1) { "Duplicate rules need review" }
    val candidate =
        matching.singleOrNull()
            ?: run {
                check(r.providerId.isEmpty()) { "Rule moved or missing" }
                return null
            }
    check(r.providerId.isEmpty() || candidate.id == r.providerId)
    val detail = scene<SceneBean> { api.getSceneDetail(home.homeId, candidate.id, it) }
    val task = detail.actions.single()
    check(
        task.entityId == r.key.substringBeforeLast('/') &&
            task.executorProperty.keys == setOf(r.key.substringAfterLast('/'))
    )
    return detail
}

suspend fun deleteCloudRule(home: HomeBean, r: Rule) {
    val existing = requireNotNull(owned(home, r))
    val instance = SDK.newSceneInstance(existing.id)
    try {
        action("Delete rule") { instance.deleteSceneWithHomeId(home.homeId, it) }
    } finally {
        instance.onDestroy()
    }
}

suspend fun saveCloudRule(home: HomeBean, c: Control, r: Rule, zone: ZoneId): Rule {
    require(r.key == c.key && (!r.enabled || !r.on || !c.heating) && r.offset in -120..120)
    val api = SDK.getSceneManagerInstance()
    val existing = owned(home, r)
    if (!r.enabled) {
        val previous = requireNotNull(existing)
        val instance = SDK.newSceneInstance(previous.id)
        try {
            action("Disable rule") { instance.disableScene(previous.id, it) }
        } finally {
            instance.onDestroy()
        }
        check(owned(home, r)?.isEnabled == false)
        return r
    }
    val condition =
        if (r.event == "sunset" || r.event == "sunrise") {
            require(home.lon != 0.0 || home.lat != 0.0)
            val place =
                scene<PlaceFacadeBean> {
                    api.getCityByLatLng(home.lon.toString(), home.lat.toString(), it)
                }
            val type =
                if (r.event == "sunset") SunSetRiseRule.SunType.SUNSET
                else SunSetRiseRule.SunType.SUNRISE
            SceneCondition.createSunRiseSetCondition(
                place,
                SunSetRiseRule.newInstance(place, type, r.offset),
            )
        } else {
            LocalTime.parse(r.event)
            require(r.days.matches(Regex("[01]{7}")) && '1' in r.days)
            val timer = TimerRule.newInstance(zone.id, r.days, r.event, "")
            SceneCondition.createTimerCondition("Schedule", r.event, r.days, timer)
        }
    val task = SceneTask.createDpTask(c.device, HashMap(c.encode(IntentValue(r.on))))
    val saved =
        if (existing == null) {
            require(r.enabled)
            val background = scene<ArrayList<String>> { api.getSceneBgs(it) }.first()
            scene<SceneBean> {
                api.createScene(
                    home.homeId,
                    tag(home, r),
                    background,
                    listOf(condition),
                    listOf(task),
                    SceneBean.MATCH_TYPE_OR,
                    it,
                )
            }
        } else {
            val instance = SDK.newSceneInstance(existing.id)
            try {
                existing.conditions = listOf(condition)
                existing.actions = listOf(task)
                scene<SceneBean> { instance.modifyScene(existing, it) }
                action("Enable rule") { instance.enableScene(existing.id, it) }
            } finally {
                instance.onDestroy()
            }
            existing
        }
    val result = r.copy(providerId = saved.id)
    check(owned(home, result)?.isEnabled == r.enabled)
    return result
}

// Checked against live hourly data on 31 December 2026. Tuya labels daily totals in India time.
private val STATS_ZONE = ZoneId.of("Asia/Kolkata")
private const val STATS_GAP_MS = 1200L

/** Repeat a request Tuya refused only because another one was too recent. */
internal suspend fun <T> spaced(
    attempts: Int = 3,
    gap: Long = STATS_GAP_MS,
    retrying: () -> Unit = { Log.w("Abode", "Statistics request was rate limited. Trying again.") },
    request: suspend () -> T,
): T {
    repeat(attempts - 1) {
        try {
            return request()
        } catch (e: VendorError) {
            if (e.code != "FREQUENCY_LIMIT_ERROR") throw e
            retrying()
            delay(gap * (it + 1))
        }
    }
    return request()
}

/** Measured kWh per day from Tuya's cloud. One failing plug does not hide the others. */
suspend fun statistics(s: Session, zone: ZoneId, today: LocalDate): List<Bucket> {
    val plugs = s.controls.filter { it.spec("add_ele")?.numeric == true && it.kind == Kind.PLUG }
    if (plugs.isEmpty()) return emptyList()
    if (zone != STATS_ZONE) error("Statistics day boundaries are verified only for $STATS_ZONE")
    val start = today.minusMonths(1).withDayOfMonth(1)
    val results =
        plugs.mapIndexed { i, c ->
            if (i > 0) delay(STATS_GAP_MS)
            try {
                val raw = spaced { dailyEnergy(c, start, today) }
                val now = parseStatistics(raw, s.scope, c.key, start, today, zone, "kWh", 0)
                Result.success(now)
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                val reason = (e as? VendorError)?.code ?: e.javaClass.simpleName
                Log.w("Abode", "Statistics unavailable for one plug ($reason)")
                Result.failure(e)
            }
        }
    if (results.none { it.isSuccess }) results.first().getOrThrow()
    return results.flatMap { it.getOrDefault(emptyList()) }
}

/** Daily sums of the incremental energy DP, scaled to kWh by Tuya, with gaps marked "#". */
private suspend fun dailyEnergy(c: Control, start: LocalDate, today: LocalDate): String =
    call("Meter statistics") {
        val callback =
            object : IThingDataCallback<String?> {
                override fun onSuccess(value: String?) {
                    if (value == null) fail("empty") else ok(value)
                }

                override fun onError(code: String?, message: String?) = fail(code)
            }
        ThingSmartBusinessRequest.getDayData(
            c.device,
            requireNotNull(c.spec("add_ele")).id,
            ThingSmartBusinessRequest.StatType.SUM.value,
            start.format(BASIC_ISO_DATE),
            today.format(BASIC_ISO_DATE),
            2,
            true,
            callback,
        )
    }
