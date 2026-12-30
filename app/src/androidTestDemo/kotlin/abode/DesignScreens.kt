// Android instrumentation only. The 108 design states never enter a shipped APK.
package abode.home

// Synthetic design states. Keep in a dedicated preview-only source set.
val designScreenIds = listOf("home", "empty", "settings", "rooms", "newroom", "editroom", "deleteroom", "room", "assign", "edit", "channel", "allDevices", "plug", "small", "board", "boardinfo", "deviceSettings", "details", "remove", "removed", "confirm", "timer", "autooff", "lamp", "colour", "hex", "mixed", "groups", "nogroups", "groupguide", "sceneguide", "newgroup", "editgroup", "grouproom", "delgroup", "group", "sceneList", "newscene", "editscene", "delscene", "partial", "energy", "perEnergy", "compare", "tariff", "export", "gaps", "coverage", "balcony", "routines", "newrule", "rule", "target", "delrule", "location", "timezone", "away", "noaway", "awayselect", "quick", "result", "alerts", "notifications", "add", "method", "access", "denied", "wifi", "hotspot", "discover", "found", "connecting", "timeout", "inventory", "troubleshoot", "restricted", "paired", "welcome", "signin", "register", "forgot", "verify", "password", "homes", "createhome", "managehome", "permission", "account", "privacy", "deleteaccount", "signout", "diagnostics", "about", "appearance", "widgets", "widgetdone", "loading", "offline", "stale", "pending", "unconfirmed", "conflict", "hidden", "unsupported", "expired", "failed", "nohome", "ruleerror")

fun designScreen(id: String): UiPage = when (id) {
    "home" -> page_home()
    "empty" -> page_empty()
    "settings" -> page_settings()
    "rooms" -> page_rooms()
    "newroom" -> page_newroom()
    "editroom" -> page_editroom()
    "deleteroom" -> page_deleteroom()
    "room" -> page_room()
    "assign" -> page_assign()
    "edit" -> page_edit()
    "channel" -> page_channel()
    "allDevices" -> page_allDevices()
    "plug" -> page_plug()
    "small" -> page_small()
    "board" -> page_board()
    "boardinfo" -> page_boardinfo()
    "deviceSettings" -> page_deviceSettings()
    "details" -> page_details()
    "remove" -> page_remove()
    "removed" -> page_removed()
    "confirm" -> page_confirm()
    "timer" -> page_timer()
    "autooff" -> page_autooff()
    "lamp" -> page_lamp()
    "colour" -> page_colour()
    "hex" -> page_hex()
    "mixed" -> page_mixed()
    "groups" -> page_groups()
    "nogroups" -> page_nogroups()
    "groupguide" -> page_groupguide()
    "sceneguide" -> page_sceneguide()
    "newgroup" -> page_newgroup()
    "editgroup" -> page_editgroup()
    "grouproom" -> page_grouproom()
    "delgroup" -> page_delgroup()
    "group" -> page_group()
    "sceneList" -> page_sceneList()
    "newscene" -> page_newscene()
    "editscene" -> page_editscene()
    "delscene" -> page_delscene()
    "partial" -> page_partial()
    "energy" -> page_energy()
    "perEnergy" -> page_perEnergy()
    "compare" -> page_compare()
    "tariff" -> page_tariff()
    "export" -> page_export()
    "gaps" -> page_gaps()
    "coverage" -> page_coverage()
    "balcony" -> page_balcony()
    "routines" -> page_routines()
    "newrule" -> page_newrule()
    "rule" -> page_rule()
    "target" -> page_target()
    "delrule" -> page_delrule()
    "location" -> page_location()
    "timezone" -> page_timezone()
    "away" -> page_away()
    "noaway" -> page_noaway()
    "awayselect" -> page_awayselect()
    "quick" -> page_quick()
    "result" -> page_result()
    "alerts" -> page_alerts()
    "notifications" -> page_notifications()
    "add" -> page_add()
    "method" -> page_method()
    "access" -> page_access()
    "denied" -> page_denied()
    "wifi" -> page_wifi()
    "hotspot" -> page_hotspot()
    "discover" -> page_discover()
    "found" -> page_found()
    "connecting" -> page_connecting()
    "timeout" -> page_timeout()
    "inventory" -> page_inventory()
    "troubleshoot" -> page_troubleshoot()
    "restricted" -> page_restricted()
    "paired" -> page_paired()
    "welcome" -> page_welcome()
    "signin" -> page_signin()
    "register" -> page_register()
    "forgot" -> page_forgot()
    "verify" -> page_verify()
    "password" -> page_password()
    "homes" -> page_homes()
    "createhome" -> page_createhome()
    "managehome" -> page_managehome()
    "permission" -> page_permission()
    "account" -> page_account()
    "privacy" -> page_privacy()
    "deleteaccount" -> page_deleteaccount()
    "signout" -> page_signout()
    "diagnostics" -> page_diagnostics()
    "about" -> page_about()
    "appearance" -> page_appearance()
    "widgets" -> page_widgets()
    "widgetdone" -> page_widgetdone()
    "loading" -> page_loading()
    "offline" -> page_offline()
    "stale" -> page_stale()
    "pending" -> page_pending()
    "unconfirmed" -> page_unconfirmed()
    "conflict" -> page_conflict()
    "hidden" -> page_hidden()
    "unsupported" -> page_unsupported()
    "expired" -> page_expired()
    "failed" -> page_failed()
    "nohome" -> page_nohome()
    "ruleerror" -> page_ruleerror()
    else -> error("Unknown demo route")
}

private fun page_home(): UiPage = UiPage("home", "My home", "Demo · 10 controls on",
    listOf(
        UiPart("meter", "Heating today", "1,984 W now", "Zap", "energy", "5,5,6,6,5,6,7,11,12,22,44,51,46,16,10,8,9,13,30,28,15,12,9,8,9,10,7,8,7,12,14,10,9,16,20,20,26,41,55,53,57", "4.82"),
        UiPart("title", "Geysers & heater", "1 of 3 on", "", "away"),
        UiPart("panel", children = listOf(
        UiPart("power", "Bathroom Geyser", "On · 1,984 W · 2.74 kWh", "ShowerHead", "plug:0", "mint", "1"),
        UiPart("power", "Kitchen Geyser", "Off · 0 W · 1.36 kWh", "Droplets", "plug:1", "mint", "0"),
        UiPart("power", "Room Heater", "Off · 0 W · 0.72 kWh", "Heater", "plug:2", "mint", "0")
    )),
        UiPart("collapse", "Other plugs (4)", "", "", "flip:expand", "", "0", children = listOf(
        UiPart("panel", children = listOf(
        UiPart("mini", "Bedroom Repellent", "Bedroom", "Plug", "plug:3", "mint", "1"),
        UiPart("mini", "Study Repellent", "Study", "Plug", "plug:4", "mint", "0"),
        UiPart("mini", "Living Room Repellent", "Living Room", "Plug", "plug:5", "mint", "1"),
        UiPart("mini", "Desk Plug", "Study", "Plug", "plug:6", "mint", "0")
    ))
    ))
    ),
    listOf(
        UiPart("title", "Switches", "2 hidden", "", "edit"),
        UiPart("boards", children = listOf(
        UiPart("board", "Bedroom", "2 on", "BedDouble", "board:0", "lilac", children = listOf(
        UiPart("switch", "Ceiling 1", "", "", "switch:0-0", "", "1"),
        UiPart("switch", "Ceiling 2", "", "", "switch:0-1", "", "0"),
        UiPart("switch", "Cove", "", "", "switch:0-2", "", "1")
    )),
        UiPart("board", "Kitchen", "1 on", "CookingPot", "board:1", "gold", children = listOf(
        UiPart("switch", "Sink", "", "", "switch:1-0", "", "0"),
        UiPart("switch", "Ceiling", "", "", "switch:1-1", "", "1"),
        UiPart("switch", "Counter", "", "", "switch:1-3", "", "0")
    ))
    )),
        UiPart("title", "Lighting"),
        UiPart("panel", children = listOf(
        UiPart("power", "Flower Lamp", "3 of 3 on · Warm white", "LampFloor", "lamp", "lamp", "1"),
        UiPart("slider", "", "%", "Sun", "homeLight", "plain", "45"),
        UiPart("split", children = listOf(
        UiPart("button", "Read", "", "BookOpen", "preset:0", "soft"),
        UiPart("button", "Sunset", "", "Sunset", "preset:1", "soft"),
        UiPart("button", "Sleep", "", "Moon", "preset:2", "soft")
    ))
    )),
        UiPart("panel", children = listOf(
        UiPart("power", "Balcony Lights", "On · Daily routine", "Sunset", "plug:7", "gold", "1"),
        UiPart("solar", "On at sunset|Off at sunrise", "", "Sunset", "balcony")
    ))
    ))

private fun page_empty(): UiPage = UiPage("empty", "My home", "No devices added",
    listOf(
        UiPart("welcome", "Welcome home", "Start with a smart plug, switch, or bulb.", "Plus", "add"),
        UiPart("title", "Rooms", "+ Add room", "", "newroom"),
        UiPart("panel", children = listOf(
        UiPart("row", "Kitchen", "", "CookingPot", "room:0", "gold"),
        UiPart("row", "Living Room", "", "Sofa", "room:1", "mint"),
        UiPart("row", "Bedroom", "", "BedDouble", "room:2", "lilac")
    ))
    ),
    listOf(
        UiPart("title", "Shortcuts"),
        UiPart("panel", children = listOf(
        UiPart("row", "Groups & scenes", "", "Layers", "nogroups", "sky"),
        UiPart("row", "Away check", "", "ShieldCheck", "noaway", "mint")
    )),
        UiPart("note", "Devices checked at 20:36")
    ))

private fun page_settings(): UiPage = UiPage("settings", "Home settings", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("row", "Device names, order & visibility", "", "ListOrdered", "edit", "lilac"),
        UiPart("row", "Groups & scenes", "", "Layers", "groups", "sky"),
        UiPart("row", "Automations", "", "CalendarClock", "routines", "gold"),
        UiPart("row", "Energy & export", "", "Zap", "energy", "mint"),
        UiPart("row", "Away check & alerts", "", "ShieldCheck", "away", "sky"),
        UiPart("row", "Appearance", "", "Palette", "appearance", "lilac"),
        UiPart("row", "Home screen widgets", "", "PanelsTopLeft", "widgets", "gold")
    ))
    ),
    listOf(
        UiPart("title", "Home"),
        UiPart("panel", children = listOf(
        UiPart("row", "My home", "Mumbai · Asia/Kolkata", "House", "managehome", "mint"),
        UiPart("row", "Rooms", "6 rooms", "DoorOpen", "rooms", "gold"),
        UiPart("row", "Time zone", "Asia/Kolkata", "Clock3", "timezone", "sky")
    )),
        UiPart("title", "Account"),
        UiPart("panel", children = listOf(
        UiPart("row", "Account & diagnostics", "", "UserRound", "account", "lilac"),
        UiPart("row", "Refresh devices", "Last synced at 20:36", "RefreshCw", "refresh", "mint")
    ))
    ))

private fun page_rooms(): UiPage = UiPage("rooms", "Rooms", "",
    listOf(
        UiPart("title", "My home", "6 rooms"),
        UiPart("panel", children = listOf(
        UiPart("row", "Kitchen", "", "CookingPot", "room:0", "gold"),
        UiPart("row", "Living Room", "", "Sofa", "room:1", "mint"),
        UiPart("row", "Bedroom", "", "BedDouble", "room:2", "lilac"),
        UiPart("row", "Bathroom", "", "ShowerHead", "room:3", "sky"),
        UiPart("row", "Study", "", "BookOpen", "room:4", "gold"),
        UiPart("row", "Balcony", "", "Sunset", "room:5", "mint")
    ))
    ),
    listOf(
        UiPart("button", "Add room", "", "Plus", "newroom", "soft"),
        UiPart("row", "Manage home", "Mumbai · Asia/Kolkata", "House", "managehome", "mint")
    ))

