package automationGame.gui;

import java.awt.Color;
import java.util.EnumMap;
import java.util.Map;

/**
 * The colour set of a {@link GuiStyle}. Cell colours are looked up per
 * {@link CellKind}; everything else is for panels, buttons and text.
 */
public final class Palette {
    public final Color background;   // grid background
    public final Color grid;         // grid lines
    public final Color text;         // primary text on the grid
    public final Color textDim;      // secondary text (rulers, empty cells)
    public final Color panel;        // panel backgrounds
    public final Color panelText;    // panel text
    public final Color button;       // button background
    public final Color buttonText;   // button text
    public final Color accent;       // selected tool / active state
    public final Color accentText;
    public final Color selection;    // selected cell outline
    public final Color hover;        // hovered cell outline
    public final Color border;       // panel borders
    public final Color field;        // text area / text field background
    private final Map<CellKind, Color> fill = new EnumMap<>(CellKind.class);
    private final Map<CellKind, Color> ink = new EnumMap<>(CellKind.class);

    private Palette(Builder b) {
        background = b.background;
        grid = b.grid;
        text = b.text;
        textDim = b.textDim;
        panel = b.panel;
        panelText = b.panelText;
        button = b.button;
        buttonText = b.buttonText;
        accent = b.accent;
        accentText = b.accentText;
        selection = b.selection;
        hover = b.hover;
        border = b.border;
        field = b.field != null ? b.field : mix(b.panel, b.background, 0.5);
        fill.putAll(b.fill);
        ink.putAll(b.ink);
        // Depots look like chests and labs like crafters unless a palette says otherwise.
        if (fill.containsKey(CellKind.CHEST)) fill.putIfAbsent(CellKind.DEPOT, fill.get(CellKind.CHEST));
        if (ink.containsKey(CellKind.CHEST)) ink.putIfAbsent(CellKind.DEPOT, ink.get(CellKind.CHEST));
        if (fill.containsKey(CellKind.CRAFTER)) fill.putIfAbsent(CellKind.LAB, fill.get(CellKind.CRAFTER));
        if (ink.containsKey(CellKind.CRAFTER)) ink.putIfAbsent(CellKind.LAB, ink.get(CellKind.CRAFTER));
        for (CellKind k : CellKind.values()) {
            fill.putIfAbsent(k, background);
            ink.putIfAbsent(k, text);
        }
    }

    /** Background colour of a cell of the given kind. */
    public Color fill(CellKind kind) {
        return fill.get(kind);
    }

    /** Text / outline colour of a cell of the given kind. */
    public Color ink(CellKind kind) {
        return ink.get(kind);
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Mixes {@code a} towards {@code b} by {@code t} (0 = a, 1 = b). */
    public static Color mix(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    public static Color alpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, alpha)));
    }

    public static final class Builder {
        private Color background = Color.BLACK, grid = Color.DARK_GRAY, text = Color.WHITE, textDim = Color.GRAY;
        private Color panel = Color.BLACK, panelText = Color.WHITE, button = Color.DARK_GRAY, buttonText = Color.WHITE;
        private Color accent = Color.WHITE, accentText = Color.BLACK, selection = Color.WHITE, hover = Color.GRAY;
        private Color border = Color.GRAY;
        private Color field;
        private final Map<CellKind, Color> fill = new EnumMap<>(CellKind.class);
        private final Map<CellKind, Color> ink = new EnumMap<>(CellKind.class);

        public Builder background(Color c) { background = c; return this; }
        public Builder grid(Color c) { grid = c; return this; }
        public Builder text(Color c) { text = c; return this; }
        public Builder textDim(Color c) { textDim = c; return this; }
        public Builder panel(Color bg, Color fg) { panel = bg; panelText = fg; return this; }
        public Builder button(Color bg, Color fg) { button = bg; buttonText = fg; return this; }
        public Builder accent(Color bg, Color fg) { accent = bg; accentText = fg; return this; }
        public Builder selection(Color c) { selection = c; return this; }
        public Builder hover(Color c) { hover = c; return this; }
        public Builder border(Color c) { border = c; return this; }
        /** Background of text areas and fields (default: halfway between panel and grid background). */
        public Builder field(Color c) { field = c; return this; }

        /** Sets both the fill and the ink of a kind. */
        public Builder cell(CellKind kind, Color fill, Color ink) {
            this.fill.put(kind, fill);
            this.ink.put(kind, ink);
            return this;
        }

        /** Convenience for "ink only" styles: the fill is the grid background. */
        public Builder ink(CellKind kind, Color ink) {
            this.ink.put(kind, ink);
            return this;
        }

        public Palette build() {
            return new Palette(this);
        }
    }
}
