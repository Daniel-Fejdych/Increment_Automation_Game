#!/usr/bin/env python3
"""Generates the bundled 'Orbit and Beyond' progression pack.

Run from the project root:  python3 docs/generate-orbit-and-beyond.py
then validate:              ./build.sh check-campaign orbit-and-beyond -v

All numbers (costs, requirements, craft times, land) live here so the whole
campaign can be rebalanced in one place. The game never runs this script; it
only reads the JSON it writes to src/main/resources/automationGame/progressions/orbit-and-beyond/.
"""
import json, os
R='src/main/resources/automationGame/progressions/orbit-and-beyond'
os.makedirs(R, exist_ok=True)

def item(id, name, states, tags=(), maxStack=100):
    return {"id": id, "name": name, "maxStack": maxStack, "tags": list(tags), "states": states}

items = [
 item("iron", "Iron", ["ORE","INGOT","PLATE"], ["Smeltable","Can be made into plates"]),
 item("copper", "Copper", ["ORE","INGOT","WIRE"], ["Smeltable"]),
 item("coal", "Coal", ["ORE","DUST","CHUNK"], ["Fuel","Can be crushed"]),
 item("stone", "Stone", ["ORE","DUST"], ["Can be crushed"], 200),
 item("sand", "Sand", ["ORE"], [], 200),
 item("gold", "Gold", ["ORE","INGOT","WIRE"], ["Smeltable"]),
 item("silver", "Silver", ["ORE","INGOT","WIRE"], ["Smeltable"]),
 item("titanium", "Titanium", ["ORE","INGOT","PLATE"], ["Can be made into plates"]),
 item("diamond", "Diamond", ["ORE","GEM"], ["Can be cut"]),
 item("ruby", "Ruby", ["ORE","GEM","DUST"], ["Can be cut","Can be crushed"]),
 item("glass", "Glass", ["MOLTEN","PANE","ROD"], []),
 item("steel", "Steel", ["INGOT","PLATE"], ["Can be made into plates"]),
 item("gear", "Gear", ["RAW"], ["Machine part"]),
 item("circuit", "Circuit", ["RAW"], ["Machine part"]),
 item("advanced_circuit", "Advanced circuit", ["RAW"], ["Machine part"]),
 item("processor", "Processor", ["RAW"], ["Machine part"]),
 item("concrete", "Concrete", ["RAW"], ["Building material"], 200),
 item("motor", "Motor", ["RAW"], ["Machine part"]),
 item("frame", "Frame", ["RAW"], ["Machine part"]),
 item("drill_head", "Drill head", ["RAW"], ["Machine part"]),
 item("laser", "Laser", ["RAW"], ["Machine part"]),
 item("fuel", "Fuel", ["RAW"], ["Fuel"]),
 item("solar_panel", "Solar panel", ["RAW"], ["Machine part"]),
 item("battery", "Battery", ["RAW"], ["Machine part"]),
 item("rocket_part", "Rocket part", ["RAW"], ["Spacecraft part"]),
 item("guidance", "Guidance unit", ["RAW"], ["Spacecraft part"]),
 item("satellite", "Satellite", ["RAW"], ["Spacecraft"], 20),
 item("station_module", "Station module", ["RAW"], ["Spacecraft"], 20),
]

def inp(item=None, tag=None, state="RAW", amount=1):
    d = {"state": state, "amount": amount}
    if item: d["item"] = item
    else: d["tag"] = tag
    return d
def out(item, state="RAW", amount=1): return {item: {"state": state, "amount": amount}}
def recipe(id, inputs, time, outputs=None, transform=None):
    r = {"id": id, "inputs": inputs, "craftTime": time}
    if outputs: r["outputs"] = outputs
    if transform: r["stateTransform"] = {"from": transform[0], "to": transform[1]}
    return r