private fun page_newroom(): UiPage = UiPage("newroom", "Add room", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("field", "Room name", "", "", "roomDraft", "text")
    )),
        UiPart("title", "Room icon"),
        UiPart("split", children = listOf(
        UiPart("button", "Kitchen", "", "CookingPot", "set:newRoomIcon:0", "primary"),
        UiPart("button", "Living", "", "Sofa", "set:newRoomIcon:1", "soft"),
        UiPart("button", "Bed", "", "BedDouble", "set:newRoomIcon:2", "soft")
    )),
        UiPart("split", children = listOf(
        UiPart("button", "Bath", "", "ShowerHead", "set:newRoomIcon:3", "soft"),
        UiPart("button", "Study", "", "BookOpen", "set:newRoomIcon:4", "soft"),
        UiPart("button", "Outside", "", "Sunset", "set:newRoomIcon:5", "soft")
    ))
    ),
    listOf(
        UiPart("button", "Create room", "", "Check", "roomadd", "primary")
    ))

private fun page_editroom(): UiPage = UiPage("editroom", "Edit room", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("field", "Room name", "", "", "roomDraft", "text", "Kitchen")
    )),
        UiPart("title", "Room icon"),
        UiPart("split", children = listOf(
        UiPart("button", "Kitchen", "", "CookingPot", "set:newRoomIcon:0", "primary"),
        UiPart("button", "Living", "", "Sofa", "set:newRoomIcon:1", "soft"),
        UiPart("button", "Bed", "", "BedDouble", "set:newRoomIcon:2", "soft")
    )),
        UiPart("split", children = listOf(
        UiPart("button", "Bath", "", "ShowerHead", "set:newRoomIcon:3", "soft"),
        UiPart("button", "Study", "", "BookOpen", "set:newRoomIcon:4", "soft"),
        UiPart("button", "Outside", "", "Sunset", "set:newRoomIcon:5", "soft")
    ))
    ),
    listOf(
        UiPart("button", "Save changes", "", "Check", "roomedit", "primary"),
        UiPart("button", "Remove room", "", "Trash2", "deleteroom", "danger")
    ))

private fun page_deleteroom(): UiPage = UiPage("deleteroom", "Remove room?", "",
    listOf(
        UiPart("banner", "Remove room?", "Devices in this room will stay in your home and become unassigned.", "CircleAlert", "", "rose"),
        UiPart("button", "Remove room", "", "", "roomdelete", "danger"),
        UiPart("button", "Cancel", "", "", "back", "soft")
    ),
    emptyList())

private fun page_room(): UiPage = UiPage("room", "Kitchen", "",
    listOf(
        UiPart("title", "Devices", "Edit room", "", "editroom"),
        UiPart("panel", children = listOf(
        UiPart("power", "Kitchen Geyser", "Off · 0 W · 1.36 kWh", "Droplets", "plug:1", "mint", "0")
    )),
        UiPart("board", "Kitchen", "1 on", "CookingPot", "board:1", "gold", children = listOf(
        UiPart("switch", "Sink", "", "", "switch:1-0", "", "0"),
        UiPart("switch", "Ceiling", "", "", "switch:1-1", "", "1"),
        UiPart("switch", "Counter", "", "", "switch:1-3", "", "0")
    ))
    ),
    listOf(
        UiPart("row", "Assign devices", "", "ListPlus", "assign", "sky"),
        UiPart("button", "Add a device", "", "Plus", "add", "soft")
    ))

private fun page_assign(): UiPage = UiPage("assign", "Assign devices", "",
    listOf(
        UiPart("title", "Kitchen"),
        UiPart("panel", children = listOf(
        UiPart("check", "Bathroom Geyser", "Bathroom", "ShowerHead", "assign:0", "mint", "0"),
        UiPart("check", "Kitchen Geyser", "Kitchen", "Droplets", "assign:1", "mint", "1"),
        UiPart("check", "Room Heater", "Bedroom", "Heater", "assign:2", "mint", "0"),
        UiPart("check", "Bedroom Repellent", "Bedroom", "Plug", "assign:3", "mint", "0"),
        UiPart("check", "Study Repellent", "Study", "Plug", "assign:4", "mint", "0"),
        UiPart("check", "Living Room Repellent", "Living Room", "Plug", "assign:5", "mint", "0"),
        UiPart("check", "Desk Plug", "Study", "Plug", "assign:6", "mint", "0"),
        UiPart("check", "Balcony Lights", "Balcony", "Sunset", "assign:7", "mint", "0")
    ))
    ),
    listOf(
        UiPart("button", "Done", "", "Check", "back", "primary"),
        UiPart("note", "Moving a device keeps its schedules and scenes.")
    ))

private fun page_edit(): UiPage = UiPage("edit", "Edit dashboard", "",
    listOf(
        UiPart("title", "Switchboards"),
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "Bedroom", "", "", "set:editBoard:0", "", "0"),
        UiPart("option", "Kitchen", "", "", "set:editBoard:1", "", "1")
    )),
        UiPart("panel", children = listOf(
        UiPart("visibility", "Ceiling 1", "", "Eye", "channel:0", "", "1"),
        UiPart("visibility", "Ceiling 2", "", "Eye", "channel:1", "", "1"),
        UiPart("visibility", "Cove", "", "Eye", "channel:2", "", "1"),
        UiPart("visibility", "Switch 4", "", "EyeOff", "channel:3", "", "0")
    )),
        UiPart("note", "Tap a name to rename or move it. Hidden switches still work on the wall.")
    ),
    listOf(
        UiPart("title", "Home layout"),
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "Grid", "", "", "set:view:0", "", "0"),
        UiPart("option", "List", "", "", "set:view:1", "", "1")
    )),
        UiPart("row", "Device names & rooms", "", "Plug", "allDevices", "sky"),
        UiPart("row", "Appearance", "", "Palette", "appearance", "lilac"),
        UiPart("button", "Done", "", "Check", "root", "primary")
    ))

private fun page_channel(): UiPage = UiPage("channel", "Edit switch", "",
    listOf(
        UiPart("title", "Bedroom"),
        UiPart("panel", children = listOf(
        UiPart("field", "Switch name", "", "", "rename", "text", "Ceiling 1"),
        UiPart("toggle", "Show on Home", "", "Eye", "visibility:0", "mint", "1")
    )),
        UiPart("title", "Position", "1 of 4"),
        UiPart("split", children = listOf(
        UiPart("button", "Move up", "", "ArrowUp", "move:-1", "soft"),
        UiPart("button", "Move down", "", "ArrowDown", "move:1", "soft")
    ))
    ),
    listOf(
        UiPart("note", "Hiding a switch excludes it from new group actions. Review existing rules separately."),
        UiPart("button", "Save switch", "", "Check", "savename", "primary")
    ))

private fun page_allDevices(): UiPage = UiPage("allDevices", "All devices", "",
    listOf(
        UiPart("title", "Plugs"),
        UiPart("panel", children = listOf(
        UiPart("row", "Bathroom Geyser", "Bathroom", "ShowerHead", "plug:0", "mint"),
        UiPart("row", "Kitchen Geyser", "Kitchen", "Droplets", "plug:1", "mint"),
        UiPart("row", "Room Heater", "Bedroom", "Heater", "plug:2", "mint"),
        UiPart("row", "Bedroom Repellent", "Bedroom", "Plug", "plug:3", "mint"),
        UiPart("row", "Study Repellent", "Study", "Plug", "plug:4", "mint"),
        UiPart("row", "Living Room Repellent", "Living Room", "Plug", "plug:5", "mint"),
        UiPart("row", "Desk Plug", "Study", "Plug", "plug:6", "mint"),
        UiPart("row", "Balcony Lights", "Balcony", "Sunset", "plug:7", "mint")
    ))
    ),
    listOf(
        UiPart("title", "Lighting & switches"),
        UiPart("panel", children = listOf(
        UiPart("row", "Flower Lamp", "3 bulbs", "LampFloor", "lamp", "gold"),
        UiPart("row", "Bedroom", "4 channels", "BedDouble", "board:0", "lilac"),
        UiPart("row", "Kitchen", "4 channels", "CookingPot", "board:1", "lilac")
    )),
        UiPart("button", "Add device", "", "Plus", "add", "soft")
    ))

private fun page_plug(): UiPage = UiPage("plug", "Bathroom Geyser", "",
    listOf(
        UiPart("hero", "On", "Bathroom · 16 A plug", "ShowerHead", "power:0", "green", "Power"),
        UiPart("split", children = listOf(
        UiPart("stat", "1,984 W", "Current draw", "Zap", "", "mint"),
        UiPart("stat", "2.74 kWh", "Today", "ChartNoAxesColumn", "", "gold")
    )),
        UiPart("note", "Relay reported on at 20:36 · Demo"),
        UiPart("row", "Energy history", "Today, week and month", "ChartSpline", "perEnergy", "sky")
    ),
    listOf(
        UiPart("title", "Controls"),
        UiPart("panel", children = listOf(
        UiPart("row", "Countdown", "Set a switch-off timer", "Timer", "timer", "gold"),
        UiPart("row", "Schedules", "Time, sunrise or sunset", "CalendarClock", "routines", "lilac"),
        UiPart("row", "Automatic shut-off", "Off", "TimerOff", "autooff", "mint")
    )),
        UiPart("title", "Device"),
        UiPart("panel", children = listOf(
        UiPart("row", "Device settings", "Bathroom", "Settings2", "deviceSettings", "mint"),
        UiPart("row", "Connection details", "Online", "Wifi", "details", "sky")
    )),
        UiPart("note", "A relay report cannot confirm physical isolation. Power draw can vary independently.")
    ))

private fun page_small(): UiPage = UiPage("small", "Bedroom Repellent", "",
    listOf(
        UiPart("hero", "On", "Bedroom · 6 A plug", "Plug", "power:3", "green", "Power"),
        UiPart("note", "Relay reported on at 20:36 · Demo")
    ),
    listOf(
        UiPart("title", "Controls"),
        UiPart("panel", children = listOf(
        UiPart("row", "Countdown", "Set a switch-off timer", "Timer", "timer", "gold"),
        UiPart("row", "Schedules", "Time, sunrise or sunset", "CalendarClock", "routines", "lilac"),
        UiPart("row", "Automatic shut-off", "Off", "TimerOff", "autooff", "mint")
    )),
        UiPart("title", "Device"),
        UiPart("panel", children = listOf(
        UiPart("row", "Device settings", "Bedroom", "Settings2", "deviceSettings", "mint"),
        UiPart("row", "Connection details", "Online", "Wifi", "details", "sky")
    ))
    ))

private fun page_board(): UiPage = UiPage("board", "Bedroom", "",
    listOf(
        UiPart("title", "Switches", "Edit", "", "editboard"),
        UiPart("board", "Bedroom", "2 on", "BedDouble", "board:0", "lilac", children = listOf(
        UiPart("switch", "Ceiling 1", "", "", "switch:0-0", "", "1"),
        UiPart("switch", "Ceiling 2", "", "", "switch:0-1", "", "0"),
        UiPart("switch", "Cove", "", "", "switch:0-2", "", "1")
    )),
        UiPart("split", children = listOf(
        UiPart("button", "All on", "", "Power", "bulk:1", "soft"),
        UiPart("button", "All off", "", "PowerOff", "bulk:0", "soft")
    )),
        UiPart("note", "Only visible channels are included.")
    ),
    listOf(
        UiPart("title", "Manage"),
        UiPart("panel", children = listOf(
        UiPart("row", "Names & visibility", "", "Eye", "editboard", "lilac"),
        UiPart("row", "Schedules", "", "CalendarClock", "routines", "gold"),
        UiPart("row", "Connection details", "4 channels · Wi-Fi", "Wifi", "boardinfo", "sky")
    ))
    ))

