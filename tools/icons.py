"""Builds the device icon library: vector drawables and the searchable Kotlin table.

Usage: python tools/icons.py <lucide-static>/icons
Lucide 1.97.0 supplies most outlines. OWN holds original drawings on the same 24-unit grid.
Icon IDs are saved in preferences, so never rename or reuse one.
"""

import logging
import re
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

logging.basicConfig(
    format="%(asctime)s.%(msecs)03d %(levelname)-5s %(message)s",
    datefmt="%Y-%m-%d %H:%M:%S",
    level=logging.INFO,
)
log = logging.getLogger(__name__)

MAIN = Path(__file__).resolve().parent.parent / "app/src/main"
DRAWABLES = MAIN / "res/drawable"
TABLE = MAIN / "kotlin/abode/home/IconLibrary.kt"
STROKE = 1.9

# Original outlines. "@name scale x y" places a scaled Lucide icon inside the drawing.
OWN = {
    "downlight": ["M3 4h18", "M7 4v3a1 1 0 0 0 1 1h8a1 1 0 0 0 1-1V4", "M8.5 12 6 19", "M12 12v8", "M15.5 12 18 19"],
    "cove": ["M2 4h20", "M2 4v7h4V8h12v3h4V4", "M8 12v3", "M12 12v6", "M16 12v3"],
    "led_strip": ["M3 9h18a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1v-4a1 1 0 0 1 1-1z", "M6 12h.01", "M10 12h.01", "M14 12h.01", "M18 12h.01", "M7 5v1", "M12 4v2", "M17 5v1", "M7 18v1", "M12 18v2", "M17 18v1"],
    "bedside": ["M9 2h6l2 6H7z", "M12 8v4", "M4 12h16", "M5 12v9", "M19 12v9", "M5 17h14", "M12 14.5h.01"],
    "chandelier": ["M12 2v13", "M4 10v1a4 4 0 0 0 4 4h8a4 4 0 0 0 4-4v-1", "M2.5 10h3", "M18.5 10h3", "M4 7V5", "M20 7V5", "M8 18v1", "M12 18v3", "M16 18v1"],
    "pendant": ["M12 2v6", "M4 16a8 8 0 0 1 16 0z", "M9.5 19a2.6 2.6 0 0 0 5 0"],
    "lantern": ["M12 2v2", "M8 8l4-4 4 4", "M7 8h10l-1 9H8z", "M12 11v3", "M12 17v5", "M9 22h6"],
    "fairy_lights": ["M2 4c4 6 16 6 20 0", "M6 7.2v2", "M12 8.5v2", "M18 7.2v2", "M8 11.2a2 2 0 1 1-4 0 2 2 0 0 1 4 0z", "M14 12.5a2 2 0 1 1-4 0 2 2 0 0 1 4 0z", "M20 11.2a2 2 0 1 1-4 0 2 2 0 0 1 4 0z", "M6 17v1", "M12 18v2", "M18 17v1"],
    "festive_lights": ["M2 5c5 4 15 4 20 0", "M7 7.5v2", "M17 7.5v2", "M7 9.5l2.5 4L7 17.5l-2.5-4z", "M17 9.5l2.5 4-2.5 4-2.5-4z", "M12 12v.01", "M12 17v3", "M10.5 18.5h3"],
    "diya": ["M2 13h20a10 7 0 0 1-20 0z", "M12 10c-2.6-2-1.6-4.600 0-7 1.600 2.400 2.600 5 0 7z", "M9 20v1h6v-1"],
    "tube_light": ["M4 8h16a1 1 0 0 1 1 1v3a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z", "M6 8v5", "M18 8v5", "M8 17l-1 2", "M12 17v3", "M16 17l1 2", "M12 4v1"],
    "geyser": ["M8 2h8a3 3 0 0 1 3 3v9a3 3 0 0 1-3 3H8a3 3 0 0 1-3-3V5a3 3 0 0 1 3-3z", "M9 17v5", "M15 17v5", "M12 5c2.700 2.900 2.500 5.500 0 5.500S9.300 7.900 12 5z", "M10 13.700h4"],
    "water_heater": ["M5 5h14a3 3 0 0 1 3 3v5a3 3 0 0 1-3 3H5a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3z", "M7 16v4", "M17 16v4", "M18 10.500a2 2 0 1 1-4 0 2 2 0 0 1 4 0z", "M6 9h4", "M6 12h4"],
    "radiator": ["M4 6v12", "M8 5v14", "M12 5v14", "M16 5v14", "M20 6v12", "M4 8.500h16", "M4 15.500h16", "M6 21h1", "M17 21h1"],
    "ceiling_fan": ["M12 2v5", "M14 9a2 2 0 1 1-4 0 2 2 0 0 1 4 0z", "M10 9.300C7 7.300 3 8 2 10c2 2 6 2 8.300.300", "M14 9.300c3-2 7-1.300 8 .7-2 2-6 2-8.300.300", "M11.200 10.900C9.500 13.500 10 17 12 19c2-2 2.500-5.500.800-8.100"],
    "table_fan": ["M19 9A7 7 0 1 1 5 9a7 7 0 0 1 14 0z", "M12 9h.01", "M12 7c-.5-2 1.500-2.800 2.500-1.700", "M13.800 10c1.900.500 1.700 2.600.300 3", "M10.200 10c-1.300 1.400-3 .300-2.700-1.200", "M12 16v5", "M8 21h8"],
    "exhaust_fan": ["M4 2h16a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z", "@fan .62 4.560 4.560"],
    "air_purifier": ["M8 2h8a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z", "M9 6h6", "M9 9.500h6", "M14 16a2 2 0 1 1-4 0 2 2 0 0 1 4 0z"],
    "air_cooler": ["M5 2h14a1 1 0 0 1 1 1v15a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V3a1 1 0 0 1 1-1z", "M7 6h10", "M7 9h10", "M12 11.500c1.700 1.900 1.600 4 0 4s-1.700-2.100 0-4z", "M7 19v3", "M17 19v3"],
    "humidifier": ["M7 12h10l2 8a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1z", "M9 9c-1.500-1.500 1.500-2.500 0-5", "M12 8c-1.500-1.500 1.500-2.500 0-5", "M15 9c-1.500-1.500 1.500-2.500 0-5", "M10 17h4"],
    "dehumidifier": ["M6 2h12a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z", "@droplet-off .6 4.800 6.200", "M8 5h8"],
    "oven": ["M5 2h14a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z", "M3 8h18", "M7 5h.01", "M12 5h.01", "M17 5h.01", "M8 12h8a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H8a1 1 0 0 1-1-1v-4a1 1 0 0 1 1-1z"],
    "induction": ["M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M16.500 10.500a4.500 4.500 0 1 1-9 0 4.500 4.500 0 0 1 9 0z", "M12 10.500h.01", "M8 17.500h.01", "M12 17.500h.01", "M16 17.500h.01"],
    "kettle": ["M7 7h9l1.500 12a2 2 0 0 1-2 2h-8a2 2 0 0 1-2-2z", "M9 7a2.600 2.600 0 0 1 5 0", "M11.500 4V3", "M16.200 9H18a3 3 0 0 1 3 3v2a3 3 0 0 1-3 3", "M6.600 10 3 8", "M9.500 17h4"],
    "toaster": ["M4 9h14a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2z", "M6 9V6a2 2 0 0 1 2-2h6a2 2 0 0 1 2 2v3", "M20 12h2v3", "M7 16h8", "M5 20v1", "M17 20v1"],
    "dishwasher": ["M5 2h14a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z", "M3 7h18", "M17 4.500h.01", "M7 4.500h4", "M7 11v3a5 5 0 0 0 10 0v-3", "M12 11v2", "M9 19h6"],
    "water_purifier": ["M7 2h10a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z", "M5 13h14", "M12 4.500c2.200 2.500 2 5 0 5s-2.200-2.500 0-5z", "M12 13v3", "M9 19h6"],
    "chimney": ["M9 2h6v7H9z", "M9 9 3 14v3h18v-3l-6-5", "M7 17v1", "M17 17v1", "M8 21c1-1 2-1 3 0s2 1 3 0 2-1 2.500-.5"],
    "air_fryer": ["M7 2h10a3 3 0 0 1 3 3v13a4 4 0 0 1-4 4H8a4 4 0 0 1-4-4V5a3 3 0 0 1 3-3z", "M4 10h16", "M9 6h6", "M10 10v5h4v-5"],
    "rice_cooker": ["M4 10h16v6a4 4 0 0 1-4 4H8a4 4 0 0 1-4-4z", "M5 10a7 5 0 0 1 14 0", "M12 5V3", "M2 12.500h2", "M20 12.500h2", "M10 15h4"],
    "dryer": ["M5 2h14a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z", "M6 5h3", "M18 13a6 6 0 1 1-12 0 6 6 0 0 1 12 0z", "M10 15.500c-1.200-1.500 1.200-2.500 0-4.500", "M14 15.500c-1.200-1.500 1.200-2.500 0-4.500", "M17 5h.01"],
    "vacuum": ["M4 3h3a3 3 0 0 1 3 2.500L12 17", "M12 11a5 5 0 0 1 9 3v3h-9.300", "M20 19.500a2 2 0 1 1-4 0 2 2 0 0 1 4 0z", "M5 21v-2a2 2 0 0 1 2-2h5v4z", "M17 13.500h.01"],
    "iron": ["M2 18a9 9 0 0 1 9-9h8l2 9z", "M8 9V7a2 2 0 0 1 2-2h7a2 2 0 0 1 2 2v2", "M9 14h.01", "M13 14h.01", "M17 14h.01"],
    "water_pump": ["M17 13a5 5 0 1 1-10 0 5 5 0 0 1 10 0z", "M12 8V3h6", "M18 1.500v3", "M7 13H2", "M2 11v4", "M12 13h.01", "M7 21h10", "M9 17.500 8 21", "M15 17.500l1 3.500", "M17 13h5"],
    "electric_blanket": ["M4 4h16v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z", "M4 8h16", "M13 10.500 10 14h4l-3 3.500"],
    "hair_dryer": ["M9 3h5a6 6 0 0 1 0 12H9a6 6 0 0 1 0-12z", "M3.300 7H2v4h1.300", "M12 15l1 6h4l-1.500-6.500", "M11 9h.01", "M15 9h.01"],
    "mosquito_vaporiser": ["M8 11h8v7a4 4 0 0 1-8 0z", "M10 11V8h4v3", "M8 15h8", "M10 5.500c-1.200-1.200 1.200-2 0-3.500", "M14 5.500c-1.200-1.200 1.200-2 0-3.500"],
    "soundbar": ["M3 9h18a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1v-4a1 1 0 0 1 1-1z", "M6 12h.01", "M9 12h6", "M18 12h.01", "M8 5.500a8 8 0 0 1 8 0", "M8 18.500a8 8 0 0 0 8 0"],
    "ups": ["M6 2h12a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z", "M8 6h8", "M13 9.500 10 13.500h4L11 17.500", "M8 19.500h.01"],
    "set_top_box": ["M4 13h16a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2z", "M6 16.500h.01", "M10 16.500h8", "M8 13 5 5", "M16 13l3-8"],
    "dining": ["M3 10h18", "M6 10v11", "M18 10v11", "M12 10V7", "M9 7h6", "M10 4h4", "M12 4v3"],
    "balcony": ["M6 13V4a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v9", "M12 2v11", "M2 13h20", "M4 13v8", "M8 13v8", "M12 13v8", "M16 13v8", "M20 13v8", "M2 21h20"],
    "terrace": ["M12 2v19", "M3 10a9 8 0 0 1 18 0z", "M5 21h14", "M16 21v-5h4v5", "M4 16h4"],
    "staircase": ["M2 21h5v-4.500h4.500V12H16V7.500h4.500V3H22"],
    "wardrobe": ["M5 2h14a1 1 0 0 1 1 1v16H4V3a1 1 0 0 1 1-1z", "M12 2v17", "M9.500 9.500v3", "M14.500 9.500v3", "M6 19v3", "M18 19v3"],
    "socket": ["M5 2h14a3 3 0 0 1 3 3v14a3 3 0 0 1-3 3H5a3 3 0 0 1-3-3V5a3 3 0 0 1 3-3z", "M12 7v2", "M8.500 14v2", "M15.500 14v2"],
    "extension_board": ["M4 8h14a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2z", "M6 11v2", "M8.500 11v2", "M12.500 11v2", "M15 11v2", "M20 12a2 2 0 0 0 2-2V4"],
    "wall_switch": ["M6 2h12a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z", "M9 6h6v12H9z", "M9 12h6", "M12 8.500v1"],
    "switchboard": ["M4 3h16a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M6 7h2.500v10H6z", "M10.750 7h2.500v10h-2.500z", "M15.500 7H18v10h-2.500z"],
    "power_supply": ["M4 6h16a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z", "M13 8.500 10.500 12h3L11 15.500", "M6 18v3", "M18 18v3", "M12 6V3"],
    "inverter": ["M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M6 12c1.500-4 4.500-4 6 0s4.500 4 6 0", "M6 7h2", "M16 17h2"],
    "aquarium": ["M3 5h18v13a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M3 9c1.500-1 3-1 4.500 0s3 1 4.500 0 3-1 4.500 0 3 1 4.500 0", "@fish .5 6 9"],
    "generic": ["M7 3h10a4 4 0 0 1 4 4v10a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4V7a4 4 0 0 1 4-4z", "M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0z", "M17 6.500h.01"],
}

