package automationGame.gui;

import java.awt.Font;
import java.util.List;

/**
 * A complete visual style: colours, fonts, cell renderer, frame style and
 * panel arrangement. Styles are immutable and built with {@link #builder};
 * see {@link Styles} for the built-in ones and {@code docs/GUI.md} for how to
 * add your own.
 */
public final class GuiStyle {
    private final String name;
    private final String description;
    private final Palette palette;
    private final List<String> fontFamilies;
    private final List<String> textFontFamilies;
    private final int fontSize;
    private final int cellFontSize;
    private final int cellSize;
    private final CellRenderer renderer;
    private final BorderKind border;
    private final PanelLayout layout;
    private final boolean showGrid;
    private final boolean dashedGrid;
    private final boolean uppercase;

    private GuiStyle(Builder b) {
        if (b.name == null || b.name.isBlank()) throw new IllegalArgumentException("Style name must not be blank");
        if (b.palette == null || b.renderer == null || b.layout == null || b.border == null) {
            throw new IllegalArgumentException("Style '" + b.name + "' is missing a part");
        }
        if (b.cellSize < FactoryView.MIN_CELL) throw new IllegalArgumentException("Cell size too small for " + b.name);
        name = b.name;
        description = b.description == null ? "" : b.description;
        palette = b.palette;
        fontFamilies = List.copyOf(b.fontFamilies);
        textFontFamilies = b.textFontFamilies == null ? fontFamilies : List.copyOf(b.textFontFamilies);
        fontSize = b.fontSize;
        cellFontSize = b.cellFontSize;
        cellSize = b.cellSize;
        renderer = b.renderer;
        border = b.border;
        layout = b.layout;
        showGrid = b.showGrid;
        dashedGrid = b.dashedGrid;
        uppercase = b.uppercase;
    }

    public static Builder builder(String name) {
        return new Builder(name);
    }

    /** A builder pre-filled with this style's settings, for deriving variants. */
    public Builder derive(String newName) {
        Builder b = new Builder(newName);
        b.description = description;
        b.palette = palette;
        b.fontFamilies = fontFamilies;
        b.textFontFamilies = textFontFamilies;
        b.fontSize = fontSize;
        b.cellFontSize = cellFontSize;
        b.cellSize = cellSize;
        b.renderer = renderer;
        b.border = border;
        b.layout = layout;
        b.showGrid = showGrid;
        b.dashedGrid = dashedGrid;
        b.uppercase = uppercase;
        return b;
    }

    /** Shown on the style button. */
    public String name() {
        return name;
    }

    /** One line shown in the log when the style is selected. */
    public String description() {
        return description;
    }

    public Palette palette() {
        return palette;
    }

    /** Preferred font families for buttons, labels and cells; first installed wins, else Monospaced. */
    public List<String> fontFamilies() {
        return fontFamilies;
    }

    /** Preferred font families for the inspector/log text areas (pixel fonts read badly there). */
    public List<String> textFontFamilies() {
        return textFontFamilies;
    }

    public int fontSize() {
        return fontSize;
    }

    public int cellFontSize() {
        return cellFontSize;
    }

    /** Default cell size in pixels; the user can zoom. */
    public int cellSize() {
        return cellSize;
    }

    public CellRenderer renderer() {
        return renderer;
    }

    public BorderKind border() {
        return border;
    }

    public PanelLayout layout() {
        return layout;
    }

    public boolean showGrid() {
        return showGrid;
    }

    public boolean dashedGrid() {
        return dashedGrid;
    }

    /** Render panel titles and button captions in upper case. */
    public boolean uppercase() {
        return uppercase;
    }

    /** The panel/button font, resolved against the fonts installed on this machine. */
    public Font uiFont() {
        return Ui.pickFont(fontFamilies, Font.PLAIN, fontSize);
    }

    /** The font for multi-line text areas. */
    public Font textFont() {
        return Ui.pickFont(textFontFamilies, Font.PLAIN, Math.max(11, fontSize));
    }

    /** The font used inside cells; scaled with the zoomed cell size. */
    public Font cellFont(int actualCellSize) {
        double scale = actualCellSize / (double) cellSize;
        int size = (int) Math.max(7, Math.round(cellFontSize * scale));
        return Ui.pickFont(fontFamilies, Font.PLAIN, size);
    }

    public Font titleFont() {
        return Ui.pickFont(fontFamilies, Font.BOLD, fontSize);
    }

    /** Applies the style's text casing to a caption. */
    public String caption(String text) {
        return uppercase ? text.toUpperCase() : text;
    }

    @Override
    public String toString() {
        return name;
    }

    public static final class Builder {
        private final String name;
        private String description = "";
        private Palette palette;
        private List<String> fontFamilies = List.of();
        private List<String> textFontFamilies;
        private int fontSize = 13;
        private int cellFontSize = 12;
        private int cellSize = 96;
        private CellRenderer renderer;
        private BorderKind border = BorderKind.LINE;
        private PanelLayout layout = PanelLayout.CLASSIC;
        private boolean showGrid = true;
        private boolean dashedGrid = false;
        private boolean uppercase = false;

        private Builder(String name) {
            this.name = name;
        }

        public Builder description(String d) { description = d; return this; }
        public Builder palette(Palette p) { palette = p; return this; }
        public Builder fonts(List<String> families) { fontFamilies = families; return this; }
        public Builder textFonts(List<String> families) { textFontFamilies = families; return this; }
        public Builder fontSize(int size) { fontSize = size; return this; }
        public Builder cellFontSize(int size) { cellFontSize = size; return this; }
        public Builder cellSize(int px) { cellSize = px; return this; }
        public Builder renderer(CellRenderer r) { renderer = r; return this; }
        public Builder border(BorderKind b) { border = b; return this; }
        public Builder layout(PanelLayout l) { layout = l; return this; }
        public Builder grid(boolean show) { showGrid = show; return this; }
        public Builder dashedGrid(boolean dashed) { dashedGrid = dashed; return this; }
        public Builder uppercase(boolean upper) { uppercase = upper; return this; }

        public GuiStyle build() {
            return new GuiStyle(this);
        }
    }
}
