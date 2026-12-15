package automationGame;

import java.util.List;

/**
 * How the endgame contracts are generated (from {@code contracts.json}):
 * which products can be demanded, how many, how long the player has, and
 * what is paid. The final victory is reached once <em>every</em> product in
 * the pool has been fulfilled at least once - proof that each resource is
 * automated.
 */
public final class ContractRules {
    private static ContractRules current;

    private final List<String> pool;
    private final int minAmount;
    private final int maxAmount;
    private final int durationTicks;
    private final ItemAmounts rewardPerItem;
    private final String finalMessage;

    public ContractRules(List<String> pool, int minAmount, int maxAmount, int durationTicks,
                         ItemAmounts rewardPerItem, String finalMessage) {
        if (pool == null || pool.isEmpty()) throw new IllegalArgumentException("Contract pool must not be empty");
        for (String key : pool) ItemAmounts.validateKey(key);
        if (minAmount < 1 || maxAmount < minAmount) throw new IllegalArgumentException("Invalid contract amount range");
        if (durationTicks < 1) throw new IllegalArgumentException("Contract duration must be positive");
        this.pool = List.copyOf(pool);
        this.minAmount = minAmount;
        this.maxAmount = maxAmount;
        this.durationTicks = durationTicks;
        this.rewardPerItem = rewardPerItem == null ? ItemAmounts.NONE : rewardPerItem;
        this.finalMessage = finalMessage == null ? "You have automated everything. Final victory!" : finalMessage;
    }

    public List<String> pool() { return pool; }
    public int minAmount() { return minAmount; }
    public int maxAmount() { return maxAmount; }
    public int durationTicks() { return durationTicks; }
    /** Materials paid into the stockpile per item shipped for a contract. */
    public ItemAmounts rewardPerItem() { return rewardPerItem; }
    public String finalMessage() { return finalMessage; }

    public static ContractRules current() {
        return current;
    }

    public static void set(ContractRules rules) {
        current = rules;
    }

    public static void clear() {
        current = null;
    }
}
