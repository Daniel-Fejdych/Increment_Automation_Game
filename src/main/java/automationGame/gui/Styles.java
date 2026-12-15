package automationGame.gui;

import static automationGame.gui.CellKind.BELT;
import static automationGame.gui.CellKind.BELT_DISCONNECTED;
import static automationGame.gui.CellKind.CHEST;
import static automationGame.gui.CellKind.CRAFTER;
import static automationGame.gui.CellKind.CRAFTER_IDLE;
import static automationGame.gui.CellKind.OTHER;
import static automationGame.gui.CellKind.PRODUCER;

import automationGame.gui.render.AsciiRenderer;
import automationGame.gui.render.BlockRenderer;
import automationGame.gui.render.BoxRenderer;
import automationGame.gui.render.CardRenderer;
import automationGame.gui.render.CompactRenderer;
import automationGame.gui.render.HeatRenderer;
import automationGame.gui.render.OutlineRenderer;
import automationGame.gui.render.SchematicRenderer;

import java.awt.Color;
import java.util.List;

/**
 * The built-in GUI styles. Each one is a different experiment in how the
 * factory grid and the controls can look; the user cycles through them with
 * the Style button. See {@code docs/GUI.md} for the design notes behind each.
 * <p>
 * To add a style, build a {@link GuiStyle} here and add it to {@link #ALL}.
 */
public final class Styles {
    private Styles() {}

    // Renderers are stateless and shared.
    public static final CellRenderer BOX = new BoxRenderer();
    public static final CellRenderer ASCII = new AsciiRenderer();
    public static final CellRenderer BLOCK = new BlockRenderer();
    public static final CellRenderer OUTLINE = new OutlineRenderer();
    public static final CellRenderer HEAT = new HeatRenderer();
    public static final CellRenderer SCHEMATIC = new SchematicRenderer();
    public static final CellRenderer COMPACT = new CompactRenderer();
    public static final CellRenderer CARD = new CardRenderer();

    private static final List<String> TERMINAL_FONTS = List.of("VT323", "Share Tech Mono", "IBM Plex Mono",
            "DejaVu Sans Mono", "Consolas", "Menlo", "Courier New");
    private static final List<String> PIXEL_FONTS = List.of("Press Start 2P", "Silkscreen", "Pixelify Sans", "Tiny5",
            "Courier New");
    private static final List<String> TYPEWRITER_FONTS = List.of("Cutive Mono", "Courier Prime", "Courier 10 Pitch",
            "Courier New", "Courier");
    private static final List<String> CLEAN_FONTS = List.of("JetBrains Mono", "Fira Mono", "Cascadia Mono",
            "IBM Plex Mono", "DejaVu Sans Mono", "Consolas", "Menlo");
    private static final List<String> TECH_FONTS = List.of("Share Tech Mono", "Space Mono", "DejaVu Sans Mono",
            "Consolas");

    /** Green-on-black CRT terminal; the closest thing to the console {@code print} command. */
    public static final GuiStyle PHOSPHOR = GuiStyle.builder("Phosphor")
            .description("Green CRT terminal, ASCII cells, tools left, log below")
            .palette(Palette.builder()
                    .background(c("#061006")).grid(c("#0f2a0f")).text(c("#4cff4c")).textDim(c("#1e6b1e"))
                    .panel(c("#071a07"), c("#4cff4c")).button(c("#0d2b0d"), c("#4cff4c"))
                    .accent(c("#4cff4c"), c("#061006")).selection(c("#ffffff")).hover(c("#9fff9f")).border(c("#2f8f2f"))
                    .ink(PRODUCER, c("#7dff7d")).ink(CRAFTER, c("#4cff4c")).ink(CRAFTER_IDLE, c("#2a9a2a"))
                    .ink(CHEST, c("#b8ffb8")).ink(BELT, c("#8cd98c")).ink(BELT_DISCONNECTED, c("#ff6b6b"))
                    .ink(OTHER, c("#4cff4c")).build())
            .fonts(TERMINAL_FONTS).fontSize(14).cellFontSize(14).cellSize(96)
            .renderer(ASCII).border(BorderKind.LINE).layout(PanelLayout.CLASSIC)
            .grid(true).dashedGrid(false).uppercase(true)
            .build();

