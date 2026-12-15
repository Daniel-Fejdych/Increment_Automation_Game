package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Scanner;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class LauncherTest {

    private Path tmp;
    private Path oldExternal;
    private Path oldSaves;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        tmp = Files.createTempDirectory("launcher");
        oldExternal = ProgressionPacks.externalDir();
        oldSaves = ProgressionPacks.savesDir();
        ProgressionPacks.setExternalDir(tmp.resolve("progressions"));
        ProgressionPacks.setSavesDir(tmp.resolve("saves"));
    }

    @After
    public void tearDown() throws Exception {
        ContentLoader.clearAll();
        ProgressionPacks.setExternalDir(oldExternal);
        ProgressionPacks.setSavesDir(oldSaves);
        TestFiles.deleteRecursively(tmp);
    }

    private static String[] menu(String input) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        Launcher.Launch l = Launcher.console(new Scanner(input), new PrintStream(buf, true));
        return new String[] {l == null ? null : l.describe(), buf.toString()};
    }

    @Test
    public void consoleMenuChoosesPackAndMode() {
        String[] r = menu("2\n1\n");
        assertEquals("new campaign of 'tiny'", r[0]);
        assertTrue(r[1], r[1].contains("1. Ore to Orbit [ore-to-orbit]"));
        assertTrue(r[1], r[1].contains("2. Tiny Example [tiny]"));
        assertTrue(r[1], r[1].contains("--- Tiny Example ---"));
        assertTrue(r[1], r[1].contains("(no saves in"));

        assertEquals("sandbox with the content of 'ore-to-orbit'", menu("1\n2\n")[0]);
        assertNull("quit", menu("q\n")[0]);
        assertNull("end of input", menu("")[0]);
        assertNull("end of input in the second menu", menu("1\n")[0]);

        String[] retry = menu("x\n9\n1\n7\nb\n2\n2\n");
        assertEquals("sandbox with the content of 'tiny'", retry[0]);
        assertTrue(retry[1], retry[1].contains("Please enter a number between 1 and 3"));
        assertTrue(retry[1], retry[1].contains("Please enter one of the numbers shown"));
    }

    @Test
    public void consoleMenuListsSavesAndLoadsThem() throws Exception {
        ProgressionPacks.load("tiny");
        Factory f = new Factory();
        Progression.start(f);
        SaveEdits.run(f, "chest 1 - - 0 0 0");
        SaveEdits.run(f, "save slot1");
        String[] r = menu("2\n3\n");
        assertTrue(r[1], r[1].contains("3. load slot1.json"));
        assertTrue(r[0], r[0].startsWith("'tiny' from ") && r[0].endsWith("slot1.json"));

        Launcher.Launch launch = Launcher.console(new Scanner("2\n3\n"), new PrintStream(new ByteArrayOutputStream()));
        Factory loaded = Launcher.apply(launch);
        assertTrue(loaded.isCampaign());
        assertNotNull(loaded.getEntityAt(new Position(0, 0, 0)));
    }

    @Test
    public void applyHandlesAllModesAndValidates() throws Exception {
        ProgressionPack tiny = ProgressionPacks.get("tiny");
        Factory campaign = Launcher.apply(Launcher.Launch.campaign(tiny));
        assertTrue(campaign.isCampaign());
        assertEquals(20, campaign.getStockpile().count("iron:INGOT"));
        Factory sandbox = Launcher.apply(Launcher.Launch.sandbox(tiny));
        assertFalse(sandbox.isCampaign());
        assertTrue(sandbox.getUnlocks().unrestricted());

        Path dir = ProgressionPacks.externalDir().resolve("nomilestones");
        TestFiles.copyPack(tiny, dir);
        Files.delete(dir.resolve("milestones.json"));
        Files.writeString(dir.resolve("progression.json"), "{\"id\":\"nomilestones\",\"name\":\"N\"}");
        ProgressionPack noCampaign = ProgressionPacks.get("nomilestones");
        assertFalse(noCampaign.hasCampaign());
        try {
            Launcher.apply(Launcher.Launch.campaign(noCampaign));
            throw new AssertionError("expected ContentException");
        } catch (ContentLoader.ContentException expected) {
            assertTrue(expected.getMessage().contains("no milestones"));
        }
        assertFalse(Launcher.apply(Launcher.Launch.sandbox(noCampaign)).isCampaign());
        String[] r = menu("4\n1\n2\n");
        assertTrue(r[1], r[1].contains("(sandbox only)"));
        assertTrue(r[1], r[1].contains("has no milestones; choose the sandbox"));
        assertEquals("sandbox with the content of 'nomilestones'", r[0]);

        try {
            new Launcher.Launch(tiny, Launcher.Mode.LOAD, null);
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // LOAD needs a file
        }
    }

    @Test
    public void legacySavesWithoutPackUseTheDefaultPack() throws Exception {
        Path legacy = tmp.resolve("legacy.json");
        try (var in = getClass().getResourceAsStream("/automationGame/playtest-save.json")) {
            assertNotNull("fixture", in);
            Files.copy(in, legacy);
        }
        assertNull(SaveGame.peekPack(legacy));
        Launcher.Launch launch = Launcher.forSave(legacy);
        assertEquals(ProgressionPacks.DEFAULT_PACK, launch.pack().id());
        Factory f = Launcher.apply(launch);
        assertEquals(13192, f.getTickCount());
        assertEquals(24, f.getEntities().size());
        assertEquals(3, f.getProgression().milestones().completed().size());
    }
}
