package automationGame.tools;

import automationGame.ContentLoader;
import automationGame.ContractRules;
import automationGame.Factory;
import automationGame.Ingredient;
import automationGame.Item;
import automationGame.ItemAmounts;
import automationGame.ItemRegistry;
import automationGame.ItemStack;
import automationGame.ItemState;
import automationGame.ItemStateIngredient;
import automationGame.MachineDefinition;
import automationGame.MachineRegistry;
import automationGame.Milestone;
import automationGame.MilestoneRegistry;
import automationGame.ProgressionPack;
import automationGame.ProgressionPacks;
import automationGame.Recipe;
import automationGame.RecipeOutput;
import automationGame.RecipeRegistry;
import automationGame.ResearchNode;
import automationGame.ResearchRegistry;
import automationGame.Rewards;
import automationGame.TagStateIngredient;
import automationGame.Unlocks;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * <b>Tool, not part of the game:</b> checks a progression pack for problems
 * a player could run into - above all <em>deadlocks</em>: a milestone that
 * demands something that can never be produced, research that can never be
 * paid for, buildings that can never be afforded, a contract pool with
 * unobtainable products.
 * <p>
 * It simulates the campaign with the game's own rules: starting from the
 * start kit it repeatedly researches everything that is affordable with
 * producible items, then tries the next milestone, until it gets stuck or
 * wins. For every dead end it explains the chain of missing things.
 * <pre>
 * java -cp ... automationGame.tools.CampaignChecker &lt;pack id | pack folder&gt; [--progressions &lt;dir&gt;] [--verbose]
 * </pre>
 * Exit status 1 if any error was found.
 */
public final class CampaignChecker {

    public enum Severity { ERROR, WARNING, INFO }

    /** One finding. */
    public record Problem(Severity severity, String message) {
        @Override
        public String toString() {
            return severity + ": " + message;
        }
    }

    /** The result of a check. */
    public static final class Report {
        private final List<Problem> problems = new ArrayList<>();
        private final List<String> trace = new ArrayList<>();

        public List<Problem> problems() {
            return problems;
        }

        /** The stage-by-stage simulation log. */
        public List<String> trace() {
            return trace;
        }

        public List<Problem> errors() {
            return problems.stream().filter(p -> p.severity() == Severity.ERROR).toList();
        }

        public List<Problem> warnings() {
            return problems.stream().filter(p -> p.severity() == Severity.WARNING).toList();
        }

        public boolean ok() {
            return errors().isEmpty();
        }

        void error(String m) {
            problems.add(new Problem(Severity.ERROR, m));
        }

        void warn(String m) {
            problems.add(new Problem(Severity.WARNING, m));
        }

        void info(String m) {
            problems.add(new Problem(Severity.INFO, m));
        }

        public String summary() {
            StringBuilder sb = new StringBuilder();
            for (Problem p : problems) sb.append(p).append('\n');
            sb.append(errors().size()).append(" error(s), ").append(warnings().size()).append(" warning(s)");
            return sb.toString();
        }
    }

    private final Report report = new Report();
    private final Factory scratch = new Factory();
    private final Set<String> researched = new LinkedHashSet<>();
    private final Set<String> gifted = new TreeSet<>();
    private Set<String> producible = Set.of();

    private CampaignChecker() {}

