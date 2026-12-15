package automationGame;

/**
 * A quantity of a single {@link Item} in a single {@link ItemState}.
 * <p>
 * Stacks are mutable: inventories grow and shrink them in place. A stack never
 * holds a negative quantity, and an item can only be stacked in a state it
 * supports (see {@link Item#supportsState(ItemState)}).
 */
public class ItemStack {
    private final Item item;
    private ItemState state;
    private int quantity;

    public ItemStack(Item item, ItemState state, int quantity) {
        if (item == null) {
            throw new IllegalArgumentException("Item must not be null");
        }
        if (!item.supportsState(state)) {
            throw new IllegalArgumentException(
                    "Invalid state " + state + " for item '" + item.getId() + "'");
        }
        if (quantity < 0) {
            throw new IllegalArgumentException("Quantity must not be negative: " + quantity);
        }
        this.item = item;
        this.state = state;
        this.quantity = quantity;
    }

    public Item getItem() {
        return item;
    }

    public ItemState getState() {
        return state;
    }

    public void setState(ItemState newState) {
        if (!item.supportsState(newState)) {
            throw new IllegalArgumentException(
                    "Invalid state " + newState + " for item '" + item.getId() + "'");
        }
        this.state = newState;
    }

    public int getQuantity() {
        return quantity;
    }

    /**
     * Removes {@code amount} units from this stack.
     *
     * @throws IllegalArgumentException if {@code amount} is negative or larger
     *                                  than the current quantity
     */
    public void remove(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount must not be negative: " + amount);
        }
        if (amount > quantity) {
            throw new IllegalArgumentException(
                    "Cannot remove " + amount + " from a stack of " + quantity);
        }
        quantity -= amount;
    }

    /**
     * Adds {@code amount} units to this stack. Callers (normally an
     * {@link Inventory}) are responsible for respecting the item's max stack size.
     */
    public void add(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount must not be negative: " + amount);
        }
        quantity += amount;
    }

    /** True if this stack holds the same item in the same state as {@code other}. */
    public boolean isSameKind(ItemStack other) {
        return other != null
                && item.getId().equals(other.item.getId())
                && state == other.state;
    }

    @Override
    public String toString() {
        return item.getName() + " (" + state + ") x" + quantity;
    }
}