private fun page_boardinfo(): UiPage = UiPage("boardinfo", "Switchboard details", "",
    listOf(
        UiPart("hero", "Bedroom", "HomeMate · 4 channels", "BedDouble", "", "green"),
        UiPart("panel", children = listOf(
        UiPart("row", "Connection", "Wi-Fi · Online", "Wifi", "", "mint"),
        UiPart("row", "Last report", "20:36", "Clock3", "", "sky")
    ))
    ),
    listOf(
        UiPart("row", "Manage channels", "", "Settings2", "editboard", "mint"),
        UiPart("row", "Diagnostics", "", "Activity", "diagnostics", "sky")
    ))

private fun page_deviceSettings(): UiPage = UiPage("deviceSettings", "Device settings", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("field", "Device name", "", "", "deviceDraft", "text", "Bathroom Geyser")
    )),
        UiPart("title", "Room"),
        UiPart("panel", children = listOf(
        UiPart("check", "Kitchen", "", "CookingPot", "set:defaultRoom:0", "mint", "0"),
        UiPart("check", "Living Room", "", "Sofa", "set:defaultRoom:1", "lilac", "0"),
        UiPart("check", "Bedroom", "", "BedDouble", "set:defaultRoom:2", "gold", "0"),
        UiPart("check", "Bathroom", "", "ShowerHead", "set:defaultRoom:3", "sky", "1"),
        UiPart("check", "Study", "", "BookOpen", "set:defaultRoom:4", "mint", "0"),
        UiPart("check", "Balcony", "", "Sunset", "set:defaultRoom:5", "lilac", "0")
    ))
    ),
    listOf(
        UiPart("button", "Save changes", "", "Check", "saveplug", "primary"),
        UiPart("row", "Connection details", "Online", "Wifi", "details", "sky"),
        UiPart("button", "Remove device", "", "Trash2", "remove", "danger")
    ))

private fun page_details(): UiPage = UiPage("details", "Connection details", "",
    listOf(
        UiPart("hero", "Online", "Bathroom Geyser", "Wifi", "", "green"),
        UiPart("panel", children = listOf(
        UiPart("row", "Network", "Home Wi-Fi", "Radio", "", "mint"),
        UiPart("row", "Last report", "20:36 · Cloud", "Clock3", "", "mint"),
        UiPart("row", "Model", "Wipro · 16 A", "Plug", "", "mint")
    ))
    ),
    listOf(
        UiPart("title", "Support"),
        UiPart("row", "Connection help", "", "CircleHelp", "troubleshoot", "gold"),
        UiPart("row", "View diagnostics", "", "Activity", "diagnostics", "sky")
    ))

private fun page_remove(): UiPage = UiPage("remove", "Remove device?", "",
    listOf(
        UiPart("banner", "Remove device?", "Removing Bathroom Geyser may interrupt its rules and scenes. Pair again to restore access.", "CircleAlert", "", "rose"),
        UiPart("button", "Remove device", "", "", "removed", "danger"),
        UiPart("button", "Cancel", "", "", "back", "soft")
    ),
    emptyList())

private fun page_removed(): UiPage = UiPage("removed", "Device removed", "",
    listOf(
        UiPart("banner", "Device removed", "This demo keeps the sample household intact.", "Unplug", "", "mint")
    ),
    listOf(
        UiPart("button", "Back to Home", "", "", "root", "primary")
    ))

private fun page_confirm(): UiPage = UiPage("confirm", "Switch on?", "",
    listOf(
        UiPart("banner", "Switch on?", "Confirm that Bathroom Geyser is suitable for this use and safe to start. This demo sends no commands.", "Power", "", "gold"),
        UiPart("button", "Switch on", "", "", "powerok", "primary"),
        UiPart("button", "Cancel", "", "", "back", "soft")
    ),
    emptyList())

private fun page_timer(): UiPage = UiPage("timer", "Countdown", "",
    listOf(
        UiPart("hero", "30 min", "Switch off · Bathroom Geyser", "Timer", "", "green"),
        UiPart("panel", children = listOf(
        UiPart("slider", "Duration", " min", "Timer", "timer", "duration", "30")
    )),
        UiPart("split", children = listOf(
        UiPart("button", "15 min", "", "", "set:timer:15", "soft"),
        UiPart("button", "30 min", "", "", "set:timer:30", "soft"),
        UiPart("button", "60 min", "", "", "set:timer:60", "soft")
    ))
    ),
    listOf(
        UiPart("note", "Device timer · Runs independently of this screen."),
        UiPart("button", "Start countdown", "", "Play", "starttimer", "primary")
    ))

private fun page_autooff(): UiPage = UiPage("autooff", "Automatic shut-off", "",
    listOf(
        UiPart("banner", "Limit run time", "Send an off command after the plug has been on for the selected duration.", "TimerOff", "", "gold"),
        UiPart("panel", children = listOf(
        UiPart("toggle", "Automatic shut-off", "Bathroom Geyser", "PowerOff", "flip:autoOff", "mint", "1"),
        UiPart("slider", "After", " min", "Clock3", "autoMinutes", "duration", "30")
    ))
    ),
    listOf(
        UiPart("note", "Only available on supported devices. A timer cannot guarantee shutdown."),
        UiPart("button", "Save", "", "Check", "done", "primary")
    ))

private fun page_lamp(): UiPage = UiPage("lamp", "Flower Lamp", "",
    listOf(
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "All", "", "", "set:bulb:0", "", "0"),
        UiPart("option", "Top", "", "", "set:bulb:1", "", "1"),
        UiPart("option", "Left", "", "", "set:bulb:2", "", "2"),
        UiPart("option", "Right", "", "", "set:bulb:3", "", "3")
    )),
        UiPart("lamp", "All bulbs", "3 of 3 on", "LampFloor", "bulbPower", "#ffcf88,#ffcf88,#ffcf88", "1"),
        UiPart("panel", children = listOf(
        UiPart("slider", "Brightness", "%", "Sun", "brightness", "plain", "45")
    )),
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "White", "", "", "set:mode:0", "", "0"),
        UiPart("option", "Colour", "", "", "set:mode:1", "", "1")
    )),
        UiPart("panel", children = listOf(
        UiPart("slider", "Warm to cool", "%", "Thermometer", "temp", "temperature", "20"),
        UiPart("swatches", "", "", "", "swatch", "#ffcf88,#fff0ce,#e1f2ff", "#ffcf88")
    ))
    ),
    listOf(
        UiPart("title", "Favourites", "+ Save", "", "savecolour"),
        UiPart("panel", children = listOf(
        UiPart("swatches", "", "", "", "swatch", "#ffcf88,#fff0ce,#e1f2ff,#ff8177,#ff94c7,#ae9efc", "#ffcf88")
    )),
        UiPart("title", "Whole lamp scenes", "Edit", "", "groups"),
        UiPart("split", children = listOf(
        UiPart("button", "Read", "", "BookOpen", "preset:0", "soft"),
        UiPart("button", "Sunset", "", "Sunset", "preset:1", "soft"),
        UiPart("button", "Sleep", "", "Moon", "preset:2", "soft")
    )),
        UiPart("title", "Bulbs", "Manage", "", "editgroup"),
        UiPart("panel", children = listOf(
        UiPart("toggle", "Top bulb", "45% brightness", "Lightbulb", "light:0", "gold", "1"),
        UiPart("toggle", "Left bulb", "45% brightness", "Lightbulb", "light:1", "gold", "1"),
        UiPart("toggle", "Right bulb", "45% brightness", "Lightbulb", "light:2", "gold", "1")
    )),
        UiPart("row", "Schedules & routines", "", "CalendarClock", "routines", "gold")
    ))

private fun page_colour(): UiPage = UiPage("colour", "Flower Lamp", "",
    listOf(
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "All", "", "", "set:bulb:0", "", "0"),
        UiPart("option", "Top", "", "", "set:bulb:1", "", "1"),
        UiPart("option", "Left", "", "", "set:bulb:2", "", "2"),
        UiPart("option", "Right", "", "", "set:bulb:3", "", "3")
    )),
        UiPart("lamp", "All bulbs", "3 of 3 on", "LampFloor", "bulbPower", "#ffcf88,#ffcf88,#ffcf88", "1"),
        UiPart("panel", children = listOf(
        UiPart("slider", "Brightness", "%", "Sun", "brightness", "plain", "45")
    )),
        UiPart("tabs", "", "", "", "", "", "1", children = listOf(
        UiPart("option", "White", "", "", "set:mode:0", "", "0"),
        UiPart("option", "Colour", "", "", "set:mode:1", "", "1")
    )),
        UiPart("panel", children = listOf(
        UiPart("colour", "Colour", "", "", "pickColour", "", "#ffcf88"),
        UiPart("slider", "Saturation", "%", "Droplets", "sat", "plain", "85"),
        UiPart("row", "Custom colour", "#ffcf88", "Pipette", "hex", "lilac")
    ))
    ),
    listOf(
        UiPart("title", "Favourites", "+ Save", "", "savecolour"),
        UiPart("panel", children = listOf(
        UiPart("swatches", "", "", "", "swatch", "#ffcf88,#fff0ce,#e1f2ff,#ff8177,#ff94c7,#ae9efc", "#ffcf88")
    )),
        UiPart("title", "Whole lamp scenes", "Edit", "", "groups"),
        UiPart("split", children = listOf(
        UiPart("button", "Read", "", "BookOpen", "preset:0", "soft"),
        UiPart("button", "Sunset", "", "Sunset", "preset:1", "soft"),
        UiPart("button", "Sleep", "", "Moon", "preset:2", "soft")
    )),
        UiPart("title", "Bulbs", "Manage", "", "editgroup"),
        UiPart("panel", children = listOf(
        UiPart("toggle", "Top bulb", "45% brightness", "Lightbulb", "light:0", "gold", "1"),
        UiPart("toggle", "Left bulb", "45% brightness", "Lightbulb", "light:1", "gold", "1"),
        UiPart("toggle", "Right bulb", "45% brightness", "Lightbulb", "light:2", "gold", "1")
    )),
        UiPart("row", "Schedules & routines", "", "CalendarClock", "routines", "gold")
    ))

private fun page_hex(): UiPage = UiPage("hex", "Custom colour", "",
    listOf(
        UiPart("colour", "Colour", "", "", "customColour", "", "#ff94c7"),
        UiPart("panel", children = listOf(
        UiPart("field", "HEX value", "", "", "hex", "text", "#ff94c7")
    ))
    ),
    listOf(
        UiPart("button", "Apply colour", "", "Check", "applyhex", "primary"),
        UiPart("button", "Save to favourites", "", "Heart", "favhex", "soft")
    ))

private fun page_mixed(): UiPage = UiPage("mixed", "Apply colour", "",
    listOf(
        UiPart("banner", "2 of 3 support colour", "Left supports white only. Its current colour and brightness will stay unchanged.", "Lightbulb", "", "gold"),
        UiPart("panel", children = listOf(
        UiPart("check", "Top bulb", "Colour", "Lightbulb", "", "mint", "1"),
        UiPart("row", "Left bulb", "White only", "Lightbulb", "", "gold"),
        UiPart("check", "Right bulb", "Colour", "Lightbulb", "", "mint", "1")
    ))
    ),
    listOf(
        UiPart("button", "Apply to Top & Right", "", "", "applymixed", "primary"),
        UiPart("button", "Cancel", "", "", "back", "soft")
    ))

private fun page_groups(): UiPage = UiPage("groups", "Groups & scenes", "",
    listOf(
        UiPart("title", "Groups", "+ New", "", "newgroup"),
        UiPart("panel", children = listOf(
        UiPart("power", "Flower Lamp", "3 of 3 on · Warm white", "LampFloor", "lamp", "lamp", "1")
    )),
        UiPart("row", "Manage Flower Lamp", "Top, Left and Right", "SlidersHorizontal", "editgroup", "sky")
    ),
    listOf(
        UiPart("title", "Scenes", "+ New", "", "newscene"),
        UiPart("panel", children = listOf(
        UiPart("row", "Read", "Soft white · 85 / 70 / 70%", "BookOpen", "preset:0", "sky", "Play"),
        UiPart("row", "Sunset", "Rose, amber & coral", "Sunset", "preset:1", "gold", "Play"),
        UiPart("row", "Sleep", "Left bulb · 5%", "Moon", "preset:2", "lilac", "Play")
    )),
        UiPart("note", "Tap a scene to apply it. Demo scenes run while Abode is open."),
        UiPart("row", "Edit scenes", "", "Pencil", "sceneList", "lilac")
    ))