    /** Amber monochrome terminal with double-line DOS frames; tools on the right. */
    public static final GuiStyle AMBER = GuiStyle.builder("Amber")
            .description("Amber terminal, double frames, tools right, log below")
            .palette(Palette.builder()
                    .background(c("#120c02")).grid(c("#2e2008")).text(c("#ffb000")).textDim(c("#7a5400"))
                    .panel(c("#1a1204"), c("#ffb000")).button(c("#2e2008"), c("#ffb000"))
                    .accent(c("#ffb000"), c("#120c02")).selection(c("#ffffff")).hover(c("#ffd466")).border(c("#a87300"))
                    .ink(PRODUCER, c("#ffd466")).ink(CRAFTER, c("#ffb000")).ink(CRAFTER_IDLE, c("#a87300"))
                    .ink(CHEST, c("#ffe3a3")).ink(BELT, c("#d99a00")).ink(BELT_DISCONNECTED, c("#ff5c5c"))
                    .ink(OTHER, c("#ffb000")).build())
            .fonts(TERMINAL_FONTS).fontSize(14).cellFontSize(14).cellSize(96)
            .renderer(ASCII).border(BorderKind.DOUBLE).layout(PanelLayout.MIRRORED)
            .grid(true).dashedGrid(false).uppercase(true)
            .build();

    /** Ink on off-white paper with outlined cells; inspector as a right sidebar. */
    public static final GuiStyle PAPER = GuiStyle.builder("Paper")
            .description("Ink on paper, outlined cells, sidebar inspector")
            .palette(Palette.builder()
                    .background(c("#f6f1e3")).grid(c("#d9d2bf")).text(c("#2b2a26")).textDim(c("#9a948a"))
                    .panel(c("#ece6d5"), c("#2b2a26")).button(c("#e2dcc9"), c("#2b2a26"))
                    .accent(c("#2b2a26"), c("#f6f1e3")).selection(c("#2b2a26")).hover(c("#8a3b2b")).border(c("#6b665a"))
                    .cell(PRODUCER, c("#dcefd3"), c("#2f6b2f")).cell(CRAFTER, c("#d7e7f2"), c("#1f4f73"))
                    .cell(CRAFTER_IDLE, c("#f3e2dc"), c("#8a3b2b")).cell(CHEST, c("#efe6c8"), c("#6b5513"))
                    .cell(BELT, c("#ffffff"), c("#555555")).cell(BELT_DISCONNECTED, c("#ffffff"), c("#b33333"))
                    .cell(OTHER, c("#ffffff"), c("#2b2a26")).build())
            .fonts(TYPEWRITER_FONTS).fontSize(14).cellFontSize(12).cellSize(96)
            .renderer(OUTLINE).border(BorderKind.LINE).layout(PanelLayout.SIDEBAR)
            .grid(true).dashedGrid(false).uppercase(false)
            .build();

    /** White lines on blueprint blue with a dashed grid; console-style bottom toolbar. */
    public static final GuiStyle BLUEPRINT = GuiStyle.builder("Blueprint")
            .description("Blueprint blue, dashed grid, controls along the bottom")
            .palette(Palette.builder()
                    .background(c("#123a6e")).grid(c("#2a5390")).text(c("#e8f0ff")).textDim(c("#7fa3d8"))
                    .panel(c("#0e2d57"), c("#e8f0ff")).button(c("#1a4380"), c("#e8f0ff"))
                    .accent(c("#e8f0ff"), c("#123a6e")).selection(c("#ffffff")).hover(c("#ffe08a")).border(c("#7fa3d8"))
                    .ink(PRODUCER, c("#9ff0a0")).ink(CRAFTER, c("#ffffff")).ink(CRAFTER_IDLE, c("#c9d4e8"))
                    .ink(CHEST, c("#ffe08a")).ink(BELT, c("#bcd4ff")).ink(BELT_DISCONNECTED, c("#ff9b9b"))
                    .ink(OTHER, c("#e8f0ff")).build())
            .fonts(TECH_FONTS).fontSize(13).cellFontSize(13).cellSize(96)
            .renderer(OUTLINE).border(BorderKind.LINE).layout(PanelLayout.CONSOLE)
            .grid(true).dashedGrid(true).uppercase(true)
            .build();

