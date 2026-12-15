# The graphical interface

The GUI (`automationGame.gui`) is a Swing window that shows one horizontal
layer of the factory as a grid of information cells — the same information the
console `print` command shows, but clickable. Buildings are placed, inspected
and removed with the mouse; parameters are chosen from drop-downs, and the
only free-text field is an optional console line.

![All styles](screenshots/all-styles.png)

## The launcher

Before the game window opens, a launcher lists the progression packs
(bundled and from `progressions/`), describes the selected one and shows its
saves. *New campaign*, *Sandbox* and *Load save* start the game;
*Refresh* re-reads the folders (e.g. after creating a pack with the
progression editor). `--progression <id>` or `--load <file>` skip it.

![Launcher](screenshots/launcher.png)

## Using it

```
mvn exec:java                                  # GUI + console
mvn exec:java -Dexec.args="--style Blueprint"  # start in a given style
./build.sh run --style Neon
```

| Area | What it does |
|------|--------------|
| **Toolbar** | `Layer -` / `Layer +` move through the vertical layers (the label shows the current `y`). `Tick`, `x10`, `x100` advance the simulation; `Run`/`Pause` with the speed drop-down runs it continuously. `< > ^ v` pan, `Fit view` centres (and zooms out to show) the buildings of the layer, `-`/`+` zoom. `Ghost layers` shows faint outlines of the buildings one layer above (`+1`) and below (`-1`). `Save`/`Load` open a file chooser. `Style: …` cycles through the visual styles (Shift+click goes backwards). `?` prints the key help into the log. |
| **Tools** | One toggle button per tool. `Select` inspects, `Miner`/`Machine`/`Chest`/`Belt`/`Depot`/`Lab` place a building with the parameters in the **Options** drop-downs (in a campaign the hint shows the cost), `Connect` lays a belt line between two machines (click the source, then the target), `Delete` removes (and refunds). Belt and Delete also work by dragging across cells. |
| **Campaign** | Stockpile, current milestone with progress, the selected research and its progress (and queue), and the current contract. The drop-down lists the research that can be started; `Research` starts it (the button reads `Queue` while another one runs), `Guide` prints the rules to the log. In the sandbox the box just says so. |
| **Map** | Left-click applies the tool. Right-click opens a menu (inspect, build more like this, upgrade to the next tier, delete, connect from/to here, centre). With the Connect tool and a source chosen, hovering previews the belts (red = the path is blocked by a building or locked land). Hovering shows the cell summary in the status bar. Clicking a building with a placement tool selects it instead of failing. In a campaign, land that is not unlocked yet is dimmed and hatched. |
| **Inspector** | Inventories, belt links and a **Status** line that says what the building is doing or why it is idle. |
| **Inspector** | Inventories and belt links of the selected cell. |
| **Log** | Every command the GUI issued (in console syntax) and its result — so the GUI doubles as a tutorial for the console. The `>` field at the bottom accepts console commands directly. |
| **Status bar** | Tick count, current layer, hovered cell, active tool hint. |

Keyboard (when the map has focus): arrows pan, `PageUp`/`PageDown` change
layer, `+`/`-` zoom, `Home` fits the view, `Space` runs/pauses, `Delete`
removes the selected building, `Esc` returns to Select, digits `1`–`7` pick
tools. The mouse wheel zooms.

### Reading a cell

Every style shows the same facts per cell, drawn differently:

* **title** – type and tier: `furnace t1`, `miner t2`, `belt t1`, `chest`, `depot`, `lab t1`
* **lines** – for miners the item and output count, for crafters `I:n O:n` and
  the job progress or `idle`, for chests the item and slot counts, for belts
  the flow (`< >` = from the left to the right, `v ^` = from below to above)
  and the item on the belt
* **progress** – a bar, squares or `[####....]` depending on the style
* **colour** – miners green-ish, working crafters blue/cyan, idle crafters
  red-ish, chests and depots yellow/brown, labs like crafters, belts grey,
  unlinked belts red (each palette picks its own hues but keeps this mapping)

