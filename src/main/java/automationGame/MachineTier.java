package automationGame;

/**
 * Upgrade level of a machine or belt. Each tier above 1 doubles the speed:
 * tier 1 = x1, tier 2 = x2, tier 3 = x4, ...
 */
public class MachineTier {

    public static final int MIN_TIER = 1;

    private final int level;

    public MachineTier(int level) {
        if (level < MIN_TIER) {
            throw new IllegalArgumentException("Tier must be at least " + MIN_TIER + ", got " + level);
        }
        this.level = level;
    }

    public double getSpeedMultiplier() {
        return Math.pow(2, level - 1);
    }

    public int getTier() {
        return level;
    }

    @Override
    public String toString() {
        return "t" + level;
    }
}
