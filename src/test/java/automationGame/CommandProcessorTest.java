package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class CommandProcessorTest {

    private Factory factory;
    private ByteArrayOutputStream buf;
    private PrintStream out;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        ContentLoader.loadDefaults();
        factory = new Factory();
        buf = new ByteArrayOutputStream();
        out = new PrintStream(buf, true, StandardCharsets.UTF_8);
    }

    @After
    public void tearDown() {
        ContentLoader.clearAll();
    }

    private boolean run(String line) {
        buf.reset();
        return CommandProcessor.processUserInput(factory, line, out);
    }

    private String output() {
        return buf.toString(StandardCharsets.UTF_8);
    }

    @Test
    public void craftPlacesACrafterMachine() {
        assertTrue(run("craft furnace 2 - 1 0 3"));
        WorldEntity e = factory.getEntityAt(new Position(1, 0, 3));
        assertTrue(e instanceof CrafterMachine);
        assertEquals(2, ((Machine) e).getTier());
        assertTrue(output().contains("Placed furnace"));
    }

    @Test
    public void commandsAreCaseInsensitiveAndTolerateExtraWhitespace() {
        assertTrue(run("  CHEST 4 - - 0 0 0  "));
        assertTrue(factory.getEntityAt(new Position(0, 0, 0)) instanceof Chest);
    }

    @Test
    public void prodPlacesAMiner() {
        assertTrue(run("prod copper 10 1 0 0 0"));
        WorldEntity e = factory.getEntityAt(new Position(0, 0, 0));
        assertTrue(e instanceof ProducerMachine);
        assertEquals("copper", ((ProducerMachine) e).getProducedItem().getId());
        assertEquals(ItemState.ORE, ((ProducerMachine) e).getProducedState());
    }

    @Test
    public void prodRejectsUnknownItemAndItemsWithoutOre() {
        assertTrue(run("prod unobtainium 10 1 0 0 0"));
        assertTrue(output(), output().contains("Unknown item"));
        assertNull(factory.getEntityAt(new Position(0, 0, 0)));

        assertTrue(run("prod gear 10 1 0 0 0"));
        assertTrue(output(), output().contains("cannot be produced in state ORE"));
        assertNull(factory.getEntityAt(new Position(0, 0, 0)));
    }

    @Test
    public void tooFewArgumentsPrintsUsageInsteadOfCrashing() {
        // Regression: "craft" checked for 5 args but used args[5].
        assertTrue(run("craft furnace 1 - 0 0"));
        assertTrue(output(), output().contains("Usage: craft"));
        assertTrue(run("chest 4 - - 0 0"));
        assertTrue(output(), output().contains("Usage: chest"));
        assertTrue(run("belt 4 1 - 0"));
        assertTrue(output(), output().contains("Usage: belt"));
        assertTrue(run("connect 1 1 - 0 0 0"));
        assertTrue(output(), output().contains("Usage: connect"));
        assertTrue(run("wait"));
        assertTrue(output(), output().contains("Usage: wait"));
        assertTrue(run("print"));
        assertTrue(output(), output().contains("Usage: print"));
        assertTrue(factory.getEntities().isEmpty());
    }

    @Test
    public void nonNumericArgumentsAreReported() {
        assertTrue(run("chest four - - 0 0 0"));
        assertTrue(output(), output().contains("slots must be a whole number"));
        assertTrue(run("wait -"));
        assertTrue(output(), output().contains("Missing value for ticks"));
        assertTrue(factory.getEntities().isEmpty());
    }

    @Test
    public void unknownMachineAndBadTierAreReported() {
        assertTrue(run("craft teleporter 1 - 0 0 0"));
        assertTrue(output(), output().contains("Unknown machine"));
        assertTrue(run("craft furnace 0 - 0 0 0"));
        assertTrue(output(), output().contains("Tier must be at least 1"));
        assertTrue(factory.getEntities().isEmpty());
    }

    @Test
    public void occupiedCellIsReported() {
        run("chest 4 - - 0 0 0");
        assertTrue(run("craft furnace 1 - 0 0 0"));
        assertTrue(output(), output().contains("already occupied"));
        assertTrue(factory.getEntityAt(new Position(0, 0, 0)) instanceof Chest);
    }

    @Test
    public void connectDoesNotFallThroughToDelete() {
        // Regression: the "connect" case was missing a break and ran "delete" too.
        run("prod iron 5 1 0 0 0");
        run("chest 8 - - 3 0 0");
        assertTrue(run("connect 2 1 - 0 0 0 3 0 0"));
        assertTrue(output(), output().contains("Connected"));
        assertFalse(output(), output().contains("DELETE"));
        assertEquals(2, factory.getBelts().size());
        assertNotNull(factory.getEntityAt(new Position(0, 0, 0)));

        run("wait 100");
        Chest chest = (Chest) factory.getEntityAt(new Position(3, 0, 0));
        assertTrue(chest.getInputInventory().getTotalItemCount() > 0);
    }

    @Test
    public void connectErrorsAreReported() {
        run("chest 8 - - 0 0 0");
        assertTrue(run("connect 2 1 - 0 0 0 3 0 0"));
        assertTrue(output(), output().contains("Both endpoints"));
    }

    @Test
    public void deleteRemovesEntity() {
        run("chest 4 - - 2 0 2");
        assertTrue(run("delete - - - 2 0 2"));
        assertTrue(output(), output().contains("Removed"));
        assertNull(factory.getEntityAt(new Position(2, 0, 2)));

        assertTrue(run("delete - - - 2 0 2"));
        assertTrue(output(), output().contains("Nothing at"));
    }

    @Test
    public void beltCommandPlacesAndAutoConnects() {
        run("prod iron 1 1 0 0 0");
        run("chest 4 - - 2 0 0");
        assertTrue(run("belt 1 1 - 1 0 0"));
        Belt belt = (Belt) factory.getEntityAt(new Position(1, 0, 0));
        assertNotNull(belt.getInput());
        assertNotNull(belt.getOutput());
        assertFalse(output(), output().contains("not yet connected"));
    }

    @Test
    public void waitAdvancesTicksAndPrintsLayerZero() {
        run("prod iron 2 1 0 0 0");
        assertTrue(run("wait 10"));
        assertEquals(10, factory.getTickCount());
        assertTrue(output(), output().contains("slice at y = 0"));
        assertTrue(output(), output().contains("O:5"));
    }

    @Test
    public void printShowsRequestedLayer() {
        run("chest 4 - - 0 5 0");
        assertTrue(run("print 5"));
        assertTrue(output(), output().contains("C[0 | 0/4 slots]"));
        assertTrue(run("print 0"));
        assertTrue(output(), output().contains("No entities at y = 0"));
    }

    @Test
    public void inspectShowsInventories() {
        run("chest 4 - - 0 0 0");
        Chest c = (Chest) factory.getEntityAt(new Position(0, 0, 0));
        c.getInputInventory().addItem(ItemRegistry.require("iron"), ItemState.INGOT, 3);
        assertTrue(run("inspect - - - 0 0 0"));
        assertTrue(output(), output().contains("Iron (INGOT) x3"));
        assertTrue(run("inspect - - - 9 9 9"));
        assertTrue(output(), output().contains("Nothing at"));
    }

    @Test
    public void helpExitAndUnknown() {
        assertTrue(run("help"));
        assertTrue(output().contains("connect"));
        assertTrue(run("bogus 1 2 3"));
        assertTrue(output(), output().contains("Unknown command: bogus"));
        assertTrue(run("   "));
        assertTrue(output(), output().contains("No input"));
        assertFalse(run("exit"));
        assertFalse(run("QUIT"));
    }

    @Test
    public void scannerVariantStopsAtEndOfInput() {
        PrintStream original = System.out;
        System.setOut(out);
        try {
            Scanner sc = new Scanner("chest 4 - - 0 0 0\n\nexit\nchest 4 - - 1 0 0\n");
            assertTrue(CommandProcessor.processUserInput(factory, sc));
            assertTrue(CommandProcessor.processUserInput(factory, sc)); // blank line
            assertFalse(CommandProcessor.processUserInput(factory, sc)); // exit
            assertNotNull(factory.getEntityAt(new Position(0, 0, 0)));

            Scanner empty = new Scanner("");
            assertFalse("EOF ends the game instead of throwing", CommandProcessor.processUserInput(factory, empty));
        } finally {
            System.setOut(original);
        }
    }

    @Test
    public void buildCommandLineReplacesBlanksWithPlaceholders() {
        String line = CommandProcessor.buildCommandLine("delete", "", " ", null, "1", "2", "3", "", "", "");
        assertEquals("delete - - - 1 2 3 - - -", line);
        assertTrue(run("chest 1 - - 1 2 3"));
        assertTrue(run(line));
        assertNull(factory.getEntityAt(new Position(1, 2, 3)));
        assertEquals("help", CommandProcessor.buildCommandLine("help"));
    }
}