## Architecture

```
GameController      state + actions (layer, selection, tool, style, run timer, log);
                    all mutations go through CommandProcessor. No Swing types -> unit-testable.
  └─ Tool / Tools   what a click does; each tool owns its OptionsPanel (drop-downs)
GamePanel           composes toolbar, palette, FactoryView, inspector, log, status bar
                    according to the style's PanelLayout; re-built on style change
  └─ FactoryView    paints the grid via the style's CellRenderer; mouse/keyboard -> tools
GuiStyle            palette + fonts + cell size + CellRenderer + BorderKind + PanelLayout
  ├─ Palette        colours, including fill/ink per CellKind
  ├─ PanelLayout    where toolbar / palette / inspector go
  └─ CellRenderer   render/*Renderer: how one CellInfo is drawn
CellInfo            plain record describing a cell (kind, title, lines, progress, flow)
Styles              the catalogue of built-in styles
StyleGallery        headless tool that renders every style to docs/screenshots
```

Design rules that keep it extensible:

* Renderers and styles never touch game classes; they only see `CellInfo`.
  Adding a new building type means extending `CellInfo.of(...)` (and possibly
  `CellKind`) once, and every style picks it up.
* The GUI never mutates the world directly: tools build console command lines
  and run them through `GameController.run`, which logs them. New game
  commands automatically become available to new tools.
* Layout and looks are data (`GuiStyle`), not code paths. `GamePanel.rebuild()`
  is the only place that knows how to arrange panels, driven by `PanelLayout`.
* Everything except the `JFrame` works headless, so the GUI is covered by the
  JUnit suite (`src/test/java/automationGame/gui`), including painting every
  style and every cell kind into off-screen images.

### Adding a style

```java
public static final GuiStyle MY_STYLE = GuiStyle.builder("My Style")
        .description("one line for the log")
        .palette(Palette.builder()
                .background(...).grid(...).text(...).textDim(...)
                .panel(bg, fg).button(bg, fg).accent(bg, fg)
                .selection(...).hover(...).border(...)
                .cell(CellKind.PRODUCER, fill, ink)   // or .ink(kind, ink) for fill-less looks
                ...
                .build())
        .fonts(List.of("Preferred Font", "Fallback", ...))   // first installed wins, else Monospaced
        .fontSize(13).cellFontSize(12).cellSize(96)
        .renderer(Styles.BOX)                 // or ASCII, BLOCK, OUTLINE, HEAT, SCHEMATIC, COMPACT, CARD
        .border(BorderKind.LINE)              // LINE, DOUBLE, BEVEL, THICK, NONE
        .layout(PanelLayout.CLASSIC)          // or any new PanelLayout(toolbar, palette, inspector, compact)
        .grid(true).dashedGrid(false).uppercase(false)
        .build();
```

Add it to `Styles.ALL` and it appears in the Style button cycle and as a
`--style` argument. `existing.derive("name")` gives a builder pre-filled from
another style for quick variants.

### Adding a renderer

Implement `CellRenderer.paint(Graphics2D, CellInfo, Rectangle, GuiStyle, Flags)`
(see `render/BoxRenderer` for the simplest complete example, `render/Draw` for
text fitting, bars and flow arrows). The graphics context is clipped to the
cell and already carries the style's cell font. `StylesTest` automatically
paints every renderer used by a style with every cell kind at the minimum,
default and maximum cell size.

### Adding a tool

Extend `Tool` (or `Tools.PlaceTool` for "click an empty cell to place X")
and add it to `Tools.standard()`. The palette button, keyboard shortcut,
options card and status-bar hint come for free.

## The style experiments

Sixteen variations of looks and button arrangements were built and rendered
side by side with `StyleGallery`. Fifteen are kept as selectable styles; the
rejected one is listed at the end.

