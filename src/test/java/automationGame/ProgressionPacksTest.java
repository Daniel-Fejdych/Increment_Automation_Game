package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class ProgressionPacksTest {

    private Path tmp;
    private Path oldExternal;
    private Path oldSaves;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        tmp = Files.createTempDirectory("packs");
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

    @Test
    public void bundledPacksAreListedAndLoadable() throws Exception {
        List<ProgressionPack> bundled = ProgressionPacks.bundled();
        assertEquals(List.of("ore-to-orbit", "tiny", "orbit-and-beyond"), bundled.stream().map(ProgressionPack::id).toList());
        for (ProgressionPack p : bundled) {
            assertTrue(p.isBundled());
            assertTrue(p.hasCampaign());
            assertFalse(p.name().isBlank());
            assertFalse(p.description().isBlank());
            assertNull(p.directory());
            for (String f : ProgressionPack.ALL_FILES) assertTrue(p.id() + " has " + f, p.has(f));
            assertFalse(p.has("nope.json"));
            ProgressionPacks.load(p);
            assertSame(p, ProgressionPacks.current());
            assertFalse(ItemRegistry.all().isEmpty());
            assertFalse(MilestoneRegistry.isEmpty());
            assertNotNull(ContractRules.current());
            assertTrue(p.toString().contains(p.id()));
        }
        ContentLoader.loadDefaults();
        assertEquals(ProgressionPacks.DEFAULT_PACK, ProgressionPacks.current().id());
        ContentLoader.clearAll();
        assertNull("clearing the content forgets the pack", ProgressionPacks.current());
    }

    @Test
    public void tinyPackIsReallyTiny() throws Exception {
        ProgressionPacks.load("tiny");
        assertEquals(1, ItemRegistry.all().size());
        assertEquals(1, RecipeRegistry.all().size());
        assertEquals(2, MilestoneRegistry.all().size());
        assertEquals(1, ResearchRegistry.all().size());
        assertEquals(6, MachineRegistry.all().size());
    }

    @Test
    public void externalPacksOverrideBundledOnesAndAreDiscovered() throws Exception {
        assertTrue(ProgressionPacks.external().isEmpty());
        Path dir = ProgressionPacks.externalDir().resolve("tiny");
        TestFiles.copyPack(ProgressionPacks.get("tiny"), dir);
        Files.writeString(dir.resolve("progression.json"),
                "{\"id\":\"tiny\",\"name\":\"Tiny (modded)\",\"description\":\"d\",\"author\":\"me\",\"version\":\"2\"}",
                StandardCharsets.UTF_8);
        Path other = ProgressionPacks.externalDir().resolve("other");
        TestFiles.copyPack(ProgressionPacks.get("ore-to-orbit"), other);
        Files.writeString(other.resolve("progression.json"), "{\"name\":\"Other\"}", StandardCharsets.UTF_8); // id from folder
        Files.createDirectories(ProgressionPacks.externalDir().resolve("not-a-pack"));
        Files.createDirectories(ProgressionPacks.externalDir().resolve("broken"));
        Files.writeString(ProgressionPacks.externalDir().resolve("broken").resolve("progression.json"), "{ broken",
                StandardCharsets.UTF_8);

        List<ProgressionPack> all = ProgressionPacks.all();
        assertEquals(List.of("ore-to-orbit", "tiny", "orbit-and-beyond", "other"), all.stream().map(ProgressionPack::id).toList());
        ProgressionPack tiny = ProgressionPacks.get("tiny");
        assertFalse(tiny.isBundled());
        assertEquals("Tiny (modded)", tiny.name());
        assertEquals("me", tiny.author());
        assertEquals("2", tiny.version());
        assertEquals(dir, tiny.directory());
        assertEquals("other", ProgressionPacks.get("other").id());
        assertNull(ProgressionPacks.get("nope"));
        assertNull(ProgressionPacks.readExternal(ProgressionPacks.externalDir().resolve("not-a-pack")));
        assertNull(ProgressionPacks.readExternal(ProgressionPacks.externalDir().resolve("broken")));

        ProgressionPacks.load("tiny");
        assertEquals("Tiny (modded)", ProgressionPacks.current().name());
        try {
            ProgressionPacks.load("nope");
            throw new AssertionError("expected ContentException");
        } catch (ContentLoader.ContentException expected) {
            assertTrue(expected.getMessage().contains("Unknown progression"));
        }

        // a pack without milestones is sandbox-only but loads
        Files.delete(other.resolve("milestones.json"));
        assertFalse(ProgressionPacks.get("other").hasCampaign());
        ProgressionPacks.load("other");
        assertTrue(MilestoneRegistry.isEmpty());
        ContentLoader.loadDirectory(other); // the --content option goes the same way
        assertEquals("other", ProgressionPacks.current().id());

        // a pack missing a required file is rejected
        Files.delete(other.resolve("items.json"));
        try {
            ProgressionPacks.load("other");
            throw new AssertionError("expected ContentException");
        } catch (ContentLoader.ContentException expected) {
            assertTrue(expected.getMessage().contains("missing items.json"));
        }
    }

    @Test
    public void saveNamesAndFoldersArePerPack() throws Exception {
        ProgressionPack tiny = ProgressionPacks.get("tiny");
        Path saves = ProgressionPacks.savesDirOf(tiny);
        assertEquals(ProgressionPacks.savesDir().resolve("tiny"), saves);
        assertEquals(saves.resolve("game.json"), ProgressionPacks.saveFile(tiny, "game"));
        assertEquals(saves.resolve("game.json"), ProgressionPacks.saveFile(tiny, " game.json "));
        assertEquals(Path.of("/abs/x.json"), ProgressionPacks.saveFile(tiny, "/abs/x.json"));
        assertEquals(Path.of("sub/x.json"), ProgressionPacks.saveFile(tiny, "sub/x.json"));
        assertEquals(Path.of("x"), ProgressionPacks.saveFile(null, "x"));
        assertTrue(ProgressionPacks.listSaves(tiny).isEmpty());

        ProgressionPacks.load(tiny);
        Factory f = new Factory();
        Progression.start(f);
        assertTrue(SaveEdits.run(f, "save one").contains("Saved to " + saves.resolve("one.json")));
        Thread.sleep(20);
        assertTrue(SaveEdits.run(f, "save two").contains("two.json"));
        List<Path> listed = ProgressionPacks.listSaves(tiny);
        assertEquals(2, listed.size());
        assertEquals("newest first", "two.json", listed.get(0).getFileName().toString());
        assertTrue(SaveEdits.run(f, "saves").contains("one.json"));
        assertEquals("tiny", SaveGame.peekPack(saves.resolve("one.json")));

        // a save of another pack is refused while tiny is loaded, and accepted via the launcher
        ProgressionPacks.load("ore-to-orbit");
        Factory g = new Factory();
        Progression.start(g);
        Path foreign = ProgressionPacks.saveFile(ProgressionPacks.current(), "foreign");
        Files.createDirectories(foreign.getParent());
        SaveGame.save(g, foreign);
        ProgressionPacks.load(tiny);
        String out = SaveEdits.run(f, "load " + foreign);
        assertTrue(out, out.contains("belongs to progression 'ore-to-orbit'"));
        Launcher.Launch launch = Launcher.forSave(foreign);
        assertEquals("ore-to-orbit", launch.pack().id());
        Factory loaded = Launcher.apply(launch);
        assertTrue(loaded.isCampaign());
        assertEquals("ore-to-orbit", ProgressionPacks.current().id());
    }

    @Test
    public void packIdsAreValidated() {
        assertTrue(ProgressionPack.isValidId("ore-to-orbit"));
        assertTrue(ProgressionPack.isValidId("a1_b"));
        assertFalse(ProgressionPack.isValidId("Bad Id"));
        assertFalse(ProgressionPack.isValidId("-x"));
        assertFalse(ProgressionPack.isValidId(""));
        assertFalse(ProgressionPack.isValidId(null));
    }
}
