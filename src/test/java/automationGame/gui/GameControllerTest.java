package automationGame.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import automationGame.Chest;
import automationGame.ContentLoader;
import automationGame.Factory;
import automationGame.Position;

import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class GameControllerTest {

    private Factory factory;
    private GameController c;
    private final List<GameController.Change> changes = new ArrayList<>();

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        ContentLoader.loadDefaults();
        factory = new Factory();
        c = new GameController(factory);
        c.addListener(changes::add);
    }

    @After
    public void tearDown() {
        c.setRunning(false);
        ContentLoader.clearAll();
    }

    @Test
    public void runExecutesCommandsAndLogsOutput() {
        String out = c.run("chest 4 - - 1 0 1");
        assertTrue(out, out.contains("Placed chest"));
        assertTrue(factory.getEntityAt(new Position(1, 0, 1)) instanceof Chest);
        List<String> log = c.log();
        assertEquals("> chest 4 - - 1 0 1", log.get(log.size() - 2));
        assertTrue(log.get(log.size() - 1).contains("Placed chest"));
        assertTrue(changes.contains(GameController.Change.WORLD));
        assertTrue(changes.contains(GameController.Change.LOG));
    }

    @Test
    public void runStripsAnsiColours() {
        c.run("chest 4 - - 0 0 0");
        String out = c.run("print 0");
        assertFalse(out.contains("\u001B["));
        assertTrue(out.contains("C[0 | 0/4 slots]"));
    }

    @Test
    public void exitCommandStopsTheSimulation() {
        c.setRunning(true);
        assertTrue(c.isRunning());
        c.run("exit");
        assertFalse(c.isRunning());
    }

    @Test
    public void tickAdvancesTheFactory() {
        c.run("prod iron 2 1 0 0 0");
        changes.clear();
        c.tick(4);
        assertEquals(4, c.tickCount());
        assertEquals(List.of(GameController.Change.WORLD), changes);
    }

    @Test
    public void layerSelectionAndTools() {
        c.layerUp();
        c.layerUp();
        c.layerDown();
        assertEquals(1, c.layer());
        c.setLayer(1); // no change -> no event
        assertEquals(3, changes.stream().filter(ch -> ch == GameController.Change.LAYER).count());

        Position p = new Position(2, 1, 2);
        c.select(p);
        assertEquals(p, c.selected());
        assertTrue(changes.contains(GameController.Change.SELECTION));

        assertTrue(c.selectToolByKey('5'));
        assertTrue(c.tool() instanceof Tools.BeltTool);
        assertFalse(c.selectToolByKey('z'));
        c.setConnectSource(p);
        c.setTool(c.tools().get(0));
        assertNull("changing tool cancels a pending connect", c.connectSource());
        try {
            c.setTool(new Tools.SelectTool());
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // unknown tool instance
        }
    }

    @Test
    public void styleCycling() {
        assertSame(Styles.DEFAULT, c.style());
        c.nextStyle(1);
        assertSame(Styles.ALL.get(1), c.style());
        c.nextStyle(-1);
        assertSame(Styles.ALL.get(0), c.style());
        c.setStyle(Styles.NEON);
        assertSame(Styles.NEON, c.style());
        assertTrue(c.log().get(c.log().size() - 1).startsWith("Style: Neon"));
        assertTrue(changes.contains(GameController.Change.STYLE));
    }

    @Test
    public void describeAndBounds() {
        assertTrue(c.describe(null).contains("Nothing selected"));
        assertTrue(c.describe(new Position(5, 5, 5)).contains("Empty cell"));
        assertNull(c.layerBounds(0));

        c.run("prod iron 5 1 0 0 0");
        c.run("chest 4 - - 3 0 2");
        c.run("connect 1 1 - 0 0 0 3 0 2");
        int[] b = c.layerBounds(0);
        assertEquals(0, b[0]);
        assertEquals(3, b[1]);
        assertEquals(0, b[2]);
        assertEquals(2, b[3]);

        String miner = c.describe(new Position(0, 0, 0));
        assertTrue(miner, miner.contains("Iron miner"));
        assertTrue(miner, miner.contains("Output Inventory"));
        assertFalse("producers have no input inventory to show", miner.contains("Input Inventory"));
        String belt = c.describe(new Position(1, 0, 0));
        assertTrue(belt, belt.contains("Pulls from"));
        assertTrue(belt, belt.contains("Pushes to"));
        assertNotNull(c.cellInfo(new Position(1, 0, 0)).flowOut());
    }

    @Test
    public void speedAndTimerPlan() {
        assertEquals(60, c.ticksPerSecond());
        c.setTicksPerSecond(60);
        assertEquals(60, c.ticksPerSecond());
        int[] slow = GameController.timerPlan(1);
        assertEquals(1000, slow[0]);
        assertEquals(1, slow[1]);
        int[] fast = GameController.timerPlan(240);
        assertEquals(16, fast[0]);
        assertEquals(4, fast[1]);
        try {
            c.setTicksPerSecond(0);
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // invalid speed
        }
    }

    @Test
    public void runningTimerTicks() throws Exception {
        c.setTicksPerSecond(240);
        c.setRunning(true);
        c.setTicksPerSecond(60); // restart while running
        long deadline = System.currentTimeMillis() + 5000;
        while (c.tickCount() == 0 && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        c.setRunning(false);
        assertTrue("timer should have ticked", c.tickCount() > 0);
        long after = c.tickCount();
        Thread.sleep(80);
        assertEquals("stopped timer must not tick", after, c.tickCount());
        c.toggleRunning();
        assertTrue(c.isRunning());
        c.toggleRunning();
        assertFalse(c.isRunning());
    }

    @Test
    public void logIsBounded() {
        for (int i = 0; i < 1000; i++) c.log("line " + i);
        assertTrue(c.log().size() <= 400);
        assertEquals("line 999", c.log().get(c.log().size() - 1));
    }

    @Test
    public void ghostLayersToggle() {
        assertTrue(c.ghostLayers());
        c.setGhostLayers(false);
        assertFalse(c.ghostLayers());
        assertTrue(changes.contains(GameController.Change.VIEW));
    }
}
