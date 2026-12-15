package automationGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The campaign: milestones (land and the path to the initial victory),
 * research (better machines), build costs, and the endgame contracts that
 * lead to the final victory. Installed on a {@link Factory} with
 * {@link Factory#setProgression}; without one the factory is a sandbox.
 * <p>
 * The three "global" buildings are easy to confuse, so their roles are
 * fixed here and repeated in the GUI and the {@code guide} command:
 * <ul>
 *   <li><b>Depot</b> (building) - items delivered to it are <em>shipped</em>:
 *       they count for milestones and contracts and become <b>Stockpile</b>.</li>
 *   <li><b>Stockpile</b> (not a building) - your building materials; spent
 *       when you place buildings, refunded when you delete them.</li>
 *   <li><b>Lab</b> (building) - accepts only what the selected research
 *       needs and turns it into research progress.</li>
 * </ul>
 */
public class Progression implements FactoryListener {

    public static final String GUIDE = String.join("\n",
            "HOW THE CAMPAIGN WORKS",
            "  Ship products through a DEPOT to complete MILESTONES. Milestones are the only way to",
            "  get more land (plots) and discover new ores. Finishing all milestones wins the campaign.",
            "  Feed a LAB the items a selected RESEARCH needs ('research list', 'research <id>').",
            "  Research is the only way to get better machines: higher tiers, speed, new recipes.",
            "  Buildings cost materials from your STOCKPILE; deleting a building refunds it.",
            "",
            "THE THREE 'GLOBAL' THINGS",
            "  DEPOT     (building)  " + Depot.DESCRIPTION,
            "  STOCKPILE (not a building) Your building materials. Filled only by depots, spent by placing",
            "            buildings, refunded by deleting them. See 'stockpile'.",
            "  LAB       (building)  " + Lab.DESCRIPTION,
            "  A CHEST just stores items; nothing in it counts for anything.",
            "",
            "AFTER THE CAMPAIGN",
            "  Timed CONTRACTS demand random products. Fulfil one of each product in the pool to prove",
            "  every resource is automated and reach the final victory.");

    private final Milestones milestones = new Milestones(this);
    private final Research research = new Research(this);
    private final Contracts contracts = new Contracts(this);
    private final Map<String, Map<String, Integer>> storedResearchProgress = new TreeMap<>();
    private final List<String> messages = new ArrayList<>();
    private final List<String> pending = new ArrayList<>();
    private boolean initialVictoryAnnounced;
    private boolean finalVictoryAnnounced;

    /**
     * Creates a campaign from the loaded content and installs it on the
     * factory: unlocks are restricted and the first milestone (usually with
     * no requirements) grants the starting land and kit.
     */
    public static Progression start(Factory factory) {
        if (MilestoneRegistry.isEmpty()) {
            throw new IllegalStateException("No milestones loaded - cannot start a campaign");
        }
        Progression p = new Progression();
        factory.getUnlocks().reset();
        factory.getUnlocks().restrict();
        factory.setProgression(p);
        Rewards start = MilestoneRegistry.start();
        start.apply(factory);
        List<String> lines = new ArrayList<>();
        lines.add("CAMPAIGN STARTED");
        if (!start.message().isEmpty()) lines.add(start.message());
        for (String l : start.describe()) lines.add("  + " + l);
        Milestone first = p.milestones.current();
        if (first != null) lines.add("  first milestone: " + first.getName() + " - ship " + first.getRequires().describe());
        lines.add("  type 'guide' for how depots, the stockpile and labs work");
        p.announce(String.join("\n", lines));
        p.milestones.check(factory);
        return p;
    }

    public Milestones milestones() {
        return milestones;
    }

    public Research research() {
        return research;
    }

    public Contracts contracts() {
        return contracts;
    }

    public boolean isInitialVictory() {
        return milestones.isVictory();
    }

    public boolean isFinalVictory() {
        return contracts.isFinalVictory();
    }

    // -----------------------------
    // Factory events
    // -----------------------------

    @Override
    public void onItemShipped(Factory factory, Depot depot, ItemStack stack) {
        milestones.check(factory);
    }

    @Override
    public void onTick(Factory factory, long tick) {
        contracts.tick(factory);
    }

    void onInitialVictory(Factory factory) {
        if (!initialVictoryAnnounced) {
            initialVictoryAnnounced = true;
            announce("*** CAMPAIGN COMPLETE - all milestones reached! ***\n"
                    + "Contracts will now test whether every product is automated. Fulfil one contract for each "
                    + "product in the pool for the final victory.");
        }
        contracts.enable(factory);
    }

    void onFinalVictory(Factory factory) {
        if (finalVictoryAnnounced) return;
        finalVictoryAnnounced = true;
        ContractRules rules = ContractRules.current();
        announce("*** " + (rules == null ? "FINAL VICTORY" : rules.finalMessage()) + " ***\n"
                + "Every product was delivered on demand: " + contracts.completedCount() + " contracts fulfilled, "
                + contracts.failedCount() + " failed, after " + factory.getTickCount() + " ticks.");
    }

    // -----------------------------
    // Messages
    // -----------------------------

    /** Queues a message for the player (console prints them after the next command, the GUI logs them). */
    public void announce(String message) {
        messages.add(message);
        pending.add(message);
        while (messages.size() > 200) messages.remove(0);
    }

    /** Messages not yet shown; clears the queue. */
    public List<String> drainMessages() {
        List<String> out = new ArrayList<>(pending);
        pending.clear();
        return out;
    }

    public List<String> messages() {
        return Collections.unmodifiableList(messages);
    }

    // -----------------------------
    // Research progress parking (switching research keeps partial progress)
    // -----------------------------

    Map<String, Integer> storedProgress(String id) {
        return storedResearchProgress.getOrDefault(id, Map.of());
    }

    void storeProgress(String id, Map<String, Integer> progress) {
        if (progress.isEmpty()) storedResearchProgress.remove(id);
        else storedResearchProgress.put(id, new TreeMap<>(progress));
    }

    void clearStoredProgress(String id) {
        storedResearchProgress.remove(id);
    }

    Map<String, Map<String, Integer>> storedResearchProgress() {
        return storedResearchProgress;
    }

    void restoreFlags(boolean initialAnnounced, boolean finalAnnounced) {
        initialVictoryAnnounced = initialAnnounced;
        finalVictoryAnnounced = finalAnnounced;
    }

    boolean initialVictoryAnnounced() {
        return initialVictoryAnnounced;
    }

    boolean finalVictoryAnnounced() {
        return finalVictoryAnnounced;
    }

    // -----------------------------
    // Costs
    // -----------------------------

    /** Build cost of {@code count} buildings of a type at a tier. */
    public ItemAmounts cost(String typeId, int tier, int count) {
        return MachineRegistry.costOf(typeId, tier).scaled(count);
    }

    /** Build cost of an existing entity (what deleting it refunds). */
    public ItemAmounts costOf(WorldEntity e) {
        if (e instanceof Belt b) return MachineRegistry.costOf(Belt.TYPE_ID, b.getTier());
        if (e instanceof Machine m) return MachineRegistry.costOf(m.getTypeId(), m.getTier());
        return ItemAmounts.NONE;
    }

    // -----------------------------
    // Status
    // -----------------------------

    /** Multi-line overview for the GUI panel and the {@code progress} command. */
    public String status(Factory factory) {
        StringBuilder sb = new StringBuilder();
        sb.append(factory.getStockpile().summary()).append('\n');
        sb.append(milestones.status(factory)).append('\n');
        sb.append(research.status()).append('\n');
        sb.append(contracts.status(factory));
        if (!factory.getModifiers().speedBonuses().isEmpty()) {
            sb.append("\nBonuses: ").append(factory.getModifiers().summary());
        }
        return sb.toString();
    }
}