private fun page_nogroups(): UiPage = UiPage("nogroups", "Groups & scenes", "",
    listOf(
        UiPart("banner", "Control lights together", "Connect a light to build your first group or save a scene.", "Layers", "", "sky"),
        UiPart("button", "Add device", "", "Plus", "add", "soft")
    ),
    listOf(
        UiPart("title", "How it works"),
        UiPart("panel", children = listOf(
        UiPart("row", "Groups", "Control several lights at once", "LampFloor", "groupguide", "gold"),
        UiPart("row", "Scenes", "Recall brightness and colours", "Sunset", "sceneguide", "lilac")
    ))
    ))

private fun page_groupguide(): UiPage = UiPage("groupguide", "Groups", "",
    listOf(
        UiPart("hero", "One tap", "Control a room or a collection of lights.", "Layers", "", "green")
    ),
    listOf(
        UiPart("note", "A device may belong to several groups. Each member reports its own status."),
        UiPart("button", "Add device", "", "Plus", "add", "soft")
    ))

private fun page_sceneguide(): UiPage = UiPage("sceneguide", "Scenes", "",
    listOf(
        UiPart("hero", "Set the mood", "Save a combination of brightness and colours.", "Sunset", "", "evening")
    ),
    listOf(
        UiPart("note", "App scenes run while Abode is open. Unattended routines need compatible cloud actions."),
        UiPart("button", "Add device", "", "Plus", "add", "soft")
    ))

private fun page_newgroup(): UiPage = UiPage("newgroup", "New group", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("field", "Group name", "", "", "groupDraft", "text")
    )),
        UiPart("title", "Members", "0 selected"),
        UiPart("panel", children = listOf(
        UiPart("check", "Top bulb", "Flower Lamp", "Lightbulb", "pick:members:0", "gold", "0"),
        UiPart("check", "Left bulb", "Flower Lamp", "Lightbulb", "pick:members:1", "gold", "0"),
        UiPart("check", "Right bulb", "Flower Lamp", "Lightbulb", "pick:members:2", "gold", "0"),
        UiPart("check", "Ceiling 1", "Bedroom", "ToggleRight", "pick:members:3", "lilac", "0"),
        UiPart("check", "Cove", "Bedroom", "ToggleRight", "pick:members:4", "lilac", "0"),
        UiPart("check", "Balcony lights", "Balcony", "Plug", "pick:members:5", "lilac", "0")
    ))
    ),
    listOf(
        UiPart("title", "Grouping"),
        UiPart("panel", children = listOf(
        UiPart("toggle", "Use room members", "Include devices from a room", "DoorOpen", "flip:linkRooms", "mint", "0")
    )),
        UiPart("note", "A device can belong to more than one group."),
        UiPart("button", "Save group", "", "Check", "savegroup", "primary")
    ))

private fun page_editgroup(): UiPage = UiPage("editgroup", "Edit group", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("field", "Group name", "", "", "groupDraft", "text", "Flower Lamp")
    )),
        UiPart("title", "Members", "3 selected"),
        UiPart("panel", children = listOf(
        UiPart("check", "Top bulb", "Flower Lamp", "Lightbulb", "pick:members:0", "gold", "1"),
        UiPart("check", "Left bulb", "Flower Lamp", "Lightbulb", "pick:members:1", "gold", "1"),
        UiPart("check", "Right bulb", "Flower Lamp", "Lightbulb", "pick:members:2", "gold", "1"),
        UiPart("check", "Ceiling 1", "Bedroom", "ToggleRight", "pick:members:3", "lilac", "0"),
        UiPart("check", "Cove", "Bedroom", "ToggleRight", "pick:members:4", "lilac", "0"),
        UiPart("check", "Balcony lights", "Balcony", "Plug", "pick:members:5", "lilac", "0")
    ))
    ),
    listOf(
        UiPart("title", "Grouping"),
        UiPart("panel", children = listOf(
        UiPart("toggle", "Use room members", "Include devices from a room", "DoorOpen", "flip:linkRooms", "mint", "0")
    )),
        UiPart("note", "A device can belong to more than one group."),
        UiPart("button", "Save group", "", "Check", "savegroup", "primary"),
        UiPart("button", "Delete group", "", "Trash2", "delgroup", "danger")
    ))

private fun page_grouproom(): UiPage = UiPage("grouproom", "Choose a room", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("check", "Kitchen", "", "CookingPot", "set:r:0", "mint", "1"),
        UiPart("check", "Living Room", "", "Sofa", "set:r:1", "lilac", "0"),
        UiPart("check", "Bedroom", "", "BedDouble", "set:r:2", "gold", "0"),
        UiPart("check", "Bathroom", "", "ShowerHead", "set:r:3", "sky", "0"),
        UiPart("check", "Study", "", "BookOpen", "set:r:4", "mint", "0"),
        UiPart("check", "Balcony", "", "Sunset", "set:r:5", "lilac", "0")
    ))
    ),
    listOf(
        UiPart("button", "Use this room", "", "", "back", "primary")
    ))

private fun page_delgroup(): UiPage = UiPage("delgroup", "Delete group?", "",
    listOf(
        UiPart("banner", "Delete group?", "Members stay connected. Review scenes that use this group.", "CircleAlert", "", "rose"),
        UiPart("button", "Delete group", "", "", "demodelete", "danger"),
        UiPart("button", "Cancel", "", "", "back", "soft")
    ),
    emptyList())

private fun page_group(): UiPage = UiPage("group", "Evening lights", "",
    listOf(
        UiPart("hero", "3 members", "Group control", "Layers", "", "green"),
        UiPart("split", children = listOf(
        UiPart("button", "All on", "", "Power", "groupPower:1", "soft"),
        UiPart("button", "All off", "", "PowerOff", "groupPower:0", "soft")
    ))
    ),
    listOf(
        UiPart("title", "Members", "Edit", "", "editgroup"),
        UiPart("panel", children = listOf(
        UiPart("toggle", "Top bulb", "", "Lightbulb", "member:0", "mint", "1"),
        UiPart("toggle", "Right bulb", "", "Lightbulb", "member:2", "mint", "1"),
        UiPart("toggle", "Cove", "", "Plug", "member:4", "mint", "1")
    ))
    ))

private fun page_sceneList(): UiPage = UiPage("sceneList", "Manage scenes", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("row", "Read", "", "BookOpen", "editscene:0", "lilac"),
        UiPart("row", "Sunset", "", "Sunset", "editscene:1", "lilac"),
        UiPart("row", "Sleep", "", "Moon", "editscene:2", "lilac")
    ))
    ),
    listOf(
        UiPart("button", "New scene", "", "Plus", "newscene", "soft")
    ))

private fun page_newscene(): UiPage = UiPage("newscene", "New scene", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("field", "Scene name", "", "", "sceneDraft", "text")
    )),
        UiPart("title", "Include in scene"),
        UiPart("panel", children = listOf(
        UiPart("check", "Top bulb", "Flower Lamp", "Lightbulb", "pick:sceneMembers:0", "gold", "1"),
        UiPart("check", "Left bulb", "Flower Lamp", "Lightbulb", "pick:sceneMembers:1", "gold", "1"),
        UiPart("check", "Right bulb", "Flower Lamp", "Lightbulb", "pick:sceneMembers:2", "gold", "1"),
        UiPart("check", "Ceiling 1", "Bedroom", "ToggleRight", "pick:sceneMembers:3", "lilac", "0"),
        UiPart("check", "Cove", "Bedroom", "ToggleRight", "pick:sceneMembers:4", "lilac", "0"),
        UiPart("check", "Balcony lights", "Balcony", "Plug", "pick:sceneMembers:5", "lilac", "0")
    ))
    ),
    listOf(
        UiPart("title", "Target states"),
        UiPart("panel", children = listOf(
        UiPart("toggle", "Top bulb", "", "", "pick:scenePower:0", "mint", "1"),
        UiPart("toggle", "Left bulb", "", "", "pick:scenePower:1", "mint", "1"),
        UiPart("toggle", "Right bulb", "", "", "pick:scenePower:2", "mint", "1")
    )),
        UiPart("note", "Bulb colours and brightness are saved from the lamp. Runs in Abode."),
        UiPart("button", "Save scene", "", "Check", "savescene", "primary")
    ))

private fun page_editscene(): UiPage = UiPage("editscene", "Edit scene", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("field", "Scene name", "", "", "sceneDraft", "text", "Read")
    )),
        UiPart("title", "Include in scene"),
        UiPart("panel", children = listOf(
        UiPart("check", "Top bulb", "Flower Lamp", "Lightbulb", "pick:sceneMembers:0", "gold", "1"),
        UiPart("check", "Left bulb", "Flower Lamp", "Lightbulb", "pick:sceneMembers:1", "gold", "1"),
        UiPart("check", "Right bulb", "Flower Lamp", "Lightbulb", "pick:sceneMembers:2", "gold", "1"),
        UiPart("check", "Ceiling 1", "Bedroom", "ToggleRight", "pick:sceneMembers:3", "lilac", "0"),
        UiPart("check", "Cove", "Bedroom", "ToggleRight", "pick:sceneMembers:4", "lilac", "0"),
        UiPart("check", "Balcony lights", "Balcony", "Plug", "pick:sceneMembers:5", "lilac", "0")
    ))
    ),
    listOf(
        UiPart("title", "Target states"),
        UiPart("panel", children = listOf(
        UiPart("toggle", "Top bulb", "", "", "pick:scenePower:0", "mint", "1"),
        UiPart("toggle", "Left bulb", "", "", "pick:scenePower:1", "mint", "1"),
        UiPart("toggle", "Right bulb", "", "", "pick:scenePower:2", "mint", "1")
    )),
        UiPart("note", "Bulb colours and brightness are saved from the lamp. Runs in Abode."),
        UiPart("button", "Save scene", "", "Check", "savescene", "primary"),
        UiPart("button", "Delete scene", "", "Trash2", "delscene", "danger")
    ))

private fun page_delscene(): UiPage = UiPage("delscene", "Delete scene?", "",
    listOf(
        UiPart("banner", "Delete scene?", "This removes the saved settings. Devices stay unchanged.", "CircleAlert", "", "rose"),
        UiPart("button", "Delete scene", "", "", "demodelete", "danger"),
        UiPart("button", "Cancel", "", "", "back", "soft")
    ),
    emptyList())

private fun page_partial(): UiPage = UiPage("partial", "Group result", "",
    listOf(
        UiPart("banner", "2 of 3 updated", "Right bulb did not respond.", "CircleAlert", "", "gold"),
        UiPart("panel", children = listOf(
        UiPart("row", "Top", "Updated", "CircleCheck", "", "mint"),
        UiPart("row", "Left", "Updated", "CircleCheck", "", "mint"),
        UiPart("row", "Right", "Offline", "WifiOff", "", "gold")
    ))
    ),
    listOf(
        UiPart("button", "Retry Right bulb", "", "RefreshCw", "retrylamp", "primary"),
        UiPart("button", "Back to lamp", "", "", "lamp", "soft")
    ))

