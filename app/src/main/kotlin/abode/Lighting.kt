// Summarise bulb reports and map the built-in foreground scenes.
package abode

fun lampSummary(items: List<Control>, now: Long): String {
    val count = items.count { it.current(now) == true }
    val unknown = items.count { it.current(now) == null }
    val mode =
        when {
            unknown > 0 -> "$unknown unknown"
            count in 1 until items.size -> "Mixed power"
            items.map { it.colourMode to it.hsv }.distinct().size > 1 -> "Mixed colours"
            items.all { it.colourMode } -> "Colour"
            items.all { (it.white?.let { d -> it.number(d)?.let(d::percent) } ?: 100) < 35 } ->
                "Warm white"
            else -> "White"
        }
    return "$count of ${items.size} on · $mode"
}

fun HomeModel.lampPreset(name: String): Map<String, IntentValue> {
    val m = this
    val defaults = api.presets
    return defaults[name]
        ?: m.lamps
            .mapIndexed { i, c ->
                c.key to
                    when (name) {
                        "Sleep" -> if (i == 1) IntentValue(true, 5, 10) else IntentValue(false)
                        "Sunset" ->
                            if (i == 1) IntentValue(true, 25, 10)
                            else
                                IntentValue(
                                    true,
                                    if (i == 0) 50 else 35,
                                    hue = if (i == 0) 325 else 12,
                                    saturation = 70,
                                )
                        else -> IntentValue(true, if (i == 0) 85 else 70, 50)
                    }
            }
            .toMap()
}
