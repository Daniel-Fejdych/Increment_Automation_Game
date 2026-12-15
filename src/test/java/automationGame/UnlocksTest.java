package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class UnlocksTest {

    private Factory factory;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        ContentLoader.loadDefaults();
        factory = new Factory();
    }

    @After
    public void tearDown() {
        ContentLoader.clearAll();
    }

    private String run(String line) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        CommandProcessor.processUserInput(factory, line, new PrintStream(buf, true));
        return buf.toString();
    }

    @Test
    public void newFactoriesAllowEverything() {
        Unlocks u = factory.getUnlocks();
        assertTrue(u.unrestricted());
        assertNull(u.checkMachine("furnace", 9));
        assertNull(u.checkMinable("iron"));
        assertNull(u.checkBelt(5));
        assertNull(u.checkChest(64));
        assertEquals("Unlocks[everything]", u.toString());
        assertTrue(run("craft press 5 - 0 0 0").contains("Placed press"));
    }

    @Test
    public void restrictedModeBlocksUntilUnlocked() {
        Unlocks u = factory.getUnlocks();
        u.restrict();
        assertFalse(u.unrestricted());

        assertNotNull(u.checkMachine("furnace", 1));
        assertFalse(u.canBuildMachine("furnace", 1));
        assertTrue(run("craft furnace 1 - 0 0 0").contains("Locked: 'furnace' is not unlocked yet"));
        assertNull(factory.getEntityAt(new Position(0, 0, 0)));

        u.unlockMachine("furnace");
        assertTrue(u.canBuildMachine("furnace", 1));
        assertTrue("no land yet", run("craft furnace 1 - 0 0 0").contains("Locked: no land at (0, 0, 0)"));
        assertNotNull(u.checkPosition(new Position(0, 0, 0)));
        u.unlockPlot(0, 0, 0);
        assertNull(u.checkPosition(new Position(0, 0, 0)));
        assertNull(u.checkPosition(new Position(Unlocks.PLOT_SIZE - 1, 0, Unlocks.PLOT_SIZE - 1)));
        assertNotNull("next plot east is still locked", u.checkPosition(new Position(Unlocks.PLOT_SIZE, 0, 0)));
        assertNotNull("negative coordinates belong to plot -1", u.checkPosition(new Position(-1, 0, 0)));
        assertNotNull("other layer is still locked", u.checkPosition(new Position(0, 1, 0)));
        assertTrue(u.isPlotUnlocked(0, 0, 0));
        assertEquals(new Unlocks.Plot(0, -1, -1), Unlocks.Plot.containing(new Position(-1, 0, -8)));
        assertTrue(run("craft furnace 1 - 0 0 0").contains("Placed furnace"));

        assertTrue(run("prod iron 5 1 1 0 0").contains("Locked: mining 'iron'"));
        u.unlockItem("iron");
        assertTrue(run("prod iron 5 1 1 0 0").contains("Locked: 'miner' is not unlocked yet"));
        u.unlockMachine("miner");
        assertTrue(run("prod iron 5 1 1 0 0").contains("Placed Iron miner"));
        assertTrue(u.unlockedMachines().contains("furnace"));
        assertTrue(u.unlockedItems().contains("iron"));
        assertTrue(u.toString().contains("furnace"));

        u.allowEverything();
        assertTrue(run("craft press 1 - 2 0 0").contains("Placed press"));
    }

    @Test
    public void tierLimitsApplyEvenWhenUnrestricted() {
        Unlocks u = factory.getUnlocks();
        u.setMaxTier("furnace", 2);
        assertNull(u.checkMachine("furnace", 2));
        assertTrue(run("craft furnace 3 - 0 0 0").contains("max tier 2"));
        assertTrue(run("craft furnace 2 - 0 0 0").contains("Placed furnace"));
        assertTrue("other machines unaffected", run("craft press 4 - 1 0 0").contains("Placed press"));

        u.setMaxMachineTier(1);
        assertTrue(run("craft press 2 - 2 0 0").contains("max tier 1"));
        assertTrue(run("prod iron 5 2 3 0 0").contains("max tier 1"));

        u.setMaxBeltTier(1);
        assertTrue(run("belt 5 2 - 4 0 0").contains("belt tier 2 is not unlocked"));
        assertTrue(run("connect 5 2 - 0 0 0 1 0 0").contains("belt tier 2 is not unlocked"));
        assertTrue(run("belt 5 1 - 4 0 0").contains("Placed belt"));

        u.setMaxChestSlots(4);
        assertTrue(run("chest 8 - - 5 0 0").contains("more than 4 slots"));
        assertTrue(run("chest 4 - - 5 0 0").contains("Placed chest"));
    }
}
