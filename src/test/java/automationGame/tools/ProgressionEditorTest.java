package automationGame.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import automationGame.ContentLoader;
import automationGame.Factory;
import automationGame.ItemRegistry;
import automationGame.Launcher;
import automationGame.MilestoneRegistry;
import automationGame.Position;
import automationGame.ProgressionPacks;
import automationGame.TestFiles;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Scanner;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class ProgressionEditorTest {

    private Path tmp;
    private Path packs;
    private Path oldExternal;
    private Path oldSaves;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        tmp = Files.createTempDirectory("progeditor");
        packs = tmp.resolve("progressions");
        oldExternal = ProgressionPacks.externalDir();
        oldSaves = ProgressionPacks.savesDir();
        ProgressionPacks.setExternalDir(packs);
        ProgressionPacks.setSavesDir(tmp.resolve("saves"));
    }

    @After
    public void tearDown() throws Exception {
        ContentLoader.clearAll();
        ProgressionPacks.setExternalDir(oldExternal);
        ProgressionPacks.setSavesDir(oldSaves);
        TestFiles.deleteRecursively(tmp);
    }

    private String[] run(String script) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        ProgressionEditor editor = new ProgressionEditor(packs, new PrintStream(buf, true, StandardCharsets.UTF_8));
        boolean ok = editor.runScript(script);
        return new String[] {String.valueOf(ok), buf.toString(StandardCharsets.UTF_8)};
    }

    @Test
    public void createEditValidateSaveAndPlay() throws Exception {
        String[] r = run(String.join(";",
                "list",
                "create my-pack from tiny",
                "info name My Pack",
                "info description Two ores.",
                "files",
                "new item copper",
                "set items /items/1/states [\"ORE\",\"INGOT\"]",
                "set items /items/1/tags [\"Smeltable\"]",
                "set milestones /milestones/0/requires/iron:INGOT 3",
                "add milestones /milestones/0/rewards/items [\"copper\"]",
                "add milestones /milestones/0/rewards/plots [0,-1,0]",
                "get milestones /milestones/0/rewards",
                "del research /research/0/text",
                "set contracts /pool [\"iron:INGOT\",\"copper:INGOT\"]",
                "validate",
                "save",
                "list"));
        assertEquals(r[1], "true", r[0]);
        assertTrue(r[1], r[1].contains("Created " + packs.resolve("my-pack")));
        assertTrue(r[1], r[1].contains("OK - 'my-pack' loads: 2 items, 1 recipes, 6 machines, 2 milestones, 1 research, contracts"));
        assertTrue(r[1], r[1].contains("my-pack - My Pack"));

        Path dir = packs.resolve("my-pack");
        JsonObject meta = JsonParser.parseString(Files.readString(dir.resolve("progression.json"))).getAsJsonObject();
        assertEquals("my-pack", meta.get("id").getAsString());
        assertEquals("My Pack", meta.get("name").getAsString());
        assertEquals("Two ores.", meta.get("description").getAsString());
        JsonObject items = JsonParser.parseString(Files.readString(dir.resolve("items.json"))).getAsJsonObject();
        assertEquals(2, items.getAsJsonArray("items").size());
        assertFalse(Files.readString(dir.resolve("research.json")).contains("\"text\""));

        // the launcher sees it and the game plays it
        assertNotNull(ProgressionPacks.get("my-pack"));
        Factory f = Launcher.apply(Launcher.Launch.campaign(ProgressionPacks.get("my-pack")));
        assertEquals(2, ItemRegistry.all().size());
        assertEquals(3, MilestoneRegistry.all().get(0).getRequires().get("iron:INGOT"));
        assertFalse(f.getUnlocks().canMine("copper"));
        assertTrue(f.getUnlocks().canBuildAt(new Position(0, 0, 0)));
    }

    @Test
    public void validationCatchesContentRulesAndSaveRefusesBrokenPacks() throws Exception {
        String[] r = run(String.join(";",
                "create bad",
                "set research /research/0/rewards/plots [[0,2,2]]",
                "validate",
                "save"));
        assertEquals("false", r[0]);
        assertTrue(r[1], r[1].contains("may not grant plots"));
        assertFalse("not saved with a bad file",
                Files.readString(packs.resolve("bad").resolve("research.json"), StandardCharsets.UTF_8).contains("plots"));

        r = run("use bad; set milestones /milestones/0/rewards/maxTier {\"furnace\":2}; validate");
        assertEquals("false", r[0]);
        assertTrue(r[1], r[1].contains("may not improve machines"));

        r = run("use bad; set recipes /recipes/0/inputs/0/item unobtainium; del recipes /recipes/0/inputs/0/tag; validate");
        assertEquals("false", r[0]);
        assertTrue(r[1], r[1].contains("unknown item 'unobtainium'"));
    }

    @Test
    public void removeAndErrors() throws Exception {
        String[] r = run("create gone; remove gone; list; remove tiny; remove gone; use gone; create Bad Id; create gone from nothing; set items /x 1");
        assertEquals("false", r[0]);
        assertTrue(r[1], r[1].contains("Removed " + packs.resolve("gone")));
        assertTrue(r[1], r[1].contains("(none - use 'create <id>')"));
        assertTrue(r[1], r[1].contains("bundled ones cannot be removed"));
        assertTrue(r[1], r[1].contains("'gone' is not an external progression"));
        assertTrue(r[1], r[1].contains("Ids use lower-case letters"));
        assertTrue(r[1], r[1].contains("No progression 'nothing' to copy from"));
        assertTrue(r[1], r[1].contains("No progression selected"));
        assertFalse(Files.exists(packs.resolve("gone")));

        r = run("create p; get items /items/5; get items /nope; set items items/0 1; add items /items/0/name x; del items /items/9; new widget w; template nope; new item iron");
        assertEquals("false", r[0]);
        assertTrue(r[1], r[1].contains("Index 5 out of range"));
        assertTrue(r[1], r[1].contains("No 'nope' in /nope"));
        assertTrue(r[1], r[1].contains("A pointer starts with '/'"));
        assertTrue(r[1], r[1].contains("exists and is not an array (use set)"));
        assertTrue(r[1], r[1].contains("Index 9 out of range"));
        assertTrue(r[1], r[1].contains("new item|recipe|machine|milestone|research <id>"));
        assertTrue(r[1], r[1].contains("template item|recipe"));
        assertTrue(r[1], r[1].contains("item 'iron' already exists"));
    }

    @Test
    public void templatesSkeletonsAndInteractiveMode() {
        for (String kind : new String[] {"item", "recipe", "machine", "milestone", "research", "contracts", "start"}) {
            assertTrue(kind, ProgressionEditor.Templates.of(kind).contains("\""));
        }
        for (String kind : new String[] {"item", "recipe", "machine", "milestone", "research"}) {
            assertEquals("x_y", ProgressionEditor.Templates.skeleton(kind, "x_y").get("id").getAsString());
        }
        assertEquals("X y", ProgressionEditor.Templates.skeleton("item", "x_y").get("name").getAsString());
        assertEquals("hello world", ProgressionEditor.value("hello world").getAsString());
        assertEquals(3, ProgressionEditor.value("3").getAsInt());
        assertTrue(ProgressionEditor.value("[1,2]").isJsonArray());

        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        ProgressionEditor editor = new ProgressionEditor(packs, new PrintStream(buf, true, StandardCharsets.UTF_8));
        assertTrue(editor.runInteractive(new Scanner("help\ncreate inter from ore-to-orbit\nnew research cheap_belts\n"
                + "set research /research/12/rewards/beltTier 4\nshow research /research/12\nvalidate\ninfo\nquit\n")));
        String text = buf.toString(StandardCharsets.UTF_8);
        assertTrue(text, text.contains("Progression editor commands"));
        assertTrue(text, text.contains("13 research"));
        assertTrue(text, text.contains("(unsaved changes discarded)"));
        assertFalse("not saved: the new research is not on disk",
                readFile(packs.resolve("inter").resolve("research.json")).contains("cheap_belts"));
    }

    private static String readFile(Path p) {
        try {
            return Files.readString(p, StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            return "";
        }
    }
}