private fun page_energy(): UiPage = UiPage("energy", "Heating energy", "",
    listOf(
        UiPart("range", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "Today", "", "", "set:range:0", "", "0"),
        UiPart("option", "Yesterday", "", "", "set:range:1", "", "1"),
        UiPart("option", "7 days", "", "", "set:range:2", "", "2"),
        UiPart("option", "30 days", "", "", "set:range:3", "", "3"),
        UiPart("option", "Month", "", "", "set:range:4", "", "4")
    )),
        UiPart("meter", "Today", "1,984 W now", "Zap", "compare", "5,5,6,6,5,6,7,11,12,22,44,51,46,16,10,8,9,13,30,28,15,12,9,8,9,10,7,8,7,12,14,10,9,16,20,20,26,41,55,53,57", "4.82"),
        UiPart("split", children = listOf(
        UiPart("stat", "₹40.97", "Estimated cost", "IndianRupee", "", "gold"),
        UiPart("stat", "₹8.50", "Per kWh", "Zap", "", "mint")
    )),
        UiPart("note", "Demo readings · 20:36 · Asia/Kolkata")
    ),
    listOf(
        UiPart("title", "By appliance"),
        UiPart("panel", children = listOf(
        UiPart("row", "Bathroom Geyser", "On · 1,984 W", "ShowerHead", "meter:0", "mint", "2.74 kWh"),
        UiPart("row", "Kitchen Geyser", "Off · 0 W", "Droplets", "meter:1", "mint", "1.36 kWh"),
        UiPart("row", "Room Heater", "Off · 0 W", "Heater", "meter:2", "mint", "0.72 kWh")
    )),
        UiPart("title", "Insights"),
        UiPart("panel", children = listOf(
        UiPart("row", "Compare periods", "Day or month", "ChartColumn", "compare", "sky"),
        UiPart("row", "Electricity tariff", "₹8.50 per kWh", "IndianRupee", "tariff", "gold"),
        UiPart("row", "Export readings", "CSV file", "FileDown", "export", "lilac")
    ))
    ))

private fun page_perEnergy(): UiPage = UiPage("perEnergy", "Bathroom Geyser", "",
    listOf(
        UiPart("range", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "Today", "", "", "set:range:0", "", "0"),
        UiPart("option", "Yesterday", "", "", "set:range:1", "", "1"),
        UiPart("option", "7 days", "", "", "set:range:2", "", "2"),
        UiPart("option", "30 days", "", "", "set:range:3", "", "3"),
        UiPart("option", "Month", "", "", "set:range:4", "", "4")
    )),
        UiPart("meter", "Today", "1,984 W now", "Zap", "compare", "5,5,6,6,5,6,7,11,12,22,44,51,46,16,10,8,9,13,30,28,15,12,9,8,9,10,7,8,7,12,14,10,9,16,20,20,26,41,55,53,57", "2.74"),
        UiPart("split", children = listOf(
        UiPart("stat", "₹23.29", "Estimated cost", "IndianRupee", "", "gold"),
        UiPart("stat", "₹8.50", "Per kWh", "Zap", "", "mint")
    )),
        UiPart("split", children = listOf(
        UiPart("stat", "231 V", "Voltage", "Activity", "", "sky"),
        UiPart("stat", "8.59 A", "Current", "Cable", "", "lilac")
    )),
        UiPart("note", "Demo readings · 20:36 · Asia/Kolkata")
    ),
    listOf(
        UiPart("title", "Insights"),
        UiPart("panel", children = listOf(
        UiPart("row", "Compare periods", "Day or month", "ChartColumn", "compare", "sky"),
        UiPart("row", "Electricity tariff", "₹8.50 per kWh", "IndianRupee", "tariff", "gold"),
        UiPart("row", "Export readings", "CSV file", "FileDown", "export", "lilac")
    )),
        UiPart("button", "Open device", "", "Plug", "plug:0", "soft")
    ))

private fun page_compare(): UiPage = UiPage("compare", "Compare energy", "",
    listOf(
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "Day", "", "", "set:comp:0", "", "0"),
        UiPart("option", "Month", "", "", "set:comp:1", "", "1")
    )),
        UiPart("hero", "18.1% higher", "Today vs yesterday", "TrendingUp", "", "green"),
        UiPart("panel", children = listOf(
        UiPart("progress", "Today", "4.82 kWh", "", "", "mint", "100"),
        UiPart("progress", "Yesterday", "4.08 kWh", "", "", "sky", "84.64730290456431")
    ))
    ),
    listOf(
        UiPart("title", "Difference"),
        UiPart("split", children = listOf(
        UiPart("stat", "0.74 kWh", "More used", "Zap", "", "mint"),
        UiPart("stat", "₹6.29", "Est. difference", "IndianRupee", "", "gold")
    )),
        UiPart("note", "The current period is incomplete. Demo data uses local calendar dates."),
        UiPart("button", "Export readings", "", "FileDown", "export", "soft")
    ))

private fun page_tariff(): UiPage = UiPage("tariff", "Electricity tariff", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("toggle", "Estimate cost", "Indian rupees", "IndianRupee", "flip:cost", "mint", "1"),
        UiPart("field", "Rate per kWh (₹)", "", "", "tariff", "number", "8.50")
    )),
        UiPart("banner", "₹40.97 today", "Based on 4.82 kWh of heating.", "Zap", "", "gold")
    ),
    listOf(
        UiPart("note", "Flat-rate estimate. Slabs, fixed fees and taxes are excluded."),
        UiPart("button", "Save tariff", "", "Check", "savetariff", "primary")
    ))

private fun page_export(): UiPage = UiPage("export", "Export readings", "",
    listOf(
        UiPart("title", "Period"),
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "Today", "", "", "set:period:0", "", "0"),
        UiPart("option", "7 days", "", "", "set:period:1", "", "1"),
        UiPart("option", "30 days", "", "", "set:period:2", "", "2")
    )),
        UiPart("title", "Appliances"),
        UiPart("panel", children = listOf(
        UiPart("check", "Bathroom Geyser", "", "ShowerHead", "pick:selected:0", "mint", "1"),
        UiPart("check", "Kitchen Geyser", "", "Droplets", "pick:selected:1", "mint", "1"),
        UiPart("check", "Room Heater", "", "Heater", "pick:selected:2", "mint", "1")
    ))
    ),
    listOf(
        UiPart("banner", "CSV file", "Includes device name, period, usage in kWh and estimated cost when enabled.", "FileSpreadsheet", "", "sky"),
        UiPart("button", "Download sample CSV", "", "Download", "csv", "primary")
    ))

private fun page_gaps(): UiPage = UiPage("gaps", "Heating energy", "",
    listOf(
        UiPart("banner", "Partial coverage", "The Room Heater has no reading for this period.", "ChartNoAxesColumn", "", "gold"),
        UiPart("meter", "2 of 3 plugs", "Partial total", "Zap", "coverage", "5,20,0,0,0,12,14,29,30,27,0,0,40,39", "4.10"),
        UiPart("row", "View coverage", "", "Info", "coverage", "mint")
    ),
    listOf(
        UiPart("title", "Appliances"),
        UiPart("panel", children = listOf(
        UiPart("row", "Bathroom Geyser", "2.74 kWh", "ShowerHead", "meter:0", "mint"),
        UiPart("row", "Kitchen Geyser", "1.36 kWh", "Droplets", "meter:1", "mint"),
        UiPart("row", "Room Heater", "Unavailable", "CircleHelp", "coverage", "gold")
    ))
    ))

private fun page_coverage(): UiPage = UiPage("coverage", "Energy history", "",
    listOf(
        UiPart("banner", "No history available", "Live power and historical energy are separate capabilities.", "ChartSpline", "", "gold"),
        UiPart("panel", children = listOf(
        UiPart("row", "Live meter", "Available", "Activity", "", "mint"),
        UiPart("row", "Energy history", "Access unavailable", "LockKeyhole", "", "gold")
    ))
    ),
    listOf(
        UiPart("button", "Check again", "", "RefreshCw", "refresh", "primary"),
        UiPart("button", "Diagnostics", "", "", "diagnostics", "soft")
    ))

private fun page_balcony(): UiPage = UiPage("balcony", "Balcony Lights", "",
    listOf(
        UiPart("hero", "On", "Mumbai · Balcony", "Sunset", "power:7", "evening", "Power"),
        UiPart("title", "Daily schedule"),
        UiPart("panel", children = listOf(
        UiPart("rule", "Sunset", "On · Every day", "Sunset", "editrule:0", "gold", "1"),
        UiPart("rule", "Sunrise", "Off · Every day", "Sunrise", "editrule:1", "sky", "1")
    ))
    ),
    listOf(
        UiPart("row", "Home location", "Mumbai · Asia/Kolkata", "MapPin", "location", "gold"),
        UiPart("note", "Sunrise and sunset follow the home location every day."),
        UiPart("button", "Add schedule", "", "Plus", "newbalcony", "soft"),
        UiPart("row", "Device settings", "", "Settings2", "deviceSettings", "mint")
    ))

private fun page_routines(): UiPage = UiPage("routines", "Automations", "",
    listOf(
        UiPart("hero", "2 active", "Cloud routines · Mumbai", "CalendarClock", "", "green"),
        UiPart("title", "Schedules", "+ New", "", "newrule"),
        UiPart("panel", children = listOf(
        UiPart("rule", "Sunset", "On · Balcony Lights", "Sunset", "editrule:0", "gold", "1"),
        UiPart("rule", "Sunrise", "Off · Balcony Lights", "Sunrise", "editrule:1", "sky", "1")
    ))
    ),
    listOf(
        UiPart("title", "Preferences"),
        UiPart("panel", children = listOf(
        UiPart("row", "Home location", "Mumbai · Asia/Kolkata", "MapPin", "location", "gold"),
        UiPart("row", "Time zone", "Asia/Kolkata", "Clock3", "timezone", "sky")
    )),
        UiPart("button", "New automation", "", "Plus", "newrule", "soft")
    ))

private fun page_newrule(): UiPage = UiPage("newrule", "New automation", "",
    listOf(
        UiPart("title", "When"),
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "Sunset", "", "", "set:kind:0", "", "0"),
        UiPart("option", "Sunrise", "", "", "set:kind:1", "", "1"),
        UiPart("option", "Fixed time", "", "", "set:kind:2", "", "2")
    )),
        UiPart("hero", "Sunset", "Mumbai · Changes daily", "Sunset", "location", "evening"),
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "After", "", "", "set:direction:0", "", "0"),
        UiPart("option", "Before", "", "", "set:direction:1", "", "1")
    )),
        UiPart("panel", children = listOf(
        UiPart("slider", "Offset", " min", "Clock3", "offset", "offset", "0")
    )),
        UiPart("title", "Repeat", "Every day"),
        UiPart("days", "", "", "", "", "", "1111111")
    ),
    listOf(
        UiPart("title", "Device"),
        UiPart("row", "Balcony Lights", "Balcony", "Sunset", "target", "mint"),
        UiPart("title", "Action"),
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "Switch on", "", "", "set:effect:0", "", "0"),
        UiPart("option", "Switch off", "", "", "set:effect:1", "", "1")
    )),
        UiPart("note", "Cloud schedule · Asia/Kolkata"),
        UiPart("button", "Save schedule", "", "Check", "saverule", "primary")
    ))

private fun page_rule(): UiPage = UiPage("rule", "Edit schedule", "",
    listOf(
        UiPart("title", "When"),
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "Sunset", "", "", "set:kind:0", "", "0"),
        UiPart("option", "Sunrise", "", "", "set:kind:1", "", "1"),
        UiPart("option", "Fixed time", "", "", "set:kind:2", "", "2")
    )),
        UiPart("hero", "Sunset", "Mumbai · Changes daily", "Sunset", "location", "evening"),
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "After", "", "", "set:direction:0", "", "0"),
        UiPart("option", "Before", "", "", "set:direction:1", "", "1")
    )),
        UiPart("panel", children = listOf(
        UiPart("slider", "Offset", " min", "Clock3", "offset", "offset", "0")
    )),
        UiPart("title", "Repeat", "Every day"),
        UiPart("days", "", "", "", "", "", "1111111")
    ),
    listOf(
        UiPart("title", "Device"),
        UiPart("row", "Balcony Lights", "Balcony", "Sunset", "target", "mint"),
        UiPart("title", "Action"),
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "Switch on", "", "", "set:effect:0", "", "0"),
        UiPart("option", "Switch off", "", "", "set:effect:1", "", "1")
    )),
        UiPart("note", "Cloud schedule · Asia/Kolkata"),
        UiPart("button", "Save schedule", "", "Check", "saverule", "primary"),
        UiPart("button", "Delete schedule", "", "Trash2", "delrule", "danger")
    ))

