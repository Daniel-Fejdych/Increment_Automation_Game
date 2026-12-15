package automationGame;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Running totals of everything a factory has done, kept up to date through
 * {@link FactoryListener}. Every factory owns one ({@link Factory#getStatistics()}).
 * <p>
 * Progression systems (milestones, research, money, ...) read these counters
 * instead of polling inventories: "has the player delivered 100 iron plates
 * to chests yet?" is {@code delivered("iron", PLATE) >= 100}.
 */
public class Statistics implements FactoryListener {

    private final Map<String, Long> produced = new TreeMap<>();
    private final Map<String, Long> crafted = new TreeMap<>();
    private final Map<String, Long> craftedItems = new TreeMap<>();
    private final Map<String, Long> delivered = new TreeMap<>();
    private final Map<String, Long> shipped = new TreeMap<>();
    private long beltMoves;
    private long entitiesPlaced;
    private long entitiesRemoved;
    private long ticks;

    /** Key used in the per-item maps: {@code itemId:STATE}. */
    public static String key(Item item, ItemState state) {
        return item.getId() + ":" + state;
    }

    public static String key(String itemId, ItemState state) {
        return itemId + ":" + state;
    }

    // -----------------------------
    // FactoryListener
    // -----------------------------

    @Override
    public void onTick(Factory factory, long tick) {
        ticks = tick;
    }

    @Override
    public void onEntityAdded(Factory factory, WorldEntity entity) {
        entitiesPlaced++;
    }

    @Override
    public void onEntityRemoved(Factory factory, WorldEntity entity) {
        entitiesRemoved++;
    }

    @Override
    public void onItemProduced(Factory factory, ProducerMachine producer, Item item, ItemState state, int amount) {
        produced.merge(key(item, state), (long) amount, Long::sum);
    }

    @Override
    public void onCraftCompleted(Factory factory, CrafterMachine crafter, Recipe recipe, List<ItemStack> outputs) {
        crafted.merge(recipe.getId(), 1L, Long::sum);
        for (ItemStack s : outputs) {
            craftedItems.merge(key(s.getItem(), s.getState()), (long) s.getQuantity(), Long::sum);
        }
    }

    @Override
    public void onItemDelivered(Factory factory, Belt belt, InventoryAccess target, ItemStack stack) {
        beltMoves += stack.getQuantity();
        if (target instanceof Chest) {
            delivered.merge(key(stack.getItem(), stack.getState()), (long) stack.getQuantity(), Long::sum);
        }
    }

    @Override
    public void onItemShipped(Factory factory, Depot depot, ItemStack stack) {
        shipped.merge(key(stack.getItem(), stack.getState()), (long) stack.getQuantity(), Long::sum);
    }

    // -----------------------------
    // Queries
    // -----------------------------

    /** Units of {@code itemId:STATE} shipped through depots (what goals count). */
    public long shipped(String key) {
        return shipped.getOrDefault(key, 0L);
    }

    public long shipped(String itemId, ItemState state) {
        return shipped(key(itemId, state));
    }

    public long totalShipped() {
        return shipped.values().stream().mapToLong(Long::longValue).sum();
    }

    public Map<String, Long> shippedByKey() {
        return Collections.unmodifiableMap(shipped);
    }

    /** Forgets everything (used when loading a save). */
    public void reset() {
        produced.clear();
        crafted.clear();
        craftedItems.clear();
        delivered.clear();
        shipped.clear();
        beltMoves = 0;
        entitiesPlaced = 0;
        entitiesRemoved = 0;
        ticks = 0;
    }

    /** Restores counters from a save. */
    void restore(Map<String, Long> produced, Map<String, Long> crafted, Map<String, Long> craftedItems,
                 Map<String, Long> delivered, Map<String, Long> shipped, long beltMoves,
                 long placed, long removed, long ticks) {
        reset();
        this.produced.putAll(produced);
        this.crafted.putAll(crafted);
        this.craftedItems.putAll(craftedItems);
        this.delivered.putAll(delivered);
        this.shipped.putAll(shipped);
        this.beltMoves = beltMoves;
        this.entitiesPlaced = placed;
        this.entitiesRemoved = removed;
        this.ticks = ticks;
    }

    /** Units of {@code item}/{@code state} mined by producers. */
    public long produced(String itemId, ItemState state) {
        return produced.getOrDefault(key(itemId, state), 0L);
    }

    /** Number of times {@code recipeId} was completed. */
    public long crafted(String recipeId) {
        return crafted.getOrDefault(recipeId, 0L);
    }

    /** Units of {@code item}/{@code state} created by crafters. */
    public long craftedItems(String itemId, ItemState state) {
        return craftedItems.getOrDefault(key(itemId, state), 0L);
    }

    /** Units of {@code item}/{@code state} belts have put into chests. */
    public long delivered(String itemId, ItemState state) {
        return delivered.getOrDefault(key(itemId, state), 0L);
    }

    /** Units moved by belts into any target. */
    public long beltMoves() {
        return beltMoves;
    }

    public long entitiesPlaced() {
        return entitiesPlaced;
    }

    public long entitiesRemoved() {
        return entitiesRemoved;
    }

    public long ticks() {
        return ticks;
    }

    public long totalProduced() {
        return produced.values().stream().mapToLong(Long::longValue).sum();
    }

    public long totalCrafted() {
        return crafted.values().stream().mapToLong(Long::longValue).sum();
    }

    public long totalDelivered() {
        return delivered.values().stream().mapToLong(Long::longValue).sum();
    }

    public Map<String, Long> producedByKey() {
        return Collections.unmodifiableMap(produced);
    }

    public Map<String, Long> craftedByRecipe() {
        return Collections.unmodifiableMap(crafted);
    }

    public Map<String, Long> craftedItemsByKey() {
        return Collections.unmodifiableMap(craftedItems);
    }

    public Map<String, Long> deliveredByKey() {
        return Collections.unmodifiableMap(delivered);
    }

    /** Human readable multi-line report. */
    public String summary() {
        StringBuilder sb = new StringBuilder();
        sb.append("Statistics after ").append(ticks).append(" ticks\n");
        sb.append("  buildings placed: ").append(entitiesPlaced).append(", removed: ").append(entitiesRemoved).append('\n');
        sb.append("  mined: ").append(totalProduced()).append(format(produced)).append('\n');
        sb.append("  crafted: ").append(totalCrafted()).append(" crafts").append(format(crafted)).append('\n');
        sb.append("  crafted items: ").append(format(craftedItems)).append('\n');
        sb.append("  delivered to chests: ").append(totalDelivered()).append(format(delivered)).append('\n');
        sb.append("  shipped via depots: ").append(totalShipped()).append(format(shipped)).append('\n');
        sb.append("  moved by belts: ").append(beltMoves);
        return sb.toString();
    }

    private static String format(Map<String, Long> m) {
        if (m.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(" (");
        boolean first = true;
        for (var e : m.entrySet()) {
            if (!first) sb.append(", ");
            sb.append(e.getKey()).append(" x").append(e.getValue());
            first = false;
        }
        return sb.append(')').toString();
    }
}
