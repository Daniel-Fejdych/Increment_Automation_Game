package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** The upgrade/tick/help commands, the research queue, status lines and autosave. */
public class QualityOfLifeTest {

    private Factory f;
    private Progression p;
    private Path tmp;
    private Path oldSaves;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        ContentLoader.loadDefaults();
        tmp = Files.createTempDirectory("qol");
        oldSaves = ProgressionPacks.savesDir();
        ProgressionPacks.setSavesDir(tmp);
        f = new Factory();
        p = Progression.start(f);
        p.drainMessages();
    }

    @After
    public void tearDown() throws Exception {
        ProgressionPacks.setSavesDir(oldSaves);
        ContentLoader.clearAll();
        TestFiles.deleteRecursively(tmp);
    }

    private String run(String cmd) {
        return SaveEdits.run(f, cmd);
    }

    @Test
    public void upgradePaysTheDifferenceAndKeepsContents() {
        f.getUnlocks().setMaxTier("furnace", 3);
        run("craft furnace 1 - 0 0 0");
        CrafterMachine furnace = (CrafterMachine) f.getEntityAt(new Position(0, 0, 0));
        furnace.getInputInventory().addItem(ItemRegistry.require("iron"), ItemState.ORE, 7);
        long before = f.getStockpile().count("iron:INGOT");

        String out = run("upgrade 2 - - 0 0 0");
        assertTrue(out, out.contains("Upgraded furnace at (0, 0, 0) to tier 2 for 6 iron ingot"));
        Machine upgraded = (Machine) f.getEntityAt(new Position(0, 0, 0));
        assertEquals(2, upgraded.getTier());
        assertEquals("contents kept", 7, upgraded.getInputInventory().getTotalItemCount());
        assertEquals(before - 6, f.getStockpile().count("iron:INGOT"));

        out = run("upgrade 1 - - 0 0 0");
        assertTrue(out, out.contains("Downgraded") && out.contains("refunded 6 iron ingot"));
        assertEquals(before, f.getStockpile().count("iron:INGOT"));

        assertTrue(run("upgrade 1 - - 0 0 0").contains("already is tier 1"));
        assertTrue(run("upgrade 4 - - 0 0 0").contains("Locked"));
        f.getStockpile().clear();
        assertTrue(run("upgrade 2 - - 0 0 0").contains("Cannot afford the upgrade"));
        assertTrue(run("upgrade 2 - - 5 5 5").contains("Nothing at"));
        f.getStockpile().add("iron:INGOT", 100);
        run("craft depot 1 - 1 0 0");
        assertTrue(run("upgrade 2 - - 1 0 0").contains("has no tier"));

        // belts keep their links and carried item
        f.getStockpile().add("iron:INGOT", 100);
        f.getUnlocks().setMaxBeltTier(3);
        run("prod iron - 1 2 0 0");
        run("connect - 1 - 2 0 0 1 0 0"); // adjacent: no belts; use a longer one
        run("craft depot 1 - 5 0 0");
        run("connect - 1 - 2 0 0 5 0 0");
        f.tick(30);
        Belt belt = (Belt) f.getEntityAt(new Position(3, 0, 0));
        Direction in = belt.getPreferredInput();
        assertTrue(run("upgrade 2 - - 3 0 0").contains("Upgraded belt"));
        Belt nb = (Belt) f.getEntityAt(new Position(3, 0, 0));
        assertEquals(2, nb.getTier());
        assertEquals(in, nb.getPreferredInput());
        assertNotNull(nb.getInput());
        assertNotNull(nb.getOutput());
    }

    @Test
    public void tickAndHelpCommands() {
        assertTrue(run("tick 25").contains("tick 25"));
        assertEquals(25, f.getTickCount());
        assertTrue(run("tick -1").contains("must not be negative"));
        String help = run("help upgrade");
        assertTrue(help, help.startsWith("upgrade <tier> - - <x> <y> <z>"));
        assertTrue(run("help nope").contains("Unknown command"));
        assertTrue(run("?").contains("Commands"));
        assertTrue(CommandProcessor.HELP.contains("upgrade"));
        assertTrue(CommandProcessor.HELP.contains("research [list"));
        assertTrue(run("bogus").contains("Unknown command: bogus"));
        assertTrue(run("craft").contains("Usage: craft <machine>"));
    }

    @Test
    public void researchQueue() {
        Research r = p.research();
        assertTrue(run("research basic_metallurgy").contains("Researching"));
        assertTrue(run("research wire_drawing").contains("Queued Wire drawing (position 1)"));
        assertTrue(run("research gears").contains("position 2"));
        assertTrue(run("research gears").contains("already queued"));
        assertEquals(List.of("wire_drawing", "gears"), r.queued());
        assertTrue(run("research queue").contains("wire_drawing, gears"));
        assertTrue(r.status().contains("queued"));

        r.contribute(f, ItemRegistry.require("iron"), ItemState.INGOT, 10); // completes basic_metallurgy
        assertTrue(r.isCompleted("basic_metallurgy"));
        assertEquals("next queued research started", "wire_drawing", r.active().getId());
        assertEquals(List.of("gears"), r.queued());
        String msgs = String.join("\n", p.drainMessages());
        assertTrue(msgs, msgs.contains("Research queue: started Wire drawing"));

        assertTrue(run("research cancel").contains("now researching Gears"));
        assertTrue(r.queued().isEmpty());
        assertTrue(run("research clear").contains("cleared"));

        // a queued research whose prerequisites are not met is skipped
        run("research electronics");
        assertEquals(List.of("electronics"), r.queued());
        r.contribute(f, ItemRegistry.require("iron"), ItemState.PLATE, 10); // completes gears
        assertFalse("electronics still needs wire_drawing", r.isActive());
        assertTrue(r.queued().isEmpty());
    }

    @Test
    public void statusLinesExplainWhatIsWrong() {
        run("craft furnace 1 - 0 0 0");
        CrafterMachine furnace = (CrafterMachine) f.getEntityAt(new Position(0, 0, 0));
        assertTrue(furnace.getStatus(), furnace.getStatus().contains("waiting for input"));
        furnace.getInputInventory().addItem(ItemRegistry.require("coal"), ItemState.ORE, 1);
        assertTrue(furnace.getStatus(), furnace.getStatus().contains("holds items no researched recipe uses"));
        furnace.getInputInventory().addItem(ItemRegistry.require("iron"), ItemState.INGOT, 1);
        f.getUnlocks().unlockRecipe("steel");
        assertTrue(furnace.getStatus(), furnace.getStatus().contains("needs more ingredients for steel"));
        furnace.getInputInventory().addItem(ItemRegistry.require("iron"), ItemState.ORE, 1);
        f.tick(1);
        assertTrue(furnace.getStatus(), furnace.getStatus().contains("working on universal_smelting"));

        run("craft lab 1 - 1 0 0");
        Lab lab = (Lab) f.getEntityAt(new Position(1, 0, 0));
        assertTrue(lab.getStatus().contains("no research selected"));
        run("research basic_metallurgy");
        assertTrue(lab.getStatus(), lab.getStatus().contains("waiting for 10 iron ingot"));

        run("craft depot 1 - 2 0 0");
        assertTrue(((Machine) f.getEntityAt(new Position(2, 0, 0))).getStatus().contains("waiting for deliveries"));
        run("chest 1 - - 3 0 0");
        assertEquals("empty", ((Machine) f.getEntityAt(new Position(3, 0, 0))).getStatus());
        run("belt - 1 - 4 0 0");
        Belt belt = (Belt) f.getEntityAt(new Position(4, 0, 0));
        assertTrue(belt.getStatus(), belt.getStatus().contains("no output"));
        run("prod iron - 1 5 0 0");
        assertTrue(belt.getStatus(), belt.getStatus().contains("pulling from") || belt.getStatus().contains("waiting for items"));
        assertTrue(run("inspect - - - 4 0 0").contains("Status:"));
        ProducerMachine miner = (ProducerMachine) f.getEntityAt(new Position(5, 0, 0));
        assertTrue(miner.getStatus().contains("mining iron"));
    }

    @Test
    public void autosaveWritesPeriodicallyAndOnDemand() throws Exception {
        AutoSave saver = AutoSave.install(f, 100);
        assertNotNull(saver);
        assertEquals(tmp.resolve("ore-to-orbit").resolve("autosave.json"), saver.file());
        run("chest 2 - - 0 0 0");
        f.tick(99);
        assertFalse(Files.exists(saver.file()));
        f.tick(1);
        assertTrue(Files.exists(saver.file()));
        assertEquals("ore-to-orbit", SaveGame.peekPack(saver.file()));
        Factory g = new Factory();
        SaveGame.load(g, saver.file());
        assertEquals(100, g.getTickCount());
        assertNotNull(g.getEntityAt(new Position(0, 0, 0)));
        assertTrue(saver.save(f));
        assertNull(saver.lastError());

        ContentLoader.clearAll();
        assertNull("no pack loaded: no autosave", AutoSave.install(new Factory(), 10));
    }

    @Test
    public void itemAmountsMinus() {
        ItemAmounts a = ItemAmounts.of("iron:INGOT", 10, "gear:RAW", 2);
        assertEquals(ItemAmounts.of("iron:INGOT", 4), a.minus(ItemAmounts.of("iron:INGOT", 6, "gear:RAW", 5)));
        assertEquals(ItemAmounts.NONE, a.minus(a));
    }
}
