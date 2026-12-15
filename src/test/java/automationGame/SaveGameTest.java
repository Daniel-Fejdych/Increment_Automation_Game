package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class SaveGameTest {

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        ContentLoader.loadDefaults();
    }

    @After
    public void tearDown() {
        ContentLoader.clearAll();
    }

    private static void run(Factory f, String cmd) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        CommandProcessor.processUserInput(f, cmd, new PrintStream(buf, true));
        if (buf.toString().contains("Error:")) throw new AssertionError(cmd + " -> " + buf);
    }

    /** A campaign factory in the middle of things: running lines, research in progress, belts in flight. */
    private static Factory busyCampaign() {
        Factory f = new Factory();
        Progression p = Progression.start(f);
        run(f, "prod iron - 1 0 0 0");
        run(f, "craft furnace 1 - 3 0 0");
        run(f, "craft depot 1 - 6 0 0");
        run(f, "connect - 1 - 0 0 0 3 0 0");
        run(f, "connect - 1 - 3 0 0 6 0 0");
        run(f, "chest 4 - - 0 0 3");
        f.tick(600);
        run(f, "craft lab 1 - 3 0 3");
        run(f, "connect - 1 - 3 0 0 3 0 3");
        run(f, "research basic_metallurgy");
        f.tick(333);
        ((Chest) f.getEntityAt(new Position(0, 0, 3))).getInputInventory().addItem(ItemRegistry.require("coal"), ItemState.ORE, 7);
        p.drainMessages();
        return f;
    }

    private static String snapshot(Factory f) {
        StringBuilder sb = new StringBuilder();
        sb.append(f.renderSliceAtY(0, false));
        sb.append(f.getStatistics().summary()).append('\n');
        sb.append(f.getStockpile().summary()).append('\n');
        sb.append(f.getUnlocks()).append('\n');
        if (f.getProgression() != null) sb.append(f.getProgression().status(f)).append('\n');
        for (Belt b : f.getBelts()) {
            sb.append(b.getPosition()).append(b.getPreferredInput()).append(b.getPreferredOutput())
              .append(b.getInput()).append(b.getOutput()).append(b.getProgress()).append('\n');
        }
        return sb.toString();
    }

    @Test
    public void roundTripPreservesEverythingAndContinuesIdentically() throws Exception {
        Factory original = busyCampaign();
        String before = snapshot(original);

        StringWriter w = new StringWriter();
        SaveGame.save(original, w);
        String json = w.toString();
        assertTrue(json.contains("\"campaign\": true"));
        assertTrue(json.contains("\"activeRecipe\": \"universal_smelting\"") || json.contains("\"progress\""));

        Factory loaded = new Factory();
        loaded.addEntity(new Chest(new Position(9, 0, 9), 1)); // will be replaced by the load
        SaveGame.load(loaded, new StringReader(json));

        assertEquals(before, snapshot(loaded));
        assertNull(loaded.getEntityAt(new Position(9, 0, 9)));
        assertEquals(original.getTickCount(), loaded.getTickCount());
        assertTrue(loaded.isCampaign());
        assertTrue(loaded.getProgression().research().isActive());
        assertEquals(original.getProgression().research().progressPercent(),
                loaded.getProgression().research().progressPercent(), 1e-9);
        assertEquals(7, ((Chest) loaded.getEntityAt(new Position(0, 0, 3))).getInputInventory().getTotalItemCount());
        assertEquals(1, loaded.getProgression().milestones().completed().size());

        // both factories evolve identically afterwards (belt order is seeded identically)
        original.tick(500);
        loaded.tick(500);
        assertEquals(snapshot(original), snapshot(loaded));
        Research r = loaded.getProgression().research();
        assertTrue("research went on after loading", r.isCompleted("basic_metallurgy") || r.progressPercent() > 0);
    }

    @Test
    public void sandboxRoundTrip() throws Exception {
        Factory f = new Factory();
        run(f, "prod copper 3 2 0 0 0");
        run(f, "craft press 3 - 2 0 0");
        run(f, "connect 2 2 - 0 0 0 2 0 0");
        f.tick(50);
        StringWriter w = new StringWriter();
        SaveGame.save(f, w);
        Factory g = new Factory();
        SaveGame.load(g, new StringReader(w.toString()));
        assertFalse(g.isCampaign());
        assertTrue(g.getUnlocks().unrestricted());
        ProducerMachine miner = (ProducerMachine) g.getEntityAt(new Position(0, 0, 0));
        assertEquals(3, miner.getBaseProductionTime());
        assertEquals(2, miner.getTier());
        assertEquals("copper", miner.getProducedItem().getId());
        assertEquals(3, ((Machine) g.getEntityAt(new Position(2, 0, 0))).getTier());
        assertEquals(2, ((Belt) g.getEntityAt(new Position(1, 0, 0))).getBaseMoveTime());
        assertEquals(snapshot(f), snapshot(g));
    }

    @Test
    public void filesAndCommands() throws Exception {
        Path file = Files.createTempFile("factory", ".json");
        try {
            Factory f = busyCampaign();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            CommandProcessor.processUserInput(f, "save " + file, new PrintStream(buf, true));
            assertTrue(buf.toString(), buf.toString().contains("Saved to"));

            Factory g = new Factory();
            buf.reset();
            CommandProcessor.processUserInput(g, "load " + file, new PrintStream(buf, true));
            assertTrue(buf.toString(), buf.toString().contains("Loaded"));
            assertEquals(snapshot(f), snapshot(g));

            buf.reset();
            CommandProcessor.processUserInput(g, "load /no/such/file.json", new PrintStream(buf, true));
            assertTrue(buf.toString(), buf.toString().contains("Could not load"));
            buf.reset();
            // a path below an existing *file* cannot be created on any platform
            // (on Windows "/no/such/dir" would simply be created on the current drive)
            CommandProcessor.processUserInput(g, "save " + file + "/sub/x.json", new PrintStream(buf, true));
            assertTrue(buf.toString(), buf.toString().contains("Could not save"));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    public void badSavesAreReported() {
        Factory f = new Factory();
        assertSaveError(f, "{ not json", "Malformed");
        assertSaveError(f, "[]", "JSON object");
        assertSaveError(f, "{\"version\": 99}", "Unsupported save version");
        String unknownItem = "{\"version\":1,\"tick\":0,\"campaign\":false,\"unlocks\":{\"unrestricted\":true,\"machines\":[],"
                + "\"items\":[],\"recipes\":[],\"maxTier\":{},\"plots\":[]},\"modifiers\":{},\"stockpile\":{},"
                + "\"statistics\":{\"beltMoves\":0,\"placed\":0,\"removed\":0},"
                + "\"entities\":[{\"type\":\"chest\",\"pos\":[0,0,0],\"slots\":1,\"items\":[[\"unobtainium:ORE\",1]]}]}";
        assertSaveError(f, unknownItem, "unknown item");
        String unknownType = unknownItem.replace("\"type\":\"chest\"", "\"type\":\"teleporter\"");
        assertSaveError(f, unknownType, "Unknown entity type");
    }

    private static void assertSaveError(Factory f, String json, String fragment) {
        try {
            SaveGame.load(f, new StringReader(json));
        } catch (SaveGame.SaveException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(fragment));
            return;
        }
        throw new AssertionError("expected SaveException mentioning " + fragment);
    }

    @Test
    public void lockedLandIsRestoredBeforeEntitiesArePlaced() throws Exception {
        Factory f = busyCampaign();
        StringWriter w = new StringWriter();
        SaveGame.save(f, w);
        Factory g = new Factory();
        SaveGame.load(g, new StringReader(w.toString()));
        assertFalse(g.getUnlocks().unrestricted());
        assertNotNull(g.getEntityAt(new Position(0, 0, 0)));
        assertFalse(g.getUnlocks().canBuildAt(new Position(20, 0, 0)));
    }
}