    /** Blue-and-cyan text-mode file manager look with solid block cells. */
    public static final GuiStyle DOS = GuiStyle.builder("DOS Panel")
            .description("Text-mode file manager colours, solid block cells")
            .palette(Palette.builder()
                    .background(c("#0000aa")).grid(c("#2222bb")).text(c("#ffffff")).textDim(c("#5555ff"))
                    .panel(c("#0000aa"), c("#55ffff")).button(c("#00aaaa"), c("#000000"))
                    .accent(c("#aaaaaa"), c("#000000")).selection(c("#ffff55")).hover(c("#ffffff")).border(c("#55ffff"))
                    .cell(PRODUCER, c("#00aa00"), c("#ffffff")).cell(CRAFTER, c("#00aaaa"), c("#000000"))
                    .cell(CRAFTER_IDLE, c("#aa0000"), c("#ffffff")).cell(CHEST, c("#aa5500"), c("#ffffff"))
                    .cell(BELT, c("#aaaaaa"), c("#000000")).cell(BELT_DISCONNECTED, c("#aa0000"), c("#ffff55"))
                    .cell(OTHER, c("#aaaaaa"), c("#000000")).build())
            .fonts(List.of("Perfect DOS VGA 437", "Px437 IBM VGA8", "IBM Plex Mono", "DejaVu Sans Mono", "Courier New"))
            .fontSize(14).cellFontSize(13).cellSize(96)
            .renderer(BLOCK).border(BorderKind.DOUBLE).layout(PanelLayout.CLASSIC)
            .grid(false).dashedGrid(false).uppercase(true)
            .build();

    /** Four-shade green handheld palette, pixel font, big cells, tool deck at the bottom. */
    public static final GuiStyle GAMEBOY = GuiStyle.builder("Handheld")
            .description("Four-shade green handheld palette, pixel font, tool deck at the bottom")
            .palette(Palette.builder()
                    .background(c("#9bbc0f")).grid(c("#8bac0f")).text(c("#0f380f")).textDim(c("#306230"))
                    .panel(c("#8bac0f"), c("#0f380f")).button(c("#9bbc0f"), c("#0f380f"))
                    .accent(c("#0f380f"), c("#9bbc0f")).selection(c("#0f380f")).hover(c("#306230")).border(c("#0f380f"))
                    .cell(PRODUCER, c("#306230"), c("#9bbc0f")).cell(CRAFTER, c("#0f380f"), c("#9bbc0f"))
                    .cell(CRAFTER_IDLE, c("#8bac0f"), c("#0f380f")).cell(CHEST, c("#306230"), c("#9bbc0f"))
                    .cell(BELT, c("#8bac0f"), c("#0f380f")).cell(BELT_DISCONNECTED, c("#8bac0f"), c("#306230"))
                    .cell(OTHER, c("#8bac0f"), c("#0f380f")).build())
            .fonts(PIXEL_FONTS).textFonts(TERMINAL_FONTS).fontSize(9).cellFontSize(8).cellSize(104)
            .renderer(BLOCK).border(BorderKind.THICK).layout(PanelLayout.DECK)
            .grid(true).dashedGrid(false).uppercase(true)
            .build();

    /** Dark synthwave palette with neon-coloured window cards. */
    public static final GuiStyle NEON = GuiStyle.builder("Neon")
            .description("Dark synthwave palette, window-card cells, tools right")
            .palette(Palette.builder()
                    .background(c("#0d0b1a")).grid(c("#1c1838")).text(c("#f4f0ff")).textDim(c("#5a4f8a"))
                    .panel(c("#14112a"), c("#d8ccff")).button(c("#221c47"), c("#d8ccff"))
                    .accent(c("#ff3df0"), c("#0d0b1a")).selection(c("#ffffff")).hover(c("#ff3df0")).border(c("#6b4fd6"))
                    .cell(PRODUCER, c("#0d2a22"), c("#3dffc8")).cell(CRAFTER, c("#0e1f3a"), c("#3dd6ff"))
                    .cell(CRAFTER_IDLE, c("#2a0d1f"), c("#ff6bd6")).cell(CHEST, c("#2a220d"), c("#ffd93d"))
                    .cell(BELT, c("#1a1530"), c("#b39dff")).cell(BELT_DISCONNECTED, c("#2a0d0d"), c("#ff4d4d"))
                    .cell(OTHER, c("#1a1530"), c("#f4f0ff")).build())
            .fonts(TECH_FONTS).fontSize(13).cellFontSize(12).cellSize(96)
            .renderer(CARD).border(BorderKind.LINE).layout(PanelLayout.MIRRORED)
            .grid(true).dashedGrid(false).uppercase(true)
            .build();

