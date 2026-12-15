# Content file format

Game content comes in **progression packs**: a folder with a
`progression.json` and up to six content files, loaded in this order:
**items → recipes → machines → milestones → research → contracts** (later
files reference earlier ones). Every reference is validated; a bad file is
reported with a message naming the offending entry.

```
progressions/my-world/
  progression.json      { "id": "my-world", "name": "My World", "description": "...", "author": "...", "version": "1.0" }
  items.json            required
  recipes.json          required
  machines.json         required
  milestones.json       optional - without it the pack is sandbox-only
  research.json         optional
  contracts.json        optional
```

Three packs are bundled: `ore-to-orbit` (the standard campaign), `tiny` (a
minimal example) and `orbit-and-beyond` (the long campaign; it is generated
by `docs/generate-orbit-and-beyond.py`, a good starting point for large packs).
Always run the campaign checker on a pack (`./build.sh check-campaign <id>`,
see TOOLS.md): it finds milestones that can never be reached. Packs in the `progressions/` folder next to the game are
found automatically and an external pack with the same id as a bundled one
replaces it. Each pack has its own save folder, `saves/<id>/`. The launcher
lists all packs; `--progression <id>` picks one directly and
`--content <dir>` plays a folder that is not in `progressions/`. The
progression editor (`docs/TOOLS.md`) creates and validates packs.

Quantities of items are written as `"itemId:STATE": amount` everywhere
(costs, requirements, gifts, contract pools), e.g. `"iron:PLATE": 10`.

## items.json

```json
{
  "items": [
    {
      "id": "iron",
      "name": "Iron",
      "maxStack": 100,
      "tags": ["Smeltable", "Meltable", "Can be made into plates"],
      "states": ["ORE", "INGOT", "MOLTEN", "PLATE"]
    }
  ]
}
```

| Field      | Required | Meaning |
|------------|----------|---------|
| `id`       | yes      | Unique key used by recipes and the `prod` command. |
| `name`     | no       | Display name (defaults to `id`). |
| `maxStack` | no       | Units per inventory slot (default 64, must be ≥ 1). |
| `tags`     | no       | Free-form strings that tag-based ingredients match on. |
| `states`   | yes      | The `ItemState`s this item can exist in. At least one. |

Valid states: `ORE, INGOT, NUGGET, MOLTEN, PLATE, WIRE, DUST, CHUNK, GEM, PANE, ROD, RAW`
(see `ItemState.java`). The `prod` command always mines the `ORE` state, so
an item must list `ORE` to be minable.

## recipes.json

```json
{
  "recipes": [
    {
      "id": "universal_smelting",
      "inputs": [ { "tag": "Smeltable", "state": "ORE", "amount": 1 } ],
      "stateTransform": { "from": "ORE", "to": "INGOT" },
      "craftTime": 40
    },
    {
      "id": "iron_gear",
      "inputs": [ { "item": "iron", "state": "PLATE", "amount": 2 } ],
      "outputs": { "gear": { "state": "RAW", "amount": 1 } },
      "craftTime": 30
    },
    {
      "id": "copper_wire",
      "inputs": [ { "item": "copper", "state": "INGOT" } ],
      "outputs": { "copper": { "state": "WIRE", "amount": 3 } },
      "craftTime": 30
    }
  ]
}
```

| Field            | Required | Meaning |
|------------------|----------|---------|
| `id`             | yes      | Unique key referenced by machines. |
| `inputs`         | yes      | Array of ingredients (at least one). |
| `outputs`        | one of   | Object mapping item id → amount, or item id → `{ "state": ..., "amount": ... }`. |
| `stateTransform` | one of   | `{ "from": STATE, "to": STATE }`. |
| `craftTime`      | yes      | Ticks at tier 1 (≥ 1). |

### Ingredients

Each entry has a `state` and an optional `amount` (default 1), plus either

* `"item": "<id>"` — exactly that item (it must support `state`), or
* `"tag": "<tag>"` — any item carrying that tag.

### Outputs

* Short form `"copper": 1` produces the item in the `INGOT` state
  (`ContentLoader.DEFAULT_OUTPUT_STATE`).
* Long form `"copper": { "state": "WIRE", "amount": 3 }` chooses the state
  explicitly. The item must support that state.

### State transforms

Instead of explicit outputs a recipe can re-emit **one unit** of the matched
ingredient in a different state. The crafter looks for an input stack that
matches one of the ingredients, is in the `from` state and whose item supports
the `to` state. All ingredient amounts are consumed (so
`ingot_to_plate` turns 2 ingots into 1 plate).

## machines.json

