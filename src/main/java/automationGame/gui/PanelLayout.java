package automationGame.gui;

/**
 * Where the main panels of the window are placed. Part of a {@link GuiStyle}
 * so that styles can experiment with button arrangements, not just colours.
 *
 * @param toolbar   NORTH or SOUTH
 * @param palette   WEST, EAST or SOUTH (tool buttons; SOUTH lays them out in a row)
 * @param inspector EAST or SOUTH (inspector + log)
 * @param compact   use short button captions (icons-as-text) to save space
 */
public record PanelLayout(Side toolbar, Side palette, Side inspector, boolean compact) {

    public enum Side { NORTH, SOUTH, EAST, WEST }

    public static final PanelLayout CLASSIC = new PanelLayout(Side.NORTH, Side.WEST, Side.SOUTH, false);
    public static final PanelLayout MIRRORED = new PanelLayout(Side.NORTH, Side.EAST, Side.SOUTH, false);
    public static final PanelLayout SIDEBAR = new PanelLayout(Side.NORTH, Side.WEST, Side.EAST, false);
    public static final PanelLayout SIDEBAR_RIGHT = new PanelLayout(Side.NORTH, Side.EAST, Side.EAST, false);
    public static final PanelLayout CONSOLE = new PanelLayout(Side.SOUTH, Side.SOUTH, Side.EAST, true);
    public static final PanelLayout DECK = new PanelLayout(Side.NORTH, Side.SOUTH, Side.EAST, true);
    public static final PanelLayout BOTTOM_HEAVY = new PanelLayout(Side.SOUTH, Side.WEST, Side.SOUTH, false);

    public PanelLayout {
        if (toolbar != Side.NORTH && toolbar != Side.SOUTH) {
            throw new IllegalArgumentException("toolbar must be NORTH or SOUTH");
        }
        if (palette == Side.NORTH) {
            throw new IllegalArgumentException("palette must be WEST, EAST or SOUTH");
        }
        if (inspector != Side.EAST && inspector != Side.SOUTH) {
            throw new IllegalArgumentException("inspector must be EAST or SOUTH");
        }
    }
}