# id | label | colour tone | source | search aliases
LIBRARY = {
    "Lighting": """
bulb|Bulb|LIGHT|lightbulb|light lamp led smart bulb
ceiling-light|Ceiling light|LIGHT|lamp-ceiling|light lamp panel
downlight|Downlight|LIGHT|!downlight|light recessed spot cob ceiling
cove-light|Cove lighting|LIGHT|!cove|light false ceiling subtle ambient indirect
led-strip|LED strip|LIGHT|!led_strip|light tape rope profile
tube-light|Tube light|LIGHT|!tube_light|light batten fluorescent
floor-lamp|Floor lamp|LIGHT|lamp-floor|light standing
table-lamp|Table lamp|LIGHT|lamp|light
desk-lamp|Desk lamp|LIGHT|lamp-desk|light study reading
bedside-lamp|Bedside lamp|LIGHT|!bedside|light night nightstand
chandelier|Chandelier|LIGHT|!chandelier|light jhoomar crystal
pendant-light|Pendant light|LIGHT|!pendant|light hanging
outdoor-light|Outdoor light|LIGHT|!lantern|light lantern gate garden porch balcony
wall-light|Wall light|LIGHT|lamp-wall-down|light sconce
uplighter|Wall uplighter|LIGHT|lamp-wall-up|light sconce
spotlight|Spotlight|LIGHT|spotlight|light track focus
decorative-lights|Decorative lights|LIGHT|sparkles|light diwali christmas festival party
fairy-lights|Fairy lights|LIGHT|!fairy_lights|light string diwali christmas festival decorative
night-light|Night light|LIGHT|moon-star|light sleep
""",
    "Heating & cooling": """
geyser|Geyser|WATER|!geyser|water heater boiler hot water bathroom
water-heater|Water heater|WATER|!water_heater|geyser boiler hot water bathroom
shower|Shower|WATER|shower-head|geyser water heater hot water bathroom
hot-water|Hot water|WATER|droplets|geyser water heater boiler
room-heater|Room heater|HEAT|heater|warm blower convector
radiator|Radiator|HEAT|!radiator|room heater warm oil filled
air-conditioner|Air conditioner|WATER|air-vent|ac a/c aircon split cooling
fan|Fan|WATER|fan|air cooling
ceiling-fan|Ceiling fan|WATER|!ceiling_fan|air cooling
table-fan|Table fan|WATER|!table_fan|air cooling pedestal
exhaust-fan|Exhaust fan|WATER|!exhaust_fan|air ventilation bathroom kitchen
air-purifier|Air purifier|PLUG|!air_purifier|clean filter hepa
air-cooler|Air cooler|WATER|!air_cooler|desert cooling
humidifier|Humidifier|WATER|!humidifier|mist vapour diffuser
dehumidifier|Dehumidifier|WATER|!dehumidifier|dry moisture
thermostat|Thermostat|HEAT|thermometer|temperature
cooling|Cooling|WATER|snowflake|ac cold freezer
""",
    "Kitchen": """
refrigerator|Refrigerator|KITCHEN|refrigerator|fridge freezer
microwave|Microwave|KITCHEN|microwave|oven
oven|Oven|KITCHEN|!oven|otg baking
induction|Induction cooktop|KITCHEN|!induction|stove hob cooker
kettle|Electric kettle|KITCHEN|!kettle|tea boil water
coffee-machine|Coffee machine|KITCHEN|coffee|espresso tea
toaster|Toaster|KITCHEN|!toaster|bread sandwich
mixer-grinder|Mixer grinder|KITCHEN|blender|juicer blender mixie
dishwasher|Dishwasher|KITCHEN|!dishwasher|dishes
water-purifier|Water purifier|WATER|!water_purifier|ro filter aquaguard kent
chimney|Chimney|KITCHEN|!chimney|hood exhaust
air-fryer|Air fryer|KITCHEN|!air_fryer|fry
rice-cooker|Rice cooker|KITCHEN|!rice_cooker|instant pot
cooking-pot|Cooking pot|KITCHEN|cooking-pot|kitchen cooker
stove|Stove|KITCHEN|flame|gas fire hob
""",
    "Home appliances": """
washing-machine|Washing machine|WATER|washing-machine|laundry washer
dryer|Dryer|HEAT|!dryer|laundry clothes tumble
vacuum-cleaner|Vacuum cleaner|PLUG|!vacuum|hoover cleaning
robot-vacuum|Robot vacuum|PLUG|robot-vacuum|cleaning roomba
iron|Iron|HEAT|!iron|press clothes
mosquito-repellent|Mosquito repellent|PLUG|bug-off|all out good knight goodknight insect
mosquito-vaporiser|Mosquito vaporiser|PLUG|!mosquito_vaporiser|all out good knight goodknight repellent liquid
water-pump|Water pump|WATER|!water_pump|motor tank
electric-blanket|Electric blanket|HEAT|!electric_blanket|bed warm
hair-dryer|Hair dryer|HEAT|!hair_dryer|blow
aquarium|Aquarium|WATER|!aquarium|fish tank
treadmill|Gym equipment|PLUG|dumbbell|treadmill exercise
sprinkler|Sprinkler|WATER|droplet|irrigation garden water
""",
    "Entertainment & electronics": """
television|Television|PLUG|tv|tv screen
speaker|Speaker|PLUG|speaker|audio music
soundbar|Soundbar|PLUG|!soundbar|audio speaker music
gaming-console|Gaming console|PLUG|gamepad-2|playstation ps5 xbox nintendo
projector|Projector|PLUG|projector|cinema
set-top-box|Set-top box|PLUG|!set_top_box|tv dish cable streaming
computer|Computer|PLUG|pc-case|pc desktop cpu
monitor|Monitor|PLUG|monitor|screen display desktop
laptop|Laptop|PLUG|laptop|computer notebook
router|Router|PLUG|router|wifi internet modem
charger|Charger|ENERGY|smartphone-charging|phone mobile
tablet|Tablet|PLUG|tablet|ipad
ups|UPS|ENERGY|!ups|battery backup
cctv|CCTV camera|PLUG|cctv|security
camera|Camera|PLUG|camera|photo
printer|Printer|PLUG|printer|scanner
server|Server|PLUG|server|nas storage
radio|Radio|PLUG|radio|music audio
music|Music system|PLUG|music|audio hi-fi amplifier
headphones|Headphones|PLUG|headphones|audio
doorbell|Doorbell|PLUG|bell|bell chime
""",
    "Rooms & locations": """
bedroom|Bedroom|BEDROOM|bed-double|room bed
guest-room|Single bed|BEDROOM|bed-single|room guest bedroom
living-room|Living room|BEDROOM|sofa|room lounge hall drawing
kitchen|Kitchen|KITCHEN|utensils|room cooking
bathroom|Bathroom|WATER|bath|room washroom toilet
dining-room|Dining room|KITCHEN|!dining|room table
study|Study|SCENE|book-open|room reading library
balcony|Balcony|LIGHT|!balcony|outdoor
garden|Garden|ENERGY|trees|outdoor lawn
terrace|Terrace|LIGHT|!terrace|outdoor roof patio
garage|Garage|OFFLINE|warehouse|parking
parking|Car|OFFLINE|car|garage parking porch
entrance|Entrance|LIGHT|door-open|door foyer main gate
staircase|Staircase|LIGHT|!staircase|stairs steps
office|Office|SCENE|briefcase|room work
wardrobe|Wardrobe|BEDROOM|!wardrobe|closet cupboard almirah
kids-room|Kids room|BEDROOM|baby|room children nursery
reading-chair|Armchair|BEDROOM|armchair|room chair
store-room|Store room|OFFLINE|package|room storage box
laundry|Laundry|WATER|shirt|room clothes utility
""",
    "Electrical": """
smart-plug|Smart plug|PLUG|plug|outlet
power-socket|Power socket|PLUG|!socket|outlet wall point
extension-board|Extension board|PLUG|!extension_board|spike guard power strip
switch|Switch|PLUG|toggle-right|toggle
wall-switch|Wall switch|PLUG|!wall_switch|switch rocker
switchboard|Switchboard|PLUG|!switchboard|switch board panel gang
power-supply|Power supply|ENERGY|!power_supply|adapter transformer smps
battery|Battery|ENERGY|battery-charging|backup
inverter|Inverter|ENERGY|!inverter|backup
solar-panel|Solar panel|ENERGY|solar-panel|sun
electricity-meter|Electricity meter|ENERGY|gauge|energy meter
ev-charger|EV charger|ENERGY|ev-charger|car electric vehicle
power|Power|PLUG|power|on off
cable|Cable|PLUG|cable|wire
""",
    "Miscellaneous": """
house|House|PLUG|house|home
star|Star|LIGHT|star|favourite
heart|Heart|ERROR|heart|favourite love
flower|Flower|SCENE|flower-2|garden
plant|Plant|ENERGY|sprout|garden pot grow
leaf|Leaf|ENERGY|leaf|eco nature
moon|Moon|SCENE|moon|night sleep
sun|Sun|LIGHT|sun|day
sunrise|Sunrise|LIGHT|sunrise|morning dawn
sunset|Sunset|LIGHT|sunset|evening dusk balcony
lightning|Lightning|ENERGY|zap|electric energy power
festive-lights|Festive lights|LIGHT|!festive_lights|light diwali christmas festival party
diya|Diya|LIGHT|!diya|light diwali pooja puja temple lamp festival
gift|Gift|SCENE|gift|festival birthday
pet|Pet|TIMER|paw-print|dog cat feeder
lock|Lock|OFFLINE|lock|security door
umbrella|Umbrella|WATER|umbrella|rain
pool|Pool|WATER|waves|water swimming
layers|Group|SCENE|layers|several devices stack
generic|Generic device|PLUG|!generic|custom other appliance
""",
}


