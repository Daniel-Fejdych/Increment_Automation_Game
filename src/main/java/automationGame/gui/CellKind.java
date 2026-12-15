package automationGame.gui;

/**
 * The visual category of a grid cell. Styles map each kind to colours, so
 * renderers never need to know about concrete game classes.
 */
public enum CellKind {
    EMPTY,
    PRODUCER,
    CRAFTER,
    CRAFTER_IDLE,
    CHEST,
    /** Shipping depot: everything delivered here leaves the factory and counts for goals. */
    DEPOT,
    /** Research lab. */
    LAB,
    BELT,
    BELT_DISCONNECTED,
    OTHER
}
