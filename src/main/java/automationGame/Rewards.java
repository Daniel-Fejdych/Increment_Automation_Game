package automationGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The shared reward schema of milestones and research. A reward is a bundle
 * of grants applied to a {@link Factory}'s {@link Unlocks}, {@link Modifiers}
 * and {@link Stockpile}:
 * <pre>
 * "rewards": {
 *   "machines":  ["press"],            unlock building types
 *   "items":     ["copper"],           unlock mining of items
 *   "recipes":   ["ingot_to_plate"],   unlock recipes (crafters only run unlocked ones)
 *   "maxTier":   { "furnace": 2 },     raise the maximum tier of a building type
 *   "beltTier":  2,                    raise the maximum belt tier
 *   "chestSlots": 16,                  raise the maximum chest size
 *   "speed":     { "furnace": 2.0 },   multiply the speed of a building type ("*" = all)
 *   "plots":     [[0, 1, 0]],          unlock plots [y, plotX, plotZ] (see Unlocks.PLOT_SIZE)
 *   "stockpile": { "iron:INGOT": 20 }, gift building materials
 *   "message":   "..."                 shown to the player
 * }
 * </pre>
 * By design rule, <b>plots</b> may only be granted by milestones and
 * <b>maxTier / speed / recipes / machines</b> only by research; the content
 * loader enforces this.
 */
public final class Rewards {

    private final List<String> machines = new ArrayList<>();
    private final List<String> items = new ArrayList<>();
    private final List<String> recipes = new ArrayList<>();
    private final Map<String, Integer> maxTier = new LinkedHashMap<>();
    private final Map<String, Double> speed = new LinkedHashMap<>();
    private final List<int[]> plots = new ArrayList<>();
    private int beltTier;
    private int chestSlots;
    private ItemAmounts stockpile = ItemAmounts.NONE;
    private String message = "";

    public static Rewards none() {
        return new Rewards();
    }

    // ---- builder-style setters (used by the content loader and tests) ----

    public Rewards machine(String id) { machines.add(id); return this; }
    public Rewards item(String id) { items.add(id); return this; }
    public Rewards recipe(String id) { recipes.add(id); return this; }
    public Rewards maxTier(String machineId, int tier) { maxTier.put(machineId, tier); return this; }
    public Rewards speed(String typeId, double factor) { speed.put(typeId, factor); return this; }
    public Rewards plot(int y, int px, int pz) { plots.add(new int[] {y, px, pz}); return this; }
    public Rewards beltTier(int tier) { beltTier = tier; return this; }
    public Rewards chestSlots(int slots) { chestSlots = slots; return this; }
    public Rewards stockpile(ItemAmounts amounts) { stockpile = amounts; return this; }
    public Rewards message(String text) { message = text == null ? "" : text; return this; }

    public List<String> machines() { return Collections.unmodifiableList(machines); }
    public List<String> items() { return Collections.unmodifiableList(items); }
    public List<String> recipes() { return Collections.unmodifiableList(recipes); }
    public Map<String, Integer> maxTiers() { return Collections.unmodifiableMap(maxTier); }
    public Map<String, Double> speeds() { return Collections.unmodifiableMap(speed); }
    public List<int[]> plots() { return Collections.unmodifiableList(plots); }
    public int beltTier() { return beltTier; }
    public int chestSlots() { return chestSlots; }
    public ItemAmounts stockpile() { return stockpile; }
    public String message() { return message; }

    /** True if this reward changes what can be built or how fast (anything but a message/gift). */
    public boolean expandsSpace() {
        return !plots.isEmpty();
    }

    public boolean improvesMachines() {
        return !maxTier.isEmpty() || !speed.isEmpty() || !recipes.isEmpty() || !machines.isEmpty()
                || beltTier > 0 || chestSlots > 0;
    }

    /** Grants everything to the factory. */
    public void apply(Factory factory) {
        Unlocks u = factory.getUnlocks();
        for (String m : machines) u.unlockMachine(m);
        for (String i : items) u.unlockItem(i);
        for (String r : recipes) u.unlockRecipe(r);
        for (var e : maxTier.entrySet()) {
            if (e.getValue() > u.maxTier(e.getKey())) u.setMaxTier(e.getKey(), e.getValue());
        }
        if (beltTier > u.maxBeltTier()) u.setMaxBeltTier(beltTier);
        if (chestSlots > u.maxChestSlots()) u.setMaxChestSlots(chestSlots);
        for (int[] p : plots) u.unlockPlot(p[0], p[1], p[2]);
        for (var e : speed.entrySet()) factory.getModifiers().multiplySpeed(e.getKey(), e.getValue());
        factory.getStockpile().add(stockpile);
    }

    /** One line per grant, for the player. */
    public List<String> describe() {
        List<String> lines = new ArrayList<>();
        if (!machines.isEmpty()) lines.add("new buildings: " + String.join(", ", machines));
        if (!items.isEmpty()) lines.add("can now mine: " + String.join(", ", items));
        if (!recipes.isEmpty()) lines.add("new recipes: " + String.join(", ", recipes));
        for (var e : maxTier.entrySet()) lines.add(e.getKey() + " up to tier " + e.getValue());
        if (beltTier > 0) lines.add("belts up to tier " + beltTier);
        if (chestSlots > 0) lines.add("chests up to " + chestSlots + " slots");
        for (var e : speed.entrySet()) {
            lines.add((e.getKey().equals(Modifiers.ALL) ? "all buildings" : e.getKey()) + " speed x" + Modifiers.fmt(e.getValue()));
        }
        if (!plots.isEmpty()) lines.add(plots.size() + " new plot" + (plots.size() == 1 ? "" : "s") + " of land");
        if (!stockpile.isEmpty()) lines.add("materials: " + stockpile.describe());
        return lines;
    }

    public boolean isEmpty() {
        return machines.isEmpty() && items.isEmpty() && recipes.isEmpty() && maxTier.isEmpty() && speed.isEmpty()
                && plots.isEmpty() && beltTier == 0 && chestSlots == 0 && stockpile.isEmpty();
    }
}