    /** Flat light theme without frames; the "modern" control. */
    public static final GuiStyle MINIMAL = GuiStyle.builder("Minimal")
            .description("Flat light theme, rounded cards, no frames")
            .palette(Palette.builder()
                    .background(c("#fafafa")).grid(c("#e6e6e6")).text(c("#222222")).textDim(c("#aaaaaa"))
                    .panel(c("#f0f0f0"), c("#222222")).button(c("#ffffff"), c("#222222"))
                    .accent(c("#222222"), c("#ffffff")).selection(c("#222222")).hover(c("#1565c0")).border(c("#cfcfcf"))
                    .field(c("#ffffff"))
                    .cell(PRODUCER, c("#e3f4e1"), c("#2e7d32")).cell(CRAFTER, c("#e1ecf7"), c("#1565c0"))
                    .cell(CRAFTER_IDLE, c("#f7e6e1"), c("#c62828")).cell(CHEST, c("#f7f0dc"), c("#8d6e00"))
                    .cell(BELT, c("#f2f2f2"), c("#616161")).cell(BELT_DISCONNECTED, c("#fdecea"), c("#d32f2f"))
                    .cell(OTHER, c("#f2f2f2"), c("#222222")).build())
            .fonts(CLEAN_FONTS).fontSize(13).cellFontSize(12).cellSize(96)
            .renderer(BOX).border(BorderKind.NONE).layout(PanelLayout.SIDEBAR)
            .grid(true).dashedGrid(false).uppercase(false)
            .build();

    /** Dark dashboard where every cell is a gauge that fills with progress. */
    public static final GuiStyle REACTOR = GuiStyle.builder("Reactor")
            .description("Dark dashboard, cells fill up like gauges, controls along the bottom")
            .palette(Palette.builder()
                    .background(c("#101418")).grid(c("#1e262e")).text(c("#e6edf3")).textDim(c("#4b5560"))
                    .panel(c("#161b22"), c("#e6edf3")).button(c("#21262d"), c("#c9d1d9"))
                    .accent(c("#f78166"), c("#101418")).selection(c("#ffffff")).hover(c("#f78166")).border(c("#30363d"))
                    .cell(PRODUCER, c("#2ea043"), c("#dfffe0")).cell(CRAFTER, c("#388bfd"), c("#eaf3ff"))
                    .cell(CRAFTER_IDLE, c("#6e7681"), c("#f0f6fc")).cell(CHEST, c("#d29922"), c("#fff8e0"))
                    .cell(BELT, c("#57606a"), c("#e6edf3")).cell(BELT_DISCONNECTED, c("#f85149"), c("#ffffff"))
                    .cell(OTHER, c("#57606a"), c("#e6edf3")).build())
            .fonts(CLEAN_FONTS).fontSize(13).cellFontSize(12).cellSize(96)
            .renderer(HEAT).border(BorderKind.LINE).layout(PanelLayout.BOTTOM_HEAVY)
            .grid(true).dashedGrid(false).uppercase(false)
            .build();

    /** Engineering-paper schematic: boxes and arrows, little text. */
    public static final GuiStyle SCHEMATIC_STYLE = GuiStyle.builder("Schematic")
            .description("Engineering paper, boxes and flow arrows, details in the inspector")
            .palette(Palette.builder()
                    .background(c("#fbfbf5")).grid(c("#dcdccc")).text(c("#1b1b1b")).textDim(c("#a0a090"))
                    .panel(c("#ecece0"), c("#1b1b1b")).button(c("#f5f5ea"), c("#1b1b1b"))
                    .accent(c("#1b1b1b"), c("#fbfbf5")).selection(c("#1b1b1b")).hover(c("#1f4d8a")).border(c("#8a8a78"))
                    .cell(PRODUCER, c("#e0f0d8"), c("#2a6b1f")).cell(CRAFTER, c("#dde8f5"), c("#1f4d8a"))
                    .cell(CRAFTER_IDLE, c("#f5e4dd"), c("#8a2f1f")).cell(CHEST, c("#f5efd4"), c("#7a5d0f"))
                    .cell(BELT, c("#c8d4e8"), c("#1f4d8a")).cell(BELT_DISCONNECTED, c("#f5d4d4"), c("#b03030"))
                    .cell(OTHER, c("#eeeeee"), c("#1b1b1b")).build())
            .fonts(CLEAN_FONTS).fontSize(13).cellFontSize(10).cellSize(80)
            .renderer(SCHEMATIC).border(BorderKind.LINE).layout(PanelLayout.SIDEBAR)
            .grid(true).dashedGrid(false).uppercase(false)
            .build();

