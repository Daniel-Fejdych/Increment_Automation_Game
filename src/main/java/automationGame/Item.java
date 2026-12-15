package automationGame;

import java.util.Collections;
import java.util.Set;

/**
 * Immutable definition of an item type (e.g. "iron"), loaded from
 * {@code items.json}.
 * <p>
 * An item can exist in several {@link ItemState}s (ore, ingot, plate, ...) and
 * carries free-form tags that recipes can match on (see
 * {@link TagStateIngredient}).
 */
public class Item {
    private final String id;
    private final String name;
    private final int maxStackSize;
    private final Set<String> tags;
    private final Set<ItemState> validStates;

    public Item(String id,
                String name,
                int maxStackSize,
                Set<String> tags,
                Set<ItemState> validStates) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Item id must not be blank");
        }
        if (maxStackSize < 1) {
            throw new IllegalArgumentException(
                    "Item '" + id + "' must have a max stack size of at least 1");
        }
        if (validStates == null || validStates.isEmpty()) {
            throw new IllegalArgumentException(
                    "Item '" + id + "' must support at least one state");
        }
        this.id = id;
        this.name = name == null ? id : name;
        this.maxStackSize = maxStackSize;
        this.tags = Collections.unmodifiableSet(tags == null ? Set.of() : Set.copyOf(tags));
        this.validStates = Collections.unmodifiableSet(Set.copyOf(validStates));
    }

    public String getId() {
        return id;
    }

    public boolean hasTag(String tag) {
        return tags.contains(tag);
    }

    public Set<String> getTags() {
        return tags;
    }

    public boolean supportsState(ItemState state) {
        return validStates.contains(state);
    }

    public Set<ItemState> getValidStates() {
        return validStates;
    }

    public String getName() {
        return name;
    }

    public int getMaxStackSize() {
        return maxStackSize;
    }

    @Override
    public String toString() {
        return "Item[" + id + "]";
    }
}
