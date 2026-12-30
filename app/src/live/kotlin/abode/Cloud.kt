// SmartLife-owned solar and weekly scenes and the optional statistics service.
package abode

import abode.app.BuildConfig
import com.thingclips.smart.home.sdk.ThingHomeSdk as SDK
import com.thingclips.smart.home.sdk.bean.HomeBean
import com.thingclips.smart.home.sdk.bean.scene.*
import com.thingclips.smart.home.sdk.bean.scene.condition.rule.SunSetRiseRule
import com.thingclips.smart.home.sdk.bean.scene.condition.rule.TimerRule
import com.thingclips.smart.home.sdk.callback.IThingResultCallback
import com.thingclips.smart.sdk.api.IThingDataCallback
import java.lang.reflect.Modifier
import java.time.*
import java.time.format.DateTimeFormatter.BASIC_ISO_DATE
import java.util.UUID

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
    require(
        r.key == c.key && (!r.enabled || !r.on || c.approved && !c.heating) && r.offset in -120..120
    )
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

// Tuya documents this optional helper but does not ship it in the base SDK.
// Require the entitled class and owner-confirmed aggregation units before importing.
suspend fun statistics(s: Session, zone: ZoneId, today: LocalDate): List<Bucket> {
    val keys = s.controls.filter { it.spec("add_ele")?.numeric == true && it.kind == Kind.PLUG }
    if (keys.isEmpty()) return emptyList()
    if (BuildConfig.STATS_CLASS.isBlank() || BuildConfig.STATS_ZONE != zone.id)
        error("Statistics not configured")
    val helper = Class.forName(BuildConfig.STATS_CLASS)
    val method = helper.methods.single { it.name == "getDayData" && it.parameterCount == 8 }
    val receiver =
        if (Modifier.isStatic(method.modifiers)) null else helper.getField("INSTANCE").get(null)
    val start = today.minusMonths(1).withDayOfMonth(1)
    return keys.flatMap { c ->
        val dp = requireNotNull(c.spec("add_ele"))
        val raw =
            call<String>("Meter statistics") {
                val callback =
                    object : IThingDataCallback<String?> {
                        override fun onSuccess(value: String?) {
                            if (value == null) fail("empty") else ok(value)
                        }

                        override fun onError(code: String?, message: String?) = fail(code)
                    }
                val id =
                    if (method.parameterTypes[1] == String::class.java) dp.id else dp.id.toInt()
                method.invoke(
                    receiver,
                    c.device,
                    id,
                    "sum",
                    start.format(BASIC_ISO_DATE),
                    today.format(BASIC_ISO_DATE),
                    2,
                    true,
                    callback,
                )
            }
        parseStatistics(raw, s.scope, c.key, start, today, zone, BuildConfig.STATS_UNIT, dp.scale)
    }
}
