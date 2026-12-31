// Icon choices for devices, channels and groups. Local presentation only, never sent to Tuya.
package abode

import abode.home.IconColour
import abode.home.IconLibrary
import abode.home.glyphId

/** The Flower Lamp group. Saved groups use their own preference key, "group:<name>". */
internal const val FLOWER = "group/flower/lights"

private const val ICON = "icon"
private const val HIDDEN = "iconHidden"
private const val COLOUR = "iconColour"
private const val HEX = "iconHex"
private const val RECENT = "recentIcons"
private const val MAX_RECENT = 8

/** What to draw. A blank icon means hidden. [custom] is false for the automatic icon. */
internal data class Look(val icon: String, val tone: String, val custom: Boolean) {
    val res
        get() = icon.takeIf { it.isNotEmpty() }?.let(::glyphId)
}

/** One saved choice. A blank [icon] or [colour] means automatic. */
internal data class IconChoice(
    val icon: String = "",
    val hidden: Boolean = false,
    val colour: String = "",
    val hex: String = "",
) {
    /** [name] is the automatic icon, which keeps its category colour. */
    fun look(name: String): Look {
        if (hidden) return Look("", "", false)
        // An icon that this version does not know falls back to the automatic one.
        val chosen = IconLibrary[icon]
        val hue =
            when {
                colour == IconColour.CUSTOM.id -> hex.takeIf { hex(it) != null }
                colour.isNotEmpty() && IconColour.entries.any { it.id == colour } -> "colour:$colour"
                else -> null
            }
        return Look(
            chosen?.id ?: name,
            hue ?: if (chosen != null) "tone:" + chosen.tone.name else "",
            chosen != null,
        )
    }

    fun entries(target: String): Map<String, String?> =
        mapOf(
            "$ICON:$target" to icon.ifEmpty { null },
            "$HIDDEN:$target" to if (hidden) "true" else null,
            "$COLOUR:$target" to colour.ifEmpty { null },
            "$HEX:$target" to hex.ifEmpty { null },
        )
}

/** Targets are "device/channel", "device" for a whole switchboard, or a group key. */
internal fun Options.iconChoice(target: String) =
    IconChoice(
        this["$ICON:$target"].orEmpty(),
        this["$HIDDEN:$target"] == "true",
        this["$COLOUR:$target"].orEmpty(),
        this["$HEX:$target"].orEmpty(),
    )

/** Saved groups are keyed by name, so a rename has to carry the choice to the new key. */
internal fun Options.moveIcon(from: String, to: String?): Map<String, String?> =
    IconChoice().entries(from) + if (to == null) emptyMap() else iconChoice(from).entries(to)

internal val Options.recentIcons
    get() = this[RECENT].orEmpty().split(",").mapNotNull { IconLibrary[it] }

internal fun Options.withRecent(id: String): Map<String, String?> =
    mapOf(
        RECENT to
            (listOf(id) + recentIcons.map { it.id }).distinct().take(MAX_RECENT).joinToString(",")
    )

internal val Control.glyph
    get() =
        when {
            kind == Kind.LAMP -> "Lightbulb"
            kind == Kind.BOARD -> "ToggleRight"
            heating && title.contains("bath", true) -> "ShowerHead"
            heating && title.contains("heater", true) -> "Heater"
            heating -> "Droplets"
            balcony -> "Sunset"
            else -> "Plug"
        }

internal fun roomGlyph(name: String) =
    when {
        name.contains("kitchen", true) -> "CookingPot"
        name.contains("bed", true) -> "BedDouble"
        name.contains("living", true) -> "Sofa"
        else -> "House"
    }

/** One plug, bulb or switch channel. */
internal fun Options.look(c: Control) = iconChoice(c.key).look(c.glyph)

/** The whole device, which for a switchboard is not the same as any of its channels. */
internal fun Options.deviceLook(c: Control) =
    if (c.kind == Kind.BOARD)
        iconChoice(c.device).look(roomGlyph(c.board.ifBlank { c.room }))
    else look(c)

internal fun Options.groupLook(target: String) =
    iconChoice(target).look(if (target == FLOWER) "LampFloor" else "Layers")

/** A settings row that states the current choice and opens the picker. */
internal fun Parts.iconRow(
    label: String,
    look: Look,
    target: String,
    open: (String, String) -> Unit,
) =
    row(
        label,
        when {
            look.icon.isEmpty() -> "Hidden"
            look.custom -> IconLibrary[look.icon]?.label.orEmpty()
            else -> "Automatic"
        },
        look.icon,
        look.tone,
    ) {
        open("Icon", target)
    }
