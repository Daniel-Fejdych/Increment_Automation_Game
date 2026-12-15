package automationGame;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Fan-out of {@link FactoryListener} callbacks, owned by a {@link Factory}
 * and handed to the machines and belts it contains so they can report what
 * they do. Entities that are not in a factory use {@link #NONE}.
 */
public final class FactoryEvents {

    /** Sink for entities that are not (yet) part of a factory: drops everything. */
    public static final FactoryEvents NONE = new FactoryEvents(null);

    private final Factory factory;
    private final List<FactoryListener> listeners = new CopyOnWriteArrayList<>();

    FactoryEvents(Factory factory) {
        this.factory = factory;
    }

    public void addListener(FactoryListener l) {
        if (this != NONE && l != null) listeners.add(l);
    }

    public void removeListener(FactoryListener l) {
        listeners.remove(l);
    }

    public boolean hasListeners() {
        return !listeners.isEmpty();
    }

    void tick(long tick) {
        for (FactoryListener l : listeners) l.onTick(factory, tick);
    }

    void entityAdded(WorldEntity e) {
        for (FactoryListener l : listeners) l.onEntityAdded(factory, e);
    }

    void entityRemoved(WorldEntity e) {
        for (FactoryListener l : listeners) l.onEntityRemoved(factory, e);
    }

    void itemProduced(ProducerMachine producer, Item item, ItemState state, int amount) {
        for (FactoryListener l : listeners) l.onItemProduced(factory, producer, item, state, amount);
    }

    void craftCompleted(CrafterMachine crafter, Recipe recipe, List<ItemStack> outputs) {
        for (FactoryListener l : listeners) l.onCraftCompleted(factory, crafter, recipe, outputs);
    }

    void itemDelivered(Belt belt, InventoryAccess target, ItemStack stack) {
        for (FactoryListener l : listeners) l.onItemDelivered(factory, belt, target, stack);
    }

    void itemShipped(Depot depot, ItemStack stack) {
        for (FactoryListener l : listeners) l.onItemShipped(factory, depot, stack);
    }
}