recipes = [
 recipe("universal_smelting", [inp(tag="Smeltable", state="ORE")], 40, transform=("ORE","INGOT")),
 recipe("ingot_to_plate", [inp(tag="Can be made into plates", state="INGOT", amount=2)], 30, transform=("INGOT","PLATE")),
 recipe("iron_gear", [inp("iron", state="PLATE", amount=2)], 30, out("gear")),
 recipe("copper_wire", [inp("copper", state="INGOT")], 20, out("copper","WIRE",2)),
 recipe("circuit", [inp("iron", state="PLATE"), inp("copper", state="WIRE", amount=3)], 40, out("circuit")),
 recipe("crushing", [inp(tag="Can be crushed", state="ORE")], 20, transform=("ORE","DUST")),
 recipe("coke", [inp("coal", state="DUST", amount=2)], 30, out("coal","CHUNK")),
 recipe("steel", [inp("iron", state="INGOT", amount=2), inp("coal", state="CHUNK")], 60, out("steel","INGOT")),
 recipe("ore_to_plate", [inp(tag="Can be made into plates", state="ORE", amount=2)], 50, transform=("ORE","PLATE")),
 recipe("glass_melting", [inp("sand", state="ORE", amount=2)], 40, out("glass","MOLTEN")),
 recipe("glass_pane", [inp("glass", state="MOLTEN")], 30, transform=("MOLTEN","PANE")),
 recipe("glass_rod", [inp("glass", state="MOLTEN")], 30, out("glass","ROD",2)),
 recipe("concrete", [inp("stone", state="DUST", amount=2), inp("sand", state="ORE")], 40, out("concrete", amount=2)),
 recipe("gold_wire", [inp("gold", state="INGOT")], 30, out("gold","WIRE",3)),
 recipe("silver_wire", [inp("silver", state="INGOT")], 30, out("silver","WIRE",3)),
 recipe("processor", [inp("circuit"), inp("gold", state="WIRE", amount=2), inp("glass", state="PANE")], 60, out("processor")),
 recipe("advanced_circuit", [inp("circuit", amount=2), inp("silver", state="WIRE")], 50, out("advanced_circuit")),
 recipe("motor", [inp("gear", amount=2), inp("copper", state="WIRE", amount=3), inp("steel", state="PLATE")], 60, out("motor")),
 recipe("frame", [inp("steel", state="PLATE", amount=4), inp("gear", amount=2)], 60, out("frame")),
 recipe("titanium_smelting", [inp("titanium", state="ORE"), inp("coal", state="CHUNK")], 80, out("titanium","INGOT")),
 recipe("gem_cutting", [inp(tag="Can be cut", state="ORE")], 60, transform=("ORE","GEM")),
 recipe("laser", [inp("ruby", state="GEM"), inp("processor", amount=2), inp("glass", state="ROD")], 80, out("laser")),
 recipe("drill_head", [inp("diamond", state="GEM"), inp("steel", state="PLATE", amount=2)], 60, out("drill_head")),
 recipe("refining", [inp("coal", state="DUST", amount=3)], 60, out("fuel", amount=2)),
 recipe("solar_panel", [inp("glass", state="PANE", amount=2), inp("silver", state="WIRE", amount=2), inp("circuit")], 80, out("solar_panel")),
 recipe("battery", [inp("iron", state="PLATE", amount=2), inp("silver", state="WIRE", amount=2), inp("ruby", state="DUST")], 60, out("battery")),
 recipe("rocket_part", [inp("frame", amount=2), inp("motor"), inp("titanium", state="PLATE", amount=4)], 120, out("rocket_part")),
 recipe("guidance", [inp("processor", amount=2), inp("advanced_circuit"), inp("laser")], 100, out("guidance")),
 recipe("satellite", [inp("rocket_part"), inp("guidance"), inp("solar_panel", amount=4), inp("battery", amount=2)], 200, out("satellite")),
 recipe("station_module", [inp("rocket_part", amount=4), inp("frame", amount=4), inp("solar_panel", amount=2), inp("processor")], 300, out("station_module")),
]

def machine(id, recipes=(), cost=None, desc="", kind=None, inputSize=8, outputSize=8, baseTime=None):
    m = {"id": id, "inputSize": inputSize, "outputSize": outputSize, "recipes": list(recipes), "cost": cost or {}, "description": desc}
    if kind: m["kind"] = kind
    if baseTime: m["baseTime"] = baseTime
    return m

