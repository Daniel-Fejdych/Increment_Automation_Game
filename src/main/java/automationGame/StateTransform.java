package automationGame;

/**
 * Describes a recipe that changes the {@link ItemState} of its input (e.g.
 * ORE -> INGOT) while keeping the item type, so one recipe can serve every
 * item that supports both states.
 */
public class StateTransform {
    private final ItemState from;
    private final ItemState to;

    public StateTransform(ItemState from, ItemState to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("State transform states must not be null");
        }
        this.from = from;
        this.to = to;
    }

    public ItemState getFrom() {
        return from;
    }

    public ItemState getTo() {
        return to;
    }

    @Override
    public String toString() {
        return from + " -> " + to;
    }
}