private fun page_target(): UiPage = UiPage("target", "Choose device", "",
    listOf(
        UiPart("title", "Lights & plugs"),
        UiPart("panel", children = listOf(
        UiPart("check", "Bathroom Geyser", "Off only", "ShowerHead", "set:target:0", "mint", "0"),
        UiPart("check", "Kitchen Geyser", "Off only", "Droplets", "set:target:1", "mint", "0"),
        UiPart("check", "Room Heater", "Off only", "Heater", "set:target:2", "mint", "0"),
        UiPart("check", "Bedroom Repellent", "Bedroom", "Plug", "set:target:3", "mint", "0"),
        UiPart("check", "Study Repellent", "Study", "Plug", "set:target:4", "mint", "0"),
        UiPart("check", "Living Room Repellent", "Living Room", "Plug", "set:target:5", "mint", "0"),
        UiPart("check", "Desk Plug", "Study", "Plug", "set:target:6", "mint", "0"),
        UiPart("check", "Balcony Lights", "Balcony", "Sunset", "set:target:7", "mint", "1")
    ))
    ),
    listOf(
        UiPart("button", "Done", "", "", "back", "primary")
    ))

private fun page_delrule(): UiPage = UiPage("delrule", "Delete schedule?", "",
    listOf(
        UiPart("banner", "Delete schedule?", "Only this schedule will be removed. The device will keep its current state.", "CircleAlert", "", "rose"),
        UiPart("button", "Delete schedule", "", "", "deleterule", "danger"),
        UiPart("button", "Cancel", "", "", "back", "soft")
    ),
    emptyList())

private fun page_location(): UiPage = UiPage("location", "Home location", "",
    listOf(
        UiPart("hero", "Mumbai", "Sunrise & sunset · Home time", "MapPin", "", "evening"),
        UiPart("panel", children = listOf(
        UiPart("field", "City", "", "", "cityDraft", "text", "Mumbai"),
        UiPart("row", "Time zone", "Asia/Kolkata", "Clock3", "timezone", "mint")
    )),
        UiPart("button", "Use current location", "", "LocateFixed", "permission", "soft")
    ),
    listOf(
        UiPart("note", "The city sets the solar schedule even while you travel. No continuous location tracking."),
        UiPart("button", "Save location", "", "MapPin", "savecity", "primary")
    ))

private fun page_timezone(): UiPage = UiPage("timezone", "Time zone", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("check", "Asia/Kolkata", "", "", "set:tz:0", "mint", "1"),
        UiPart("check", "Asia/Dubai", "", "", "set:tz:1", "lilac", "0"),
        UiPart("check", "Europe/London", "", "", "set:tz:2", "gold", "0"),
        UiPart("check", "Asia/Singapore", "", "", "set:tz:3", "sky", "0")
    ))
    ),
    listOf(
        UiPart("note", "Review existing schedules after changing the home time zone."),
        UiPart("button", "Save time zone", "", "Check", "done", "primary")
    ))

private fun page_away(): UiPage = UiPage("away", "Away check", "",
    listOf(
        UiPart("hero", "1 of 3 on", "Latest relay states · 20:36", "ShieldCheck", "", "green"),
        UiPart("title", "Appliances", "Edit", "", "awayselect"),
        UiPart("panel", children = listOf(
        UiPart("power", "Bathroom Geyser", "On · 1,984 W · 2.74 kWh", "ShowerHead", "plug:0", "mint", "1"),
        UiPart("power", "Kitchen Geyser", "Off · 0 W · 1.36 kWh", "Droplets", "plug:1", "mint", "0"),
        UiPart("power", "Room Heater", "Off · 0 W · 0.72 kWh", "Heater", "plug:2", "mint", "0")
    )),
        UiPart("button", "Quick off · 1", "", "PowerOff", "quick", "primary")
    ),
    listOf(
        UiPart("title", "Preferences"),
        UiPart("row", "Device alerts", "After 60 minutes", "Bell", "alerts", "gold"),
        UiPart("note", "Reports describe the plug relay. They cannot verify physical isolation or guarantee safety. No location tracking.")
    ))

private fun page_noaway(): UiPage = UiPage("noaway", "Away check", "",
    listOf(
        UiPart("banner", "No appliances to check", "Add a compatible plug to check its relay state when you’re away.", "ShieldCheck", "", "mint"),
        UiPart("button", "Add device", "", "Plus", "add", "soft")
    ),
    listOf(
        UiPart("row", "Device alerts", "", "Bell", "alerts", "gold"),
        UiPart("note", "Alerts may be delayed and cannot turn off a device.")
    ))

private fun page_awayselect(): UiPage = UiPage("awayselect", "Choose appliances", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("check", "Bathroom Geyser", "Bathroom", "ShowerHead", "pick:away:0", "mint", "1"),
        UiPart("check", "Kitchen Geyser", "Kitchen", "Droplets", "pick:away:1", "mint", "1"),
        UiPart("check", "Room Heater", "Bedroom", "Heater", "pick:away:2", "mint", "1"),
        UiPart("check", "Bedroom Repellent", "Bedroom", "Plug", "pick:away:3", "mint", "0"),
        UiPart("check", "Study Repellent", "Study", "Plug", "pick:away:4", "mint", "0"),
        UiPart("check", "Living Room Repellent", "Living Room", "Plug", "pick:away:5", "mint", "0"),
        UiPart("check", "Desk Plug", "Study", "Plug", "pick:away:6", "mint", "0"),
        UiPart("check", "Balcony Lights", "Balcony", "Sunset", "pick:away:7", "mint", "0")
    ))
    ),
    listOf(
        UiPart("note", "Quick off will request OFF only for selected plugs reporting on."),
        UiPart("button", "Save selection", "", "Check", "done", "primary")
    ))

private fun page_quick(): UiPage = UiPage("quick", "Switch off?", "",
    listOf(
        UiPart("banner", "Review devices", "Send a separate OFF request to each listed plug.", "PowerOff", "", "gold"),
        UiPart("panel", children = listOf(
        UiPart("row", "Bathroom Geyser", "On", "ShowerHead", "", "mint")
    ))
    ),
    listOf(
        UiPart("button", "Switch off selected", "", "PowerOff", "quickoff", "primary"),
        UiPart("button", "Cancel", "", "", "back", "soft")
    ))

private fun page_result(): UiPage = UiPage("result", "Quick off results", "",
    listOf(
        UiPart("banner", "Reports received", "Review each relay state below.", "CircleCheck", "", "mint"),
        UiPart("panel", children = listOf(
        UiPart("row", "Bathroom Geyser", "Reported off · 20:36", "CircleCheck", "plug:0", "mint"),
        UiPart("row", "Kitchen Geyser", "Reported off · 20:36", "CircleCheck", "plug:1", "mint"),
        UiPart("row", "Room Heater", "Reported off · 20:36", "CircleCheck", "plug:2", "mint")
    ))
    ),
    listOf(
        UiPart("note", "Relay state does not verify physical isolation."),
        UiPart("button", "Done", "", "", "root", "primary")
    ))

private fun page_alerts(): UiPage = UiPage("alerts", "Device alerts", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("toggle", "Long-running plugs", "Notify after a duration", "Bell", "flip:alerts", "gold", "1"),
        UiPart("slider", "Alert after", " min", "Clock3", "minutes", "duration", "60"),
        UiPart("toggle", "Offline devices", "Notify if a plug drops offline", "WifiOff", "flip:offlineAlerts", "sky", "1")
    )),
        UiPart("row", "Monitored appliances", "3 selected", "Plug", "awayselect", "mint")
    ),
    listOf(
        UiPart("row", "Notification access", "Allowed", "BellRing", "notifications", "lilac"),
        UiPart("note", "Phone alerts may be delayed. They cannot shut down a device."),
        UiPart("button", "Save alerts", "", "Check", "done", "primary")
    ))

private fun page_notifications(): UiPage = UiPage("notifications", "Notifications", "",
    listOf(
        UiPart("banner", "Stay informed", "Receive a reminder when a monitored plug is offline or running for too long.", "BellRing", "", "gold"),
        UiPart("panel", children = listOf(
        UiPart("toggle", "Allow notifications", "Demo permission", "Bell", "flip:notify", "mint", "1")
    ))
    ),
    listOf(
        UiPart("button", "Done", "", "", "back", "primary")
    ))

private fun page_add(): UiPage = UiPage("add", "Add device", "",
    listOf(
        UiPart("hero", "Add to My home", "Choose the device you want to connect.", "Plus", "", "green"),
        UiPart("title", "Device type"),
        UiPart("panel", children = listOf(
        UiPart("row", "Smart plug", "6 A or 16 A", "Plug", "kind:0", "mint"),
        UiPart("row", "Switchboard", "Individual channels", "ToggleRight", "kind:1", "lilac"),
        UiPart("row", "Smart bulb", "White or colour", "Lightbulb", "kind:2", "gold")
    ))
    ),
    listOf(
        UiPart("title", "Already connected?"),
        UiPart("row", "Check devices", "Refresh the home inventory", "RefreshCw", "inventory", "sky"),
        UiPart("row", "Pairing help", "", "CircleHelp", "troubleshoot", "mint")
    ))

private fun page_method(): UiPage = UiPage("method", "Pairing method", "",
    listOf(
        UiPart("title", "Smart plug", "1 of 4"),
        UiPart("panel", children = listOf(
        UiPart("check", "Wi-Fi · EZ mode", "Quick setup for compatible devices", "Wifi", "set:method:0", "mint", "1"),
        UiPart("check", "Wi-Fi · AP mode", "Connect to the device hotspot", "Radio", "set:method:1", "gold", "0"),
        UiPart("check", "Bluetooth", "Find nearby compatible devices", "Bluetooth", "set:method:2", "sky", "0")
    ))
    ),
    listOf(
        UiPart("banner", "Prepare your device", "Follow the model instructions to enter pairing mode. Prepare only the device you want to add.", "Radio", "", "gold"),
        UiPart("button", "My device is ready", "", "ArrowRight", "access", "primary"),
        UiPart("button", "Check devices", "", "", "inventory", "soft")
    ))

private fun page_access(): UiPage = UiPage("access", "Nearby devices", "",
    listOf(
        UiPart("banner", "Find nearby devices", "Allow access during setup to discover your device. This preview requests no phone permissions.", "Radar", "", "sky")
    ),
    listOf(
        UiPart("button", "Allow in demo", "", "Check", "allow", "primary"),
        UiPart("button", "Skip for now", "", "", "denied", "soft")
    ))

private fun page_denied(): UiPage = UiPage("denied", "Access needed", "",
    listOf(
        UiPart("banner", "Discovery paused", "Nearby access is unavailable. Review permission settings and return to pairing.", "LockKeyhole", "", "gold")
    ),
    listOf(
        UiPart("button", "Review permission", "", "", "access", "primary"),
        UiPart("button", "Cancel setup", "", "", "root", "soft")
    ))

private fun page_wifi(): UiPage = UiPage("wifi", "Connect to Wi-Fi", "",
    listOf(
        UiPart("title", "Home network", "2 of 4"),
        UiPart("panel", children = listOf(
        UiPart("check", "Home Wi-Fi", "", "Wifi", "set:network:0", "mint", "1"),
        UiPart("check", "Guest Wi-Fi", "", "Wifi", "set:network:1", "lilac", "0")
    )),
        UiPart("panel", children = listOf(
        UiPart("row", "Password", "•••••••• · Sample only", "LockKeyhole", "", "mint")
    )),
        UiPart("note", "Use a compatible network. Many devices require 2.4 GHz.")
    ),
    listOf(
        UiPart("banner", "Demo credentials", "No Wi-Fi password is collected in this preview.", "ShieldCheck", "", "mint"),
        UiPart("button", "Continue", "", "ArrowRight", "discover", "primary"),
        UiPart("button", "Change method", "", "", "method", "soft")
    ))