machines = [
 machine("miner", cost={"iron:INGOT": 5}, desc="Mines one ore of the chosen item every 10 ticks.", kind="producer", inputSize=0, baseTime=10),
 machine("furnace", ["universal_smelting"], {"iron:INGOT": 6}, "Smelts smeltable ore into ingots."),
 machine("press", ["ingot_to_plate","copper_wire","iron_gear","gold_wire","silver_wire","glass_pane"], {"iron:INGOT": 10}, "Presses ingots into plates, wire and gears; moulds glass panes."),
 machine("assembler", ["circuit"], {"iron:PLATE": 10, "gear:RAW": 4}, "Assembles circuits."),
 machine("crusher", ["crushing"], {"iron:PLATE": 8, "gear:RAW": 2}, "Crushes coal, stone and ruby ore into dust."),
 machine("kiln", ["coke","glass_melting","glass_rod","concrete"], {"iron:PLATE": 12}, "Bakes coke, melts sand into glass, casts rods and concrete."),
 machine("blast_furnace", ["steel","titanium_smelting"], {"iron:PLATE": 20, "gear:RAW": 10}, "Alloys steel from ingots and coke; smelts titanium."),
 machine("rolling_mill", ["ore_to_plate"], {"steel:PLATE": 6, "gear:RAW": 10}, "Rolls plate-able ore straight into plates."),
 machine("electronics_plant", ["processor","advanced_circuit","laser","solar_panel","guidance"], {"circuit:RAW": 10, "gear:RAW": 10, "glass:PANE": 5}, "Builds processors, advanced circuits, lasers, solar panels and guidance units."),
 machine("fabricator", ["motor","frame","gem_cutting","drill_head","battery"], {"steel:PLATE": 10, "gear:RAW": 10, "circuit:RAW": 5}, "Fabricates motors, frames, batteries, cut gems and drill heads."),
 machine("refinery", ["refining"], {"steel:PLATE": 10, "concrete:RAW": 5}, "Refines coal dust into fuel."),
 machine("launch_assembly", ["rocket_part","satellite","station_module"], {"steel:PLATE": 20, "motor:RAW": 10, "frame:RAW": 10, "processor:RAW": 5}, "Assembles rocket parts, satellites and station modules."),
 machine("chest", cost={"iron:INGOT": 2}, desc="Stores items. Nothing in a chest counts for anything.", kind="chest", inputSize=0, outputSize=0),
 machine("belt", cost={"iron:INGOT": 1}, desc="Moves one item at a time between neighbours.", kind="belt", inputSize=0, outputSize=0, baseTime=5),
 machine("depot", cost={"iron:INGOT": 4}, desc="Ships everything delivered to it: counts for milestones and contracts, fills the Stockpile.", kind="depot", outputSize=0),
 machine("lab", cost={"iron:INGOT": 8}, desc="Consumes only the items the selected research needs and turns them into research progress.", kind="lab", outputSize=0),
]