    /** Small cells with one big symbol each, for overviewing large factories. */
    public static final GuiStyle OVERVIEW = GuiStyle.builder("Overview")
            .description("Small symbol-only cells for large factories, everything on the right")
            .palette(Palette.builder()
                    .background(c("#1b1f24")).grid(c("#2a3038")).text(c("#e0e6ec")).textDim(c("#4a525c"))
                    .panel(c("#20252b"), c("#e0e6ec")).button(c("#2b323a"), c("#e0e6ec"))
                    .accent(c("#4fd1c5"), c("#1b1f24")).selection(c("#ffffff")).hover(c("#4fd1c5")).border(c("#3a424c"))
                    .cell(PRODUCER, c("#1f4d3a"), c("#6ee7b7")).cell(CRAFTER, c("#1e3a5f"), c("#7cc4ff"))
                    .cell(CRAFTER_IDLE, c("#4a2a2a"), c("#ff9f9f")).cell(CHEST, c("#4d3f1f"), c("#ffd479"))
                    .cell(BELT, c("#2a3442"), c("#b6c2cf")).cell(BELT_DISCONNECTED, c("#4a2a2a"), c("#ff6b6b"))
                    .cell(OTHER, c("#2a3442"), c("#e0e6ec")).build())
            .fonts(CLEAN_FONTS).fontSize(12).cellFontSize(10).cellSize(48)
            .renderer(COMPACT).border(BorderKind.LINE).layout(PanelLayout.SIDEBAR_RIGHT)
            .grid(true).dashedGrid(false).uppercase(false)
            .build();

    /** High-contrast, big cells and big text. */
    public static final GuiStyle LARGE_PRINT = GuiStyle.builder("Large Print")
            .description("High contrast, large cells and text")
            .palette(Palette.builder()
                    .background(c("#000000")).grid(c("#333333")).text(c("#ffffff")).textDim(c("#777777"))
                    .panel(c("#111111"), c("#ffffff")).button(c("#222222"), c("#ffffff"))
                    .accent(c("#ffeb3b"), c("#000000")).selection(c("#ffeb3b")).hover(c("#ffffff")).border(c("#888888"))
                    .cell(PRODUCER, c("#003300"), c("#66ff66")).cell(CRAFTER, c("#001a33"), c("#66ccff"))
                    .cell(CRAFTER_IDLE, c("#330000"), c("#ff6666")).cell(CHEST, c("#332b00"), c("#ffd966"))
                    .cell(BELT, c("#222222"), c("#dddddd")).cell(BELT_DISCONNECTED, c("#330000"), c("#ff4444"))
                    .cell(OTHER, c("#222222"), c("#ffffff")).build())
            .fonts(CLEAN_FONTS).fontSize(17).cellFontSize(15).cellSize(128)
            .renderer(BOX).border(BorderKind.THICK).layout(PanelLayout.MIRRORED)
            .grid(true).dashedGrid(false).uppercase(false)
            .build();

    /** Typewriter on paper with ASCII cells and the tool deck at the bottom. */
    public static final GuiStyle TELETYPE = GuiStyle.builder("Teletype")
            .description("Typewriter on paper, ASCII cells, tool deck at the bottom")
            .palette(Palette.builder()
                    .background(c("#f4efe6")).grid(c("#e2dbcd")).text(c("#3a3530")).textDim(c("#b5ad9f"))
                    .panel(c("#e9e2d6"), c("#3a3530")).button(c("#ddd5c6"), c("#3a3530"))
                    .accent(c("#3a3530"), c("#f4efe6")).selection(c("#3a3530")).hover(c("#a83232")).border(c("#7c7468"))
                    .ink(PRODUCER, c("#2f5d2f")).ink(CRAFTER, c("#2f4b6e")).ink(CRAFTER_IDLE, c("#8b4a3b"))
                    .ink(CHEST, c("#6e5a1f")).ink(BELT, c("#4a4a4a")).ink(BELT_DISCONNECTED, c("#a83232"))
                    .ink(OTHER, c("#3a3530")).build())
            .fonts(TYPEWRITER_FONTS).fontSize(14).cellFontSize(13).cellSize(96)
            .renderer(ASCII).border(BorderKind.NONE).layout(PanelLayout.DECK)
            .grid(true).dashedGrid(false).uppercase(false)
            .build();

