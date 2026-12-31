// Icon library coverage, search aliases, saved choices and icon colour contrast.
package abode

import abode.home.*
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.*
import org.junit.Test

class IconTest {
    private fun ids(query: String) = IconLibrary.search(query).map { it.id }

    private fun plug(title: String, heating: Boolean = false, device: String = "device") =
        Control(device, title, Kind.PLUG, "1", emptyMap(), emptyMap(), true, heating = heating)

    @Test
    fun libraryIsLargeUniqueAndCoversEveryRequestedIcon() {
        assertTrue(IconLibrary.all.size >= 100)
        assertEquals(IconLibrary.all.size, IconLibrary.all.map { it.id }.toSet().size)
        assertEquals(IconLibrary.all.size, IconLibrary.all.map { it.res }.toSet().size)
        val labels = IconLibrary.all.map { it.label.lowercase() }
        val requested =
            """bulb,ceiling light,downlight,cove lighting,led strip,floor lamp,table lamp,bedside lamp,
            chandelier,pendant light,outdoor light,decorative lights,fairy lights,spotlight,wall light,
            geyser,water heater,room heater,radiator,air conditioner,ceiling fan,table fan,exhaust fan,
            air purifier,air cooler,humidifier,dehumidifier,refrigerator,microwave,oven,
            induction cooktop,electric kettle,coffee machine,toaster,mixer grinder,dishwasher,
            water purifier,chimney,air fryer,washing machine,dryer,vacuum cleaner,robot vacuum,iron,
            mosquito repellent,water pump,electric blanket,hair dryer,television,speaker,soundbar,
            gaming console,projector,computer,monitor,laptop,router,charger,ups,cctv camera,bedroom,
            living room,kitchen,bathroom,dining room,study,balcony,garden,terrace,garage,entrance,
            staircase,office,wardrobe,smart plug,power socket,extension board,switch,switchboard,
            power supply,battery,inverter,solar panel,electricity meter,house,star,heart,flower,plant,
            moon,sun,sunrise,sunset,lightning,festive lights,generic device"""
                .split(",")
                .map { it.trim() }
        assertEquals(emptyList<String>(), requested.filterNot { it in labels })
    }

    @Test
    fun searchUnderstandsAliases() {
        assertTrue(ids("geyser").containsAll(listOf("geyser", "water-heater")))
        assertEquals("geyser", ids("Geyser").first())
        assertTrue("air-conditioner" in ids("AC"))
        assertTrue("air-conditioner" in ids("a/c"))
        assertFalse("vacuum-cleaner" in ids("ac"))
        assertTrue("mosquito-repellent" in ids("All Out"))
        assertTrue(ids("diwali").containsAll(listOf("decorative-lights", "festive-lights")))
        assertTrue(ids("fridg").contains("refrigerator"))
        assertTrue(ids("Zephyr").isEmpty())
        assertTrue(ids(" ").isEmpty())
    }

    @Test
    fun recommendationsUseOnlyWhatTheNameSays() {
        val fallback = listOf("smart-plug", "generic")
        assertEquals(
            fallback,
            IconLibrary.recommended("Zephyr", fallback).map { it.id },
        )
        val repellent = IconLibrary.recommended("Hall Mosquito Repellent", fallback).map { it.id }
        assertTrue("mosquito-repellent" in repellent)
        assertFalse("air-conditioner" in IconLibrary.recommended("Vacuum", fallback).map { it.id })
    }

    @Test
    fun automaticIsTheDefaultAndIndependentOfTheSavedChoices() {
        val none: Options = emptyMap()
        assertEquals(Look("ShowerHead", "", false), none.look(plug("Bathroom Geyser", true)))
        assertEquals("Heater", none.look(plug("Room Heater", true)).icon)
        assertEquals("Droplets", none.look(plug("Kitchen Geyser", true)).icon)
        assertEquals("Plug", none.look(plug("Zephyr")).icon)
        val c = plug("Zephyr")
        val coloured = IconChoice(colour = "pink").entries(c.key).saved()
        assertEquals(Look("Plug", "colour:pink", false), coloured.look(c))
        val unknown = IconChoice("from-a-later-version").entries(c.key).saved()
        assertEquals("Plug", unknown.look(c).icon)
    }

    private fun Map<String, String?>.saved(): Options =
        filterValues { it != null }.mapValues { it.value!! }

    @Test
    fun choicesFollowTheDeviceNotItsNameOrRoom() {
        val c = plug("Zephyr")
        val choice = IconChoice("computer", false, "custom", "#3366FF")
        val prefs = choice.entries(c.key).saved()
        assertTrue(prefs.keys.all { it.endsWith(":device/1") })
        assertEquals(choice, prefs.iconChoice(c.key))
        assertEquals(prefs.look(c), prefs.look(c.copy(title = "Desktop", room = "Study")))
        assertEquals("Plug", prefs.look(plug("Zephyr", device = "another")).icon)
        assertEquals("", IconChoice("computer", true).entries(c.key).saved().look(c).icon)
        assertTrue(IconChoice().entries(c.key).values.all { it == null })
    }

    @Test
    fun switchboardAndChannelsAreIndependent() {
        val c = plug("Ceiling").copy(kind = Kind.BOARD, board = "Kitchen")
        val prefs = IconChoice("switchboard").entries(c.device).saved()
        assertEquals("switchboard", prefs.deviceLook(c).icon)
        assertFalse(prefs.look(c).custom)
        val channel = IconChoice("downlight").entries(c.key).saved()
        assertEquals("CookingPot", channel.deviceLook(c).icon)
        assertEquals("downlight", channel.look(c).icon)
    }

    @Test
    fun renamingAGroupCarriesItsIconAndDeletingClearsIt() {
        val from = "group:Evening"
        val prefs = IconChoice("diya", colour = "amber").entries(from).saved()
        val moved = (prefs + prefs.moveIcon(from, "group:Diwali")).saved()
        assertEquals("diya", moved.groupLook("group:Diwali").icon)
        assertEquals("Layers", moved.groupLook(from).icon)
        assertTrue((prefs + prefs.moveIcon(from, null)).saved().isEmpty())
    }

    @Test
    fun recentIconsStayShortAndUnique() {
        var prefs: Options = emptyMap()
        (IconLibrary.all.take(12) + IconLibrary.all[11]).forEach {
            prefs = prefs.withRecent(it.id).saved()
        }
        assertEquals(8, prefs.recentIcons.size)
        assertEquals(IconLibrary.all[11], prefs.recentIcons.first())
    }

    @Test
    fun everyIconColourReadsOnItsCardInEveryTheme() {
        val themes =
            listOf(false to false, true to false, true to true).flatMap { (dark, amoled) ->
                listOf(
                    abodePalette(dark, amoled),
                    abodePalette(dark, amoled, custom = Color.Red),
                    abodePalette(dark, amoled, if (dark) darkColorScheme() else lightColorScheme()),
                )
            }
        val names =
            IconColour.entries.filter { it.id.isNotEmpty() }.map { "colour:${it.id}" } +
                listOf("#000000", "#FFFFFF", "#0000FF", "#FFFF00", "tone:WATER")
        for (p in themes) for (name in names) {
            val c = p.tint(null, name)
            assertTrue("$name ${contrast(c, p.surface)}", contrast(c, p.surface) >= 4.5f)
        }
    }
}
