package automationGame;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Operations a save-file editor needs that go beyond the normal game API:
 * completing milestones or research directly, resetting the campaign,
 * placing buildings without paying, and verifying that the result still
 * loads. Used by {@code automationGame.tools.SaveEditor}; the game itself
 * never calls these. Everything here keeps the factory in a state that
 * {@link SaveGame} can write and read back.
 */
public final class SaveEdits {
    private SaveEdits() {}

    private static Progression campaign(Factory f) {
        if (f.getProgression() == null) throw new IllegalStateException("This save is a sandbox - no campaign to edit");
        return f.getProgression();
    }

    // -----------------------------
    // Milestones
    // -----------------------------

    /** Completes milestones in order up to and including {@code id}, applying their rewards. */
    public static List<String> completeMilestone(Factory f, String id) {
        Progression p = campaign(f);
        if (MilestoneRegistry.get(id) == null) throw new IllegalArgumentException("Unknown milestone '" + id + "'");
        List<String> done = new ArrayList<>();
        Set<String> completed = new LinkedHashSet<>(p.milestones().completed());
        for (Milestone m : MilestoneRegistry.all()) {
            if (!completed.contains(m.getId())) {
                m.getRewards().apply(f);
                completed.add(m.getId());
                done.add(m.getId());
            }
            if (m.getId().equals(id)) break;
        }
        boolean victory = completed.size() == MilestoneRegistry.all().size();
        p.milestones().restore(completed, victory);
        if (victory) p.onInitialVictory(f);
        p.drainMessages();
        return done;
    }

    /** Completes every milestone (initial victory). */
    public static List<String> completeAllMilestones(Factory f) {
        List<Milestone> all = MilestoneRegistry.all();
        if (all.isEmpty()) throw new IllegalStateException("No milestones in this progression");
        return completeMilestone(f, all.get(all.size() - 1).getId());
    }

    /** Forgets milestone completion (rewards already granted are kept). */
    public static void resetMilestones(Factory f) {
        campaign(f).milestones().restore(Set.of(), false);
    }

    // -----------------------------
    // Research
    // -----------------------------

    /** Completes {@code id} and everything it requires, applying rewards. */
    public static List<String> completeResearch(Factory f, String id) {
        Progression p = campaign(f);
        ResearchNode node = ResearchRegistry.get(id);
        if (node == null) throw new IllegalArgumentException("Unknown research '" + id + "'");
        List<String> done = new ArrayList<>();
        Set<String> completed = new LinkedHashSet<>(p.research().completed());
        completeWithRequirements(f, node, completed, done);
        ResearchNode active = p.research().active();
        String activeId = active != null && !completed.contains(active.getId()) ? active.getId() : null;
        p.research().restore(completed, activeId, activeId == null ? Map.of() : new TreeMap<>(p.research().progress()));
        p.drainMessages();
        return done;
    }

    private static void completeWithRequirements(Factory f, ResearchNode node, Set<String> completed, List<String> done) {
        if (completed.contains(node.getId())) return;
        for (String req : node.getRequires()) {
            ResearchNode r = ResearchRegistry.get(req);
            if (r != null) completeWithRequirements(f, r, completed, done);
        }
        node.getRewards().apply(f);
        completed.add(node.getId());
        done.add(node.getId());
    }

    public static List<String> completeAllResearch(Factory f) {
        List<String> done = new ArrayList<>();
        for (ResearchNode n : ResearchRegistry.all()) done.addAll(completeResearch(f, n.getId()));
        return done;
    }

    /** Forgets all research (rewards already granted are kept). */
    public static void resetResearch(Factory f) {
        campaign(f).research().restore(Set.of(), null, Map.of());
    }

    // -----------------------------
    // Contracts
    // -----------------------------

    public static void enableContracts(Factory f) {
        campaign(f).contracts().enable(f);
        campaign(f).drainMessages();
    }

    public static void finishContracts(Factory f) {
        campaign(f).contracts().finish(f);
        campaign(f).drainMessages();
    }

    public static void resetContracts(Factory f) {
        campaign(f).contracts().reset();
    }

    // -----------------------------
    // Unlocks / sandbox
    // -----------------------------

    /** Turns a campaign save into a sandbox save (keeps the buildings). */
    public static void makeSandbox(Factory f) {
        f.setProgression(null);
        f.getUnlocks().allowEverything();
    }

    /**
     * Starts a fresh campaign state on this factory: keeps the buildings and
     * the tick, resets statistics, stockpile, bonuses and unlocks to the
     * start kit (so milestones do not complete from the old shipping totals).
     */
    public static void makeCampaign(Factory f) {
        if (MilestoneRegistry.isEmpty()) throw new IllegalStateException("The loaded progression has no milestones");
        long tick = f.getTickCount();
        f.setProgression(null);
        f.getStockpile().clear();
        f.getModifiers().clear();
        f.getStatistics().reset();
        f.getStatistics().onTick(f, tick);
        Progression.start(f);
        f.getProgression().drainMessages();
    }

    // -----------------------------
    // Time and buildings
    // -----------------------------

    public static void setTick(Factory f, long tick) {
        if (tick < 0) throw new IllegalArgumentException("tick must not be negative");
        f.setTickCount(tick);
    }

    /** Replaces the building at {@code pos} by the same type at another tier (see {@link Factory#rebuildAtTier}). */
    public static WorldEntity setTier(Factory f, Position pos, int tier) {
        return f.rebuildAtTier(pos, tier);
    }

    /**
     * Runs a game command ignoring costs and unlocks (the campaign is
     * detached and every restriction lifted for the duration of the command).
     */
    public static String runFree(Factory f, String command) {
        Progression p = f.getProgression();
        Unlocks u = f.getUnlocks();
        boolean wasRestricted = !u.unrestricted();
        Set<Position> before = new LinkedHashSet<>(f.getEntities().keySet());
        f.setProgression(null);
        u.allowEverything();
        try {
            return run(f, command);
        } finally {
            if (wasRestricted) u.restrict();
            f.setProgression(p);
            // land under anything built while unrestricted is unlocked, so the state stays consistent
            for (Position pos : f.getEntities().keySet()) {
                if (!before.contains(pos) && !u.canBuildAt(pos)) {
                    Unlocks.Plot plot = Unlocks.Plot.containing(pos);
                    u.unlockPlot(plot.y(), plot.px(), plot.pz());
                }
            }
        }
    }

    /** Runs a normal game command (costs and unlocks apply) and returns its output. */
    public static String run(Factory f, String command) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try (PrintStream ps = new PrintStream(buf, true, StandardCharsets.UTF_8)) {
            CommandProcessor.processUserInput(f, command, ps);
        }
        return buf.toString(StandardCharsets.UTF_8).replaceAll("\u001B\\[[0-9;]*m", "").stripTrailing();
    }

    // -----------------------------
    // Verification
    // -----------------------------

    /**
     * Writes the factory to JSON and reads it back into a fresh factory,
     * throwing if that fails - the guarantee that the game will load it.
     *
     * @return the JSON text
     */
    public static String verify(Factory f) throws SaveGame.SaveException {
        StringWriter w = new StringWriter();
        try {
            SaveGame.save(f, w);
        } catch (java.io.IOException e) {
            throw new SaveGame.SaveException("Could not serialise: " + e.getMessage(), e);
        }
        Factory check = new Factory();
        SaveGame.load(check, new StringReader(w.toString()));
        if (check.getEntities().size() != f.getEntities().size()) {
            throw new SaveGame.SaveException("Round trip lost buildings");
        }
        return w.toString();
    }
}
