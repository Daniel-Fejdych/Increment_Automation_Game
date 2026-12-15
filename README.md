# Increment Automation Game

A small factory-automation game in the incremental genre, written in Java 21.
You place **miners**, **crafting machines**, **chests** and **belts** on a 3D
grid, then advance the simulation tick by tick and watch raw ore get mined,
transported, smelted and pressed into plates.

The game can be played in a Swing window - a clickable grid of information
cells in one of fifteen retro-flavoured styles - or with text commands on the
console; both work on the same factory at the same time. A **campaign** gives
it direction: milestones expand your land, research improves your machines,
buildings cost the materials you ship, and once every milestone is reached
timed contracts test whether every product is truly automated. Items,
recipes, machine types, milestones, research and contracts are all data-driven
JSON, so new content needs no Java.

![The GUI in the Phosphor style](docs/screenshots/phosphor.png)

```
=== Factory slice at y = 0 (tick 600) ===
.                                .              .              .              C[4 | 1/4 slots]
.                                .              .              .              B[-> 0 | 100%]
.                                .              .              .              B[-> 0 | 100%]
M[Iron miner t1 | I:0 O:0 | 0%]  B[-> 0 | 20%]  B[-> 0 | 20%]  B[-> 1 | 20%]  M[furnace t1 | I:55 O:0 | 88%]
```

## Requirements