private fun page_hotspot(): UiPage = UiPage("hotspot", "Device hotspot", "",
    listOf(
        UiPart("banner", "Connect to the device", "Choose its temporary Wi-Fi network, then return to Abode.", "Radio", "", "gold"),
        UiPart("panel", children = listOf(
        UiPart("check", "SmartLife ••••", "Example device network", "Wifi", "", "mint", "1")
    ))
    ),
    listOf(
        UiPart("button", "Connected in demo", "", "Wifi", "discover", "primary"),
        UiPart("button", "Troubleshooting", "", "", "troubleshoot", "soft")
    ))

private fun page_discover(): UiPage = UiPage("discover", "Looking nearby", "",
    listOf(
        UiPart("hero", "Scanning", "Searching for smart plugs", "Radar", "", "green"),
        UiPart("progress", "Discovery", "3 of 4", "", "", "mint", "62")
    ),
    listOf(
        UiPart("row", "View demo result", "1 nearby device", "Radio", "found", "mint"),
        UiPart("row", "Device did not appear", "", "CircleHelp", "timeout", "gold"),
        UiPart("button", "Cancel setup", "", "", "root", "soft")
    ))

private fun page_found(): UiPage = UiPage("found", "Select a device", "",
    listOf(
        UiPart("title", "Nearby", "1 device"),
        UiPart("panel", children = listOf(
        UiPart("row", "16 A plug", "Wi-Fi · EZ mode", "Plug", "connecting", "mint")
    ))
    ),
    listOf(
        UiPart("note", "Confirm this is the device you prepared."),
        UiPart("button", "Scan again", "", "RefreshCw", "discover", "soft")
    ))

private fun page_connecting(): UiPage = UiPage("connecting", "Connecting", "",
    listOf(
        UiPart("hero", "Connecting", "16 A plug", "Radio", "", "green"),
        UiPart("panel", children = listOf(
        UiPart("row", "Device discovered", "Complete", "CircleCheck", "", "mint"),
        UiPart("row", "Adding to home", "Waiting for confirmation", "Clock3", "", "gold")
    ))
    ),
    listOf(
        UiPart("title", "Simulate outcome"),
        UiPart("button", "Connection confirmed", "", "Check", "paired", "primary"),
        UiPart("button", "Timeout", "", "", "timeout", "soft"),
        UiPart("button", "Activation restricted", "", "", "restricted", "soft"),
        UiPart("button", "Cancel", "", "", "root", "soft")
    ))

private fun page_timeout(): UiPage = UiPage("timeout", "Add device", "",
    listOf(
        UiPart("banner", "Pairing timed out", "The device may already be connected. Check your devices before trying again.", "Clock3", "inventory", "gold", "Check devices"),
        UiPart("button", "Troubleshooting", "", "", "troubleshoot", "soft")
    ),
    listOf(
        UiPart("title", "Pairing method"),
        UiPart("panel", children = listOf(
        UiPart("check", "Wi-Fi · EZ mode", "Quick setup for compatible devices", "Wifi", "set:method:0", "mint", "1"),
        UiPart("check", "Wi-Fi · AP mode", "Connect to the device hotspot", "Radio", "set:method:1", "gold", "0"),
        UiPart("check", "Bluetooth", "Find nearby compatible devices", "Bluetooth", "set:method:2", "sky", "0")
    )),
        UiPart("note", "Use a method supported by your device.")
    ))

private fun page_inventory(): UiPage = UiPage("inventory", "Check devices", "",
    listOf(
        UiPart("banner", "No new device found", "Inventory refreshed at 20:36. Check the network and pairing method before trying again.", "Search", "", "sky"),
        UiPart("row", "Already in this home?", "16 A plug · Preview match", "CircleCheck", "paired", "mint")
    ),
    listOf(
        UiPart("button", "Try again", "", "RefreshCw", "method", "primary"),
        UiPart("button", "Use AP mode", "", "", "tryap", "soft"),
        UiPart("button", "Back to Home", "", "", "root", "soft")
    ))

private fun page_troubleshoot(): UiPage = UiPage("troubleshoot", "Pairing help", "",
    listOf(
        UiPart("banner", "Check setup", "Verify pairing mode and select a network supported by the device. Confirm the correct home and account.", "CircleHelp", "", "gold"),
        UiPart("panel", children = listOf(
        UiPart("row", "Check devices", "Review inventory before retrying", "RefreshCw", "inventory", "mint"),
        UiPart("row", "Choose a method", "EZ, AP or Bluetooth", "Radio", "method", "sky")
    ))
    ),
    listOf(
        UiPart("title", "Example diagnostic"),
        UiPart("row", "Tuya 1006", "Timeout · Cause unconfirmed", "Activity", "diagnostics", "lilac"),
        UiPart("note", "The code alone does not identify the cause.")
    ))

private fun page_restricted(): UiPage = UiPage("restricted", "Unable to activate", "",
    listOf(
        UiPart("banner", "Activation restricted", "This device may be linked to another account or restricted to an approved app. Review its pairing requirements.", "LockKeyhole", "", "gold")
    ),
    listOf(
        UiPart("button", "View diagnostics", "", "", "diagnostics", "primary"),
        UiPart("button", "Back to Home", "", "", "root", "soft")
    ))

private fun page_paired(): UiPage = UiPage("paired", "Device added", "",
    listOf(
        UiPart("title", "Finish setup", "4 of 4"),
        UiPart("panel", children = listOf(
        UiPart("field", "Device name", "", "", "pairname", "text", "16 A plug")
    )),
        UiPart("title", "Room"),
        UiPart("panel", children = listOf(
        UiPart("check", "Kitchen", "", "CookingPot", "set:pairRoom:0", "mint", "1"),
        UiPart("check", "Living Room", "", "Sofa", "set:pairRoom:1", "lilac", "0"),
        UiPart("check", "Bedroom", "", "BedDouble", "set:pairRoom:2", "gold", "0"),
        UiPart("check", "Bathroom", "", "ShowerHead", "set:pairRoom:3", "sky", "0"),
        UiPart("check", "Study", "", "BookOpen", "set:pairRoom:4", "mint", "0"),
        UiPart("check", "Balcony", "", "Sunset", "set:pairRoom:5", "lilac", "0")
    ))
    ),
    listOf(
        UiPart("banner", "Connected", "First device report received in this demo.", "CircleCheck", "", "mint"),
        UiPart("button", "Finish", "", "Check", "finishpair", "primary"),
        UiPart("button", "Create room", "", "Plus", "newroom", "soft")
    ))

private fun page_welcome(): UiPage = UiPage("welcome", "Abode", "",
    listOf(
        UiPart("brand", "Abode", "Your home, together.", "House")
    ),
    listOf(
        UiPart("button", "Sign in", "", "ArrowRight", "signin", "primary"),
        UiPart("button", "Create an account", "", "", "register", "soft"),
        UiPart("button", "Explore demo home", "", "House", "home", "soft")
    ))

private fun page_signin(): UiPage = UiPage("signin", "Sign in", "",
    listOf(
        UiPart("brand", "Abode", "Your home, together.", "House"),
        UiPart("panel", children = listOf(
        UiPart("row", "Country or region", "India", "Globe", "", "mint"),
        UiPart("row", "Email", "alex@example.com", "Mail", "", "mint"),
        UiPart("row", "Password", "••••••••", "LockKeyhole", "", "mint")
    )),
        UiPart("note", "Demo only · Sample credentials are fixed. No account or password is collected.")
    ),
    listOf(
        UiPart("button", "Sign in with sample account", "", "ArrowRight", "homes", "primary"),
        UiPart("button", "Forgot password?", "", "", "forgot", "soft"),
        UiPart("button", "Create account", "", "", "register", "soft"),
        UiPart("row", "Privacy & data", "", "ShieldCheck", "privacy", "mint")
    ))

private fun page_register(): UiPage = UiPage("register", "Create an account", "",
    listOf(
        UiPart("brand", "Abode", "Your home, together.", "House"),
        UiPart("panel", children = listOf(
        UiPart("row", "Country or region", "India", "Globe", "", "mint"),
        UiPart("row", "Email", "alex@example.com", "Mail", "", "mint")
    )),
        UiPart("note", "Demo only · Sample credentials are fixed. No account or password is collected.")
    ),
    listOf(
        UiPart("button", "Send code", "", "ArrowRight", "verify", "primary"),
        UiPart("button", "Sign in", "", "", "signin", "soft"),
        UiPart("row", "Privacy & data", "", "ShieldCheck", "privacy", "mint")
    ))

private fun page_forgot(): UiPage = UiPage("forgot", "Reset password", "",
    listOf(
        UiPart("banner", "Recover your account", "Send a verification code to your registered email.", "Mail", "", "sky"),
        UiPart("row", "Sample account", "alex@example.com", "UserRound", "", "mint"),
        UiPart("note", "Demo only · Sample credentials are fixed. No account or password is collected.")
    ),
    listOf(
        UiPart("button", "Send demo code", "", "", "verify", "primary")
    ))

private fun page_verify(): UiPage = UiPage("verify", "Verify email", "",
    listOf(
        UiPart("banner", "Check your inbox", "Example verification code for alex@example.com", "Mail", "", "sky"),
        UiPart("code", "3  8  5  2  4  1"),
        UiPart("note", "Demo only · Sample credentials are fixed. No account or password is collected.")
    ),
    listOf(
        UiPart("button", "Verify code", "", "", "password", "primary"),
        UiPart("button", "Resend code", "", "", "resend", "soft")
    ))

private fun page_password(): UiPage = UiPage("password", "Set password", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("row", "New password", "••••••••••", "LockKeyhole", "", "mint"),
        UiPart("row", "Confirm password", "••••••••••", "LockKeyhole", "", "mint")
    )),
        UiPart("note", "Demo only · Sample credentials are fixed. No account or password is collected.")
    ),
    listOf(
        UiPart("button", "Continue", "", "", "homes", "primary")
    ))

private fun page_homes(): UiPage = UiPage("homes", "Choose home", "",
    listOf(
        UiPart("title", "Your homes"),
        UiPart("row", "My home", "Mumbai · Asia/Kolkata", "House", "root", "mint")
    ),
    listOf(
        UiPart("button", "Create home", "", "Plus", "createhome", "soft"),
        UiPart("button", "Sign out", "", "", "signout", "soft")
    ))

private fun page_createhome(): UiPage = UiPage("createhome", "Create home", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("field", "Home name", "", "", "homename", "text"),
        UiPart("field", "City", "", "", "cityDraft", "text", "Mumbai"),
        UiPart("row", "Time zone", "Asia/Kolkata", "Clock3", "timezone", "sky")
    )),
        UiPart("note", "A home city lets Abode schedule lights around sunrise and sunset.")
    ),
    listOf(
        UiPart("button", "Create home", "", "Check", "create", "primary")
    ))

private fun page_managehome(): UiPage = UiPage("managehome", "Home details", "",
    listOf(
        UiPart("panel", children = listOf(
        UiPart("field", "Home name", "", "", "homename", "text", "My home"),
        UiPart("field", "City", "", "", "cityDraft", "text", "Mumbai"),
        UiPart("row", "Time zone", "Asia/Kolkata", "Clock3", "timezone", "sky")
    )),
        UiPart("note", "A home city lets Abode schedule lights around sunrise and sunset.")
    ),
    listOf(
        UiPart("button", "Save home", "", "Check", "savehome", "primary"),
        UiPart("row", "Switch home", "", "House", "homes", "mint")
    ))

private fun page_permission(): UiPage = UiPage("permission", "Use location", "",
    listOf(
        UiPart("banner", "Set your home city", "Use location once or enter the city manually. No background tracking.", "LocateFixed", "", "sky")
    ),
    listOf(
        UiPart("button", "Use sample location", "", "", "locate", "primary"),
        UiPart("button", "Enter manually", "", "", "back", "soft")
    ))

