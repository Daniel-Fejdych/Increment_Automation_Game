package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class ProgressionTest {

    private Factory f;
    private Progression p;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        ContentLoader.loadDefaults();
        f = new Factory();
        p = Progression.start(f);
    }

    @After
    public void tearDown() {
        ContentLoader.clearAll();
    }

    private String run(String cmd) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        CommandProcessor.processUserInput(f, cmd, new PrintStream(buf, true));
        return buf.toString();
    }

    private Item item(String id) {
        return ItemRegistry.require(id);
    }

    // ---------------- start ----------------

    @Test
    public void campaignStartAppliesTheStartingKitAndRestricts() {
        assertTrue(f.isCampaign());
        assertFalse(f.getUnlocks().unrestricted());
        assertEquals(40, f.getStockpile().count("iron:INGOT"));
        assertTrue(f.getUnlocks().canBuildMachine("furnace", 1));
        assertFalse(f.getUnlocks().canBuildMachine("press", 1));
        assertTrue(f.getUnlocks().canMine("iron"));
        assertFalse(f.getUnlocks().canMine("copper"));
        assertTrue(f.getUnlocks().canUseRecipe("universal_smelting"));
        assertFalse(f.getUnlocks().canUseRecipe("ingot_to_plate"));
        assertEquals(4, f.getUnlocks().unlockedPlots().size());
        assertTrue(f.getUnlocks().canBuildAt(new Position(-8, 0, 7)));
        assertFalse(f.getUnlocks().canBuildAt(new Position(8, 0, 0)));
        assertEquals("first_ingots", p.milestones().current().getId());
        List<String> msgs = p.drainMessages();
        assertEquals(1, msgs.size());
        assertTrue(msgs.get(0), msgs.get(0).startsWith("CAMPAIGN STARTED"));
        assertTrue(p.drainMessages().isEmpty());
    }

    @Test
    public void contentRulesAreEnforced() {
        // milestones never improve machines, research never grants land
        try {
            new Milestone("m", "m", "", ItemAmounts.NONE, Rewards.none().maxTier("furnace", 2));
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("only research"));
        }
        try {
            new ResearchNode("r", "r", "", ItemAmounts.of("iron:INGOT", 1), List.of(), Rewards.none().plot(0, 0, 0));
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("only milestones"));
        }
        for (ResearchNode n : ResearchRegistry.all()) {
            assertTrue(n.getId() + " should improve machines", n.getRewards().improvesMachines());
        }
        for (Milestone m : MilestoneRegistry.all()) {
            assertFalse(m.getId(), m.getRewards().improvesMachines());
        }
        int plots = 0;
        for (Milestone m : MilestoneRegistry.all()) plots += m.getRewards().plots().size();
        assertTrue("milestones expand space", plots > 0);
    }

    // ---------------- depot, stockpile, costs ----------------

    @Test
    public void depotShipsToTheStockpileAndCountsForMilestones() {
        Depot depot = new Depot(new Position(1, 0, 1), 8);
        f.addEntity(depot);
        depot.getInputInventory().addItem(item("iron"), ItemState.INGOT, 12);
        f.tick();
        assertEquals(0, depot.getInputInventory().getTotalItemCount());
        assertEquals(12, depot.getShippedTotal());
        assertEquals(12, f.getStatistics().shipped("iron", ItemState.INGOT));
        assertTrue("milestone 1 (10 ingots) completed", p.milestones().isCompleted("first_ingots"));
        assertEquals("pressing_on", p.milestones().current().getId());
        assertTrue("milestone reward land", f.getUnlocks().canBuildAt(new Position(8, 0, 0)));
        assertEquals(40 + 12 + 20, f.getStockpile().count("iron:INGOT")); // + gift
        String msg = String.join("\n", p.drainMessages());
        assertTrue(msg, msg.contains("MILESTONE 1/6 COMPLETE"));
        assertTrue(msg, msg.contains("next: Pressing on"));
    }

    @Test
    public void buildingsCostMaterialsAndRefundOnDelete() {
        assertTrue(run("craft furnace 1 - 0 0 0").contains("for 6 iron ingot"));
        assertEquals(34, f.getStockpile().count("iron:INGOT"));
        assertTrue(run("craft furnace 2 - 1 0 0").contains("Locked: 'furnace' tier 2")); // tier before cost
        f.getUnlocks().setMaxTier("furnace", 3);
        assertTrue(run("craft furnace 2 - 1 0 0").contains("for 12 iron ingot"));
        assertEquals(22, f.getStockpile().count("iron:INGOT"));
        String out = run("craft furnace 3 - 2 0 0");
        assertTrue(out, out.contains("Cannot afford furnace tier 3: costs 24 iron ingot, missing 2 iron ingot"));
        assertNull(f.getEntityAt(new Position(2, 0, 0)));
        assertTrue(run("delete - - - 1 0 0").contains("refunded 12 iron ingot"));
        assertEquals(34, f.getStockpile().count("iron:INGOT"));

        // connect charges per belt, refuses to cross buildings, and refunds belts it replaces
        run("craft depot 1 - 4 0 0"); // 4
        assertEquals(30, f.getStockpile().count("iron:INGOT"));
        run("chest 4 - - 2 0 0"); // 2, in the way
        assertTrue(run("connect - 1 - 0 0 0 4 0 0").contains("Path blocked by Chest@(2, 0, 0)"));
        assertEquals("nothing charged", 28, f.getStockpile().count("iron:INGOT"));
        run("delete - - - 2 0 0"); // +2
        run("belt - 1 - 2 0 0"); // -1, will be replaced
        assertTrue(run("connect - 1 - 0 0 0 4 0 0").contains("with 3 belts for 3 iron ingot"));
        assertEquals(30 - 1 - 3 + 1, f.getStockpile().count("iron:INGOT"));
        assertTrue(f.getEntityAt(new Position(2, 0, 0)) instanceof Belt);

        // a failed placement (occupied) must not charge
        long before = f.getStockpile().count("iron:INGOT");
        assertTrue(run("craft furnace 1 - 0 0 0").contains("already occupied"));
        assertEquals(before, f.getStockpile().count("iron:INGOT"));
    }

    @Test
    public void campaignFixesBaseTimesAndSandboxDoesNot() {
        run("prod iron 1 1 0 0 0");
        assertEquals(10, ((ProducerMachine) f.getEntityAt(new Position(0, 0, 0))).getBaseProductionTime());
        run("belt 1 1 - 1 0 0");
        assertEquals(5, ((Belt) f.getEntityAt(new Position(1, 0, 0))).getBaseMoveTime());

        Factory sandbox = new Factory();
        CommandProcessor.processUserInput(sandbox, "prod iron 1 1 0 0 0", new PrintStream(new ByteArrayOutputStream()));
        assertEquals(1, ((ProducerMachine) sandbox.getEntityAt(new Position(0, 0, 0))).getBaseProductionTime());
        CommandProcessor.processUserInput(sandbox, "prod iron - 1 2 0 0", new PrintStream(new ByteArrayOutputStream()));
        assertEquals(10, ((ProducerMachine) sandbox.getEntityAt(new Position(2, 0, 0))).getBaseProductionTime());
    }

    // ---------------- research & lab ----------------

    @Test
    public void researchTreeAvailabilityAndTextViews() {
        Research r = p.research();
        assertEquals(List.of("basic_metallurgy"), r.available().stream().map(ResearchNode::getId).toList());
        String tree = r.tree();
        assertTrue(tree, tree.contains("[ ] basic_metallurgy"));
        assertTrue(tree, tree.contains(" -  wire_drawing"));
        assertTrue(tree, tree.contains("requires basic_metallurgy"));
        try {
            r.start("wire_drawing");
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("requires"));
        }
        try {
            r.start("nope");
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // unknown
        }
        assertTrue(r.start("basic_metallurgy").contains("labs now accept 10 iron ingot"));
        assertTrue(r.isActive());
        assertEquals(10, r.needs(item("iron"), ItemState.INGOT));
        assertEquals(0, r.needs(item("iron"), ItemState.ORE));
        assertTrue(r.tree().contains("[>] basic_metallurgy"));
        assertTrue(r.describe("basic_metallurgy").contains("status: available"));
        assertTrue(r.status().contains("Basic metallurgy 0%"));
        assertEquals("Already researching Basic metallurgy", r.start("basic_metallurgy"));
    }

    @Test
    public void labConsumesOnlyWantedItemsAndCompletesResearch() {
        Lab lab = new Lab(new Position(0, 0, 0), 8, 1);
        f.addEntity(lab);
        ItemStack ingot = new ItemStack(item("iron"), ItemState.INGOT, 1);
        assertFalse("no research selected: refuses everything", lab.getInputInventory().canInsert(ingot));
        assertFalse(lab.getInputInventory().addItem(item("iron"), ItemState.INGOT, 1));

        p.research().start("basic_metallurgy");
        assertTrue(lab.getInputInventory().canInsert(ingot));
        assertFalse("ore is not wanted", lab.getInputInventory().canInsert(new ItemStack(item("iron"), ItemState.ORE, 1)));
        assertTrue(lab.getInputInventory().addItem(item("iron"), ItemState.INGOT, 10));

        f.tick(Lab.TICKS_PER_ITEM * 10 + 1);
        assertTrue(p.research().isCompleted("basic_metallurgy"));
        assertFalse(p.research().isActive());
        assertEquals(10, lab.getConsumedTotal());
        assertTrue(f.getUnlocks().canBuildMachine("press", 1));
        assertTrue(f.getUnlocks().canUseRecipe("ingot_to_plate"));
        assertEquals(2, f.getUnlocks().maxTier("furnace"));
        String msg = String.join("\n", p.drainMessages());
        assertTrue(msg, msg.contains("RESEARCH COMPLETE: Basic metallurgy"));
        assertTrue(msg, msg.contains("now available: wire_drawing, gears, steelmaking"));
        assertEquals(-1, lab.getProgressPercent(), 1e-9);
    }

    @Test
    public void switchingResearchKeepsPartialProgress() {
        Research r = p.research();
        r.start("basic_metallurgy");
        r.contribute(f, item("iron"), ItemState.INGOT, 4);
        assertEquals(40.0, r.progressPercent(), 1e-9);
        r.cancel();
        assertFalse(r.isActive());
        r.start("basic_metallurgy");
        assertEquals("progress restored", 40.0, r.progressPercent(), 1e-9);
        r.contribute(f, item("iron"), ItemState.INGOT, 100); // over-contribution is capped
        assertTrue(r.isCompleted("basic_metallurgy"));
        assertTrue(r.progress().isEmpty());
    }

    @Test
    public void unresearchedRecipesAreNotRun() {
        run("craft furnace 1 - 0 0 0");
        CrafterMachine furnace = (CrafterMachine) f.getEntityAt(new Position(0, 0, 0));
        furnace.getInputInventory().addItem(item("iron"), ItemState.INGOT, 4);
        furnace.getInputInventory().addItem(item("coal"), ItemState.ORE, 2);
        f.tick(200);
        assertEquals("steel is not researched", 0, furnace.getOutputInventory().getTotalItemCount());
        assertEquals(1, furnace.getAvailableRecipes().size());
        f.getUnlocks().unlockRecipe("steel");
        f.tick(200);
        assertTrue(furnace.getOutputInventory().hasItem("steel", ItemState.INGOT, 1));
    }

    @Test
    public void speedBonusesApplyToPlacedMachinesImmediately() {
        run("craft furnace 1 - 0 0 0");
        Machine furnace = (Machine) f.getEntityAt(new Position(0, 0, 0));
        assertEquals(1.0, furnace.getSpeedMultiplier(), 1e-9);
        Rewards.none().speed("furnace", 2.0).speed(Modifiers.ALL, 1.5).apply(f);
        assertEquals(3.0, furnace.getSpeedMultiplier(), 1e-9);
        run("belt - 1 - 1 0 0");
        assertEquals(1.5, ((Belt) f.getEntityAt(new Position(1, 0, 0))).getSpeedMultiplier(), 1e-9);
        assertTrue(f.getModifiers().summary().contains("furnace x2"));
    }

    // ---------------- milestones -> victory -> contracts ----------------

    @Test
    public void victoryThenContractsUntilEveryProductIsProven() {
        p.contracts().setSeed(3);
        Depot depot = new Depot(new Position(1, 0, 1), 8);
        f.addEntity(depot);
        // ship every milestone requirement at once
        for (Milestone m : MilestoneRegistry.all()) {
            for (var e : m.getRequires().asMap().entrySet()) {
                Item it = item(ItemAmounts.itemId(e.getKey()));
                int left = e.getValue();
                while (left > 0) {
                    int n = Math.min(left, 100);
                    depot.getInputInventory().addItem(it, ItemAmounts.state(e.getKey()), n);
                    f.tick();
                    left -= n;
                }
            }
        }
        assertTrue(p.isInitialVictory());
        assertTrue(p.milestones().isVictory());
        assertNull(p.milestones().current());
        assertTrue(p.contracts().isEnabled());
        String msgs = String.join("\n", p.drainMessages());
        assertTrue(msgs, msgs.contains("CAMPAIGN COMPLETE"));
        assertTrue(msgs, msgs.contains("NEW CONTRACT"));
        assertTrue(p.milestones().status(f).contains("campaign won"));

        // fulfil contracts one by one; let one expire
        int pool = ContractRules.current().pool().size();
        boolean failedOne = false;
        for (int guard = 0; guard < 20 && !p.isFinalVictory(); guard++) {
            Contracts.Contract c = p.contracts().active();
            assertNotNull(c);
            if (!failedOne) {
                f.tick(ContractRules.current().durationTicks() + 1);
                failedOne = true;
                assertEquals(1, p.contracts().failedCount());
                assertTrue(String.join("\n", p.drainMessages()).contains("CONTRACT FAILED"));
                continue;
            }
            long before = f.getStockpile().count("iron:INGOT");
            depot.getInputInventory().addItem(item(ItemAmounts.itemId(c.key)), ItemAmounts.state(c.key), c.amount);
            f.tick(2);
            assertTrue(p.contracts().fulfilled().contains(c.key));
            assertEquals("paid 1 iron ingot per item", before + c.amount, f.getStockpile().count("iron:INGOT"));
        }
        assertTrue(p.isFinalVictory());
        assertEquals(pool, p.contracts().fulfilled().size());
        String fin = String.join("\n", p.drainMessages());
        assertTrue(fin, fin.contains("FINAL VICTORY"));
        assertTrue(p.contracts().status(f).contains("FINAL VICTORY"));
        f.tick(100); // nothing more happens
        assertNull(p.contracts().active());
    }

    @Test
    public void statusAndGuideCommands() {
        assertTrue(run("progress").contains("Milestone 1/6"));
        assertTrue(run("milestones").contains("[>] 1. First ingots"));
        assertTrue(run("research").contains("[ ] basic_metallurgy"));
        assertTrue(run("research info basic_metallurgy").contains("cost: 10 iron ingot"));
        assertTrue(run("research basic_metallurgy").contains("Researching"));
        assertTrue(run("research cancel").contains("cancelled"));
        assertTrue(run("contracts").contains("start after the last milestone"));
        assertTrue(run("stockpile").contains("40 iron ingot"));
        String guide = run("guide");
        assertTrue(guide.contains("DEPOT"));
        assertTrue(guide.contains("STOCKPILE"));
        assertTrue(guide.contains("LAB"));

        Factory sandbox = new Factory();
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        CommandProcessor.processUserInput(sandbox, "research", new PrintStream(buf, true));
        assertTrue(buf.toString().contains("No campaign running"));
    }

    @Test
    public void valueTypes() {
        ItemAmounts a = ItemAmounts.of("iron:INGOT", 6, "gear:RAW", 2);
        assertEquals(8, a.total());
        assertEquals(ItemAmounts.of("iron:INGOT", 12, "gear:RAW", 4), a.scaled(2));
        assertEquals(ItemAmounts.of("iron:INGOT", 9, "gear:RAW", 3), a.scaled(1.5));
        assertEquals("2 gear raw, 6 iron ingot", a.describe());
        assertEquals("nothing", ItemAmounts.NONE.describe());
        assertEquals(ItemAmounts.of("iron:INGOT", 7, "gear:RAW", 2), a.plus(ItemAmounts.of("iron:INGOT", 1)));
        try {
            ItemAmounts.of("iron", 1);
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // no state
        }
        try {
            ItemAmounts.of("iron:LIQUID", 1);
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // unknown state
        }

        Stockpile s = new Stockpile();
        s.add(a);
        assertTrue(s.has(ItemAmounts.of("iron:INGOT", 6)));
        assertFalse(s.has(ItemAmounts.of("iron:INGOT", 7)));
        assertEquals(ItemAmounts.of("iron:INGOT", 1), s.missing(ItemAmounts.of("iron:INGOT", 7)));
        assertFalse(s.take(ItemAmounts.of("iron:INGOT", 7)));
        assertTrue(s.take(ItemAmounts.of("iron:INGOT", 6)));
        assertEquals(0, s.count("iron:INGOT"));
        assertEquals(Map.of("gear:RAW", 2L), s.asMap());
        assertTrue(s.summary().contains("2 gear raw"));

        Rewards r = Rewards.none().machine("press").plot(0, 1, 1).beltTier(2).stockpile(ItemAmounts.of("iron:INGOT", 3));
        assertTrue(r.expandsSpace());
        assertTrue(r.improvesMachines());
        assertEquals(4, r.describe().size());
        assertTrue(Rewards.none().isEmpty());
    }
}
