package automationGame;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * What the player is currently allowed to build, and where. The command
 * layer and the factory consult an {@code Unlocks} before placing anything,
 * so progression systems only have to call the {@code unlock...} methods.
 * <p>
 * A new factory starts {@link #unrestricted()}: everything is allowed
 * everywhere (sandbox). {@link #restrict()} switches to "only what has been
 * unlocked, only on unlocked plots".
 */
public class Unlocks {

    /** Land is unlocked in square plots of this many cells per side, per layer. */
    public static final int PLOT_SIZE = 8;

    /** A square of {@link #PLOT_SIZE} cells on layer {@code y}. */
    public record Plot(int y, int px, int pz) implements Comparable<Plot> {
        public static Plot containing(Position p) {
            return new Plot(p.y(), Math.floorDiv(p.x(), PLOT_SIZE), Math.floorDiv(p.z(), PLOT_SIZE));
        }

        @Override
        public int compareTo(Plot o) {
            if (y != o.y) return Integer.compare(y, o.y);
            if (px != o.px) return Integer.compare(px, o.px);
            return Integer.compare(pz, o.pz);
        }
    }

    private boolean unrestricted = true;
    private final Set<String> machines = new TreeSet<>();
    private final Set<String> items = new TreeSet<>();
    private final Set<String> recipes = new TreeSet<>();
    private final Map<String, Integer> maxTier = new TreeMap<>();
    private final Set<Plot> plots = new TreeSet<>();
    private int maxBeltTier = Integer.MAX_VALUE;
    private int maxChestSlots = Integer.MAX_VALUE;
    private int maxMachineTier = Integer.MAX_VALUE;

    public boolean unrestricted() {
        return unrestricted;
    }

    /** Everything allowed everywhere (sandbox mode). Explicit unlocks are kept. */
    public void allowEverything() {
        unrestricted = true;
    }

    /** Only explicitly unlocked things and plots are allowed from now on. */
    public void restrict() {
        unrestricted = false;
    }

    /** Forgets every unlock and returns to sandbox mode. */
    public void reset() {
        unrestricted = true;
        machines.clear();
        items.clear();
        recipes.clear();
        maxTier.clear();
        plots.clear();
        maxBeltTier = Integer.MAX_VALUE;
        maxChestSlots = Integer.MAX_VALUE;
        maxMachineTier = Integer.MAX_VALUE;
    }

    // -----------------------------
    // Granting
    // -----------------------------

    public void unlockMachine(String machineId) {
        machines.add(machineId);
    }

    public void unlockItem(String itemId) {
        items.add(itemId);
    }

    public void unlockRecipe(String recipeId) {
        recipes.add(recipeId);
    }

    public void unlockPlot(int y, int px, int pz) {
        plots.add(new Plot(y, px, pz));
    }

    /** Highest tier allowed for a machine type (also unlocks the machine). */
    public void setMaxTier(String machineId, int tier) {
        machines.add(machineId);
        maxTier.put(machineId, tier);
    }

    public void setMaxMachineTier(int tier) {
        maxMachineTier = tier;
    }

    public void setMaxBeltTier(int tier) {
        maxBeltTier = tier;
    }

    public void setMaxChestSlots(int slots) {
        maxChestSlots = slots;
    }

    // ---- revoking (used by the save editor) ----

    public void lockMachine(String machineId) {
        machines.remove(machineId);
        maxTier.remove(machineId);
    }

    public void lockItem(String itemId) {
        items.remove(itemId);
    }

    public void lockRecipe(String recipeId) {
        recipes.remove(recipeId);
    }

    public void lockPlot(int y, int px, int pz) {
        plots.remove(new Plot(y, px, pz));
    }

    // -----------------------------
    // Limits
    // -----------------------------

    /** Current max tier of a machine type (tier 1 when restricted and never raised). */
    public int maxTier(String machineId) {
        int explicit = maxTier.getOrDefault(machineId, unrestricted ? Integer.MAX_VALUE : 1);
        return Math.min(maxMachineTier, explicit);
    }

    public int maxBeltTier() {
        return unrestricted ? maxBeltTier : Math.min(maxBeltTier, maxBeltTier == Integer.MAX_VALUE ? 1 : maxBeltTier);
    }

    public int maxChestSlots() {
        return unrestricted ? maxChestSlots : Math.min(maxChestSlots, maxChestSlots == Integer.MAX_VALUE ? 8 : maxChestSlots);
    }

    // -----------------------------
    // Checks: return null if allowed, else a reason for the player
    // -----------------------------

    public String checkMachine(String machineId, int tier) {
        if (!unrestricted && !machines.contains(machineId)) {
            return "'" + machineId + "' is not unlocked yet";
        }
        int limit = maxTier(machineId);
        if (tier > limit) {
            return "'" + machineId + "' tier " + tier + " is not unlocked yet (max tier " + limit + ")";
        }
        return null;
    }

    public String checkMinable(String itemId) {
        if (!unrestricted && !items.contains(itemId)) {
            return "mining '" + itemId + "' is not unlocked yet";
        }
        return null;
    }

    public String checkRecipe(String recipeId) {
        if (!unrestricted && !recipes.contains(recipeId)) {
            return "recipe '" + recipeId + "' is not researched yet";
        }
        return null;
    }

    public String checkBelt(int tier) {
        int limit = maxBeltTier();
        if (tier > limit) {
            return "belt tier " + tier + " is not unlocked yet (max tier " + limit + ")";
        }
        return null;
    }

    public String checkChest(int slots) {
        int limit = maxChestSlots();
        if (slots > limit) {
            return "chests with more than " + limit + " slots are not unlocked yet";
        }
        return null;
    }

    /** Whether building at {@code pos} is allowed (plot unlocked). */
    public String checkPosition(Position pos) {
        if (unrestricted || plots.contains(Plot.containing(pos))) return null;
        return "no land at " + pos + " - complete milestones to expand";
    }

    public boolean canBuildMachine(String machineId, int tier) {
        return checkMachine(machineId, tier) == null;
    }

    public boolean canMine(String itemId) {
        return checkMinable(itemId) == null;
    }

    public boolean canUseRecipe(String recipeId) {
        return checkRecipe(recipeId) == null;
    }

    public boolean canBuildAt(Position pos) {
        return checkPosition(pos) == null;
    }

    public boolean isPlotUnlocked(int y, int px, int pz) {
        return unrestricted || plots.contains(new Plot(y, px, pz));
    }

    public Set<String> unlockedMachines() {
        return Collections.unmodifiableSet(machines);
    }

    public Set<String> unlockedItems() {
        return Collections.unmodifiableSet(items);
    }

    public Set<String> unlockedRecipes() {
        return Collections.unmodifiableSet(recipes);
    }

    public Set<Plot> unlockedPlots() {
        return Collections.unmodifiableSet(plots);
    }

    public Map<String, Integer> maxTiers() {
        return Collections.unmodifiableMap(maxTier);
    }

    public int maxMachineTierLimit() {
        return maxMachineTier;
    }

    public int rawMaxBeltTier() {
        return maxBeltTier;
    }

    public int rawMaxChestSlots() {
        return maxChestSlots;
    }

    @Override
    public String toString() {
        if (unrestricted) return "Unlocks[everything]";
        return "Unlocks[machines=" + machines + maxTier + ", items=" + items + ", recipes=" + recipes
                + ", plots=" + plots.size() + ", belt<=" + maxBeltTier() + ", chest<=" + maxChestSlots() + "]";
    }
}