private fun page_account(): UiPage = UiPage("account", "Account", "",
    listOf(
        UiPart("hero", "Alex", "alex@example.com · Demo", "UserRound", "", "green"),
        UiPart("panel", children = listOf(
        UiPart("row", "Manage homes", "My home", "House", "homes", "mint"),
        UiPart("row", "Privacy & data", "", "ShieldCheck", "privacy", "sky"),
        UiPart("row", "Notification preferences", "", "Bell", "notifications", "gold")
    ))
    ),
    listOf(
        UiPart("title", "Support"),
        UiPart("panel", children = listOf(
        UiPart("row", "Diagnostics", "", "Activity", "diagnostics", "mint"),
        UiPart("row", "About Abode", "", "Info", "about", "lilac")
    )),
        UiPart("button", "Sign out", "", "LogOut", "signout", "soft")
    ))

private fun page_privacy(): UiPage = UiPage("privacy", "Privacy & data", "",
    listOf(
        UiPart("banner", "Your household data", "This offline preview keeps changes in this tab. Reload to reset. No cloud account or device is accessed.", "ShieldCheck", "", "mint"),
        UiPart("panel", children = listOf(
        UiPart("row", "Location", "Manual city", "MapPin", "location", "mint"),
        UiPart("row", "Notifications", "Device alerts", "Bell", "notifications", "gold")
    ))
    ),
    listOf(
        UiPart("row", "Export energy readings", "", "FileDown", "export", "mint"),
        UiPart("row", "Delete demo account", "", "UserMinus", "deleteaccount", "rose")
    ))

private fun page_deleteaccount(): UiPage = UiPage("deleteaccount", "Delete account?", "",
    listOf(
        UiPart("banner", "Delete account?", "This preview resets the demo household. No real account will be changed.", "CircleAlert", "", "rose"),
        UiPart("button", "Delete demo account", "", "", "resetaccount", "danger"),
        UiPart("button", "Cancel", "", "", "back", "soft")
    ),
    emptyList())

private fun page_signout(): UiPage = UiPage("signout", "Sign out?", "",
    listOf(
        UiPart("banner", "Sign out?", "The next person will need to sign in to view this household.", "LogOut", "", "gold"),
        UiPart("button", "Sign out", "", "", "resetaccount", "primary"),
        UiPart("button", "Cancel", "", "", "back", "soft")
    ),
    emptyList())

private fun page_diagnostics(): UiPage = UiPage("diagnostics", "Diagnostics", "",
    listOf(
        UiPart("hero", "Demo session", "Offline preview · No network calls", "Activity", "", "green"),
        UiPart("panel", children = listOf(
        UiPart("row", "Inventory", "Sample home · 20:36", "Cloud", "", "mint"),
        UiPart("row", "Data source", "Local fixtures", "Database", "", "mint"),
        UiPart("row", "Energy history", "Example statistics", "ChartSpline", "", "sky")
    ))
    ),
    listOf(
        UiPart("title", "Support"),
        UiPart("panel", children = listOf(
        UiPart("row", "Pairing help", "", "CircleHelp", "troubleshoot", "gold"),
        UiPart("row", "Last sync", "20:36", "RefreshCw", "refresh", "mint"),
        UiPart("row", "About Abode", "", "Info", "about", "lilac")
    )),
        UiPart("note", "Never include passwords, device keys, or access tokens in a report.")
    ))

private fun page_about(): UiPage = UiPage("about", "About Abode", "",
    listOf(
        UiPart("brand", "Abode", "Your home, together.", "House")
    ),
    listOf(
        UiPart("panel", children = listOf(
        UiPart("row", "Build", "UI preview · 1.0", "Layers", "", "mint"),
        UiPart("row", "Icon library", "Lucide · ISC & MIT", "Shapes", "", "mint"),
        UiPart("row", "Your privacy", "", "ShieldCheck", "privacy", "mint")
    ))
    ))

private fun page_appearance(): UiPage = UiPage("appearance", "Appearance", "",
    listOf(
        UiPart("meter", "Preview · Heating today", "1,984 W now", "Zap", "energy", "5,5,6,6,5,6,7,11,12,22,44,51,46,16,10,8,9,13,30,28,15,12,9,8,9,10,7,8,7,12,14,10,9,16,20,20,26,41,55,53,57", "4.82"),
        UiPart("title", "Theme"),
        UiPart("panel", children = listOf(
        UiPart("check", "Light", "", "Sun", "set:theme:0", "mint", "1"),
        UiPart("check", "Dark", "", "Moon", "set:theme:1", "lilac", "0"),
        UiPart("check", "AMOLED black", "", "Contrast", "set:theme:2", "gold", "0"),
        UiPart("check", "System", "", "Smartphone", "set:theme:3", "sky", "0")
    ))
    ),
    listOf(
        UiPart("title", "Accent colour"),
        UiPart("panel", children = listOf(
        UiPart("check", "Abode teal", "", "Droplets", "set:accent:0", "mint", "1"),
        UiPart("check", "System palette", "", "Palette", "set:accent:1", "lilac", "0"),
        UiPart("check", "Custom", "", "Pipette", "set:accent:2", "gold", "0")
    )),
        UiPart("note", "System palette uses a blue example in this preview. On Android it follows available dynamic colours."),
        UiPart("button", "Apply appearance", "", "Check", "applytheme", "primary")
    ))

private fun page_widgets(): UiPage = UiPage("widgets", "Home screen widget", "",
    listOf(
        UiPart("title", "Widget preview"),
        UiPart("widget", "Bathroom Geyser", "On · 20:36", "ShowerHead", "power:0", "", "0"),
        UiPart("tabs", "", "", "", "", "", "0", children = listOf(
        UiPart("option", "Compact", "", "", "set:widgetSize:0", "", "0"),
        UiPart("option", "Detailed", "", "", "set:widgetSize:1", "", "1")
    ))
    ),
    listOf(
        UiPart("title", "Choose a plug"),
        UiPart("panel", children = listOf(
        UiPart("check", "Bathroom Geyser", "", "ShowerHead", "set:widget:0", "mint", "1"),
        UiPart("check", "Kitchen Geyser", "", "Droplets", "set:widget:1", "lilac", "0"),
        UiPart("check", "Room Heater", "", "Heater", "set:widget:2", "gold", "0"),
        UiPart("check", "Bedroom Repellent", "", "Plug", "set:widget:3", "sky", "0"),
        UiPart("check", "Study Repellent", "", "Plug", "set:widget:4", "mint", "0"),
        UiPart("check", "Living Room Repellent", "", "Plug", "set:widget:5", "lilac", "0"),
        UiPart("check", "Desk Plug", "", "Plug", "set:widget:6", "gold", "0"),
        UiPart("check", "Balcony Lights", "", "Sunset", "set:widget:7", "sky", "0")
    )),
        UiPart("button", "Preview placement", "", "Plus", "widgetdone", "primary")
    ))

private fun page_widgetdone(): UiPage = UiPage("widgetdone", "Widget placement", "",
    listOf(
        UiPart("widget", "Bathroom Geyser", "Last report · 20:36", "ShowerHead", "power:0", "", "0")
    ),
    listOf(
        UiPart("note", "Android asks you to confirm placement on your launcher. This preview does not install a widget."),
        UiPart("button", "Done", "", "", "root", "primary")
    ))

private fun page_loading(): UiPage = UiPage("loading", "Syncing home", "",
    listOf(
        UiPart("banner", "Checking devices", "Waiting for the first inventory report.", "RefreshCw", "", "sky")
    ),
    listOf(
        UiPart("button", "Show loaded home", "", "", "home", "primary"),
        UiPart("button", "Back", "", "", "back", "soft")
    ))

private fun page_offline(): UiPage = UiPage("offline", "Offline", "",
    listOf(
        UiPart("banner", "Connection lost", "Reconnect to check your appliances. Cached values may be out of date.", "WifiOff", "", "gold"),
        UiPart("row", "Bathroom Geyser", "Unknown · Last on at 19:12", "ShowerHead", "stale", "gold")
    ),
    listOf(
        UiPart("button", "Simulate reconnect", "", "", "home", "primary"),
        UiPart("button", "Back", "", "", "back", "soft")
    ))

private fun page_stale(): UiPage = UiPage("stale", "Stale report", "",
    listOf(
        UiPart("banner", "Current state unknown", "Bathroom Geyser last reported on at 19:12. No recent relay report.", "Clock3", "", "gold")
    ),
    listOf(
        UiPart("button", "Request update", "", "", "plug", "primary"),
        UiPart("button", "Back", "", "", "back", "soft")
    ))

private fun page_pending(): UiPage = UiPage("pending", "Command pending", "",
    listOf(
        UiPart("banner", "Waiting for device", "An OFF request was sent. The relay has not confirmed a change.", "Loader", "", "gold")
    ),
    listOf(
        UiPart("button", "Simulate timeout", "", "", "unconfirmed", "primary"),
        UiPart("button", "Back", "", "", "back", "soft")
    ))

private fun page_unconfirmed(): UiPage = UiPage("unconfirmed", "Unconfirmed switch", "",
    listOf(
        UiPart("banner", "No confirmation", "Check the current relay state before retrying. Last confirmed on at 20:36.", "CircleAlert", "", "gold")
    ),
    listOf(
        UiPart("button", "Refresh report", "", "", "plug", "primary"),
        UiPart("button", "Back", "", "", "back", "soft")
    ))

private fun page_conflict(): UiPage = UiPage("conflict", "Conflicting readings", "",
    listOf(
        UiPart("banner", "Check appliance", "Relay reported off while the meter reports 1,984 W. Status needs verification.", "TriangleAlert", "", "gold")
    ),
    listOf(
        UiPart("button", "View diagnostics", "", "", "diagnostics", "primary"),
        UiPart("button", "Back", "", "", "back", "soft")
    ))

private fun page_hidden(): UiPage = UiPage("hidden", "No visible devices", "",
    listOf(
        UiPart("banner", "All devices hidden", "Change dashboard visibility to restore controls.", "EyeOff", "", "gold")
    ),
    listOf(
        UiPart("button", "Review visibility", "", "", "edit", "primary"),
        UiPart("button", "Back", "", "", "back", "soft")
    ))

private fun page_unsupported(): UiPage = UiPage("unsupported", "Unsupported device", "",
    listOf(
        UiPart("banner", "Controls unavailable", "This model does not expose supported controls to this app.", "Unplug", "", "gold")
    ),
    listOf(
        UiPart("button", "View diagnostics", "", "", "diagnostics", "primary"),
        UiPart("button", "Back", "", "", "back", "soft")
    ))

private fun page_expired(): UiPage = UiPage("expired", "Session expired", "",
    listOf(
        UiPart("banner", "Sign in again", "Your session ended. Sign in to access this household.", "LockKeyhole", "", "gold")
    ),
    listOf(
        UiPart("button", "Sign in", "", "", "signin", "primary"),
        UiPart("button", "Back", "", "", "back", "soft")
    ))

private fun page_failed(): UiPage = UiPage("failed", "Inventory error", "",
    listOf(
        UiPart("banner", "Could not load home", "Check your connection or switch homes. Saved devices have not been removed.", "CloudOff", "", "gold")
    ),
    listOf(
        UiPart("button", "Try again", "", "", "home", "primary"),
        UiPart("button", "Back", "", "", "back", "soft")
    ))

private fun page_nohome(): UiPage = UiPage("nohome", "No home", "",
    listOf(
        UiPart("banner", "Set up your home", "Create a home before connecting your devices.", "House", "", "gold")
    ),
    listOf(
        UiPart("button", "Create home", "", "", "createhome", "primary"),
        UiPart("button", "Back", "", "", "back", "soft")
    ))

private fun page_ruleerror(): UiPage = UiPage("ruleerror", "Rule not saved", "",
    listOf(
        UiPart("banner", "Sunrise rule failed", "The sunset rule was saved. Review the missing sunrise rule before leaving it enabled.", "Sunrise", "", "gold")
    ),
    listOf(
        UiPart("button", "Review sunrise rule", "", "", "rule", "primary"),
        UiPart("button", "Back", "", "", "back", "soft")
    ))