def outlines(svg: Path) -> list[str]:
    """Flattens every Lucide shape into path data."""
    paths = []
    for node in ET.parse(svg).getroot():
        tag = node.tag.split("}")[-1]
        a = node.attrib
        n = {k: float(v) for k, v in a.items() if re.fullmatch(r"-?[\d.]+", v)}
        if tag == "path":
            paths.append(a["d"])
        elif tag in ("circle", "ellipse"):
            rx, ry = n.get("r", n.get("rx")), n.get("r", n.get("ry"))
            paths.append(
                f"M{n['cx'] - rx:g} {n['cy']:g}a{rx:g} {ry:g} 0 1 0 {2 * rx:g} 0"
                f"a{rx:g} {ry:g} 0 1 0 {-2 * rx:g} 0z"
            )
        elif tag == "line":
            paths.append(f"M{n['x1']:g} {n['y1']:g}L{n['x2']:g} {n['y2']:g}")
        elif tag in ("polyline", "polygon"):
            p = re.findall(r"-?[\d.]+", a["points"])
            pairs = [f"{x} {y}" for x, y in zip(p[::2], p[1::2])]
            paths.append("M" + "L".join(pairs) + ("z" if tag == "polygon" else ""))
        elif tag == "rect":
            x, y, w, h = n.get("x", 0), n.get("y", 0), n["width"], n["height"]
            r = n.get("rx", n.get("ry", 0))
            arc = f"a{r:g} {r:g} 0 0 1"
            paths.append(
                f"M{x + r:g} {y:g}h{w - 2 * r:g}{arc} {r:g} {r:g}v{h - 2 * r:g}"
                f"{arc} {-r:g} {r:g}h{2 * r - w:g}{arc} {-r:g} {-r:g}"
                f"v{2 * r - h:g}{arc} {r:g} {-r:g}z"
                if r
                else f"M{x:g} {y:g}h{w:g}v{h:g}h{-w:g}z"
            )
        else:
            raise ValueError(f"{svg.name}: unsupported <{tag}>")
    return paths