# ---- milestones: land grows outwards in rings; second floor at stage 6, basement at stage 10 ----
def plots(*ps): return [list(p) for p in ps]
ring1 = plots((0,-1,-1),(0,0,-1),(0,-1,0),(0,0,0))
milestones = [
 ("first_ingots", "First ingots", "Ship iron ingots through a depot.", {"iron:INGOT": 20},
  {"plots": plots((0,1,-1),(0,1,0)), "stockpile": {"iron:INGOT": 30}, "message": "Land to the east. Build a lab and research basic_metallurgy."}),
 ("pressing_on", "Pressing on", "Research basic metallurgy and ship plates.", {"iron:PLATE": 40},
  {"items": ["copper"], "plots": plots((0,-2,-1),(0,-2,0)), "stockpile": {"iron:PLATE": 20}, "message": "Copper ore found to the west."}),
 ("copper_age", "Copper age", "Smelt copper and draw wire.", {"copper:WIRE": 60, "iron:PLATE": 80},
  {"plots": plots((0,-1,1),(0,0,1),(0,1,1)), "stockpile": {"iron:INGOT": 40}, "message": "More land to the north."}),
 ("electronics", "Electronics", "Assemble circuits.", {"circuit:RAW": 40, "gear:RAW": 60},
  {"items": ["coal"], "plots": plots((0,2,-1),(0,2,0),(0,2,1)), "stockpile": {"iron:PLATE": 40, "gear:RAW": 10}, "message": "Coal seams to the east."}),
 ("coking", "Coking", "Crush coal and bake coke.", {"coal:CHUNK": 60, "circuit:RAW": 80},
  {"items": ["stone", "sand"], "plots": plots((0,-2,1),(0,-1,2),(0,0,2),(0,1,2)), "message": "Stone and sand deposits uncovered."}),
 ("steel_age", "Steel age", "Alloy steel in a blast furnace.", {"steel:PLATE": 80, "gear:RAW": 120},
  {"plots": plots((1,-1,-1),(1,0,-1),(1,-1,0),(1,0,0)), "stockpile": {"steel:PLATE": 20}, "message": "A second floor (y=1) opens above the starting plots."}),
 ("glassworks", "Glassworks", "Melt sand into glass and cast concrete.", {"glass:PANE": 60, "concrete:RAW": 80, "steel:PLATE": 120},
  {"items": ["gold"], "plots": plots((0,-3,-1),(0,-3,0),(0,-3,1),(1,1,-1),(1,1,0)), "message": "Gold veins to the west."}),
 ("precious_metals", "Precious metals", "Draw gold wire.", {"gold:WIRE": 90, "glass:PANE": 120},
  {"items": ["silver"], "plots": plots((0,-1,-2),(0,0,-2),(0,1,-2),(0,2,-2)), "stockpile": {"circuit:RAW": 20}, "message": "Silver veins to the south."}),
 ("microelectronics", "Microelectronics", "Build processors and advanced circuits.", {"processor:RAW": 60, "advanced_circuit:RAW": 60},
  {"plots": plots((0,3,-1),(0,3,0),(0,3,1),(0,3,2),(1,-1,1),(1,0,1),(1,1,1)), "stockpile": {"processor:RAW": 10}}),
 ("mechanics", "Mechanics", "Fabricate motors and frames.", {"motor:RAW": 60, "frame:RAW": 60, "concrete:RAW": 200},
  {"items": ["titanium"], "plots": plots((-1,-1,-1),(-1,0,-1),(-1,-1,0),(-1,0,0)), "message": "Titanium ore in a basement level (y=-1) below the start."}),
 ("titanium", "Titanium", "Smelt titanium in the blast furnace.", {"titanium:PLATE": 120, "motor:RAW": 120},
  {"items": ["diamond", "ruby"], "plots": plots((-1,1,-1),(-1,1,0),(-1,-2,-1),(-1,-2,0)), "stockpile": {"titanium:PLATE": 20}, "message": "Diamond and ruby deposits in the basement."}),
 ("gems", "Gems", "Cut gems into drill heads and lasers.", {"drill_head:RAW": 30, "laser:RAW": 30},
  {"plots": plots((0,-2,2),(0,2,2),(0,3,-2),(0,-3,-2),(0,-3,2)), "stockpile": {"steel:PLATE": 100}}),
 ("mass_production", "Mass production", "Prove the basic lines scale.", {"iron:PLATE": 600, "copper:WIRE": 600, "gear:RAW": 400, "circuit:RAW": 300},
  {"plots": plots((1,-2,-1),(1,-2,0),(1,-2,1),(1,2,-1),(1,2,0),(1,2,1)), "stockpile": {"gear:RAW": 100, "circuit:RAW": 100}}),
 ("energy", "Energy", "Refine fuel, build solar panels and batteries.", {"fuel:RAW": 200, "solar_panel:RAW": 60, "battery:RAW": 60},
  {"plots": plots((-1,-1,1),(-1,0,1),(-1,1,1),(-1,-2,1),(0,-1,3),(0,0,3),(0,1,3))}),
 ("first_rocket", "First rocket", "Assemble rocket parts and guidance units.", {"rocket_part:RAW": 40, "guidance:RAW": 20, "fuel:RAW": 400},
  {"plots": plots((1,-1,2),(1,0,2),(1,1,2),(1,-1,-2),(1,0,-2),(1,1,-2)), "stockpile": {"rocket_part:RAW": 10}}),
 ("satellites", "Satellites", "Launch satellites.", {"satellite:RAW": 10, "rocket_part:RAW": 100},
  {"plots": plots((0,4,-1),(0,4,0),(0,4,1),(0,-4,-1),(0,-4,0),(0,-4,1)), "message": "The first satellites are in orbit."}),
 ("station", "Space station", "Assemble station modules.", {"station_module:RAW": 8, "satellite:RAW": 20, "solar_panel:RAW": 200},
  {"plots": plots((-1,-1,-2),(-1,0,-2),(-1,1,-2),(-1,2,-1),(-1,2,0),(-1,2,1)), "stockpile": {"station_module:RAW": 2}}),
 ("orbit_and_beyond", "Orbit and beyond", "Complete the orbital shipyard.",
  {"station_module:RAW": 30, "satellite:RAW": 50, "rocket_part:RAW": 300, "fuel:RAW": 1500, "processor:RAW": 400},
  {"plots": plots((1,-3,-1),(1,-3,0),(1,-3,1),(1,3,-1),(1,3,0),(1,3,1)), "message": "The shipyard is complete. Contracts will test every product line."}),
]
ms = {"start": {"machines": ["miner","furnace","chest","belt","depot","lab"], "recipes": ["universal_smelting"], "items": ["iron"],
                "plots": ring1, "stockpile": {"iron:INGOT": 40},
                "message": "Orbit and Beyond: a long campaign. 40 iron ingots and a 16x16 plot. Mine, smelt, ship - and research everything."},
      "milestones": [{"id": i, "name": n, "text": t, "requires": req, "rewards": rew} for (i,n,t,req,rew) in milestones]}

