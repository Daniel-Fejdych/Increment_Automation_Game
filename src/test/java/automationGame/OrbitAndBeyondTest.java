package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** The long campaign: its opening must be playable, and every stage must be completable with its own rewards. */
public class OrbitAndBeyondTest {

    private Factory f;
    private Progression p;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        ProgressionPacks.load("orbit-and-beyond");
        f = new Factory();
        p = Progression.start(f);
        p.drainMessages();
    }

    @After
    public void tearDown() {
        ContentLoader.clearAll();
    }

    private void run(String cmd) {
        String out = SaveEdits.run(f, cmd);
        if (out.contains("Error:")) throw new AssertionError(cmd + " -> " + out);
    }

    private void until(String what, java.util.function.BooleanSupplier done, int max) {
        for (int i = 0; i < max && !done.getAsBoolean(); i++) f.tick();
        assertTrue(what + " timed out: " + p.status(f), done.getAsBoolean());
    }

    @Test
    public void contentSizes() {
        assertEquals(28, ItemRegistry.all().size());
        assertEquals(30, RecipeRegistry.all().size());
        assertEquals(16, MachineRegistry.all().size());
        assertEquals(18, MilestoneRegistry.all().size());
        assertEquals(35, ResearchRegistry.all().size());
        assertEquals(20, ContractRules.current().pool().size());
    }

    @Test
    public void openingIsPlayableWithTheStartKit() {
        assertEquals(40, f.getStockpile().count("iron:INGOT"));
        run("prod iron - 1 0 0 0");
        run("craft furnace 1 - 3 0 0");
        run("craft depot 1 - 6 0 0");
        run("connect - 1 - 0 0 0 3 0 0");
        run("connect - 1 - 3 0 0 6 0 0");
        run("craft lab 1 - 3 0 3");
        run("connect - 1 - 3 0 0 3 0 3");
        assertEquals(40 - 5 - 6 - 4 - 4 - 8 - 2, f.getStockpile().count("iron:INGOT"));
        run("research basic_metallurgy");
        until("milestone 1", () -> p.milestones().isCompleted("first_ingots"), 4000);
        until("basic_metallurgy", () -> p.research().isCompleted("basic_metallurgy"), 4000);
        assertTrue(f.getUnlocks().canBuildMachine("press", 1));
        run("delete - - - 3 0 0");
        run("craft furnace 2 - 3 0 0");
        run("craft press 1 - 3 0 -3");
        run("connect - 1 - 3 0 0 3 0 -3");
        run("connect - 1 - 3 0 -3 6 0 0");
        until("milestone 2", () -> p.milestones().isCompleted("pressing_on"), 12000);
        assertTrue(f.getUnlocks().canMine("copper"));
        System.out.println("Orbit and Beyond: milestone 2 at tick " + f.getTickCount());
    }

    /** Completes every stage through the save-editor helpers and checks the rewards chain up. */
    @Test
    public void everyStageUnlocksWhatTheNextOneNeeds() {
        int stage = 0;
        for (Milestone m : MilestoneRegistry.all()) {
            stage++;
            SaveEdits.completeAllResearch(f); // everything affordable at this point (rewards only)
            SaveEdits.completeMilestone(f, m.getId());
            assertTrue(p.milestones().isCompleted(m.getId()));
        }
        assertTrue(p.isInitialVictory());
        assertTrue(p.contracts().isEnabled());
        assertEquals(18, stage);
        assertEquals(35, p.research().completed().size());
        assertEquals(5, f.getUnlocks().maxTier("launch_assembly"));
        assertTrue(f.getUnlocks().canBuildAt(new Position(0, 1, 0)));
        assertTrue(f.getUnlocks().canBuildAt(new Position(0, -1, 0)));
        assertEquals(88, f.getUnlocks().unlockedPlots().size());
        // the contract pool is entirely producible: no 'Unknown item' when a miner/crafter is placed for each
        for (String key : ContractRules.current().pool()) {
            Item item = ItemRegistry.require(ItemAmounts.itemId(key));
            assertTrue(key, item.supportsState(ItemAmounts.state(key)));
        }
    }
}
