package automationGame.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import automationGame.ContentLoader;
import automationGame.ProgressionPack;
import automationGame.ProgressionPacks;
import automationGame.TestFiles;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class CampaignCheckerTest {

    private Path tmp;
    private Path oldExternal;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        tmp = Files.createTempDirectory("checker");
        oldExternal = ProgressionPacks.externalDir();
        ProgressionPacks.setExternalDir(tmp);
    }

    @After
    public void tearDown() throws Exception {
        ContentLoader.clearAll();
        ProgressionPacks.setExternalDir(oldExternal);
        TestFiles.deleteRecursively(tmp);
    }

    @Test
    public void bundledCampaignsHaveNoErrors() {
        for (ProgressionPack pack : ProgressionPacks.bundled()) {
            CampaignChecker.Report r = CampaignChecker.check(pack);
            assertTrue(pack.id() + ":\n" + r.summary(), r.ok());
            assertTrue(r.trace().get(r.trace().size() - 1).contains("initial victory"));
        }
        CampaignChecker.Report orbit = CampaignChecker.check(ProgressionPacks.get("orbit-and-beyond"));
        assertTrue(orbit.summary(), orbit.warnings().isEmpty());
        assertEquals(18, orbit.trace().stream().filter(l -> l.startsWith("milestone ")).count());
        assertTrue(orbit.summary().contains("35/35 technologies reachable"));
    }

    /** Copies a bundled pack into a temp folder and returns it as an external pack. */
    private ProgressionPack copy(String id, String template) throws Exception {
        Path dir = tmp.resolve(id);
        TestFiles.copyPack(ProgressionPacks.get(template), dir);
        // give the copy its own id, otherwise it would shadow the bundled template for later copies
        Files.writeString(dir.resolve("progression.json"), "{\"id\":\"" + id + "\",\"name\":\"" + id + "\"}", StandardCharsets.UTF_8);
        return ProgressionPacks.readExternal(dir);
    }

    private static com.google.gson.JsonObject json(ProgressionPack pack, String file) throws Exception {
        return com.google.gson.JsonParser.parseString(Files.readString(pack.directory().resolve(file), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static void write(ProgressionPack pack, String file, com.google.gson.JsonElement json) throws Exception {
        Files.writeString(pack.directory().resolve(file), json.toString(), StandardCharsets.UTF_8);
    }

    private static String errors(CampaignChecker.Report r) {
        StringBuilder sb = new StringBuilder();
        for (CampaignChecker.Problem p : r.errors()) sb.append(p.message()).append('\n');
        return sb.toString();
    }

    @Test
    public void findsMilestoneDeadlocks() throws Exception {
        // milestone 1 of tiny asks for plates, which nothing in tiny can make
        ProgressionPack p = copy("dead1", "tiny");
        com.google.gson.JsonObject items = json(p, "items.json");
        items.getAsJsonArray("items").get(0).getAsJsonObject().getAsJsonArray("states").add("PLATE");
        write(p, "items.json", items);
        com.google.gson.JsonObject ms = json(p, "milestones.json");
        com.google.gson.JsonObject req = new com.google.gson.JsonObject();
        req.addProperty("iron:PLATE", 5);
        ms.getAsJsonArray("milestones").get(0).getAsJsonObject().add("requires", req);
        write(p, "milestones.json", ms);
        CampaignChecker.Report r = CampaignChecker.check(p);
        assertFalse(r.ok());
        String e = errors(r);
        assertTrue(e, e.contains("DEADLOCK at milestone 1 'first_ingots'"));
        assertTrue(e, e.contains("iron:PLATE cannot be produced"));
        assertTrue(e, e.contains("no recipe produces iron:PLATE"));
    }

    @Test
    public void explainsLockedRecipesAndMachines() throws Exception {
        // ore-to-orbit where the press is never unlocked: milestone 2 (plates) deadlocks
        ProgressionPack p = copy("nopress", "ore-to-orbit");
        com.google.gson.JsonObject research = json(p, "research.json");
        research.getAsJsonArray("research").get(0).getAsJsonObject().getAsJsonObject("rewards").remove("machines");
        write(p, "research.json", research);
        CampaignChecker.Report r = CampaignChecker.check(p);
        assertFalse(r.ok());
        String e = errors(r);
        assertTrue(e, e.contains("DEADLOCK at milestone 2 'pressing_on'"));
        assertTrue(e, e.contains("recipe ingot_to_plate needs a machine that is not unlocked (press (granted by research"));
        assertTrue("the blocked research explains itself", e.contains("[cost iron:PLATE not producible]"));
        assertTrue(e, e.contains("research wire_drawing can never be completed: cost iron:PLATE not producible"));
    }

    @Test
    public void findsUnreachableResearchAndBadStartKits() throws Exception {
        // research whose cost can never be produced
        ProgressionPack p = copy("badresearch", "tiny");
        com.google.gson.JsonObject research = json(p, "research.json");
        research.getAsJsonArray("research").get(0).getAsJsonObject().getAsJsonObject("cost").addProperty("glass:PANE", 1);
        write(p, "research.json", research);
        // glass does not exist in tiny: content does not even load
        CampaignChecker.Report r = CampaignChecker.check(p);
        assertFalse(r.ok());
        assertTrue(errors(r), errors(r).contains("content does not load"));

        // research that needs something nothing produces
        ProgressionPack p3 = copy("unreachable", "ore-to-orbit");
        com.google.gson.JsonObject research3 = json(p3, "research.json");
        research3.getAsJsonArray("research").get(0).getAsJsonObject().getAsJsonObject("cost").addProperty("circuit:RAW", 1);
        write(p3, "research.json", research3);
        CampaignChecker.Report r3 = CampaignChecker.check(p3);
        assertFalse(r3.ok());
        assertTrue(errors(r3), errors(r3).contains("DEADLOCK at milestone 2"));
        assertTrue(errors(r3), errors(r3).contains("research basic_metallurgy can never be completed"));
        assertTrue(errors(r3), errors(r3).contains("cost circuit:RAW not producible"));

        // start kit without a depot, too poor
        ProgressionPack p2 = copy("poor", "tiny");
        com.google.gson.JsonObject ms = json(p2, "milestones.json");
        com.google.gson.JsonObject start = ms.getAsJsonObject("start");
        start.getAsJsonArray("machines").remove(new com.google.gson.JsonPrimitive("depot"));
        start.getAsJsonObject("stockpile").addProperty("iron:INGOT", 3);
        write(p2, "milestones.json", ms);
        CampaignChecker.Report r2 = CampaignChecker.check(p2);
        String e2 = errors(r2);
        assertTrue(e2, e2.contains("unlocks no depot"));
        assertTrue(e2, e2.contains("cannot afford a first line"));
    }

    @Test
    public void warnsAboutUnusedContentAndContracts() throws Exception {
        ProgressionPack p = copy("warn", "tiny");
        write(p, "contracts.json", com.google.gson.JsonParser.parseString(
                "{\"pool\": [\"iron:INGOT\"], \"minAmount\": 1000, \"maxAmount\": 1000, \"durationTicks\": 10, \"rewardPerItem\": {}}"));
        com.google.gson.JsonObject items = json(p, "items.json");
        items.getAsJsonArray("items").add(com.google.gson.JsonParser.parseString(
                "{\"id\":\"gold\",\"name\":\"Gold\",\"maxStack\":1,\"tags\":[],\"states\":[\"ORE\"]}"));
        write(p, "items.json", items);
        CampaignChecker.Report r = CampaignChecker.check(p);
        assertTrue(r.summary(), r.ok());
        String w = r.warnings().toString();
        assertTrue(w, w.contains("contract for iron:INGOT may be impossible"));
        assertTrue(w, w.contains("item gold has an ORE state but is never unlocked"));
    }

}