def research(id, name, text, cost, rewards, requires=()):
    return {"id": id, "name": name, "text": text, "cost": cost, "requires": list(requires), "rewards": rewards}
research_nodes = [
 research("basic_metallurgy", "Basic metallurgy", "Presses turn ingots into plates; hotter furnaces.", {"iron:INGOT": 15},
          {"machines": ["press"], "recipes": ["ingot_to_plate"], "maxTier": {"furnace": 2}}),
 research("wire_drawing", "Wire drawing", "The press draws copper ingots into wire.", {"iron:PLATE": 15},
          {"recipes": ["copper_wire"], "maxTier": {"press": 2}}, ["basic_metallurgy"]),
 research("gears", "Gears", "The press cuts plates into gears.", {"iron:PLATE": 15},
          {"recipes": ["iron_gear"]}, ["basic_metallurgy"]),
 research("electronics", "Electronics", "The assembler makes circuits from plates and wire.", {"copper:WIRE": 30, "gear:RAW": 10},
          {"machines": ["assembler"], "recipes": ["circuit"]}, ["wire_drawing", "gears"]),
 research("fast_belts", "Fast belts", "Tier 2 belts.", {"gear:RAW": 15},
          {"beltTier": 2}, ["gears"]),
 research("logistics", "Logistics", "Bigger chests, tier 2 miners.", {"gear:RAW": 15, "iron:PLATE": 15},
          {"chestSlots": 16, "maxTier": {"miner": 2}}, ["gears"]),
 research("crushing", "Crushing", "The crusher turns coal, stone and ruby ore into dust.", {"gear:RAW": 20, "iron:PLATE": 20},
          {"machines": ["crusher"], "recipes": ["crushing"]}, ["gears"]),
 research("coking", "Coking", "The kiln bakes coal dust into coke.", {"coal:DUST": 30, "circuit:RAW": 10},
          {"machines": ["kiln"], "recipes": ["coke"]}, ["crushing", "electronics"]),
 research("blast_furnace", "Blast furnace", "Steel from iron ingots and coke.", {"coal:CHUNK": 30, "gear:RAW": 30},
          {"machines": ["blast_furnace"], "recipes": ["steel"]}, ["coking"]),
 research("induction_smelting", "Induction smelting", "Every furnace works twice as fast.", {"circuit:RAW": 20},
          {"speed": {"furnace": 2.0}, "maxTier": {"furnace": 3}}, ["electronics"]),
 research("rolling_mill", "Rolling mill", "Rolls ore straight into plates - no furnace needed.", {"steel:PLATE": 20, "gear:RAW": 20},
          {"machines": ["rolling_mill"], "recipes": ["ore_to_plate"]}, ["blast_furnace", "induction_smelting"]),
 research("glassmaking", "Glassmaking", "The kiln melts sand; the press moulds panes, the kiln casts rods.", {"sand:ORE": 40, "coal:CHUNK": 20},
          {"recipes": ["glass_melting", "glass_pane", "glass_rod"]}, ["coking"]),
 research("concrete", "Concrete", "Gravel and sand become concrete.", {"stone:DUST": 40, "glass:PANE": 10},
          {"recipes": ["concrete"]}, ["glassmaking"]),
 research("precious_metals", "Precious metals", "Gold and silver wire.", {"gold:INGOT": 20, "circuit:RAW": 20},
          {"recipes": ["gold_wire", "silver_wire"], "maxTier": {"press": 3}}, ["wire_drawing"]),
 research("microelectronics", "Microelectronics", "The electronics plant makes processors.", {"gold:WIRE": 30, "glass:PANE": 20},
          {"machines": ["electronics_plant"], "recipes": ["processor"]}, ["precious_metals", "glassmaking"]),
 research("advanced_circuits", "Advanced circuits", "Silver-wired circuits.", {"processor:RAW": 10, "silver:WIRE": 20},
          {"recipes": ["advanced_circuit"]}, ["microelectronics"]),
 research("fabrication", "Fabrication", "The fabricator builds motors and frames.", {"steel:PLATE": 30, "circuit:RAW": 30},
          {"machines": ["fabricator"], "recipes": ["motor", "frame"]}, ["blast_furnace", "electronics"]),
 research("titanium_smelting", "Titanium smelting", "The blast furnace smelts titanium with coke.", {"steel:PLATE": 40, "coal:CHUNK": 40},
          {"recipes": ["titanium_smelting"], "maxTier": {"blast_furnace": 2}}, ["blast_furnace"]),
 research("express_belts", "Express belts", "Tier 3 belts and faster belts overall.", {"gear:RAW": 40, "circuit:RAW": 20},
          {"beltTier": 3, "speed": {"belt": 1.5}}, ["fast_belts", "electronics"]),
 research("precision_tools", "Precision tools", "Presses and assemblers faster and at higher tiers.", {"steel:PLATE": 30, "processor:RAW": 10},
          {"speed": {"press": 1.5, "assembler": 1.5}, "maxTier": {"press": 4, "assembler": 3}}, ["rolling_mill", "microelectronics"]),
 research("gem_cutting", "Gem cutting", "The fabricator cuts diamonds and rubies.", {"motor:RAW": 10, "titanium:PLATE": 20},
          {"recipes": ["gem_cutting"]}, ["fabrication", "titanium_smelting"]),
 research("lasers", "Lasers", "Ruby lasers from the electronics plant.", {"ruby:GEM": 10, "advanced_circuit:RAW": 20},
          {"recipes": ["laser"]}, ["gem_cutting", "advanced_circuits"]),
 research("drilling", "Drilling", "Diamond drill heads; faster, better miners.", {"diamond:GEM": 10, "steel:PLATE": 40},
          {"recipes": ["drill_head"], "maxTier": {"miner": 3}, "speed": {"miner": 1.5}}, ["gem_cutting"]),
 research("refining", "Refining", "The refinery turns coal dust into fuel.", {"concrete:RAW": 40, "coal:DUST": 60},
          {"machines": ["refinery"], "recipes": ["refining"]}, ["concrete", "crushing"]),
 research("solar_power", "Solar power", "Solar panels from glass, silver and circuits.", {"glass:PANE": 40, "silver:WIRE": 30},
          {"recipes": ["solar_panel"]}, ["microelectronics", "glassmaking"]),
 research("batteries", "Batteries", "Ruby-dust batteries.", {"ruby:DUST": 20, "advanced_circuit:RAW": 10},
          {"recipes": ["battery"]}, ["advanced_circuits", "crushing"]),
 research("rocketry", "Rocketry", "The launch assembly builds rocket parts.", {"frame:RAW": 20, "titanium:PLATE": 40, "fuel:RAW": 50},
          {"machines": ["launch_assembly"], "recipes": ["rocket_part"]}, ["fabrication", "titanium_smelting", "refining"]),
 research("guidance_systems", "Guidance systems", "Laser-guided navigation units.", {"laser:RAW": 10, "processor:RAW": 30},
          {"recipes": ["guidance"]}, ["lasers", "microelectronics"]),
 research("satellites", "Satellites", "Complete satellites.", {"rocket_part:RAW": 10, "solar_panel:RAW": 20, "battery:RAW": 10},
          {"recipes": ["satellite"], "maxTier": {"launch_assembly": 2}}, ["rocketry", "guidance_systems", "solar_power", "batteries"]),
 research("orbital_construction", "Orbital construction", "Station modules.", {"satellite:RAW": 3, "frame:RAW": 40},
          {"recipes": ["station_module"], "maxTier": {"launch_assembly": 3}}, ["satellites"]),
 research("industrial_furnaces", "Industrial furnaces", "Blast furnaces twice as fast and tier 3.", {"processor:RAW": 20, "coal:CHUNK": 60},
          {"speed": {"blast_furnace": 2.0}, "maxTier": {"blast_furnace": 3}}, ["induction_smelting", "blast_furnace"]),
 research("deep_mining", "Deep mining", "Tier 4 miners, twice as fast.", {"drill_head:RAW": 10, "motor:RAW": 20},
          {"maxTier": {"miner": 4}, "speed": {"miner": 2.0}}, ["drilling"]),
 research("clean_rooms", "Clean rooms", "The electronics plant works twice as fast.", {"advanced_circuit:RAW": 30, "glass:PANE": 60},
          {"speed": {"electronics_plant": 2.0}, "maxTier": {"electronics_plant": 3}}, ["advanced_circuits"]),
 research("automation_mastery", "Automation mastery", "Everything 50% faster; top tiers everywhere.", {"processor:RAW": 60, "motor:RAW": 40},
          {"speed": {"*": 1.5}, "maxTier": {"furnace": 5, "press": 5, "assembler": 5, "crusher": 4, "kiln": 4, "blast_furnace": 5, "rolling_mill": 4, "electronics_plant": 5, "fabricator": 5, "refinery": 4, "launch_assembly": 5, "miner": 5}},
          ["precision_tools", "express_belts", "industrial_furnaces"]),
 research("mass_drivers", "Mass drivers", "Fabricators and launch assemblies twice as fast.", {"rocket_part:RAW": 20, "laser:RAW": 20},
          {"speed": {"fabricator": 2.0, "launch_assembly": 2.0}}, ["orbital_construction", "automation_mastery"]),
]

