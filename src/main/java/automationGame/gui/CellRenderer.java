package automationGame.gui;

import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Draws one grid cell. Implementations are stateless and shared between
 * styles; a {@link GuiStyle} picks one and supplies the palette and font.
 */
public interface CellRenderer {

    /** Per-cell decoration state supplied by the view. */
    record Flags(boolean selected, boolean hovered, boolean connectSource, boolean ghost) {
        public static final Flags NONE = new Flags(false, false, false, false);
    }

    /**
     * Paints {@code cell} into {@code bounds}. The graphics context is already
     * clipped to the cell and uses the style's cell font.
     */
    void paint(Graphics2D g, CellInfo cell, Rectangle bounds, GuiStyle style, Flags flags);

    /** Short identifier used in the style description and tests. */
    String id();
}
