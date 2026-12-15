package automationGame;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Global lookup of all known {@link Item}s by id. Populated by {@link ContentLoader}. */
public class ItemRegistry {
    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    private ItemRegistry() {}

    public static void register(Item item) {
        ITEMS.put(item.getId(), item);
    }

    /** The item with the given id, or {@code null} if unknown. */
    public static Item get(String id) {
        return ITEMS.get(id);
    }

    /** The item with the given id; throws if unknown. */
    public static Item require(String id) {
        Item item = ITEMS.get(id);
        if (item == null) {
            throw new IllegalArgumentException("Unknown item: '" + id + "'");
        }
        return item;
    }

    public static boolean exists(String id) {
        return ITEMS.containsKey(id);
    }

    public static Collection<Item> all() {
        return Collections.unmodifiableCollection(ITEMS.values());
    }

    /** Removes every registered item (used when reloading content and in tests). */
    public static void clear() {
        ITEMS.clear();
    }
}