def shape(data: str, stroke: float, pad: str = "    ") -> str:
    return (
        f'{pad}<path android:fillColor="#00000000" android:strokeColor="#FF000000" '
        f'android:strokeWidth="{stroke:g}" android:strokeLineCap="round" '
        f'android:strokeLineJoin="round" android:pathData="{data}"/>'
    )


def drawable(parts: list[str], source: Path) -> str:
    lines = [
        '<vector xmlns:android="http://schemas.android.com/apk/res/android" '
        'android:width="24dp" android:height="24dp" '
        'android:viewportWidth="24" android:viewportHeight="24">'
    ]
    for part in parts:
        if not part.startswith("@"):
            lines.append(shape(part, STROKE))
            continue
        name, *numbers = part[1:].split()
        scale, x, y = map(float, numbers)
        lines.append(
            f'    <group android:scaleX="{scale:g}" android:scaleY="{scale:g}" '
            f'android:translateX="{x:g}" android:translateY="{y:g}">'
        )
        # Keep the visible line close to the outer weight.
        inner = outlines(source / f"{name}.svg")
        lines += [shape(d, 1.5 / scale, "        ") for d in inner]
        lines.append("    </group>")
    return "\n".join([*lines, "</vector>", ""])


def main(source: Path) -> None:
    rows, seen, used = [], set(), set()
    for category, block in LIBRARY.items():
        for line in block.strip().splitlines():
            key, label, tone, art, aliases = line.split("|")
            if key in seen or art in used:
                raise ValueError(f"Duplicate icon or outline: {key} {art}")
            seen.add(key)
            used.add(art)
            name = art.lstrip("!").replace("-", "_")
            res = f"abode_ui_{name}"
            existing = {"gamepad_2": "", "flower_2": ""}
            if art.startswith("!") or name in existing or not (DRAWABLES / f"{res}.xml").exists():
                res = f"abode_icon_{name}"
                parts = OWN[name] if art.startswith("!") else outlines(source / f"{art}.svg")
                (DRAWABLES / f"{res}.xml").write_text(drawable(parts, source))
            rows.append(
                f'        DeviceIcon("{key}", "{label}", "{category}", Tone.{tone}, '
                f'R.drawable.{res}, "{aliases}"),'
            )
    unused = set(OWN) - {a[1:] for a in used if a.startswith("!")}
    if unused:
        raise ValueError(f"Unused drawings: {sorted(unused)}")
    head = TABLE.read_text().split("// Generated table")[0]
    TABLE.write_text(
        head
        + "// Generated table. Edit and run tools/icons.py instead of changing it here.\n"
        + "private fun deviceIcons() =\n    listOf(\n"
        + "\n".join(rows)
        + "\n    )\n"
    )
    log.info("Wrote %d icons in %d categories", len(rows), len(LIBRARY))


if __name__ == "__main__":
    t0 = time.monotonic()
    log.info("Starting")
    try:
        main(Path(sys.argv[1]))
    except Exception:
        log.exception("Fatal error")
        sys.exit(1)
    log.info("Finished in %.3fs", time.monotonic() - t0)