    /** 8-bit home computer: blue screen, light-blue text, chunky blocks. */
    public static final GuiStyle C64 = GuiStyle.builder("Home Computer")
            .description("8-bit home computer blue, chunky blocks, controls along the bottom")
            .palette(Palette.builder()
                    .background(c("#40318d")).grid(c("#4e3fa3")).text(c("#a59cdf")).textDim(c("#6a5fb8"))
                    .panel(c("#40318d"), c("#a59cdf")).button(c("#7869c4"), c("#40318d"))
                    .accent(c("#ffffff"), c("#40318d")).selection(c("#ffffff")).hover(c("#bfce72")).border(c("#7869c4"))
                    .cell(PRODUCER, c("#5cab5e"), c("#000000")).cell(CRAFTER, c("#7abfc7"), c("#000000"))
                    .cell(CRAFTER_IDLE, c("#9f4e44"), c("#ffffff")).cell(CHEST, c("#bfce72"), c("#000000"))
                    .cell(BELT, c("#4e3fa3"), c("#ffffff")).cell(BELT_DISCONNECTED, c("#9f4e44"), c("#ffffff"))
                    .cell(OTHER, c("#4e3fa3"), c("#ffffff")).build())
            .fonts(PIXEL_FONTS).textFonts(TERMINAL_FONTS).fontSize(9).cellFontSize(8).cellSize(104)
            .renderer(BLOCK).border(BorderKind.THICK).layout(PanelLayout.CONSOLE)
            .grid(false).dashedGrid(false).uppercase(true)
            .build();

    /** Bevelled grey 90s desktop with a teal "wallpaper" grid and window cells. */
    public static final GuiStyle DESKTOP95 = GuiStyle.builder("Desktop 95")
            .description("Bevelled grey 90s desktop, teal wallpaper, window cells")
            .palette(Palette.builder()
                    .background(c("#008080")).grid(c("#00a0a0")).text(c("#ffffff")).textDim(c("#b0e0e0"))
                    .panel(c("#c0c0c0"), c("#000000")).button(c("#c0c0c0"), c("#000000"))
                    .accent(c("#000080"), c("#ffffff")).selection(c("#ffffff")).hover(c("#ffff00")).border(c("#808080"))
                    .field(c("#ffffff"))
                    .cell(PRODUCER, c("#e0ffe0"), c("#008000")).cell(CRAFTER, c("#e0e0ff"), c("#000080"))
                    .cell(CRAFTER_IDLE, c("#ffe0e0"), c("#800000")).cell(CHEST, c("#ffffe0"), c("#808000"))
                    .cell(BELT, c("#e8e8e8"), c("#404040")).cell(BELT_DISCONNECTED, c("#ffe0e0"), c("#ff0000"))
                    .cell(OTHER, c("#e8e8e8"), c("#000000")).build())
            .fonts(List.of("IBM Plex Mono", "DejaVu Sans Mono", "Consolas", "Courier New"))
            .fontSize(13).cellFontSize(12).cellSize(96)
            .renderer(CARD).border(BorderKind.BEVEL).layout(PanelLayout.CLASSIC)
            .grid(true).dashedGrid(false).uppercase(false)
            .build();

    /** All selectable styles, in the order the Style button cycles through them. */
    public static final List<GuiStyle> ALL = List.of(
            PHOSPHOR, AMBER, PAPER, BLUEPRINT, DOS, GAMEBOY, NEON, MINIMAL,
            REACTOR, SCHEMATIC_STYLE, OVERVIEW, LARGE_PRINT, TELETYPE, C64, DESKTOP95);

    public static final GuiStyle DEFAULT = PHOSPHOR;

    /** Finds a style by (case-insensitive) name, or {@code null}. */
    public static GuiStyle byName(String name) {
        if (name == null) return null;
        for (GuiStyle s : ALL) {
            if (s.name().equalsIgnoreCase(name.trim())) return s;
        }
        return null;
    }

    /** The style after {@code current} in {@link #ALL}, wrapping around. */
    public static GuiStyle next(GuiStyle current, int step) {
        int i = current == null ? -1 : ALL.indexOf(current);
        int n = ALL.size();
        return ALL.get(((i < 0 ? 0 : i + step) % n + n) % n);
    }

    static Color c(String hex) {
        return Color.decode(hex);
    }
}
