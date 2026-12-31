// Bundled device icons with offline search. IDs are saved in preferences and must stay stable.
package abode.home

import abode.app.R

data class DeviceIcon(
    val id: String,
    val label: String,
    val category: String,
    val tone: Tone,
    val res: Int,
    val aliases: String,
) {
    internal val words = "$label $aliases $category".words()
    internal val phrase = " " + words.joinToString(" ") + " "
}

private fun String.words() = lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

object IconLibrary {
    val all = deviceIcons()
    val categories = all.map { it.category }.distinct()
    private val byId = all.associateBy { it.id }
    private val byRes = all.associateBy { it.res }

    operator fun get(id: String?) = byId[id]

    fun of(res: Int?) = byRes[res]

    /**
     * Every word of the query must start a word of the icon, so "ac" never matches "vacuum". Exact
     * words rank above partial ones.
     */
    fun search(query: String): List<DeviceIcon> {
        val terms = query.replace("a/c", "ac", true).words()
        if (terms.isEmpty()) return emptyList()
        return all.mapNotNull { icon ->
                val score =
                    terms.sumOf { t ->
                        when {
                            t in icon.label.words() -> 3
                            t in icon.words -> 2
                            icon.words.any { it.startsWith(t) } -> 1
                            else -> return@mapNotNull null
                        }.toInt()
                    }
                icon to score
            }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    /** Icons for a device type, led by any that the user's own name for it mentions. */
    fun recommended(name: String, ids: List<String>): List<DeviceIcon> {
        val title = " " + name.words().joinToString(" ") + " "
        val named =
            all.filter { icon ->
                (listOf(icon.label) + phrases.filter { " $it " in icon.phrase }).any {
                    " " + it.lowercase() + " " in title
                }
            }
        return (named + ids.mapNotNull(::get)).distinct().take(12)
    }

    // Alias phrases that may appear in a device name. A name without one implies nothing.
    private val phrases =
        listOf("geyser", "heater", "all out", "good knight", "tv", "ac", "pc", "ro", "desktop")
}

// Generated table. Edit and run tools/icons.py instead of changing it here.
private fun deviceIcons() =
    listOf(
        DeviceIcon("bulb", "Bulb", "Lighting", Tone.LIGHT, R.drawable.abode_ui_lightbulb, "light lamp led smart bulb"),
        DeviceIcon("ceiling-light", "Ceiling light", "Lighting", Tone.LIGHT, R.drawable.abode_icon_lamp_ceiling, "light lamp panel"),
        DeviceIcon("downlight", "Downlight", "Lighting", Tone.LIGHT, R.drawable.abode_icon_downlight, "light recessed spot cob ceiling"),
        DeviceIcon("cove-light", "Cove lighting", "Lighting", Tone.LIGHT, R.drawable.abode_icon_cove, "light false ceiling subtle ambient indirect"),
        DeviceIcon("led-strip", "LED strip", "Lighting", Tone.LIGHT, R.drawable.abode_icon_led_strip, "light tape rope profile"),
        DeviceIcon("tube-light", "Tube light", "Lighting", Tone.LIGHT, R.drawable.abode_icon_tube_light, "light batten fluorescent"),
        DeviceIcon("floor-lamp", "Floor lamp", "Lighting", Tone.LIGHT, R.drawable.abode_ui_lamp_floor, "light standing"),
        DeviceIcon("table-lamp", "Table lamp", "Lighting", Tone.LIGHT, R.drawable.abode_icon_lamp, "light"),
        DeviceIcon("desk-lamp", "Desk lamp", "Lighting", Tone.LIGHT, R.drawable.abode_icon_lamp_desk, "light study reading"),
        DeviceIcon("bedside-lamp", "Bedside lamp", "Lighting", Tone.LIGHT, R.drawable.abode_icon_bedside, "light night nightstand"),
        DeviceIcon("chandelier", "Chandelier", "Lighting", Tone.LIGHT, R.drawable.abode_icon_chandelier, "light jhoomar crystal"),
        DeviceIcon("pendant-light", "Pendant light", "Lighting", Tone.LIGHT, R.drawable.abode_icon_pendant, "light hanging"),
        DeviceIcon("outdoor-light", "Outdoor light", "Lighting", Tone.LIGHT, R.drawable.abode_icon_lantern, "light lantern gate garden porch balcony"),
        DeviceIcon("wall-light", "Wall light", "Lighting", Tone.LIGHT, R.drawable.abode_icon_lamp_wall_down, "light sconce"),
        DeviceIcon("uplighter", "Wall uplighter", "Lighting", Tone.LIGHT, R.drawable.abode_icon_lamp_wall_up, "light sconce"),
        DeviceIcon("spotlight", "Spotlight", "Lighting", Tone.LIGHT, R.drawable.abode_icon_spotlight, "light track focus"),
        DeviceIcon("decorative-lights", "Decorative lights", "Lighting", Tone.LIGHT, R.drawable.abode_ui_sparkles, "light diwali christmas festival party"),
        DeviceIcon("fairy-lights", "Fairy lights", "Lighting", Tone.LIGHT, R.drawable.abode_icon_fairy_lights, "light string diwali christmas festival decorative"),
        DeviceIcon("night-light", "Night light", "Lighting", Tone.LIGHT, R.drawable.abode_icon_moon_star, "light sleep"),
        DeviceIcon("geyser", "Geyser", "Heating & cooling", Tone.WATER, R.drawable.abode_icon_geyser, "water heater boiler hot water bathroom"),
        DeviceIcon("water-heater", "Water heater", "Heating & cooling", Tone.WATER, R.drawable.abode_icon_water_heater, "geyser boiler hot water bathroom"),
        DeviceIcon("shower", "Shower", "Heating & cooling", Tone.WATER, R.drawable.abode_ui_shower_head, "geyser water heater hot water bathroom"),
        DeviceIcon("hot-water", "Hot water", "Heating & cooling", Tone.WATER, R.drawable.abode_ui_droplets, "geyser water heater boiler"),
        DeviceIcon("room-heater", "Room heater", "Heating & cooling", Tone.HEAT, R.drawable.abode_ui_heater, "warm blower convector"),
        DeviceIcon("radiator", "Radiator", "Heating & cooling", Tone.HEAT, R.drawable.abode_icon_radiator, "room heater warm oil filled"),
        DeviceIcon("air-conditioner", "Air conditioner", "Heating & cooling", Tone.WATER, R.drawable.abode_icon_air_vent, "ac a/c aircon split cooling"),
        DeviceIcon("fan", "Fan", "Heating & cooling", Tone.WATER, R.drawable.abode_icon_fan, "air cooling"),
        DeviceIcon("ceiling-fan", "Ceiling fan", "Heating & cooling", Tone.WATER, R.drawable.abode_icon_ceiling_fan, "air cooling"),
        DeviceIcon("table-fan", "Table fan", "Heating & cooling", Tone.WATER, R.drawable.abode_icon_table_fan, "air cooling pedestal"),
        DeviceIcon("exhaust-fan", "Exhaust fan", "Heating & cooling", Tone.WATER, R.drawable.abode_icon_exhaust_fan, "air ventilation bathroom kitchen"),
        DeviceIcon("air-purifier", "Air purifier", "Heating & cooling", Tone.PLUG, R.drawable.abode_icon_air_purifier, "clean filter hepa"),
        DeviceIcon("air-cooler", "Air cooler", "Heating & cooling", Tone.WATER, R.drawable.abode_icon_air_cooler, "desert cooling"),
        DeviceIcon("humidifier", "Humidifier", "Heating & cooling", Tone.WATER, R.drawable.abode_icon_humidifier, "mist vapour diffuser"),
        DeviceIcon("dehumidifier", "Dehumidifier", "Heating & cooling", Tone.WATER, R.drawable.abode_icon_dehumidifier, "dry moisture"),
        DeviceIcon("thermostat", "Thermostat", "Heating & cooling", Tone.HEAT, R.drawable.abode_ui_thermometer, "temperature"),
        DeviceIcon("cooling", "Cooling", "Heating & cooling", Tone.WATER, R.drawable.abode_icon_snowflake, "ac cold freezer"),
        DeviceIcon("refrigerator", "Refrigerator", "Kitchen", Tone.KITCHEN, R.drawable.abode_icon_refrigerator, "fridge freezer"),
        DeviceIcon("microwave", "Microwave", "Kitchen", Tone.KITCHEN, R.drawable.abode_icon_microwave, "oven"),
        DeviceIcon("oven", "Oven", "Kitchen", Tone.KITCHEN, R.drawable.abode_icon_oven, "otg baking"),
        DeviceIcon("induction", "Induction cooktop", "Kitchen", Tone.KITCHEN, R.drawable.abode_icon_induction, "stove hob cooker"),
        DeviceIcon("kettle", "Electric kettle", "Kitchen", Tone.KITCHEN, R.drawable.abode_icon_kettle, "tea boil water"),
        DeviceIcon("coffee-machine", "Coffee machine", "Kitchen", Tone.KITCHEN, R.drawable.abode_icon_coffee, "espresso tea"),
        DeviceIcon("toaster", "Toaster", "Kitchen", Tone.KITCHEN, R.drawable.abode_icon_toaster, "bread sandwich"),
        DeviceIcon("mixer-grinder", "Mixer grinder", "Kitchen", Tone.KITCHEN, R.drawable.abode_icon_blender, "juicer blender mixie"),
        DeviceIcon("dishwasher", "Dishwasher", "Kitchen", Tone.KITCHEN, R.drawable.abode_icon_dishwasher, "dishes"),
        DeviceIcon("water-purifier", "Water purifier", "Kitchen", Tone.WATER, R.drawable.abode_icon_water_purifier, "ro filter aquaguard kent"),
        DeviceIcon("chimney", "Chimney", "Kitchen", Tone.KITCHEN, R.drawable.abode_icon_chimney, "hood exhaust"),
        DeviceIcon("air-fryer", "Air fryer", "Kitchen", Tone.KITCHEN, R.drawable.abode_icon_air_fryer, "fry"),
        DeviceIcon("rice-cooker", "Rice cooker", "Kitchen", Tone.KITCHEN, R.drawable.abode_icon_rice_cooker, "instant pot"),
        DeviceIcon("cooking-pot", "Cooking pot", "Kitchen", Tone.KITCHEN, R.drawable.abode_ui_cooking_pot, "kitchen cooker"),
        DeviceIcon("stove", "Stove", "Kitchen", Tone.KITCHEN, R.drawable.abode_icon_flame, "gas fire hob"),
        DeviceIcon("washing-machine", "Washing machine", "Home appliances", Tone.WATER, R.drawable.abode_icon_washing_machine, "laundry washer"),
        DeviceIcon("dryer", "Dryer", "Home appliances", Tone.HEAT, R.drawable.abode_icon_dryer, "laundry clothes tumble"),
        DeviceIcon("vacuum-cleaner", "Vacuum cleaner", "Home appliances", Tone.PLUG, R.drawable.abode_icon_vacuum, "hoover cleaning"),
        DeviceIcon("robot-vacuum", "Robot vacuum", "Home appliances", Tone.PLUG, R.drawable.abode_icon_robot_vacuum, "cleaning roomba"),
        DeviceIcon("iron", "Iron", "Home appliances", Tone.HEAT, R.drawable.abode_icon_iron, "press clothes"),
        DeviceIcon("mosquito-repellent", "Mosquito repellent", "Home appliances", Tone.PLUG, R.drawable.abode_icon_bug_off, "all out good knight goodknight insect"),
        DeviceIcon("mosquito-vaporiser", "Mosquito vaporiser", "Home appliances", Tone.PLUG, R.drawable.abode_icon_mosquito_vaporiser, "all out good knight goodknight repellent liquid"),
        DeviceIcon("water-pump", "Water pump", "Home appliances", Tone.WATER, R.drawable.abode_icon_water_pump, "motor tank"),
        DeviceIcon("electric-blanket", "Electric blanket", "Home appliances", Tone.HEAT, R.drawable.abode_icon_electric_blanket, "bed warm"),
        DeviceIcon("hair-dryer", "Hair dryer", "Home appliances", Tone.HEAT, R.drawable.abode_icon_hair_dryer, "blow"),
        DeviceIcon("aquarium", "Aquarium", "Home appliances", Tone.WATER, R.drawable.abode_icon_aquarium, "fish tank"),
        DeviceIcon("treadmill", "Gym equipment", "Home appliances", Tone.PLUG, R.drawable.abode_icon_dumbbell, "treadmill exercise"),
        DeviceIcon("sprinkler", "Sprinkler", "Home appliances", Tone.WATER, R.drawable.abode_icon_droplet, "irrigation garden water"),
        DeviceIcon("television", "Television", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_tv, "tv screen"),
        DeviceIcon("speaker", "Speaker", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_speaker, "audio music"),
        DeviceIcon("soundbar", "Soundbar", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_soundbar, "audio speaker music"),
        DeviceIcon("gaming-console", "Gaming console", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_gamepad_2, "playstation ps5 xbox nintendo"),
        DeviceIcon("projector", "Projector", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_projector, "cinema"),
        DeviceIcon("set-top-box", "Set-top box", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_set_top_box, "tv dish cable streaming"),
        DeviceIcon("computer", "Computer", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_pc_case, "pc desktop cpu"),
        DeviceIcon("monitor", "Monitor", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_monitor, "screen display desktop"),
        DeviceIcon("laptop", "Laptop", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_laptop, "computer notebook"),
        DeviceIcon("router", "Router", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_router, "wifi internet modem"),
        DeviceIcon("charger", "Charger", "Entertainment & electronics", Tone.ENERGY, R.drawable.abode_icon_smartphone_charging, "phone mobile"),
        DeviceIcon("tablet", "Tablet", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_tablet, "ipad"),
        DeviceIcon("ups", "UPS", "Entertainment & electronics", Tone.ENERGY, R.drawable.abode_icon_ups, "battery backup"),
        DeviceIcon("cctv", "CCTV camera", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_cctv, "security"),
        DeviceIcon("camera", "Camera", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_camera, "photo"),
        DeviceIcon("printer", "Printer", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_printer, "scanner"),
        DeviceIcon("server", "Server", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_server, "nas storage"),
        DeviceIcon("radio", "Radio", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_ui_radio, "music audio"),
        DeviceIcon("music", "Music system", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_music, "audio hi-fi amplifier"),
        DeviceIcon("headphones", "Headphones", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_icon_headphones, "audio"),
        DeviceIcon("doorbell", "Doorbell", "Entertainment & electronics", Tone.PLUG, R.drawable.abode_ui_bell, "bell chime"),
        DeviceIcon("bedroom", "Bedroom", "Rooms & locations", Tone.BEDROOM, R.drawable.abode_ui_bed_double, "room bed"),
        DeviceIcon("guest-room", "Single bed", "Rooms & locations", Tone.BEDROOM, R.drawable.abode_icon_bed_single, "room guest bedroom"),
        DeviceIcon("living-room", "Living room", "Rooms & locations", Tone.BEDROOM, R.drawable.abode_ui_sofa, "room lounge hall drawing"),
        DeviceIcon("kitchen", "Kitchen", "Rooms & locations", Tone.KITCHEN, R.drawable.abode_icon_utensils, "room cooking"),
        DeviceIcon("bathroom", "Bathroom", "Rooms & locations", Tone.WATER, R.drawable.abode_ui_bath, "room washroom toilet"),
        DeviceIcon("dining-room", "Dining room", "Rooms & locations", Tone.KITCHEN, R.drawable.abode_icon_dining, "room table"),
        DeviceIcon("study", "Study", "Rooms & locations", Tone.SCENE, R.drawable.abode_ui_book_open, "room reading library"),
        DeviceIcon("balcony", "Balcony", "Rooms & locations", Tone.LIGHT, R.drawable.abode_icon_balcony, "outdoor"),
        DeviceIcon("garden", "Garden", "Rooms & locations", Tone.ENERGY, R.drawable.abode_icon_trees, "outdoor lawn"),
        DeviceIcon("terrace", "Terrace", "Rooms & locations", Tone.LIGHT, R.drawable.abode_icon_terrace, "outdoor roof patio"),
        DeviceIcon("garage", "Garage", "Rooms & locations", Tone.OFFLINE, R.drawable.abode_icon_warehouse, "parking"),
        DeviceIcon("parking", "Car", "Rooms & locations", Tone.OFFLINE, R.drawable.abode_icon_car, "garage parking porch"),
        DeviceIcon("entrance", "Entrance", "Rooms & locations", Tone.LIGHT, R.drawable.abode_ui_door_open, "door foyer main gate"),
        DeviceIcon("staircase", "Staircase", "Rooms & locations", Tone.LIGHT, R.drawable.abode_icon_staircase, "stairs steps"),
        DeviceIcon("office", "Office", "Rooms & locations", Tone.SCENE, R.drawable.abode_icon_briefcase, "room work"),
        DeviceIcon("wardrobe", "Wardrobe", "Rooms & locations", Tone.BEDROOM, R.drawable.abode_icon_wardrobe, "closet cupboard almirah"),
        DeviceIcon("kids-room", "Kids room", "Rooms & locations", Tone.BEDROOM, R.drawable.abode_icon_baby, "room children nursery"),
        DeviceIcon("reading-chair", "Armchair", "Rooms & locations", Tone.BEDROOM, R.drawable.abode_icon_armchair, "room chair"),
        DeviceIcon("store-room", "Store room", "Rooms & locations", Tone.OFFLINE, R.drawable.abode_icon_package, "room storage box"),
        DeviceIcon("laundry", "Laundry", "Rooms & locations", Tone.WATER, R.drawable.abode_icon_shirt, "room clothes utility"),
        DeviceIcon("smart-plug", "Smart plug", "Electrical", Tone.PLUG, R.drawable.abode_ui_plug, "outlet"),
        DeviceIcon("power-socket", "Power socket", "Electrical", Tone.PLUG, R.drawable.abode_icon_socket, "outlet wall point"),
        DeviceIcon("extension-board", "Extension board", "Electrical", Tone.PLUG, R.drawable.abode_icon_extension_board, "spike guard power strip"),
        DeviceIcon("switch", "Switch", "Electrical", Tone.PLUG, R.drawable.abode_ui_toggle_right, "toggle"),
        DeviceIcon("wall-switch", "Wall switch", "Electrical", Tone.PLUG, R.drawable.abode_icon_wall_switch, "switch rocker"),
        DeviceIcon("switchboard", "Switchboard", "Electrical", Tone.PLUG, R.drawable.abode_icon_switchboard, "switch board panel gang"),
        DeviceIcon("power-supply", "Power supply", "Electrical", Tone.ENERGY, R.drawable.abode_icon_power_supply, "adapter transformer smps"),
        DeviceIcon("battery", "Battery", "Electrical", Tone.ENERGY, R.drawable.abode_icon_battery_charging, "backup"),
        DeviceIcon("inverter", "Inverter", "Electrical", Tone.ENERGY, R.drawable.abode_icon_inverter, "backup"),
        DeviceIcon("solar-panel", "Solar panel", "Electrical", Tone.ENERGY, R.drawable.abode_icon_solar_panel, "sun"),
        DeviceIcon("electricity-meter", "Electricity meter", "Electrical", Tone.ENERGY, R.drawable.abode_icon_gauge, "energy meter"),
        DeviceIcon("ev-charger", "EV charger", "Electrical", Tone.ENERGY, R.drawable.abode_icon_ev_charger, "car electric vehicle"),
        DeviceIcon("power", "Power", "Electrical", Tone.PLUG, R.drawable.abode_ui_power, "on off"),
        DeviceIcon("cable", "Cable", "Electrical", Tone.PLUG, R.drawable.abode_ui_cable, "wire"),
        DeviceIcon("house", "House", "Miscellaneous", Tone.PLUG, R.drawable.abode_ui_house, "home"),
        DeviceIcon("star", "Star", "Miscellaneous", Tone.LIGHT, R.drawable.abode_icon_star, "favourite"),
        DeviceIcon("heart", "Heart", "Miscellaneous", Tone.ERROR, R.drawable.abode_ui_heart, "favourite love"),
        DeviceIcon("flower", "Flower", "Miscellaneous", Tone.SCENE, R.drawable.abode_icon_flower_2, "garden"),
        DeviceIcon("plant", "Plant", "Miscellaneous", Tone.ENERGY, R.drawable.abode_icon_sprout, "garden pot grow"),
        DeviceIcon("leaf", "Leaf", "Miscellaneous", Tone.ENERGY, R.drawable.abode_icon_leaf, "eco nature"),
        DeviceIcon("moon", "Moon", "Miscellaneous", Tone.SCENE, R.drawable.abode_ui_moon, "night sleep"),
        DeviceIcon("sun", "Sun", "Miscellaneous", Tone.LIGHT, R.drawable.abode_ui_sun, "day"),
        DeviceIcon("sunrise", "Sunrise", "Miscellaneous", Tone.LIGHT, R.drawable.abode_ui_sunrise, "morning dawn"),
        DeviceIcon("sunset", "Sunset", "Miscellaneous", Tone.LIGHT, R.drawable.abode_ui_sunset, "evening dusk balcony"),
        DeviceIcon("lightning", "Lightning", "Miscellaneous", Tone.ENERGY, R.drawable.abode_ui_zap, "electric energy power"),
        DeviceIcon("festive-lights", "Festive lights", "Miscellaneous", Tone.LIGHT, R.drawable.abode_icon_festive_lights, "light diwali christmas festival party"),
        DeviceIcon("diya", "Diya", "Miscellaneous", Tone.LIGHT, R.drawable.abode_icon_diya, "light diwali pooja puja temple lamp festival"),
        DeviceIcon("gift", "Gift", "Miscellaneous", Tone.SCENE, R.drawable.abode_icon_gift, "festival birthday"),
        DeviceIcon("pet", "Pet", "Miscellaneous", Tone.TIMER, R.drawable.abode_icon_paw_print, "dog cat feeder"),
        DeviceIcon("lock", "Lock", "Miscellaneous", Tone.OFFLINE, R.drawable.abode_icon_lock, "security door"),
        DeviceIcon("umbrella", "Umbrella", "Miscellaneous", Tone.WATER, R.drawable.abode_icon_umbrella, "rain"),
        DeviceIcon("pool", "Pool", "Miscellaneous", Tone.WATER, R.drawable.abode_icon_waves, "water swimming"),
        DeviceIcon("layers", "Group", "Miscellaneous", Tone.SCENE, R.drawable.abode_ui_layers, "several devices stack"),
        DeviceIcon("generic", "Generic device", "Miscellaneous", Tone.PLUG, R.drawable.abode_icon_generic, "custom other appliance"),
    )
