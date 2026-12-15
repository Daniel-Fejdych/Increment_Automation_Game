package automationGame;

/**
 * Minimal single-item transfer protocol used by {@link Belt}s to move items
 * between inventories one unit at a time.
 */
public interface ItemHandler {
    boolean canExtract();

    /** Removes and returns one unit, or {@code null} if nothing could be extracted. */
    ItemStack extractOne();

    boolean canInsert(ItemStack stack);

    /** Inserts one unit of {@code stack}'s kind; returns {@code false} if it did not fit. */
    boolean insertOne(ItemStack stack);
}