```json
{
  "machines": [
    { "id": "miner", "kind": "producer", "outputSize": 8, "baseTime": 10,
      "cost": { "iron:INGOT": 5 }, "description": "Mines one ore of the chosen item every few ticks." },
    { "id": "furnace", "inputSize": 8, "outputSize": 8, "recipes": ["universal_smelting", "steel"],
      "cost": { "iron:INGOT": 6 } },
    { "id": "belt",  "kind": "belt",  "baseTime": 5, "cost": { "iron:INGOT": 1 } },
    { "id": "chest", "kind": "chest", "cost": { "iron:INGOT": 2 } },
    { "id": "depot", "kind": "depot", "inputSize": 8, "cost": { "iron:INGOT": 4 } },
    { "id": "lab",   "kind": "lab",   "inputSize": 8, "cost": { "iron:INGOT": 8 } }
  ]
}
```

| Field         | Required | Meaning |
|---------------|----------|---------|
| `id`          | yes      | Building type; used by `craft` (crafters, depot, lab) and as the cost key. |
| `kind`        | no       | `crafter` (default), `producer`, `chest`, `belt`, `depot`, `lab`. |
| `inputSize`   | no       | Input inventory slots (default 0). Depot: shipping buffer; lab: item buffer. |
| `outputSize`  | no       | Output inventory slots (default 0). |
| `recipes`     | no       | Recipe ids a crafter can run, tried in order (each must also be researched in a campaign). |
| `cost`        | no       | Build cost at tier 1; doubles with every tier above 1. Refunded on delete. |
| `baseTime`    | no       | Producers: ticks per item (default 10); belts: ticks per step (default 5). Fixed in a campaign, only a default in the sandbox. |
| `description` | no       | Shown in the GUI tool hints. |

The `prod` command instantiates the `miner` definition; `chest`, `belt` and
`connect` use the `chest`/`belt` definitions for costs and base times; every
other definition is placed with `craft <id>`.

## Rewards (shared by milestones and research)

```json
"rewards": {
  "machines":   ["press"],             unlock building types
  "items":      ["copper"],            unlock mining of items
  "recipes":    ["ingot_to_plate"],    unlock recipes
  "maxTier":    { "furnace": 2 },      raise the maximum tier of a building type
  "beltTier":   2,                     raise the maximum belt tier
  "chestSlots": 16,                    raise the maximum chest size
  "speed":      { "furnace": 2.0 },    multiply the speed of a building type ("*" = everything)
  "plots":      [[0, 1, 0]],           unlock land: [y, plotX, plotZ]; plots are 8x8 cells
  "stockpile":  { "iron:INGOT": 20 },  gift building materials
  "message":    "..."                  shown to the player
}
```

Two rules are enforced when loading: **milestones may not improve machines**
(`machines`, `recipes`, `maxTier`, `speed`, `beltTier`, `chestSlots`) and
**research may not grant `plots`**. Land and ores come from milestones;
better machines come from research.

## milestones.json

```json
{
  "start": { "machines": ["miner", "furnace", "chest", "belt", "depot", "lab"],
             "recipes": ["universal_smelting"], "items": ["iron"],
             "plots": [[0,-1,-1],[0,0,-1],[0,-1,0],[0,0,0]], "stockpile": { "iron:INGOT": 40 },
             "message": "..." },
  "milestones": [
    { "id": "first_ingots", "name": "First ingots", "text": "...",
      "requires": { "iron:INGOT": 10 },
      "rewards":  { "plots": [[0,1,-1],[0,1,0]], "stockpile": { "iron:INGOT": 20 }, "message": "..." } }
  ]
}
```

`start` is a rewards block applied when a campaign begins (it is exempt from
the "no machines" rule: it is the starting kit). Milestones complete **in
order** as soon as the cumulative amounts **shipped through depots** reach
`requires`. Completing the last one is the initial victory and starts the
contracts.

## research.json

```json
{
  "research": [
    { "id": "basic_metallurgy", "name": "Basic metallurgy", "text": "...",
      "cost": { "iron:INGOT": 10 },
      "rewards": { "machines": ["press"], "recipes": ["ingot_to_plate"], "maxTier": { "furnace": 2 } } },
    { "id": "wire_drawing", "cost": { "iron:PLATE": 10 }, "requires": ["basic_metallurgy"],
      "rewards": { "recipes": ["copper_wire"], "maxTier": { "press": 2 } } }
  ]
}
```

`cost` is paid by feeding the items into **labs** while the research is
selected (`research <id>`); `requires` lists prerequisite ids (must exist).
Switching research keeps the partial progress of the abandoned one.

## contracts.json

```json
{
  "pool": ["iron:PLATE", "copper:WIRE", "gear:RAW", "circuit:RAW", "steel:PLATE"],
  "minAmount": 20, "maxAmount": 40, "durationTicks": 3000,
  "rewardPerItem": { "iron:INGOT": 1 },
  "finalMessage": "EVERY PRODUCT AUTOMATED - FINAL VICTORY"
}
```

After the initial victory one contract at a time demands `minAmount`–`maxAmount`
of a random product from `pool` (products not yet proven are drawn first)
within `durationTicks`. Fulfilling pays `rewardPerItem` × amount into the
stockpile; missing the deadline fails it and a new one follows. The **final
victory** is reached when every product in the pool has been fulfilled once.
