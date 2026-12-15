package automationGame;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * An immutable bag of "item in state" quantities, keyed {@code itemId:STATE}
 * (see {@link Statistics#key}). Used for build costs, milestone requirements,
 * research costs, contract demands and stockpile gifts.
 */
public final class ItemAmounts {

    public static final ItemAmounts NONE = new ItemAmounts(Map.of());

    private final Map<String, Integer> amounts;

    public ItemAmounts(Map<String, Integer> amounts) {
        Map<String, Integer> copy = new TreeMap<>();
        for (var e : amounts.entrySet()) {
            validateKey(e.getKey());
            if (e.getValue() == null || e.getValue() < 0) {
                throw new IllegalArgumentException("Amount for " + e.getKey() + " must not be negative");
            }
            if (e.getValue() > 0) copy.put(e.getKey(), e.getValue());
        }
        this.amounts = Collections.unmodifiableMap(copy);
    }

    public static ItemAmounts of(String key, int amount) {
        return new ItemAmounts(Map.of(key, amount));
    }

    public static ItemAmounts of(String key1, int amount1, String key2, int amount2) {
        return new ItemAmounts(Map.of(key1, amount1, key2, amount2));
    }

    /** Checks a key has the form {@code item:STATE} with a known state. */
    public static void validateKey(String key) {
        int colon = key == null ? -1 : key.indexOf(':');
        if (colon <= 0 || colon == key.length() - 1) {
            throw new IllegalArgumentException("Item key must look like item:STATE, got '" + key + "'");
        }
        try {
            ItemState.valueOf(key.substring(colon + 1));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown item state in '" + key + "'");
        }
    }

    public static String itemId(String key) {
        return key.substring(0, key.indexOf(':'));
    }

    public static ItemState state(String key) {
        return ItemState.valueOf(key.substring(key.indexOf(':') + 1));
    }

    public Map<String, Integer> asMap() {
        return amounts;
    }

    public int get(String key) {
        return amounts.getOrDefault(key, 0);
    }

    public boolean isEmpty() {
        return amounts.isEmpty();
    }

    public int total() {
        return amounts.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** Every amount multiplied by {@code factor}, rounded up. */
    public ItemAmounts scaled(double factor) {
        Map<String, Integer> m = new TreeMap<>();
        for (var e : amounts.entrySet()) {
            m.put(e.getKey(), (int) Math.ceil(e.getValue() * factor));
        }
        return new ItemAmounts(m);
    }

    /** This minus {@code other}, dropping anything that would go below zero. */
    public ItemAmounts minus(ItemAmounts other) {
        Map<String, Integer> m = new TreeMap<>(amounts);
        for (var e : other.amounts.entrySet()) {
            int left = m.getOrDefault(e.getKey(), 0) - e.getValue();
            if (left > 0) m.put(e.getKey(), left);
            else m.remove(e.getKey());
        }
        return new ItemAmounts(m);
    }

    public ItemAmounts plus(ItemAmounts other) {
        Map<String, Integer> m = new TreeMap<>(amounts);
        for (var e : other.amounts.entrySet()) m.merge(e.getKey(), e.getValue(), Integer::sum);
        return new ItemAmounts(m);
    }

    /** Human readable, e.g. {@code 6 iron ingot, 2 copper wire}; item names come from the registry when known. */
    public String describe() {
        if (amounts.isEmpty()) return "nothing";
        StringBuilder sb = new StringBuilder();
        for (var e : amounts.entrySet()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(e.getValue()).append(' ').append(describeKey(e.getKey()));
        }
        return sb.toString();
    }

    /** {@code iron:PLATE} as {@code iron plate}. */
    public static String describeKey(String key) {
        Item item = ItemRegistry.get(itemId(key));
        String name = item == null ? itemId(key) : item.getName().toLowerCase();
        return name + " " + state(key).name().toLowerCase();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ItemAmounts other && amounts.equals(other.amounts);
    }

    @Override
    public int hashCode() {
        return amounts.hashCode();
    }

    @Override
    public String toString() {
        return amounts.toString();
    }
}
