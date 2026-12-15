package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.StringReader;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class ContentLoaderTest {

    private static final String ITEMS = """
        { "items": [
          { "id": "iron", "name": "Iron", "maxStack": 50,
            "tags": ["Smeltable"], "states": ["ORE", "INGOT", "PLATE"] },
          { "id": "copper", "name": "Copper", "maxStack": 50,
            "tags": ["Smeltable"], "states": ["ORE", "INGOT", "WIRE"] }
        ] }""";

    private static final String RECIPES = """
        { "recipes": [
          { "id": "smelt",
            "inputs": [ { "tag": "Smeltable", "state": "ORE", "amount": 1 } ],
            "stateTransform": { "from": "ORE", "to": "INGOT" },
            "craftTime": 12 },
          { "id": "wire",
            "inputs": [ { "item": "copper", "state": "INGOT", "amount": 1 } ],
            "outputs": { "copper": { "state": "WIRE", "amount": 3 } },
            "craftTime": 4 },
          { "id": "short_form",
            "inputs": [ { "item": "iron", "state": "ORE" } ],
            "outputs": { "copper": 2 },
            "craftTime": 4 }
        ] }""";

    private static final String MACHINES = """
        { "machines": [
          { "id": "furnace", "inputSize": 4, "outputSize": 2, "recipes": ["smelt"] },
          { "id": "miner", "inputSize": 0, "outputSize": 8, "recipes": [] }
        ] }""";

    @Before
    @After
    public void clearRegistries() {
        ContentLoader.clearAll();
    }

    @Test
    public void loadsItemsRecipesAndMachinesFromReaders() throws Exception {
        ContentLoader.loadAll(new StringReader(ITEMS), new StringReader(RECIPES), new StringReader(MACHINES));

        Item iron = ItemRegistry.require("iron");
        assertEquals(50, iron.getMaxStackSize());
        assertTrue(iron.hasTag("Smeltable"));
        assertTrue(iron.supportsState(ItemState.PLATE));
        assertFalse(iron.supportsState(ItemState.WIRE));
        assertEquals(2, ItemRegistry.all().size());

        Recipe smelt = RecipeRegistry.require("smelt");
        assertTrue(smelt.getStateTransform().isPresent());
        assertEquals(ItemState.INGOT, smelt.getStateTransform().get().getTo());
        assertEquals(12, smelt.getCraftTimeTicks());
        assertTrue(smelt.getInputs().get(0) instanceof TagStateIngredient);

        Recipe wire = RecipeRegistry.require("wire");
        assertEquals(1, wire.getOutputs().size());
        assertEquals(ItemState.WIRE, wire.getOutputs().get(0).state());
        assertEquals(3, wire.getOutputs().get(0).amount());
        assertTrue(wire.getInputs().get(0) instanceof ItemStateIngredient);

        Recipe shortForm = RecipeRegistry.require("short_form");
        assertEquals(ContentLoader.DEFAULT_OUTPUT_STATE, shortForm.getOutputs().get(0).state());
        assertEquals(2, shortForm.getOutputs().get(0).amount());
        assertEquals("amount defaults to 1", 1, shortForm.getInputs().get(0).getAmount());

        MachineDefinition furnace = MachineRegistry.get("furnace");
        assertNotNull(furnace);
        assertEquals(4, furnace.getInputSize());
        assertEquals(2, furnace.getOutputSize());
        assertEquals(1, furnace.getRecipes().size());
        assertEquals(0, MachineRegistry.get("miner").getRecipes().size());
    }

    @Test
    public void bundledContentLoadsAndIsConsistent() throws Exception {
        ContentLoader.loadDefaults();

        assertTrue(ItemRegistry.exists("iron"));
        assertTrue(ItemRegistry.exists("steel"));
        assertTrue(RecipeRegistry.exists("universal_smelting"));
        assertTrue(RecipeRegistry.exists("ingot_to_plate"));
        assertTrue(MachineRegistry.exists("furnace"));
        assertTrue(MachineRegistry.exists("press"));
        assertTrue(MachineRegistry.exists("miner"));

        // Every machine recipe must be resolvable and every output state valid.
        for (MachineDefinition def : MachineRegistry.all().values()) {
            for (Recipe r : def.getRecipes()) {
                assertNotNull(r);
                for (RecipeOutput o : r.getOutputs()) {
                    assertTrue(o.item().supportsState(o.state()));
                }
            }
        }
    }

    @Test
    public void bundledContentSmeltsAndPressesEndToEnd() throws Exception {
        ContentLoader.loadDefaults();
        Position p = new Position(0, 0, 0);

        Machine furnace = MachineRegistry.create("furnace", p, 1);
        furnace.getInputInventory().addItem(ItemRegistry.require("copper"), ItemState.ORE, 2);
        for (int i = 0; i < 240; i++) furnace.tick();
        assertTrue(furnace.getOutputInventory().hasItem("copper", ItemState.INGOT, 2));

        Machine press = MachineRegistry.create("press", p, 1);
        press.getInputInventory().addItem(ItemRegistry.require("iron"), ItemState.INGOT, 2);
        for (int i = 0; i < 60; i++) press.tick();
        assertTrue(press.getOutputInventory().hasItem("iron", ItemState.PLATE, 1));
    }

    @Test
    public void unknownItemInRecipeIsReported() throws Exception {
        ContentLoader.loadItems(new StringReader(ITEMS));
        String bad = """
            { "recipes": [ { "id": "r", "craftTime": 1,
              "inputs": [ { "item": "unobtainium", "state": "ORE", "amount": 1 } ],
              "outputs": { "iron": 1 } } ] }""";
        assertContentError(() -> ContentLoader.loadRecipes(new StringReader(bad)), "unobtainium");
    }

    @Test
    public void unknownOutputItemIsReported() throws Exception {
        ContentLoader.loadItems(new StringReader(ITEMS));
        String bad = """
            { "recipes": [ { "id": "r", "craftTime": 1,
              "inputs": [ { "item": "iron", "state": "ORE" } ],
              "outputs": { "mithril": 1 } } ] }""";
        assertContentError(() -> ContentLoader.loadRecipes(new StringReader(bad)), "mithril");
    }

    @Test
    public void unsupportedOutputStateIsReported() throws Exception {
        ContentLoader.loadItems(new StringReader(ITEMS));
        String bad = """
            { "recipes": [ { "id": "r", "craftTime": 1,
              "inputs": [ { "item": "iron", "state": "ORE" } ],
              "outputs": { "iron": { "state": "WIRE" } } } ] }""";
        assertContentError(() -> ContentLoader.loadRecipes(new StringReader(bad)), "WIRE");
    }

    @Test
    public void unknownRecipeInMachineIsReported() throws Exception {
        ContentLoader.loadItems(new StringReader(ITEMS));
        ContentLoader.loadRecipes(new StringReader(RECIPES));
        String bad = """
            { "machines": [ { "id": "m", "inputSize": 1, "outputSize": 1, "recipes": ["nope"] } ] }""";
        assertContentError(() -> ContentLoader.loadMachines(new StringReader(bad)), "nope");
    }

    @Test
    public void unknownItemStateIsReported() {
        String bad = """
            { "items": [ { "id": "x", "name": "X", "maxStack": 1, "tags": [], "states": ["LIQUID"] } ] }""";
        assertContentError(() -> ContentLoader.loadItems(new StringReader(bad)), "LIQUID");
    }

    @Test
    public void malformedJsonIsReported() {
        assertContentError(() -> ContentLoader.loadItems(new StringReader("{ items: [ ")), "Malformed");
        assertContentError(() -> ContentLoader.loadItems(new StringReader("[]")), "items");
    }

    @Test
    public void missingFileIsReported() {
        assertContentError(() -> ContentLoader.loadAll("/no/such/items.json", "/no/such/r.json", "/no/such/m.json"),
                "Failed to read");
        assertContentError(() -> ContentLoader.loadResources("/nope.json", "/nope.json", "/nope.json"),
                "not found");
    }

    private interface Loader {
        void run() throws ContentLoader.ContentException;
    }

    private static void assertContentError(Loader loader, String expectedFragment) {
        try {
            loader.run();
        } catch (ContentLoader.ContentException e) {
            assertTrue("message '" + e.getMessage() + "' should mention '" + expectedFragment + "'",
                    e.getMessage().contains(expectedFragment));
            return;
        }
        fail("expected ContentException mentioning '" + expectedFragment + "'");
    }
}