* JDK 21 or newer (the code uses records, pattern matching and text blocks).
* [Gson](https://github.com/google/gson) 2.11 for reading the content files.
* JUnit 4.13 for the tests.

Maven resolves Gson and JUnit automatically. Copies of the jars are also
checked in under `lib/` so that the project can be built with nothing but a
JDK (see `build.sh`).

## Building and running

### With Maven (recommended)

```bash
mvn package                 # compile, run tests, build target/increment-automation-game-*.jar
mvn test                    # only run the tests
mvn exec:java               # start the game
mvn exec:java -Dexec.args="--nogui"
```

### Without Maven

`build.sh` only needs a JDK and the jars in `lib/`:

```bash
./build.sh            # compile everything and run the tests
./build.sh run        # start the game (GUI + console)
./build.sh run --nogui
./build.sh jar        # build out/increment-automation-game.jar
./build.sh clean
```

On Windows use Git Bash / WSL for `build.sh`, or simply use Maven.

### In an IDE

Import the folder as a Maven project (Eclipse: *File → Import → Existing
Maven Projects*; IntelliJ: *Open* the `pom.xml`). The main class is
`automationGame.Game`.

### Starting the game

The game opens with a **launcher** (a window, or a text menu with `--nogui`)
that lists the available progressions - the bundled *Ore to Orbit* campaign,
the *Tiny Example*, and anything in the `progressions/` folder - and, for
the selected one, its save files. Pick *New campaign*, *Sandbox* or a save.

### Command-line options

| Option            | Effect                                                                 |
|-------------------|------------------------------------------------------------------------|
| `--nogui`         | Console only; the launcher becomes a text menu.                        |
| `--progression <id>` | Skip the launcher and play this progression (`--sandbox` for free play). |
| `--sandbox`       | With `--progression`/`--content`: everything unlocked, no costs, no milestones. |
| `--load <file>`   | Skip the launcher and continue a saved game (its progression is read from the file). |
| `--progressions <dir>` | Where external progression packs live (default `./progressions`). |
| `--saves <dir>`   | Where saves live, one sub-folder per progression (default `./saves`).   |
| `--style <name>`  | Start the window in the given style (`Phosphor`, `Amber`, `Paper`, `Blueprint`, `DOS Panel`, `Handheld`, `Neon`, `Minimal`, `Reactor`, `Schematic`, `Overview`, `Large Print`, `Teletype`, `Home Computer`, `Desktop 95`). |
| `--content <dir>` | Play the pack folder `<dir>` directly, without it being in `progressions/`. |
| `--help`          | Print usage and the command list.                                      |

If no display is available the game automatically runs in console mode.

## Progressions (mods)

Everything that defines a game - items, recipes, machines, milestones,
research, contracts - is a **progression pack**: a folder of JSON files with
a `progression.json`. Three are bundled:

* **Ore to Orbit** (`ore-to-orbit`) - the standard campaign described below
  (six milestones, twelve technologies; 10-15 minutes at 60 ticks/s).
* **Orbit and Beyond** (`orbit-and-beyond`) - the long campaign: 18
  milestones, 35 technologies, 28 items, 12 machine types, land on three
  floors, from the first ingots to an orbital shipyard. Several hours.
* **Tiny Example** (`tiny`) - one ore, one recipe, two milestones, one
  research; a template for your own pack (a scripted play-through wins it in
  under 1 000 ticks).

Every bundled pack is checked for deadlocks by the **campaign checker**
(`./build.sh check-campaign <id>`, see [`docs/TOOLS.md`](docs/TOOLS.md)); run
it on your own packs too.

Drop your own packs into `progressions/` (or create them with the
progression editor, see [`docs/TOOLS.md`](docs/TOOLS.md)); the launcher
lists them. Every pack keeps its saves in `saves/<id>/`; the in-game
`save <name>` / `load <name>` / `saves` commands and the Save/Load buttons
use that folder, and a save remembers which pack it belongs to. The format
is described in [`docs/CONTENT_FORMAT.md`](docs/CONTENT_FORMAT.md).

## Quality of life

* **Status lines**: select a building and the inspector says what it is doing
  or why not (`idle - waiting for input`, `output full`, `no research selected`, ...).
* **Upgrade in place**: right-click → *Upgrade to tier N* or `upgrade`; contents and belt links are kept, you pay the difference.
* **Connect preview**: with the Connect tool the belts a click would lay are highlighted (red = blocked).
* **Build more like this**: right-click a building to load its type and options into the tool.
* **Research queue**: pick a second research while one runs and it starts automatically.
* **Autosave** every 3 000 ticks and on exit (`saves/<progression>/autosave.json`).
* `help <command>`, `tick <n>`, and [`docs/PLAYING.md`](docs/PLAYING.md) for a walkthrough and a "why is my machine idle" table.

## The campaign (Ore to Orbit)

A new game starts a campaign (use *Sandbox* in the launcher or `--sandbox`
for free play). Type `guide` at any time for the rules; in short:

* **Ship** products into a **Depot** to complete **milestones** - the only way
  to get more land (8×8 plots, including upper floors) and to discover new
  ores. The last milestone is the initial victory.
* **Feed** the items a selected **research** needs into a **Lab** - the only
  way to get better machines: higher tiers, speed bonuses, new recipes and
  new building types. Some research simplifies chains (e.g. the rolling mill
  rolls ore straight into plates).
* **Buildings cost materials** from your **Stockpile**, which is filled only
  by depots and refunded when you delete buildings.
* After the initial victory, timed **contracts** demand random products;
  fulfil one contract for every product in the pool for the final victory.

The three "global" things are easy to confuse, so:

| | What it is | What goes in | What happens |
|---|---|---|---|
| **Depot** | a building | anything belts deliver | shipped: counts for milestones/contracts, becomes Stockpile |
| **Stockpile** | *not* a building (`stockpile` command / Campaign panel) | what depots ship, refunds | spent when you place buildings |
| **Lab** | a building | only what the selected research needs (refuses the rest) | consumed as research progress |

A chest just stores items; nothing in it counts for anything.

The bundled campaign is deliberately short and ramps up quickly (six
milestones, twelve technologies) so every feature can be tried in one
sitting: a scripted playthrough reaches the initial victory in about 35 000
ticks and the final victory in about 50 000 (≈ 10–15 minutes at 60 ticks/s).

## Playing

Commands are typed at the `Enter command:` prompt (or into the `>` field of
the window). Arguments are **positional**; slots a command does not use are
written as `-`. The GUI issues exactly these commands and shows them in its
log, so everything you click can also be typed.

| Command | Arguments | Description |
|---------|-----------|-------------|
| `craft`   | `<machine> <tier> - <x> <y> <z>` | Place a machine (`furnace`, `press`, `assembler`, `rolling_mill`, `depot`, `lab`). |
| `prod`    | `<item> <baseTime> <tier> <x> <y> <z>` | Place a miner for `<item>` ore. `baseTime` `-` = content default; in a campaign it is always the content value. |
| `chest`   | `<slots> - - <x> <y> <z>` | Place a chest with `<slots>` stacks of storage. |
| `belt`    | `<baseTime> <tier> - <x> <y> <z>` | Place one belt (`baseTime` as for `prod`). It connects to its neighbours automatically. |
| `connect` | `<baseTime> <tier> - <x1> <y1> <z1> <x2> <y2> <z2>` | Lay a line of belts from the machine at 1 to the machine at 2 (first along X, then along Z). Belts on the path are replaced; any other building blocks it. |
| `upgrade` | `<tier> - - <x> <y> <z>` | Rebuild the building at x y z at another tier, keeping its contents and links; pays (or refunds) the cost difference. |
| `tick`    | `<ticks>` | Advance the simulation without printing. |
| `delete`  | `- - - <x> <y> <z>` | Remove the entity at that cell. |
| `inspect` | `- - - <x> <y> <z>` | Show the inventories (and belt connections) of the entity at that cell. |
| `wait`    | `<ticks>` | Advance the simulation and print layer `y = 0`. |
| `print`   | `<y>` | Print the layer at height `y`. |
| `stats`   |  | Show what the factory has mined, crafted, delivered, shipped and moved so far. |
| `progress` |  | Campaign overview: stockpile, current milestone, research, contract. |
| `milestones` |  | All milestones with their status. |
| `research` | `[list \| <id> \| info <id> \| cancel]` | Show the research tree, start a research, describe one, or cancel. |
| `contracts` |  | The current contract. |
| `stockpile` |  | Your building materials. |
| `guide`   |  | How depots, the stockpile, labs and the campaign work. |
| `save` / `load` | `<name>` | Save or load a game of this progression (`saves/<pack>/<name>.json`; a path works too). |
| `saves`   |  | List the saves of this progression. |
| `help`    |  | Show the command list. |
| `exit`    |  | Quit. |

Every tier above 1 doubles the speed of a machine or belt
(tier 1 = ×1, tier 2 = ×2, tier 3 = ×4, ...).

### Example session

```
prod iron 10 1 0 0 0          # iron miner at the origin, one ore per 10 ticks
craft furnace 1 - 4 0 0       # furnace four cells to the east
chest 4 - - 4 0 3             # chest north of the furnace
connect 5 1 - 0 0 0 4 0 0     # belts: miner -> furnace
connect 5 1 - 4 0 0 4 0 3     # belts: furnace -> chest
wait 600                      # run 600 ticks and show the layout
inspect - - - 4 0 3           # the chest now holds iron ingots
```

### Reading the map

`print`/`wait` draw one horizontal layer. X grows to the right, Z grows
upwards, `.` is an empty cell.

| Cell | Meaning |
|------|---------|
| `M[furnace t1 \| I:3 O:1 \| 55%]` | Machine: name, tier, items in input/output inventory, progress of the current job. Crafters are cyan while working and red when idle; miners are green. |
| `D[shipped 25 \| 0 waiting]` | Depot: items shipped so far and items still in its buffer. |
| `L[t1 \| 3 waiting \| 40%]` | Lab: tier, items waiting, progress of the selected research. |
| `B[-> 1 \| 20%]` | Belt: `->` connected / `x` missing an endpoint, items on the belt, transport progress. Red when not connected. |
| `C[4 \| 1/4 slots]` | Chest: items stored and slots used. |

### The window

Unless `--nogui` is given, the GUI opens alongside the console. It shows one
layer of the factory as a grid; pick a tool (Select, Miner, Machine, Chest,
Belt, Connect, Delete), choose its parameters from drop-downs and click
cells. `Layer -`/`Layer +` move between layers, `Tick`/`Run` drive the
simulation, `Style` cycles through the visual styles, and every action is
echoed in console syntax in the log. See [`docs/GUI.md`](docs/GUI.md) for
the full tour, the design, and how to add styles, renderers and tools.

![All styles](docs/screenshots/all-styles.png)

## How it works

### Simulation model

Each call to `Factory.tick()` ticks every machine and then every belt.

* **`ProducerMachine`** (miner): accumulates `speedMultiplier` progress per
  tick and emits one item every `baseProductionTime` progress. It has no input
  inventory. If its output inventory is full it pauses at 100 % — nothing is lost.
* **`CrafterMachine`** (furnace, press, ...): when idle, picks the first of its
  recipes whose ingredients are in its input inventory. When progress reaches
  the recipe's `craftTime` the inputs are consumed and the products go to the
  output inventory. If the products do not fit it stalls at 100 % and retries
  each tick; inputs are only consumed when the products can be delivered.
* **`Chest`**: a single inventory that acts as both input and output.
* **`Belt`**: a one-item buffer between an *input* neighbour (pulled from its
  output inventory) and an *output* neighbour (pushed into its input
  inventory). Pulling and pushing each take `baseMoveTime / speed` ticks.
  A belt whose buffer is occupied refuses items, so chains act as queues.

### Belt connections

A belt decides where to pull from and push to whenever something next to it
changes:

1. Explicit preferences (`setPreferredInput/Output`, set by `connect`) win.
2. Otherwise neighbours are scored by their `InventoryAccess` priorities
   (miner: great source; chest: medium both ways; crafter: good both ways).
   A neighbouring belt that already flows towards this belt is taken as input,
   and one that pulls from this belt as output; entities without an inventory
   on the relevant side (e.g. a miner as a *target*) are skipped.
3. Changes cascade: the factory re-resolves belts until nothing changes.

Hand-placed belts between two chests are ambiguous; use `connect` when the
direction matters.

### Observing the factory and the campaign hooks

`Factory.addListener(FactoryListener)` delivers events for every tick,
placement, removal, mined item, completed craft, belt delivery and depot
shipment. Every factory keeps a `Statistics` listener (`stats` command, GUI
inspector when nothing is selected). The campaign is built on four generic
hooks: `Unlocks` (what may be built, and on which plots), `Modifiers` (global
speed bonuses by building type), `Stockpile` (building materials) and the
`Rewards` schema that milestones and research share. `Progression` ties
them together with `Milestones`, `Research` and `Contracts`; a factory
without a `Progression` is a sandbox. `SaveGame` serialises all of it. See
[`docs/PROGRESSION.md`](docs/PROGRESSION.md) for the design and
[`docs/CONTENT_FORMAT.md`](docs/CONTENT_FORMAT.md) for the files.

### Fair belts

Several belts can pull from one machine output (for instance one line to a
depot and one to a lab). Belts tick in a fresh order every tick, derived from
the tick count, so such belts share the output fairly and a loaded game
continues exactly as the saved one would have.

### Recipes

A recipe has ingredients that match either a specific item
(`ItemStateIngredient`) or any item carrying a tag (`TagStateIngredient`),
always in a given `ItemState` (ORE, INGOT, PLATE, ...). It produces either

* explicit outputs (`RecipeOutput`: item, state, amount), or
* a **state transform** (e.g. `ORE -> INGOT`): one unit of the matched
  ingredient is re-emitted in the new state. This lets one `universal_smelting`
  recipe serve every `Smeltable` item.

The formats of `items.json`, `recipes.json` and `machines.json` are documented
in [`docs/CONTENT_FORMAT.md`](docs/CONTENT_FORMAT.md).

### Source layout

```
src/main/java/module-info.java         Java module: requires com.google.gson, java.desktop
src/main/java/automationGame/
  Game.java              entry point, argument parsing, console loop
  CommandProcessor.java  command parsing/execution (shared by console and GUI); commands in command/
  TextRenderer.java      the console map
  Factory.java           world grid, tick loop, belt routing, text renderer
  Machine.java           base class: position, input/output inventories, tier
  CrafterMachine.java    recipe-driven machine
  ProducerMachine.java   miner
  Chest.java             storage
  Belt.java              conveyor
  Inventory.java         slot/stack based inventory (MachineInventory extends it)
  Item*.java             items, states, stacks, ingredients
  Recipe*.java           recipes, outputs, state transforms
  *Registry.java         static lookup tables filled by ContentLoader
  FactoryListener/Events observer API for everything that happens in a factory
  Statistics             running totals (mined / crafted / delivered / shipped)
  Unlocks/Modifiers/Stockpile/Rewards   progression hooks (gate, bonuses, materials, reward schema)
  Depot, Lab             the two campaign buildings
  Progression            the campaign: Milestones, Research, Contracts (+ registries, ItemAmounts)
  SaveGame               JSON save/load of the whole game
  ProgressionPack(s)     progression packs: bundled + external discovery, per-pack saves (the mod loader)
  Launcher               the pre-game choice (pack, campaign/sandbox/save); text menu
  SaveEdits              model operations for the save editor
src/main/java/automationGame/tools/
  SaveEditor             debug tool: edit a save file (see docs/TOOLS.md)
  ProgressionEditor      tool: create/edit/remove progression packs
  CampaignChecker        tool: find deadlocks and other problems in a pack
  ContentLoader.java     JSON -> registries, with validation
  Position/Direction     grid coordinates
src/main/java/automationGame/gui/
  GameWindow/GamePanel   the window and its panel arrangement
  LauncherDialog/Panel   the progression chooser shown before the game
  FactoryView            the clickable grid
  GameController         GUI state and actions (no Swing types; testable)
  Tool/Tools             what clicks do; OptionsPanel for drop-down parameters
  GuiStyle/Styles        the visual styles (palette, fonts, renderer, layout)
  render/*               cell renderers (box, ascii, block, outline, heat, schematic, compact, card)
  StyleGallery           renders every style to docs/screenshots (headless)
src/main/resources/automationGame/progressions/   bundled packs (ore-to-orbit, tiny, orbit-and-beyond) + index.json
src/test/java/automationGame/              JUnit 4 tests (game and GUI)
```

## Documentation

| | |
|---|---|
| [docs/PLAYING.md](docs/PLAYING.md) | walkthrough, cheat-sheet, troubleshooting |
| [docs/GUI.md](docs/GUI.md) | the window, the launcher, the styles and how to add one |
| [docs/CONTENT_FORMAT.md](docs/CONTENT_FORMAT.md) | progression packs and every JSON field |
| [docs/PROGRESSION.md](docs/PROGRESSION.md) | design of the campaigns and measured pacing |
| [docs/TOOLS.md](docs/TOOLS.md) | save editor, progression editor, campaign checker |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | code map, main flows, extension points |
| [CHANGELOG.md](CHANGELOG.md) | what changed |

## Tests

`mvn test` or `./build.sh test` runs the JUnit suite, which covers the
inventory rules, machines, belts (including belt-chain direction resolution
and "no item is ever lost" guarantees), the factory/routing/rendering,
command parsing, the content loader (including the bundled JSON), the
campaign (milestones, research, labs, depots, costs, contracts), save/load
round trips, complete scripted **campaign playthroughs** of both bundled
packs to the final victory, pack discovery and the launcher (text menu and
panel), both developer tools, and the GUI (controller, tools, map geometry
and input, campaign panel, and off-screen painting of every style). The GUI
tests run headless; no display is needed.

## License

GPL-3.0 — see [LICENSE](LICENSE).