| # | Style | Idea | Renderer | Layout | Verdict |
|---|-------|------|----------|--------|---------|
| 1 | **Phosphor** | Green CRT terminal; the grid looks like the console `print` output with boxes. | ASCII | classic: tools left, inspector + log below | Default. Most faithful to the text origins, very readable. |
| 2 | **Amber** | Same idea in amber with double-line DOS frames; tools on the right for right-handed mouse users. | ASCII | mirrored | Kept – the mirrored arrangement is genuinely nicer for some. |
| 3 | **Paper** | Ink on off-white paper, outlined cells, typewriter font; tall sidebar inspector. | Outline | sidebar (tools left, inspector right) | Kept – the calmest light theme. |
| 4 | **Blueprint** | White lines on blueprint blue, dashed grid; all controls in a console strip along the bottom so the map is the whole top of the window. | Outline | console (toolbar + tools at the bottom, inspector right) | Kept – the bottom deck gives the map the most room. |
| 5 | **DOS Panel** | Blue/cyan text-mode file-manager colours; solid full-cell blocks, no grid. | Block | classic | Kept – loud but extremely legible; block cells read well from afar. |
| 6 | **Handheld** | Four-shade green handheld palette with a pixel font; tool deck below the map. | Block | deck (tools in a row under the map, inspector right) | Kept – the pixel font needed extra line spacing and a non-pixel font for text areas, both now part of the style system. |
| 7 | **Neon** | Dark synthwave palette; each cell is a tiny window with a neon title bar. | Card | mirrored | Kept – the title-bar card is the most "GUI-like" cell. |
| 8 | **Minimal** | Flat light theme, rounded cards, no frames at all – the control group for "not retro". | Box | sidebar | Kept – useful as a clean baseline and for screenshots. |
| 9 | **Reactor** | Dark dashboard where every cell fills from the bottom like a gauge (job progress, or fullness for chests). | Heat | bottom-heavy (toolbar below, inspector below) | Kept – lets you read the state of a whole factory at a glance. Text had to be forced to the light colour to stay readable on both halves of a cell. |
| 10 | **Schematic** | Engineering paper: machines as boxes, belts drawn purely as flow arrows with a dot for the carried item. | Schematic | sidebar | Kept – best for understanding belt routing; details live in the inspector. |
| 11 | **Overview** | Small 48 px cells with one big symbol (`P`, `M`, `C`, arrows), counts in the corners. | Compact | tools and inspector stacked in one right column | Kept – the only style that shows a large factory in one screen. |
| 12 | **Large Print** | High contrast, 128 px cells and 17 px text. | Box | mirrored | Kept – accessibility option; it exposed that the toolbar must wrap, which led to `WrapLayout`. |
| 13 | **Teletype** | Typewriter font on paper with ASCII cells, no frames, tool deck below. | ASCII | deck | Kept – light counterpart to Phosphor. |
| 14 | **Home Computer** | 8-bit home computer blue with chunky blocks and a pixel font, console strip at the bottom. | Block | console | Kept after darkening the belt colour (white on light purple was low contrast). |
| 15 | **Desktop 95** | Grey bevelled 90s desktop on a teal "wallpaper", cells as little windows. | Card | classic | Kept – the bevel border style and white text fields were added for it. |
| 16 | Monochrome | Pure black on white for printing / e-ink. | Outline | classic | **Dropped.** Without colour the cell kinds are only distinguishable by reading every title, which made the map much slower to scan. The printable idea is better served by the Paper style. |

Things learned along the way that are now fixed for every style: right-hand
panels must not be split panes (they collapsed to a few pixels), toolbars
must wrap, titles must fit a 96 px cell in a wide typewriter font
(`miner t2` + item line instead of `copper miner t2`), flow arrows belong
under the text, and pixel fonts need their own line spacing and must not be
used for paragraphs of text.

## Screenshots

`docs/screenshots/*.png` are generated headless:

```
./build.sh compile
java -Djava.awt.headless=true -p out/classes:lib/gson-2.11.0.jar \
     -m automationGame/automationGame.gui.StyleGallery docs/screenshots 1100 700
```
