# Architecture

```
automationGame            the model and the text interface
  Factory                 sparse 3D grid of entities + the tick loop (+ rebuildAtTier, planBeltPath)
  Machine, Belt           entities; CrafterMachine / ProducerMachine / Chest / Depot / Lab
  Inventory, ItemStack    slot/stack storage; MachineInventory for machine sides
  Item, Recipe, Ingredient, RecipeOutput, StateTransform, ItemAmounts   content value types
  *Registry               static lookup tables (items, recipes, machines, milestones, research)
  ContentLoader           JSON -> registries, with validation; ProgressionPack / ProgressionPacks (mod loader)
  FactoryListener/Events, Statistics      observer API and running totals
  Unlocks, Modifiers, Stockpile, Rewards  the progression hooks
  Progression, Milestones, Research, Contracts   the campaign
  CommandProcessor + command/*           the console commands (registry, one class per command group)
  SaveGame, SaveEdits, AutoSave          persistence
  Launcher, Game          start-up
  TextRenderer, Ansi      the console map
automationGame.gui        Swing: LauncherDialog/Panel, GameWindow/GamePanel, FactoryView, GameController,
                          Tool/Tools/OptionsPanel, GuiStyle/Styles/Palette/PanelLayout, render/* cell renderers
automationGame.tools      SaveEditor, ProgressionEditor, CampaignChecker (not used by the game)
```

## The main flows

**Tick.** `Factory.tick()` ticks every machine, then every belt in a
per-tick shuffled order derived from the tick count (fair sharing of a
machine's output, reproducible after loading), then fires `onTick`.
Machines report what they do through `FactoryEvents` (`onItemProduced`,
`onCraftCompleted`, `onItemDelivered`, `onItemShipped`); `Statistics`
aggregates, `Progression` reacts (milestones on shipments, contracts on ticks).

**Command.** Console line → `CommandProcessor` splits the first word and the
positional arguments → `CommandRegistry` finds the `Command` → it runs with a
`CommandContext` (argument parsing, cost/unlock helpers) under the factory
lock → announcements queued by the progression are printed. The GUI builds
exactly the same command lines (`Tools`) and runs them through
`GameController.run`, so the log doubles as a console tutorial.

**Campaign.** `Progression.start(factory)` restricts `Unlocks`, applies the
start `Rewards` and installs itself as a listener. Depots add to the
`Stockpile` and `Statistics.shipped`; `Milestones.check` completes
milestones in order and applies their rewards; labs feed `Research`, which
applies rewards on completion and starts the next queued research; after the
last milestone `Contracts` issues timed orders until every pool product has
been fulfilled.

**Content.** A `ProgressionPack` (bundled or external folder) is loaded by
`ContentLoader.loadPack` in the order items → recipes → machines →
milestones → research → contracts. Every reference is validated; two design
rules are enforced in the constructors of `Milestone` (no machine
improvements) and `ResearchNode` (no land).

**Save.** `SaveGame.toJson` writes tick, pack id, unlocks, modifiers,
stockpile, statistics, campaign state and every entity with inventories,
jobs and belt preferences; `fromJson` loads into an existing factory (land
checks are suspended while placing, belts are settled, counters restored last).

## Extension points

| To add … | Do … |
|---|---|
| a console command | subclass `command.Command`, register in `CommandRegistry.standard()`; help is generated |
| a building type | a `Machine` subclass + a `MachineDefinition.Kind` + its branch in `MachineDefinition.createInstance`, `SaveGame.entity/entity(JsonObject)`, `CellInfo.of`, `TextRenderer.formatEntity`; a `Tool` in `gui.Tools` if it needs a palette button |
| a GUI tool | subclass `gui.Tool` (or `Tools.PlaceTool`), add to `Tools.standard()` |
| a visual style | `GuiStyle.builder(...)` in `gui.Styles`, add to `Styles.ALL` (see docs/GUI.md) |
| a cell renderer | implement `gui.CellRenderer` (see `render/BoxRenderer`) |
| a reward kind | a field + apply/describe in `Rewards`, parsing in `ContentLoader.rewards`, checks in `CampaignChecker` |
| a reaction to the simulation | implement `FactoryListener`, `factory.addListener(...)` |
| content | a progression pack (docs/CONTENT_FORMAT.md); validate with `CampaignChecker` |

## Conventions

- Item quantities are keyed `itemId:STATE` everywhere (`ItemAmounts`).
- All world mutations from the UI go through commands; the model never
  depends on the GUI or the tools.
- Everything except top-level windows works headless; tests paint the GUI
  off-screen and drive it with synthetic events.
- Threading: the console thread and the Swing thread both run commands;
  they synchronise on the `Factory`.
