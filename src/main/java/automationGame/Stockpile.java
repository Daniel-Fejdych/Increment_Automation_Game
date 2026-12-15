package automationGame;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * The player's global stock of <em>building materials</em>. It is not a
 * building: it is filled by {@link Depot}s (everything shipped there lands
 * here), spent when buildings are placed, and refunded when they are
 * deleted. Keys are {@code itemId:STATE} like everywhere else.
 */
public class Stockpile {

    private final Map<String, Long> stock = new TreeMap<>();

    public void add(String key, long amount) {
        if (amount <= 0) return;
        ItemAmounts.validateKey(key);
        stock.merge(key, amount, Long::sum);
    }

    public void add(Item item, ItemState state, long amount) {
        add(Statistics.key(item, state), amount);
    }

    public void add(ItemAmounts amounts) {
        for (var e : amounts.asMap().entrySet()) add(e.getKey(), e.getValue());
    }

    public long count(String key) {
        return stock.getOrDefault(key, 0L);
    }

    public boolean has(ItemAmounts amounts) {
        for (var e : amounts.asMap().entrySet()) {
            if (count(e.getKey()) < e.getValue()) return false;
        }
        return true;
    }

    /** What is missing to afford {@code amounts}, or {@link ItemAmounts#NONE}. */
    public ItemAmounts missing(ItemAmounts amounts) {
        Map<String, Integer> m = new TreeMap<>();
        for (var e : amounts.asMap().entrySet()) {
            long have = count(e.getKey());
            if (have < e.getValue()) m.put(e.getKey(), (int) (e.getValue() - have));
        }
        return new ItemAmounts(m);
    }

    /** Removes {@code amounts}; nothing is removed if not everything is available. */
    public boolean take(ItemAmounts amounts) {
        if (!has(amounts)) return false;
        for (var e : amounts.asMap().entrySet()) {
            long left = count(e.getKey()) - e.getValue();
            if (left == 0) stock.remove(e.getKey());
            else stock.put(e.getKey(), left);
        }
        return true;
    }

    public void clear() {
        stock.clear();
    }

    public boolean isEmpty() {
        return stock.isEmpty();
    }

    public Map<String, Long> asMap() {
        return Collections.unmodifiableMap(stock);
    }

    public String summary() {
        if (stock.isEmpty()) return "Stockpile: empty";
        StringBuilder sb = new StringBuilder("Stockpile: ");
        boolean first = true;
        for (var e : stock.entrySet()) {
            if (!first) sb.append(", ");
            sb.append(e.getValue()).append(' ').append(ItemAmounts.describeKey(e.getKey()));
            first = false;
        }
        return sb.toString();
    }
}