contracts = {"pool": ["iron:PLATE","copper:WIRE","gear:RAW","circuit:RAW","steel:PLATE","coal:CHUNK","glass:PANE","concrete:RAW",
                      "gold:WIRE","processor:RAW","advanced_circuit:RAW","motor:RAW","frame:RAW","titanium:PLATE","fuel:RAW",
                      "solar_panel:RAW","battery:RAW","rocket_part:RAW","laser:RAW","guidance:RAW"],
             "minAmount": 10, "maxAmount": 25, "durationTicks": 8000, "rewardPerItem": {"steel:PLATE": 1},
             "finalMessage": "ORBIT AND BEYOND - EVERY PRODUCT LINE PROVEN - FINAL VICTORY"}

meta = {"id": "orbit-and-beyond", "name": "Orbit and Beyond",
        "description": "The long campaign: 18 milestones, 34 technologies, 28 items and 12 machine types, from the first ingots to an orbital shipyard across three floors. Several hours of play.",
        "author": "Increment Automation Game", "version": "1.0"}

for name, data in [("progression.json", meta), ("items.json", {"items": items}), ("recipes.json", {"recipes": recipes}),
                   ("machines.json", {"machines": machines}), ("milestones.json", ms), ("research.json", {"research": research_nodes}),
                   ("contracts.json", contracts)]:
    with open(os.path.join(R, name), "w") as f:
        json.dump(data, f, indent=2); f.write("\n")
print("items", len(items), "recipes", len(recipes), "machines", len(machines), "milestones", len(ms["milestones"]), "research", len(research_nodes))
