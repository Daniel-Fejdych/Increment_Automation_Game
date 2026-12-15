package automationGame.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import automationGame.ContentLoader;
import automationGame.Factory;
import automationGame.Launcher;
import automationGame.Machine;
import automationGame.Position;
import automationGame.Progression;
import automationGame.ProgressionPacks;
import automationGame.SaveEdits;
import automationGame.TestFiles;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Scanner;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class SaveEditorTest {

    private Path tmp;
    private Path oldExternal;
    private Path oldSaves;
    private Path save;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        tmp = Files.createTempDirectory("saveeditor");
        oldExternal = ProgressionPacks.externalDir();
        oldSaves = ProgressionPacks.savesDir();
        ProgressionPacks.setExternalDir(tmp.resolve("progressions"));
        ProgressionPacks.setSavesDir(tmp.resolve("saves"));
        save = tmp.resolve("playtest.json");
        try (var in = getClass().getResourceAsStream("/automationGame/playtest-save.json")) {
            Files.copy(in, save);
        }
    }

    @After
    public void tearDown() throws Exception {
        ContentLoader.clearAll();
        ProgressionPacks.setExternalDir(oldExternal);
        ProgressionPacks.setSavesDir(oldSaves);
        TestFiles.deleteRecursively(tmp);
    }

    private static String[] run(Path file, Path out, String script) throws Exception {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        SaveEditor editor = new SaveEditor(file, out, new PrintStream(buf, true, StandardCharsets.UTF_8));
        boolean ok = editor.runScript(script);
        return new String[] {String.valueOf(ok), buf.toString(StandardCharsets.UTF_8)};
    }

    private static Factory loadLikeTheGame(Path file) throws Exception {
        ContentLoader.clearAll();
        return Launcher.apply(Launcher.forSave(file));
    }

    @Test
    public void editsThePlaytestSaveAndTheGameLoadsTheResult() throws Exception {
        Path out = tmp.resolve("edited.json");
        String[] r = run(save, out, String.join(";",
                "show",
                "stockpile add circuit:RAW 50",
                "stockpile set iron:INGOT 1000",
                "research complete induction_smelting",     // also completes electronics (prerequisite)
                "milestone complete electronics",
                "unlock plot 1 0 0",
                "unlock belt 3",
                "modifier set belt 2",
                "entity tier 3 0 -4 2",
                "free craft assembler 2 - 30 0 30",         // locked land: the plot gets unlocked
                "inventory 30 0 30 input add iron:PLATE 5",
                "tick 20000",
                "verify",
                "save"));
        assertEquals(r[1], "true", r[0]);
        assertTrue(r[1], r[1].contains("Progression: Ore to Orbit"));
        assertTrue(r[1], r[1].contains("completed: [electronics, induction_smelting]"));
        assertTrue(r[1], r[1].contains("Saved " + out + " (verified: it loads)"));
        assertTrue(Files.exists(out));
        assertTrue("source untouched", Files.readString(save).contains("\"tick\": 13192"));

        Factory f = loadLikeTheGame(out);
        assertEquals(20000, f.getTickCount());
        assertEquals(1000, f.getStockpile().count("iron:INGOT"));
        assertEquals(50, f.getStockpile().count("circuit:RAW"));
        Progression p = f.getProgression();
        assertTrue(p.research().isCompleted("electronics"));
        assertTrue(p.research().isCompleted("induction_smelting"));
        assertTrue(p.milestones().isCompleted("electronics"));
        assertEquals("steel_age", p.milestones().current().getId());
        assertEquals(2.0, f.getModifiers().speed("furnace"), 1e-9);
        assertEquals(2.0, f.getModifiers().speed("belt"), 1e-9);
        assertEquals(3, f.getUnlocks().maxBeltTier());
        assertTrue(f.getUnlocks().canBuildAt(new Position(1, 1, 1)));
        assertTrue(f.getUnlocks().canBuildAt(new Position(30, 0, 30)));
        assertEquals(2, ((Machine) f.getEntityAt(new Position(3, 0, -4))).getTier());
        Machine assembler = (Machine) f.getEntityAt(new Position(30, 0, 30));
        assertEquals("assembler", assembler.getTypeId());
        assertEquals(5, assembler.getInputInventory().getTotalItemCount());
        f.tick(10); // and it runs
    }

    @Test
    public void campaignShortcutsAndConversions() throws Exception {
        Path out = tmp.resolve("won.json");
        String[] r = run(save, out, "milestone complete all; research complete all; contracts finish; save");
        assertEquals(r[1], "true", r[0]);
        Factory f = loadLikeTheGame(out);
        assertTrue(f.getProgression().isInitialVictory());
        assertTrue(f.getProgression().isFinalVictory());
        assertEquals(12, f.getProgression().research().completed().size());
        assertEquals(5, f.getUnlocks().maxTier("press"));

        Path sandbox = tmp.resolve("sandbox.json");
        r = run(save, sandbox, "sandbox; show; save");
        assertEquals(r[1], "true", r[0]);
        assertTrue(r[1].contains("mode: sandbox"));
        Factory s = loadLikeTheGame(sandbox);
        assertFalse(s.isCampaign());
        assertEquals(24, s.getEntities().size());

        Path restarted = tmp.resolve("restart.json");
        r = run(sandbox, restarted, "milestone list; campaign; milestone list; research reset; contracts reset; save");
        assertEquals("the first 'milestone list' fails on a sandbox", "false", r[0]);
        assertTrue(r[1], r[1].contains("Error: This save is a sandbox"));
        Factory c = loadLikeTheGame(restarted);
        assertTrue(c.isCampaign());
        assertEquals(0, c.getProgression().milestones().completed().size());
        assertEquals(40, c.getStockpile().count("iron:INGOT"));
        assertEquals("buildings are kept", 24, c.getEntities().size());
    }

    @Test
    public void errorsAreReportedAndNothingBadIsWritten() throws Exception {
        Path out = tmp.resolve("x.json");
        String[] r = run(save, out, String.join(";",
                "stockpile add unobtainium:ORE 1",
                "stockpile add iron:GEM 1",
                "research complete nope",
                "milestone complete nope",
                "entity remove 99 99 99",
                "inventory 99 0 0 input add iron:INGOT 1",
                "tick -5",
                "bogus",
                "unlock",
                "cmd craft press 1 - 90 0 90",     // normal command: locked land
                "lock restrict"));
        assertEquals("false", r[0]);
        assertTrue(r[1], r[1].contains("Unknown item in 'unobtainium:ORE'"));
        assertTrue(r[1], r[1].contains("iron has no state GEM"));
        assertTrue(r[1], r[1].contains("Unknown research 'nope'"));
        assertTrue(r[1], r[1].contains("Unknown milestone 'nope'"));
        assertTrue(r[1], r[1].contains("nothing at (99, 99, 99)"));
        assertTrue(r[1], r[1].contains("No inventory at"));
        assertTrue(r[1], r[1].contains("tick must not be negative"));
        assertTrue(r[1], r[1].contains("Unknown command 'bogus'"));
        assertTrue(r[1], r[1].contains("missing argument"));
        assertTrue(r[1], r[1].contains("Locked: no land"));
        assertFalse("nothing was saved", Files.exists(out));

        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        SaveEditor editor = new SaveEditor(save, out, new PrintStream(buf, true, StandardCharsets.UTF_8));
        assertTrue(editor.runInteractive(new Scanner("help\nshow\nentities\ninspect 6 0 0\nstockpile add iron:INGOT 1\nquit\n")));
        String text = buf.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Save editor commands"));
        assertTrue(text.contains("(unsaved changes discarded)"));
        assertTrue(text, text.contains("D[shipped") || text.contains("at (6, 0, 0)"));
        assertFalse(Files.exists(out));
    }

    @Test
    public void saveEditsHelpers() throws Exception {
        Factory f = loadLikeTheGame(save);
        assertNotNull(f.getProgression());
        assertEquals(24, f.getEntities().size());
        String json = SaveEdits.verify(f);
        assertTrue(json.contains("\"pack\": \"ore-to-orbit\""));
        assertTrue(SaveEdits.run(f, "delete - - - 99 99 99").contains("Nothing at"));
        assertTrue(SaveEdits.completeResearch(f, "basic_metallurgy").isEmpty()); // already done
        assertTrue(SaveEdits.completeResearch(f, "steelmaking").contains("steelmaking"));
        try {
            SaveEdits.setTier(f, new Position(99, 0, 0), 2);
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // nothing there
        }
    }
}
