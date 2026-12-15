package automationGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Endgame: after the initial victory, timed contracts demand a random
 * product from the pool, one at a time. Fulfilling a contract pays
 * materials; missing the deadline just fails it. Once every product in the
 * pool has been fulfilled at least once the player has proven that every
 * resource is automated, and the <b>final victory</b> is announced.
 */
public class Contracts {

    /** One open order. */
    public static final class Contract {
        public final String key;
        public final int amount;
        public final long startTick;
        public final long deadlineTick;
        public final long shippedAtStart;

        Contract(String key, int amount, long startTick, long deadlineTick, long shippedAtStart) {
            this.key = key;
            this.amount = amount;
            this.startTick = startTick;
            this.deadlineTick = deadlineTick;
            this.shippedAtStart = shippedAtStart;
        }

        public long done(Factory f) {
            return Math.min(amount, f.getStatistics().shipped(key) - shippedAtStart);
        }

        public long ticksLeft(Factory f) {
            return Math.max(0, deadlineTick - f.getTickCount());
        }
    }

    private final Progression owner;
    private Random random = new Random(42);
    private boolean enabled;
    private Contract active;
    private final Set<String> fulfilled = new LinkedHashSet<>();
    private int completedCount;
    private int failedCount;
    private boolean finalVictory;

    Contracts(Progression owner) {
        this.owner = owner;
    }

    public void setSeed(long seed) {
        random = new Random(seed);
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Starts issuing contracts (called at the initial victory). */
    public void enable(Factory factory) {
        if (ContractRules.current() == null) return;
        enabled = true;
        if (active == null && !finalVictory) issue(factory);
    }

    public Contract active() {
        return active;
    }

    public Set<String> fulfilled() {
        return Collections.unmodifiableSet(fulfilled);
    }

    public int completedCount() {
        return completedCount;
    }

    public int failedCount() {
        return failedCount;
    }

    public boolean isFinalVictory() {
        return finalVictory;
    }

    /** Products from the pool that have not been fulfilled yet. */
    public List<String> outstanding() {
        List<String> out = new ArrayList<>();
        ContractRules rules = ContractRules.current();
        if (rules == null) return out;
        for (String key : rules.pool()) {
            if (!fulfilled.contains(key)) out.add(key);
        }
        return out;
    }

    void tick(Factory factory) {
        if (!enabled || finalVictory) return;
        if (active == null) {
            issue(factory);
            return;
        }
        if (active.done(factory) >= active.amount) {
            complete(factory);
        } else if (factory.getTickCount() >= active.deadlineTick) {
            fail(factory);
        }
    }

    private void issue(Factory factory) {
        ContractRules rules = ContractRules.current();
        if (rules == null) return;
        List<String> candidates = outstanding();
        if (candidates.isEmpty()) candidates = new ArrayList<>(rules.pool());
        String key = candidates.get(random.nextInt(candidates.size()));
        int amount = rules.minAmount() + random.nextInt(rules.maxAmount() - rules.minAmount() + 1);
        long now = factory.getTickCount();
        active = new Contract(key, amount, now, now + rules.durationTicks(), factory.getStatistics().shipped(key));
        owner.announce("NEW CONTRACT: ship " + amount + " " + ItemAmounts.describeKey(key) + " within "
                + rules.durationTicks() + " ticks (" + (outstanding().size()) + " product"
                + (outstanding().size() == 1 ? "" : "s") + " still to prove)");
    }

    private void complete(Factory factory) {
        ContractRules rules = ContractRules.current();
        Contract c = active;
        active = null;
        completedCount++;
        fulfilled.add(c.key);
        ItemAmounts pay = rules.rewardPerItem().scaled(c.amount);
        factory.getStockpile().add(pay);
        String msg = "CONTRACT FULFILLED: " + c.amount + " " + ItemAmounts.describeKey(c.key)
                + " - paid " + pay.describe() + " into the stockpile";
        if (outstanding().isEmpty()) {
            finalVictory = true;
            owner.announce(msg);
            owner.onFinalVictory(factory);
        } else {
            owner.announce(msg + " (" + outstanding().size() + " product" + (outstanding().size() == 1 ? "" : "s")
                    + " still to prove: " + String.join(", ", outstanding()) + ")");
        }
    }

    private void fail(Factory factory) {
        Contract c = active;
        active = null;
        failedCount++;
        owner.announce("CONTRACT FAILED: only " + c.done(factory) + "/" + c.amount + " "
                + ItemAmounts.describeKey(c.key) + " shipped in time. A new contract follows.");
    }

    void restore(boolean enabled, Contract active, Set<String> fulfilled, int completed, int failed, boolean finalVictory) {
        this.enabled = enabled;
        this.active = active;
        this.fulfilled.clear();
        this.fulfilled.addAll(fulfilled);
        this.completedCount = completed;
        this.failedCount = failed;
        this.finalVictory = finalVictory;
    }

    /** Forgets every contract (save editor). */
    void reset() {
        enabled = false;
        active = null;
        fulfilled.clear();
        completedCount = 0;
        failedCount = 0;
        finalVictory = false;
    }

    /** Marks every product as proven and ends the contracts (save editor). */
    void finish(Factory factory) {
        ContractRules rules = ContractRules.current();
        enabled = true;
        active = null;
        if (rules != null) fulfilled.addAll(rules.pool());
        finalVictory = true;
        owner.onFinalVictory(factory);
    }

    static Contract restoredContract(String key, int amount, long start, long deadline, long shippedAtStart) {
        return new Contract(key, amount, start, deadline, shippedAtStart);
    }

    /** One line for status panels. */
    public String status(Factory factory) {
        if (!enabled) return "Contracts: start after the last milestone";
        if (finalVictory) return "Contracts: every product proven - FINAL VICTORY (" + completedCount + " fulfilled, "
                + failedCount + " failed)";
        if (active == null) return "Contracts: waiting for the next order";
        return "Contract: " + active.done(factory) + "/" + active.amount + " " + ItemAmounts.describeKey(active.key)
                + ", " + active.ticksLeft(factory) + " ticks left (" + completedCount + " fulfilled, " + failedCount
                + " failed, " + outstanding().size() + " to prove)";
    }
}
