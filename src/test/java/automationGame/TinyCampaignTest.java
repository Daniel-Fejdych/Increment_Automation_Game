package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** The tiny example progression must be winnable quickly; this also documents how to play it. */
public class TinyCampaignTest {

    private Factory f;
    private Progression p;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        ProgressionPacks.load("tiny");
        f = new Factory();
        p = Progression.start(f);
        p.contracts().setSeed(1);
    }

    @After
    public void tearDown() {
        ContentLoader.clearAll();
    }

    private void run(String cmd) {
        String out = SaveEdits.run(f, cmd);
        if (out.contains("Error:")) throw new AssertionError(cmd + " -> " + out);
    }

    private void until(java.util.function.BooleanSupplier done, int max) {
        for (int i = 0; i < max && !done.getAsBoolean(); i++) f.tick();
        assertTrue("timed out: " + p.status(f), done.getAsBoolean());
    }

    @Test
    public void tinyCampaignToFinalVictory() {
        assertEquals(20, f.getStockpile().count("iron:INGOT"));
        run("prod iron - 1 0 0 0");          // 3
        run("craft furnace 1 - 2 0 0");      // 4
        run("craft depot 1 - 4 0 0");        // 2
        run("connect - 1 - 0 0 0 2 0 0");    // 1
        run("connect - 1 - 2 0 0 4 0 0");    // 1
        run("craft lab 1 - 2 0 2");          // 3
        run("connect - 1 - 2 0 0 2 0 2");    // 1
        assertEquals(20 - 15, f.getStockpile().count("iron:INGOT"));
        until(() -> p.milestones().isCompleted("first_ingots"), 3000);
        run("research hot_furnaces");
        until(() -> p.research().isCompleted("hot_furnaces"), 3000);
        assertEquals(2.0, f.getModifiers().speed("furnace"), 1e-9);
        until(() -> p.isInitialVictory(), 6000);
        long victory = f.getTickCount();
        until(() -> p.isFinalVictory(), 10000);
        System.out.println("Tiny campaign: initial victory at tick " + victory + ", final victory at tick " + f.getTickCount());
        assertTrue(f.getTickCount() < 12000);
    }
}
