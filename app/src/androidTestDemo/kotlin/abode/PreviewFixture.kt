// Static handoff preview used exclusively for emulator comparison.
package abode.home

import abode.app.R

// Place only in the demo or dedicated preview source set. These are synthetic readings.
fun previewHome() =
    HomeView(
        title = "My home",
        subtitle = "Demo · 10 controls on",
        today = "4.82",
        powerLine = "1,984 W now",
        bars =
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
                .map { it / 64f },
        heating =
            listOf(
                Control(
                    "bath",
                    "Bathroom Geyser",
                    Relay.ON,
                    "1,984 W · 2.74 kWh",
                    R.drawable.abode_ui_shower_head,
                ),
                Control(
                    "kitchen",
                    "Kitchen Geyser",
                    Relay.OFF,
                    "0 W · 1.36 kWh",
                    R.drawable.abode_ui_droplets,
                ),
                Control(
                    "heater",
                    "Room Heater",
                    Relay.OFF,
                    "0 W · 0.72 kWh",
                    R.drawable.abode_ui_heater,
                ),
            ),
        boards =
            listOf(
                Board(
                    "bedroom",
                    "Bedroom",
                    R.drawable.abode_ui_bed_double,
                    listOf(
                        Control("bedroom-1", "Ceiling 1", Relay.ON),
                        Control("bedroom-2", "Ceiling 2", Relay.OFF),
                        Control("bedroom-3", "Cove", Relay.ON),
                    ),
                ),
                Board(
                    "kitchen-board",
                    "Kitchen",
                    R.drawable.abode_ui_cooking_pot,
                    listOf(
                        Control("kitchen-board-1", "Sink", Relay.OFF),
                        Control("kitchen-board-2", "Ceiling", Relay.ON),
                        Control("kitchen-board-4", "Counter", Relay.OFF),
                    ),
                    warm = true,
                ),
            ),
        hidden = 2,
        other =
            listOf("Bedroom Repellent", "Study Repellent", "Living Room Repellent", "Desk Plug")
                .mapIndexed { i, name ->
                    Control("other-$i", name, if (i % 2 == 0) Relay.ON else Relay.OFF)
                },
        lamps =
            listOf(
                Lamp(
                    Control(
                        "flower",
                        "Flower Lamp",
                        Relay.ON,
                        "3 of 3 on · Warm white",
                        R.drawable.abode_ui_lamp_floor,
                    ),
                    45,
                    listOf(
                        Preset("read", "Read", R.drawable.abode_ui_book_open),
                        Preset("sunset", "Sunset", R.drawable.abode_ui_sunset),
                        Preset("sleep", "Sleep", R.drawable.abode_ui_moon),
                    ),
                )
            ),
        routines =
            listOf(
                Balcony(
                    Control(
                        "balcony",
                        "Balcony Lights",
                        Relay.ON,
                        "On · Daily routine",
                        R.drawable.abode_ui_sunset,
                    ),
                    "On at sunset",
                    "Off at sunrise",
                )
            ),
    )
