# Playing guide

A walkthrough of the first minutes of *Ore to Orbit*, the console
cheat-sheet, and answers to "why is nothing happening".

## First ten minutes (Ore to Orbit)

1. **Start.** Pick *Ore to Orbit → New campaign* in the launcher. You own a
   16×16 plot (x and z from −8 to 7) and 40 iron ingots. Everything else is
   hatched: locked land.
2. **The first line.** Miner → belts → furnace → belts → depot:
   - Tool *2 Miner* (item: iron), click `(0,0,0)`.
   - Tool *3 Machine* (furnace), click `(3,0,0)`.
   - Tool *8 Depot*, click `(6,0,0)`.
   - Tool *6 Connect*: click the miner, then the furnace; click the furnace,
     then the depot. The preview shows the belts before you click (red cells
     mean the path is blocked).
   - Press **Space** (or *Run*). Ingots start arriving in the depot, the
     Campaign panel counts them, and *First ingots* completes at 10 ingots.
     You get land to the east and 20 more ingots.
3. **Research.** Place a *9 Lab* at `(3,0,3)` and connect the furnace to it.
   In the Campaign panel pick *Basic metallurgy* and press *Research*. The
   lab now accepts iron ingots (it refuses everything else) and completes the
   research after ten. You can now build presses and furnaces up to tier 2.
4. **Upgrade.** Right-click the furnace → *Upgrade to tier 2*. It keeps its
   contents and links and works twice as fast. (Console: `upgrade 2 - - 3 0 0`.)
5. **Plates.** Place a press south of the furnace at `(3,0,−3)`, connect
   furnace → press and press → depot. Queue the next research (*Wire
   drawing*, then *Gears*) - the *Research* button becomes *Queue* while one
   is running.
6. **Keep going.** Each milestone reveals what to ship next (the Campaign
   panel and `progress`), research unlocks the machines for it, and every
   shipped item becomes building material. When the last milestone completes,
   contracts start; fulfil one per product for the final victory.

Autosave writes `saves/<progression>/autosave.json` every 3 000 ticks and on
exit; `save <name>` keeps a named copy.

## Why is my …

Select any building: the Inspector's **Status** line says what it is doing
or why not (`inspect - - - x y z` on the console).

| Status | Meaning / fix |
|---|---|
| `idle - waiting for input` | Nothing arrives. Check the belt before it (its status tells you where it pulls from). |
| `idle - holds items no researched recipe uses` | You fed it something its recipes cannot use, or the recipe is not researched yet. Delete and rebuild to empty it, or research the recipe. |
| `idle - needs more ingredients for X (has 1/3 of …)` | The recipe needs several inputs; feed the missing one. |
| `output full - nothing takes … away` | Connect a belt out of it (to a depot, lab or another machine). |
| `no research selected - refuses all items` (lab) | Pick a research; labs only accept what it needs. |
| `waiting for 10 iron ingot` (lab) | Feed it those items. |
| belt `no output` / `no input` | The belt has nothing to push to / pull from. Place the building or use `connect`, which sets the belt directions explicitly. |
| belt `blocked - X does not accept …` | The target is full, or it is a lab that does not want that item. |
| `Locked: no land at …` | Complete milestones; the hatched area is locked. |
| `Cannot afford …` | Ship more through a depot; deleting buildings refunds them. |

Belts that share a source (one line to the depot, one to a lab) split its
output fairly, but a line that nobody drains will fill up and stop.

## Console cheat-sheet

```
craft <machine> <tier> - x y z      prod <item> - <tier> x y z       chest <slots> - - x y z
belt - <tier> - x y z               connect - <tier> - x1 y1 z1 x2 y2 z2
upgrade <tier> - - x y z            delete - - - x y z               inspect - - - x y z
wait <n> (prints layer 0)           tick <n>                         print <y>
progress  milestones  research [list|<id>|info <id>|queue|cancel|clear]  contracts  stockpile  guide
save <name>  load <name>  saves     stats   help [command]   exit
```

Arguments are positional; `-` fills a slot you do not use. In a campaign the
`baseTime` slots of `prod`/`belt`/`connect` are ignored (speeds come from
content and research).

## Keyboard (map)

Arrows pan · PageUp/PageDown layer · `+`/`-` zoom · Home fit · Space run/pause ·
Delete removes the selection · Esc back to Select · `1`–`9` tools ·
right-click: inspect, build more like this, upgrade, delete, connect from/to,
centre.
