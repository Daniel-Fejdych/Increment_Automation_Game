package automationGame;

import java.util.List;

/**
 * Observer of what happens inside a {@link Factory}. Every method has an
 * empty default so implementations only override what they care about.
 * <p>
 * This is the hook for anything that reacts to the simulation without being
 * part of it: statistics, milestones/quests, research, economies,
 * achievements, sound, ... Register with {@link Factory#addListener}.
 * Listeners are called on the thread that ticks or mutates the factory and
 * must return quickly.
 */
public interface FactoryListener {

    /** The factory advanced by one tick ({@code tick} is the new tick count). */
    default void onTick(Factory factory, long tick) {
    }

    default void onEntityAdded(Factory factory, WorldEntity entity) {
    }

    default void onEntityRemoved(Factory factory, WorldEntity entity) {
    }

    /** A producer created {@code amount} units of {@code item} in {@code state} in its output. */
    default void onItemProduced(Factory factory, ProducerMachine producer, Item item, ItemState state, int amount) {
    }

    /** A crafter finished {@code recipe}; {@code outputs} is what went into its output inventory. */
    default void onCraftCompleted(Factory factory, CrafterMachine crafter, Recipe recipe, List<ItemStack> outputs) {
    }

    /** A belt pushed one unit into {@code target}'s input inventory. */
    default void onItemDelivered(Factory factory, Belt belt, InventoryAccess target, ItemStack stack) {
    }

    /** A depot shipped {@code stack}: it was added to the stockpile and counts for goals. */
    default void onItemShipped(Factory factory, Depot depot, ItemStack stack) {
    }
}