    public static void main(String[] args) {
        String target = null;
        boolean verbose = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--progressions" -> ProgressionPacks.setExternalDir(Path.of(args[++i]));
                case "--verbose", "-v" -> verbose = true;
                case "-h", "--help" -> {
                    System.out.println("Usage: CampaignChecker <pack id | pack folder> [--progressions <dir>] [--verbose]");
                    return;
                }
                default -> target = args[i];
            }
        }
        if (target == null) {
            System.err.println("Usage: CampaignChecker <pack id | pack folder> [--progressions <dir>] [--verbose]");
            System.exit(2);
        }
        ProgressionPack pack = Files.isDirectory(Path.of(target)) ? ProgressionPacks.readExternal(Path.of(target))
                : ProgressionPacks.get(target);
        if (pack == null) {
            System.err.println("No progression '" + target + "'. Known: "
                    + ProgressionPacks.all().stream().map(ProgressionPack::id).toList());
            System.exit(2);
        }
        Report r = check(pack);
        System.out.println("Checking '" + pack.id() + "' (" + pack.name() + ")");
        if (verbose) {
            for (String line : r.trace()) System.out.println("  " + line);
        }
        System.out.println(r.summary());
        System.exit(r.ok() ? 0 : 1);
    }

    /** Loads the pack and checks it. The content registries hold the pack afterwards. */
    public static Report check(ProgressionPack pack) {
        CampaignChecker c = new CampaignChecker();
        try {
            ProgressionPacks.load(pack);
        } catch (ContentLoader.ContentException e) {
            c.report.error("content does not load: " + e.getMessage());
            return c.report;
        }
        c.run();
        return c.report;
    }

    // =================================================================
    // The check
    // =================================================================

    private void run() {
        staticChecks();
        if (MilestoneRegistry.isEmpty()) {
            report.warn("no milestones: the progression can only be played as a sandbox");
            return;
        }
        scratch.getUnlocks().restrict();
        applyRewards(MilestoneRegistry.start(), "start");
        trace("start: " + describeUnlocks());

        startKitChecks();

        int stage = 0;
        for (Milestone m : MilestoneRegistry.all()) {
            stage++;
            researchEverythingPossible();
            List<String> missing = missing(m.getRequires().asMap().keySet());
            if (!missing.isEmpty()) {
                StringBuilder sb = new StringBuilder("DEADLOCK at milestone " + stage + " '" + m.getId() + "': it requires ");
                sb.append(m.getRequires().describe()).append(" but ");
                for (String key : missing) {
                    sb.append("\n    - ").append(key).append(" cannot be produced: ").append(explain(key, 0));
                }
                report.error(sb.toString());
                reportUnreachableResearch();
                return;
            }
            applyRewards(m.getRewards(), "milestone " + m.getId());
            trace("milestone " + stage + " '" + m.getId() + "' reachable; unlocked: " + describeUnlocks());
        }
        researchEverythingPossible();
        trace("all milestones reachable (initial victory)");

        ContractRules rules = ContractRules.current();
        if (rules == null) {
            report.warn("no contracts.json: the game ends at the last milestone without a final victory");
        } else {
            List<String> missing = missing(new LinkedHashSet<>(rules.pool()));
            for (String key : missing) {
                report.error("contract pool product " + key + " cannot be produced even with everything researched: "
                        + explain(key, 0));
            }
            contractFeasibility(rules);
        }
        reportUnreachableResearch();
        lateChecks();
    }

    // -----------------------------
    // Simulation helpers
    // -----------------------------

    private void applyRewards(Rewards r, String from) {
        r.apply(scratch);
        gifted.addAll(r.stockpile().asMap().keySet());
        producible = computeProducible();
        checkCostsObtainable(from);
    }

    /** Researches, repeatedly, everything whose prerequisites are done and whose cost is producible. */
    private void researchEverythingPossible() {
        boolean progress = true;
        while (progress) {
            progress = false;
            producible = computeProducible();
            for (ResearchNode n : ResearchRegistry.all()) {
                if (researched.contains(n.getId())) continue;
                if (!researched.containsAll(n.getRequires())) continue;
                if (!producible.containsAll(n.getCost().asMap().keySet())) continue;
                if (!labUnlocked()) continue;
                researched.add(n.getId());
                applyRewards(n.getRewards(), "research " + n.getId());
                trace("research '" + n.getId() + "' reachable (cost " + n.getCost().describe() + ")");
                progress = true;
            }
        }
    }

    private boolean labUnlocked() {
        for (MachineDefinition d : MachineRegistry.ofKind(MachineDefinition.Kind.LAB)) {
            if (scratch.getUnlocks().canBuildMachine(d.getId(), 1)) return true;
        }
        return false;
    }

    private boolean kindUnlocked(MachineDefinition.Kind kind) {
        for (MachineDefinition d : MachineRegistry.ofKind(kind)) {
            if (scratch.getUnlocks().canBuildMachine(d.getId(), 1)) return true;
        }
        return false;
    }

    /** Every {@code item:STATE} the player can make with the current unlocks. */
    private Set<String> computeProducible() {
        Unlocks u = scratch.getUnlocks();
        Set<String> out = new TreeSet<>();
        if (kindUnlocked(MachineDefinition.Kind.PRODUCER)) {
            for (Item i : ItemRegistry.all()) {
                if (i.supportsState(ItemState.ORE) && u.canMine(i.getId())) out.add(i.getId() + ":ORE");
            }
        }
        boolean grew = true;
        while (grew) {
            grew = false;
            for (Recipe r : RecipeRegistry.all().values()) {
                if (!u.canUseRecipe(r.getId()) || !recipeHasUnlockedMachine(r)) continue;
                if (!inputsProducible(r, out)) continue;
                for (RecipeOutput o : r.getOutputs()) grew |= out.add(o.item().getId() + ":" + o.state());
                if (r.getStateTransform().isPresent()) {
                    ItemState from = r.getStateTransform().get().getFrom();
                    ItemState to = r.getStateTransform().get().getTo();
                    for (Ingredient ing : r.getInputs()) {
                        for (String key : matchingProducible(ing, out)) {
                            Item item = ItemRegistry.get(ItemAmounts.itemId(key));
                            if (ItemAmounts.state(key) == from && item != null && item.supportsState(to)) {
                                grew |= out.add(item.getId() + ":" + to);
                            }
                        }
                    }
                }
            }
        }
        return out;
    }

    private boolean recipeHasUnlockedMachine(Recipe r) {
        for (MachineDefinition d : MachineRegistry.all().values()) {
            if (d.getRecipes().contains(r) && scratch.getUnlocks().canBuildMachine(d.getId(), 1)) return true;
        }
        return false;
    }

    private static boolean inputsProducible(Recipe r, Set<String> producible) {
        for (Ingredient ing : r.getInputs()) {
            if (matchingProducible(ing, producible).isEmpty()) return false;
        }
        return true;
    }

    private static List<String> matchingProducible(Ingredient ing, Set<String> producible) {
        List<String> keys = new ArrayList<>();
        for (String key : producible) {
            Item item = ItemRegistry.get(ItemAmounts.itemId(key));
            if (item != null && ing.matches(new ItemStack(item, ItemAmounts.state(key), 1))) keys.add(key);
        }
        return keys;
    }

    private List<String> missing(Set<String> keys) {
        List<String> missing = new ArrayList<>();
        for (String k : keys) {
            if (!producible.contains(k)) missing.add(k);
        }
        return missing;
    }

    // -----------------------------
    // Explanations
    // -----------------------------

    /** Why {@code key} cannot be produced right now, as a chain of reasons. */
    private String explain(String key, int depth) {
        if (depth > 4) return "...";
        Item item = ItemRegistry.get(ItemAmounts.itemId(key));
        if (item == null) return "there is no item '" + ItemAmounts.itemId(key) + "'";
        ItemState state = ItemAmounts.state(key);
        if (!item.supportsState(state)) return item.getId() + " has no state " + state;
        Unlocks u = scratch.getUnlocks();
        List<String> reasons = new ArrayList<>();

        if (state == ItemState.ORE) {
            if (!kindUnlocked(MachineDefinition.Kind.PRODUCER)) reasons.add("no miner building is unlocked");
            else if (!u.canMine(item.getId())) reasons.add("mining " + item.getId() + " is not unlocked" + grantedBy("item", item.getId()));
        }
        List<Recipe> producers = new ArrayList<>();
        for (Recipe r : RecipeRegistry.all().values()) {
            if (produces(r, item, state)) producers.add(r);
        }
        if (producers.isEmpty() && state != ItemState.ORE) reasons.add("no recipe produces " + key);
        for (Recipe r : producers) {
            String why = whyRecipeNotRunnable(r, depth);
            if (why != null) reasons.add("recipe " + r.getId() + " " + why);
        }
        return reasons.isEmpty() ? "(no reason found)" : String.join("; ", reasons);
    }

    private static boolean produces(Recipe r, Item item, ItemState state) {
        for (RecipeOutput o : r.getOutputs()) {
            if (o.item() == item && o.state() == state) return true;
        }
        if (r.getStateTransform().isPresent() && r.getStateTransform().get().getTo() == state) {
            ItemState from = r.getStateTransform().get().getFrom();
            if (!item.supportsState(from)) return false;
            ItemStack probe = new ItemStack(item, from, 1);
            for (Ingredient ing : r.getInputs()) {
                if (ing.matches(probe)) return true;
            }
        }
        return false;
    }

    private String whyRecipeNotRunnable(Recipe r, int depth) {
        Unlocks u = scratch.getUnlocks();
        if (!u.canUseRecipe(r.getId())) return "is not researched" + grantedBy("recipe", r.getId());
        List<MachineDefinition> machines = new ArrayList<>();
        for (MachineDefinition d : MachineRegistry.all().values()) {
            if (d.getRecipes().contains(r)) machines.add(d);
        }
        if (machines.isEmpty()) return "is listed by no machine";
        boolean any = false;
        List<String> locked = new ArrayList<>();
        for (MachineDefinition d : machines) {
            if (u.canBuildMachine(d.getId(), 1)) any = true;
            else locked.add(d.getId() + grantedBy("machine", d.getId()));
        }
        if (!any) return "needs a machine that is not unlocked (" + String.join(", ", locked) + ")";
        for (Ingredient ing : r.getInputs()) {
            if (matchingProducible(ing, producible).isEmpty()) {
                String sample = sampleKey(ing);
                return "needs " + ing + (sample == null ? " which nothing matches" : " - " + sample + ": " + explain(sample, depth + 1));
            }
        }
        return null;
    }

    /** One concrete key an ingredient could be satisfied with (for explanations). */
    private static String sampleKey(Ingredient ing) {
        if (ing instanceof ItemStateIngredient i) return i.getItem().getId() + ":" + i.getRequiredState();
        if (ing instanceof TagStateIngredient t) {
            for (Item item : ItemRegistry.all()) {
                if (item.hasTag(t.getTag()) && item.supportsState(t.getRequiredState())) {
                    return item.getId() + ":" + t.getRequiredState();
                }
            }
        }
        return null;
    }

    /** " (granted by research X / milestone Y)" or " (granted by nothing!)". */
    private String grantedBy(String kind, String id) {
        List<String> sources = new ArrayList<>();
        if (grants(MilestoneRegistry.start(), kind, id)) sources.add("the start kit");
        for (Milestone m : MilestoneRegistry.all()) {
            if (grants(m.getRewards(), kind, id)) sources.add("milestone " + m.getId());
        }
        for (ResearchNode n : ResearchRegistry.all()) {
            if (grants(n.getRewards(), kind, id)) {
                sources.add("research " + n.getId() + (researched.contains(n.getId()) ? "" : " [" + whyResearchBlocked(n) + "]"));
            }
        }
        return sources.isEmpty() ? " (granted by nothing - add it to a reward)" : " (granted by " + String.join(", ", sources) + ")";
    }

    private static boolean grants(Rewards r, String kind, String id) {
        return switch (kind) {
            case "item" -> r.items().contains(id);
            case "recipe" -> r.recipes().contains(id);
            case "machine" -> r.machines().contains(id) || r.maxTiers().containsKey(id);
            default -> false;
        };
    }

    private String whyResearchBlocked(ResearchNode n) {
        List<String> reasons = new ArrayList<>();
        for (String req : n.getRequires()) {
            if (!researched.contains(req)) reasons.add("requires " + req);
        }
        for (String key : n.getCost().asMap().keySet()) {
            if (!producible.contains(key)) reasons.add("cost " + key + " not producible");
        }
        if (!labUnlocked()) reasons.add("no lab unlocked");
        return reasons.isEmpty() ? "not yet researched" : String.join(", ", reasons);
    }

    // -----------------------------
    // Other checks
    // -----------------------------

    private void staticChecks() {
        // kinds every campaign needs for the tools to work
        for (MachineDefinition.Kind kind : new MachineDefinition.Kind[] {MachineDefinition.Kind.PRODUCER,
                MachineDefinition.Kind.BELT, MachineDefinition.Kind.CHEST, MachineDefinition.Kind.DEPOT, MachineDefinition.Kind.LAB}) {
            if (MachineRegistry.ofKind(kind).isEmpty()) {
                report.error("no machine definition of kind " + kind.name().toLowerCase()
                        + " - the " + kind.name().toLowerCase() + " tool/command cannot work");
            }
        }
        if (MachineRegistry.get("miner") == null) {
            report.error("no machine with id 'miner': the prod command instantiates that definition");
        }
        // tag ingredients nobody matches
        for (Recipe r : RecipeRegistry.all().values()) {
            for (Ingredient ing : r.getInputs()) {
                if (ing instanceof TagStateIngredient t && sampleKey(t) == null) {
                    report.error("recipe " + r.getId() + " needs " + ing + " but no item has tag '" + t.getTag()
                            + "' in state " + t.getRequiredState());
                }
            }
            boolean listed = MachineRegistry.all().values().stream().anyMatch(d -> d.getRecipes().contains(r));
            if (!listed) report.warn("recipe " + r.getId() + " is listed by no machine and can never run");
        }
        // duplicate plots
        Map<String, Integer> plotCount = new LinkedHashMap<>();
        countPlots(MilestoneRegistry.start(), plotCount);
        for (Milestone m : MilestoneRegistry.all()) countPlots(m.getRewards(), plotCount);
        for (var e : plotCount.entrySet()) {
            if (e.getValue() > 1) report.warn("plot " + e.getKey() + " is granted " + e.getValue() + " times");
        }
        // research sanity
        for (ResearchNode n : ResearchRegistry.all()) {
            if (n.getRewards().isEmpty()) report.warn("research " + n.getId() + " rewards nothing");
            for (var e : n.getRewards().speeds().entrySet()) {
                if (e.getValue() < 1) report.warn("research " + n.getId() + " slows " + e.getKey() + " down (speed x" + e.getValue() + ")");
            }
            if (n.getRequires().contains(n.getId())) report.error("research " + n.getId() + " requires itself");
        }
        // milestone sanity
        int i = 0;
        for (Milestone m : MilestoneRegistry.all()) {
            i++;
            if (m.getRequires().isEmpty()) report.warn("milestone " + i + " '" + m.getId() + "' requires nothing and completes immediately");
        }
        for (Item item : ItemRegistry.all()) {
            if (item.supportsState(ItemState.ORE) && !grantedAnywhere("item", item.getId())) {
                report.warn("item " + item.getId() + " has an ORE state but is never unlocked for mining");
            }
        }
    }

    private boolean grantedAnywhere(String kind, String id) {
        if (grants(MilestoneRegistry.start(), kind, id)) return true;
        for (Milestone m : MilestoneRegistry.all()) {
            if (grants(m.getRewards(), kind, id)) return true;
        }
        for (ResearchNode n : ResearchRegistry.all()) {
            if (grants(n.getRewards(), kind, id)) return true;
        }
        return false;
    }

    private static void countPlots(Rewards r, Map<String, Integer> count) {
        for (int[] p : r.plots()) count.merge(p[0] + "/" + p[1] + "/" + p[2], 1, Integer::sum);
    }

    private void startKitChecks() {
        Unlocks u = scratch.getUnlocks();
        if (u.unlockedPlots().isEmpty()) report.error("the start kit grants no land: nothing can be built");
        if (!kindUnlocked(MachineDefinition.Kind.PRODUCER)) report.error("the start kit unlocks no miner: nothing can be mined");
        if (!kindUnlocked(MachineDefinition.Kind.DEPOT)) report.error("the start kit unlocks no depot: nothing can be shipped, no milestone can complete");
        if (!ResearchRegistry.isEmpty() && !labUnlocked() && !grantedLaterByMilestone(MachineDefinition.Kind.LAB)) {
            report.error("no lab is ever unlocked: research is impossible");
        }
        if (producible.isEmpty()) report.error("nothing is producible at the start (no unlocked minable item)");

        // can the starting stockpile afford a first line?
        ItemAmounts kit = ItemAmounts.NONE;
        MachineDefinition miner = cheapestUnlocked(MachineDefinition.Kind.PRODUCER);
        MachineDefinition depot = cheapestUnlocked(MachineDefinition.Kind.DEPOT);
        MachineDefinition belt = cheapestUnlocked(MachineDefinition.Kind.BELT);
        if (miner != null) kit = kit.plus(miner.getCost());
        if (depot != null) kit = kit.plus(depot.getCost());
        if (belt != null) kit = kit.plus(belt.getCost().scaled(4));
        MachineDefinition crafter = cheapestUnlocked(MachineDefinition.Kind.CRAFTER);
        if (crafter != null) kit = kit.plus(crafter.getCost());
        if (!scratch.getStockpile().has(kit)) {
            report.error("the starting stockpile (" + scratch.getStockpile().summary() + ") cannot afford a first line (miner + depot + 4 belts"
                    + (crafter == null ? "" : " + " + crafter.getId()) + " = " + kit.describe() + "); missing "
                    + scratch.getStockpile().missing(kit).describe());
        }
    }

    private boolean grantedLaterByMilestone(MachineDefinition.Kind kind) {
        for (MachineDefinition d : MachineRegistry.ofKind(kind)) {
            for (Milestone m : MilestoneRegistry.all()) {
                if (grants(m.getRewards(), "machine", d.getId())) return true;
            }
        }
        return false;
    }

    private MachineDefinition cheapestUnlocked(MachineDefinition.Kind kind) {
        MachineDefinition best = null;
        for (MachineDefinition d : MachineRegistry.ofKind(kind)) {
            if (!scratch.getUnlocks().canBuildMachine(d.getId(), 1)) continue;
            if (best == null || d.getCost().total() < best.getCost().total()) best = d;
        }
        return best;
    }

    /** Every unlocked building must be payable with items that are producible or were gifted. */
    private void checkCostsObtainable(String from) {
        for (MachineDefinition d : MachineRegistry.all().values()) {
            if (!scratch.getUnlocks().canBuildMachine(d.getId(), 1)) continue;
            for (String key : d.getCost().asMap().keySet()) {
                if (!producible.contains(key) && !gifted.contains(key)) {
                    String msg = "after " + from + ", building '" + d.getId() + "' is unlocked but costs " + key
                            + " which cannot be produced yet: " + explain(key, 0);
                    if (!problemsContain(msg)) report.warn(msg);
                }
            }
        }
    }

    private boolean problemsContain(String message) {
        return report.problems.stream().anyMatch(p -> p.message().equals(message));
    }

    private void reportUnreachableResearch() {
        for (ResearchNode n : ResearchRegistry.all()) {
            if (!researched.contains(n.getId())) {
                report.error("research " + n.getId() + " can never be completed: " + whyResearchBlocked(n));
            }
        }
    }

    private void contractFeasibility(ContractRules rules) {
        for (String key : rules.pool()) {
            long ticksPerItem = slowestStepTicks(key, 0);
            if (ticksPerItem <= 0) continue;
            long needed = ticksPerItem * rules.minAmount();
            if (needed > rules.durationTicks()) {
                report.warn("contract for " + key + " may be impossible with a single production line: " + rules.minAmount()
                        + " items need about " + needed + " ticks (slowest step " + ticksPerItem
                        + " ticks/item at tier 1) but the deadline is " + rules.durationTicks() + " ticks");
            }
        }
    }

    /** Rough ticks per item of the slowest recipe step in the chain producing {@code key} (tier 1, no bonuses). */
    private long slowestStepTicks(String key, int depth) {
        if (depth > 6) return 0;
        Item item = ItemRegistry.get(ItemAmounts.itemId(key));
        if (item == null) return 0;
        ItemState state = ItemAmounts.state(key);
        if (state == ItemState.ORE) {
            MachineDefinition miner = MachineRegistry.get("miner");
            return miner == null ? 10 : miner.getBaseTime();
        }
        long best = Long.MAX_VALUE;
        for (Recipe r : RecipeRegistry.all().values()) {
            if (!produces(r, item, state)) continue;
            int perCraft = 1;
            for (RecipeOutput o : r.getOutputs()) {
                if (o.item() == item && o.state() == state) perCraft = o.amount();
            }
            long step = (long) Math.ceil(r.getCraftTimeTicks() / (double) perCraft);
            for (Ingredient ing : r.getInputs()) {
                String sample = sampleKey(ing);
                if (sample != null) step = Math.max(step, slowestStepTicks(sample, depth + 1) * ing.getAmount() / perCraft);
            }
            best = Math.min(best, step);
        }
        return best == Long.MAX_VALUE ? 0 : best;
    }

    private void lateChecks() {
        // things that exist but can never be reached by the end
        for (Item item : ItemRegistry.all()) {
            for (ItemState s : item.getValidStates()) {
                String key = item.getId() + ":" + s;
                if (!producible.contains(key)) report.info("item state " + key + " is never producible (unused?)");
            }
        }
        for (Recipe r : RecipeRegistry.all().values()) {
            if (!scratch.getUnlocks().canUseRecipe(r.getId())) {
                report.warn("recipe " + r.getId() + " is never unlocked" + grantedBy("recipe", r.getId()));
            }
        }
        for (MachineDefinition d : MachineRegistry.all().values()) {
            if (!scratch.getUnlocks().canBuildMachine(d.getId(), 1)) {
                report.warn("building " + d.getId() + " is never unlocked" + grantedBy("machine", d.getId()));
            }
        }
        report.info("with everything researched " + producible.size() + " item states are producible, "
                + researched.size() + "/" + ResearchRegistry.all().size() + " technologies reachable, "
                + scratch.getUnlocks().unlockedPlots().size() + " plots of land");
    }

    private String describeUnlocks() {
        Unlocks u = scratch.getUnlocks();
        return "machines " + u.unlockedMachines() + ", items " + u.unlockedItems() + ", recipes " + u.unlockedRecipes()
                + ", plots " + u.unlockedPlots().size() + ", producible " + producible;
    }

    private void trace(String line) {
        report.trace.add(line);
    }
}
