package automationGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A slot-based inventory. {@code capacity} is the number of <em>stacks</em> the
 * inventory can hold; each stack holds up to {@link Item#getMaxStackSize()}
 * units of one item in one state.
 * <p>
 * All mutating operations are atomic: they either apply completely or leave the
 * inventory untouched and report failure. This matters for machines and belts,
 * which must never "lose" items because a target was full.
 */
public class Inventory implements ItemHandler {
    private final List<ItemStack> items;
    private final int capacity;

    public Inventory(int capacity) {
        if (capacity < 0) {
            throw new IllegalArgumentException("Capacity must not be negative: " + capacity);
        }
        this.capacity = capacity;
        this.items = new ArrayList<>();
    }

    public int getCapacity() {
        return capacity;
    }

    /** Read-only view of the stacks currently held. */
    public List<ItemStack> getStacks() {
        return Collections.unmodifiableList(items);
    }

    // -----------------------------
    // Adding
    // -----------------------------

    /**
     * Returns how many units of {@code item}/{@code state} can still be added,
     * counting free room in existing matching stacks and empty slots.
     */
    public int getRoomFor(Item item, ItemState state) {
        long room = 0;
        for (ItemStack stack : items) {
            if (matches(stack, item, state)) {
                room += Math.max(0, item.getMaxStackSize() - stack.getQuantity());
            }
        }
        room += (long) (capacity - items.size()) * item.getMaxStackSize();
        return (int) Math.min(Integer.MAX_VALUE, room);
    }

    /** True if {@code amount} units of {@code item}/{@code state} fit completely. */
    public boolean canAdd(Item item, ItemState state, int amount) {
        if (item == null || amount < 0 || !item.supportsState(state)) return false;
        return getRoomFor(item, state) >= amount;
    }

    /**
     * Adds {@code amount} units, filling existing stacks first and then opening
     * new slots. Nothing is added if the full amount does not fit.
     *
     * @return {@code true} if the items were added, {@code false} if the
     *         inventory could not take all of them
     */
    public boolean addItem(Item item, ItemState state, int amount) {
        if (amount == 0) return true;
        if (!canAdd(item, state, amount)) return false;

        int remaining = amount;

        // Top up existing stacks first.
        for (ItemStack stack : items) {
            if (remaining == 0) break;
            if (matches(stack, item, state)) {
                int space = item.getMaxStackSize() - stack.getQuantity();
                int toAdd = Math.min(space, remaining);
                stack.add(toAdd);
                remaining -= toAdd;
            }
        }

        // Then open new stacks.
        while (remaining > 0) {
            int toAdd = Math.min(item.getMaxStackSize(), remaining);
            items.add(new ItemStack(item, state, toAdd));
            remaining -= toAdd;
        }
        return true;
    }

    // -----------------------------
    // Removing
    // -----------------------------

    /**
     * Removes {@code amount} units of the item with {@code itemId} in any state.
     * Nothing is removed if fewer than {@code amount} units are present.
     */
    public boolean removeItem(String itemId, int amount) {
        int available = 0;
        for (ItemStack stack : items) {
            if (stack.getItem().getId().equals(itemId)) {
                available += stack.getQuantity();
            }
        }
        if (available < amount) return false;

        int remaining = amount;
        for (int i = 0; i < items.size() && remaining > 0; i++) {
            ItemStack stack = items.get(i);
            if (stack.getItem().getId().equals(itemId)) {
                int removed = Math.min(stack.getQuantity(), remaining);
                stack.remove(removed);
                remaining -= removed;
                if (stack.getQuantity() == 0) {
                    items.remove(i);
                    i--;
                }
            }
        }
        return true;
    }

    public boolean hasItem(String itemId, ItemState state, int amount) {
        int count = 0;
        for (ItemStack stack : items) {
            if (stack.getItem().getId().equals(itemId) && stack.getState() == state) {
                count += stack.getQuantity();
            }
        }
        return count >= amount;
    }

    /**
     * Removes {@code amount} units of exactly {@code itemId}/{@code state}.
     * Nothing is removed if fewer than {@code amount} units are present.
     */
    public boolean removeItemExact(String itemId, ItemState state, int amount) {
        if (!hasItem(itemId, state, amount)) return false;

        int remaining = amount;
        for (int i = 0; i < items.size() && remaining > 0; i++) {
            ItemStack stack = items.get(i);
            if (stack.getItem().getId().equals(itemId) && stack.getState() == state) {
                int removed = Math.min(stack.getQuantity(), remaining);
                stack.remove(removed);
                remaining -= removed;
                if (stack.getQuantity() == 0) {
                    items.remove(i);
                    i--;
                }
            }
        }
        return true;
    }

    public void removeStack(ItemStack stack) {
        items.remove(stack);
    }

    // -----------------------------
    // Recipe ingredient helpers
    // -----------------------------

    /** Total number of units matching {@code ingredient}. */
    public int countMatching(Ingredient ingredient) {
        int count = 0;
        for (ItemStack stack : items) {
            if (ingredient.matches(stack)) {
                count += stack.getQuantity();
            }
        }
        return count;
    }

    /**
     * Removes {@link Ingredient#getAmount()} units matching {@code ingredient}.
     * Nothing is removed if not enough matching units are present.
     */
    public boolean removeMatching(Ingredient ingredient) {
        if (countMatching(ingredient) < ingredient.getAmount()) return false;

        int remaining = ingredient.getAmount();
        for (int i = 0; i < items.size() && remaining > 0; i++) {
            ItemStack stack = items.get(i);
            if (ingredient.matches(stack)) {
                int removed = Math.min(stack.getQuantity(), remaining);
                stack.remove(removed);
                remaining -= removed;
                if (stack.getQuantity() == 0) {
                    items.remove(i);
                    i--;
                }
            }
        }
        return true;
    }

    public List<ItemStack> findMatching(Ingredient ingredient) {
        List<ItemStack> result = new ArrayList<>();
        for (ItemStack stack : items) {
            if (ingredient.matches(stack)) {
                result.add(stack);
            }
        }
        return result;
    }

    // -----------------------------
    // ItemHandler (single-item transfer, used by belts)
    // -----------------------------

    @Override
    public boolean canExtract() {
        return !items.isEmpty();
    }

    /** Takes one unit from the first stack, or returns {@code null} if empty. */
    @Override
    public ItemStack extractOne() {
        if (items.isEmpty()) return null;

        ItemStack stack = items.get(0);
        ItemStack extracted = new ItemStack(stack.getItem(), stack.getState(), 1);

        stack.remove(1);
        if (stack.getQuantity() == 0) {
            items.remove(0);
        }
        return extracted;
    }

    @Override
    public boolean canInsert(ItemStack stack) {
        return stack != null && canAdd(stack.getItem(), stack.getState(), 1);
    }

    /** Inserts one unit of {@code stack}'s kind. Returns {@code false} if it does not fit. */
    @Override
    public boolean insertOne(ItemStack stack) {
        if (stack == null) return false;
        return addItem(stack.getItem(), stack.getState(), 1);
    }

    // -----------------------------
    // Queries
    // -----------------------------

    public int getTotalItemCount() {
        return items.stream().mapToInt(ItemStack::getQuantity).sum();
    }

    /** True if this inventory has at least one slot (a 0-capacity inventory is a "no inventory"). */
    public boolean exists() {
        return capacity != 0;
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public boolean isFull() {
        return items.size() >= capacity
                && items.stream().allMatch(s -> s.getQuantity() >= s.getItem().getMaxStackSize());
    }

    /** The first stack, or {@code null} if the inventory is empty. */
    public ItemStack peek() {
        return items.isEmpty() ? null : items.get(0);
    }

    public void printInventory() {
        System.out.println(toString());
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("Inventory[" + items.size() + "/" + capacity + " slots]");
        for (ItemStack stack : items) {
            sb.append("\n  ").append(stack);
        }
        return sb.toString();
    }

    private static boolean matches(ItemStack stack, Item item, ItemState state) {
        return stack.getItem().getId().equals(item.getId()) && stack.getState() == state;
    }
}
