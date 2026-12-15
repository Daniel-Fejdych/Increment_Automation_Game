# Developer tools

Three command-line tools live in `automationGame.tools`. They are shipped in
the same jar but are **not part of the game**: the game never calls them, and
they only talk to it through its public model (`SaveGame`, `SaveEdits`,
`ContentLoader`, `ProgressionPacks`, `Unlocks`, `Rewards`).

Running them:

```bash
./build.sh save-editor saves/ore-to-orbit/playtest-1.json          # no Maven needed
./build.sh progression-editor --progressions progressions
./build.sh check-campaign orbit-and-beyond -v

mvn -q exec:java -Dexec.mainClass=automationGame.tools.SaveEditor \
    -Dexec.args="saves/ore-to-orbit/playtest-1.json -e 'show; stockpile add iron:INGOT 500; save'"
mvn -q exec:java -Dexec.mainClass=automationGame.tools.ProgressionEditor -Dexec.args="-e 'list'"
```

Both read commands from standard input (interactive) or from `-e "cmd; cmd; ..."`
(scripted), print `Error: ...` for anything they refuse, and exit with status
1 if any scripted command failed.

## Save editor

```
SaveEditor <save.json> [-o out.json] [-e "cmd; cmd"] [--progressions <dir>] [--saves <dir>]
```

The save is loaded into a real `Factory` together with its progression pack
(read from the file; old files default to `ore-to-orbit`), edited through the
game's own model, and written back only after a **verify** round trip
(serialise → load into a fresh factory). That is what guarantees the game can
load the result: the editor cannot produce a state the game does not accept.

| Command | Effect |
|---|---|
| `show`, `entities`, `inspect x y z` | Overview / list of buildings / one building with inventories. |
| `tick <n>` | Set the tick counter. |
| `stockpile add\|set\|remove <item:STATE> <n>`, `stockpile clear` | Building materials. |
| `unlock machine\|item\|recipe <id>`, `unlock tier <machine> <n>`, `unlock belt <n>`, `unlock chest <n>`, `unlock plot <y> <px> <pz>`, `unlock all` | Grant things. `all` = sandbox rules. |
| `lock machine\|item\|recipe <id>`, `lock plot <y> <px> <pz>`, `lock restrict` | Revoke things. `restrict` = campaign rules. |
| `milestone list\|complete <id>\|complete all\|reset` | `complete` completes every milestone up to that one **with rewards** (land, ores, gifts); the last one triggers the initial victory and the contracts. |
| `research list\|complete <id>\|complete all\|start <id>\|cancel\|reset` | `complete` also completes prerequisites, with rewards. |
| `contracts enable\|finish\|reset` | `finish` = final victory. |
| `modifier set <type\|*> <factor>`, `modifier clear` | Speed bonuses. |
| `inventory x y z input\|output add\|set\|clear <item:STATE> <n>` | Edit a building's inventory (labs refuse items the active research does not need). |
| `entity remove x y z`, `entity tier x y z <n>` | Remove, or rebuild at another tier keeping inventories and belt links. |
| `sandbox`, `campaign` | Convert to a sandbox save / restart the campaign state (buildings kept, statistics and stockpile reset). |
| `cmd <game command>` | Any console command, with costs and unlocks (e.g. `cmd craft press 2 - 4 0 0`). |
| `free <game command>` | Same, ignoring costs and unlocks; land under new buildings is unlocked so the state stays consistent. |
| `verify`, `save [file]` | Check / write (the default output is `-o`, else the input file). |

## Progression editor

```
ProgressionEditor [--progressions <dir>] [-e "cmd; cmd"]
```

Creates, edits and removes progression packs in the external folder (default
`./progressions`, the one the launcher lists). Bundled packs cannot be
changed, but any pack - bundled or external - can be used as a template.

| Command | Effect |
|---|---|
| `list` | External packs and bundled templates. |
| `create <id> [from <template>]` | New folder with a copy of the template (default `tiny`) and a fresh `progression.json`; selects it. |
| `remove <id>` | Deletes an external pack (its saves are kept). |
| `use <id>` | Select an external pack. |
| `info [name\|description\|author\|version <text>]` | Show or set metadata. |
| `files`, `show [<file> [<pointer>]]`, `get <file> <pointer>` | Inspect. |
| `set <file> <pointer> <json>` | Set a value. JSON pointers: `/items/0/name`, `/milestones/1/requires/iron:INGOT`. Bare text is a string; arrays/objects are JSON. |
| `add <file> <pointer> <json>` | Append to an array (`add milestones /milestones/0/rewards/plots [0,2,0]`) or add a key. |
| `del <file> <pointer>` | Delete. |
| `new item\|recipe\|machine\|milestone\|research <id>` | Append a skeleton entry to edit with `set`. |
| `template item\|recipe\|machine\|milestone\|research\|contracts\|start` | Print a documented example. |
| `validate` | Write the edited files to a temporary folder and load them with the game's content loader - reports missing references, rule violations (milestones improving machines, research granting land), bad states, ... |
| `save` | Validate, then write. |

`<file>` is one of `items`, `recipes`, `machines`, `milestones`, `research`,
`contracts`. See [CONTENT_FORMAT.md](CONTENT_FORMAT.md) for every field.

A typical session:

```
create my-world from tiny
info name My World
new item copper
set items /items/1/states ["ORE","INGOT"]
set items /items/1/tags ["Smeltable"]
add milestones /milestones/0/rewards/items ["copper"]
validate
save
```

Then start the game and pick *My World* in the launcher.

## Campaign checker

```
CampaignChecker <pack id | pack folder> [--progressions <dir>] [--verbose]
```

Finds problems a player could run into, above all **deadlocks**. It loads the
pack and simulates the campaign with the game's own `Unlocks` and `Rewards`
on a scratch factory:

1. Apply the start kit. Check it: land, a miner, a depot, a lab (if there is
   research), and a starting stockpile that affords a first line
   (miner + depot + 4 belts + the cheapest crafter).
2. Compute everything **producible** with the current unlocks: minable ores,
   then recipes (unlocked, listed by an unlocked machine, every ingredient
   producible - tags and state transforms included) until nothing new appears.
3. Research everything whose prerequisites are done and whose cost is
   producible; apply the rewards; repeat.
4. Try the next milestone: if a required item is not producible, report a
   **DEADLOCK** with the chain of reasons (`iron:PLATE cannot be produced:
   recipe ingot_to_plate needs a machine that is not unlocked (press
   (granted by research basic_metallurgy [cost iron:INGOT not producible]))`).
   Otherwise apply its rewards and continue.
5. After the last milestone: every contract pool product must be producible;
   research that was never completed is reported with its blocker; unused
   recipes/buildings/item states are listed.

Other checks: recipes with tags no item has, recipes no machine lists,
duplicated plots, research requiring itself or slowing things down,
milestones without requirements, contracts whose amount cannot be made in
the deadline by a single production line (a rough estimate from craft times).

Output is `ERROR`/`WARNING`/`INFO` lines and a summary; the exit status is 1
if there are errors, so it can run in CI. `--verbose` prints the simulation
trace (what becomes producible and reachable at each stage). The test suite
runs it on every bundled pack.
