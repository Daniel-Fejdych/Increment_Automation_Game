package automationGame.gui;

/** How panels and buttons are framed in a {@link GuiStyle}. */
public enum BorderKind {
    /** Single thin line. */
    LINE,
    /** Two thin lines with a gap, like DOS text-mode windows. */
    DOUBLE,
    /** Raised 3D bevel, like 90s desktop toolkits. */
    BEVEL,
    /** Thick flat line. */
    THICK,
    /** No visible frame, just padding. */
    NONE
}
