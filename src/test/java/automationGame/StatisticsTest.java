package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class StatisticsTest {

    private final Item iron = TestItems.iron();

    /** miner(1/tick) -> belt -> furnace(10 ticks) -> belt -> chest, all tier 1. */
    private static Factory line(Item iron) {
        Factory f = new Factory();
        f.addEntity(new ProducerMachine("miner", new Position(0, 0, 0), 8, iron, ItemState.ORE, 1, 1));
        f.addEntity(new CrafterMachine("furnace", new Position(2, 0, 0), 8, 8, List.of(TestItems.smelting()), 1));
        f.addEntity(new Chest(new Position(4, 0, 0), 4));
        f.connectMachinesWithBelts(new Position(0, 0, 0), new Position(2, 0, 0), 1, 1);
        f.connectMachinesWithBelts(new Position(2, 0, 0), new Position(4, 0, 0), 1, 1);
        return f;
    }

    @Test
    public void factoryEventsReachListeners() {
        List<String> events = new ArrayList<>();
        Factory f = new Factory();
        f.addListener(new FactoryListener() {
            @Override
            public void onTick(Factory factory, long tick) {
                events.add("tick " + tick);
            }

            @Override
            public void onEntityAdded(Factory factory, WorldEntity entity) {
                events.add("add " + entity.getPosition());
            }

            @Override
            public void onEntityRemoved(Factory factory, WorldEntity entity) {
                events.add("remove " + entity.getPosition());
            }

            @Override
            public void onItemProduced(Factory factory, ProducerMachine producer, Item item, ItemState state, int amount) {
                events.add("produced " + amount + " " + item.getId() + ":" + state);
            }

            @Override
            public void onCraftCompleted(Factory factory, CrafterMachine crafter, Recipe recipe, List<ItemStack> outputs) {
                events.add("crafted " + recipe.getId() + " -> " + outputs);
            }

            @Override
            public void onItemDelivered(Factory factory, Belt belt, InventoryAccess target, ItemStack stack) {
                events.add("delivered " + stack.getItem().getId() + " to " + target);
            }
        });

        ProducerMachine miner = new ProducerMachine("miner", new Position(0, 0, 0), 8, iron, ItemState.ORE, 2, 1);
        f.addEntity(miner);
        f.tick(2);
        assertEquals(List.of("add (0, 0, 0)", "tick 1", "produced 1 iron:ORE", "tick 2"), events);

        events.clear();
        Chest chest = new Chest(new Position(2, 0, 0), 2);
        f.addEntity(chest);
        f.addEntity(new Belt(new Position(1, 0, 0), 1, 1));
        events.clear();
        f.tick(2); // belt pulls on tick 1, pushes on tick 2
        assertTrue(events.toString(), events.contains("delivered iron to Chest@(2, 0, 0)"));

        events.clear();
        f.removeEntity(new Position(1, 0, 0));
        assertEquals(List.of("remove (1, 0, 0)"), events);

        CrafterMachine furnace = new CrafterMachine("furnace", new Position(5, 0, 0), 4, 4, List.of(TestItems.smelting()), 1);
        furnace.getInputInventory().addItem(iron, ItemState.ORE, 1);
        f.addEntity(furnace);
        events.clear();
        f.tick(10);
        assertTrue(events.toString(), events.contains("crafted unnamed -> [Iron (INGOT) x1]"));
    }

    @Test
    public void entitiesOutsideAFactoryReportNowhere() {
        ProducerMachine miner = new ProducerMachine("miner", new Position(0, 0, 0), 8, iron, ItemState.ORE, 1, 1);
        miner.tick(); // must not throw: events sink is FactoryEvents.NONE
        assertFalse(FactoryEvents.NONE.hasListeners());
        FactoryEvents.NONE.addListener(new FactoryListener() { });
        assertFalse("NONE never accepts listeners", FactoryEvents.NONE.hasListeners());

        Factory f = new Factory();
        f.addEntity(miner);
        f.removeEntity(miner.getPosition());
        miner.tick(); // detached again: still fine
    }

    @Test
    public void statisticsAccumulateAlongAProductionLine() {
        Factory f = line(iron);
        f.tick(300);
        Statistics s = f.getStatistics();

        assertEquals(300, s.ticks());
        assertEquals(5, s.entitiesPlaced()); // miner, furnace, chest, 2 belts (one per connect)
        assertEquals(0, s.entitiesRemoved());
        assertEquals(300, s.produced("iron", ItemState.ORE));
        assertEquals(300, s.totalProduced());
        assertTrue(s.crafted("unnamed") >= 25);
        assertEquals(s.crafted("unnamed"), s.craftedItems("iron", ItemState.INGOT));
        assertTrue(s.delivered("iron", ItemState.INGOT) >= 20);
        assertEquals(0, s.delivered("iron", ItemState.ORE)); // ore goes to the furnace, not a chest
        assertTrue("belts moved ore and ingots", s.beltMoves() > s.totalDelivered());
        assertEquals(s.totalDelivered(), s.delivered("iron", ItemState.INGOT));

        String summary = s.summary();
        assertTrue(summary, summary.contains("after 300 ticks"));
        assertTrue(summary, summary.contains("iron:ORE x300"));
        assertTrue(summary, summary.contains("unnamed x"));
        assertTrue(summary, summary.contains("delivered to chests"));
        assertEquals(1, s.producedByKey().size());
        assertEquals(1, s.deliveredByKey().size());
        assertTrue(s.craftedByRecipe().containsKey("unnamed"));
    }

    @Test
    public void statisticsAreAvailableThroughTheStatsCommand() {
        Factory f = line(iron);
        f.tick(50);
        java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
        CommandProcessor.processUserInput(f, "stats", new java.io.PrintStream(buf, true));
        String out = buf.toString();
        assertTrue(out, out.contains("Statistics after 50 ticks"));
        assertTrue(out, out.contains("iron:ORE x50"));
    }

    @Test
    public void recipesCarryTheirContentId() throws Exception {
        ContentLoader.clearAll();
        try {
            ContentLoader.loadDefaults();
            assertEquals("universal_smelting", RecipeRegistry.require("universal_smelting").getId());
            assertEquals(Recipe.UNNAMED, TestItems.smelting().getId());
            Recipe named = new Recipe("my_recipe", TestItems.smelting().getInputs(), List.of(),
                    new StateTransform(ItemState.ORE, ItemState.INGOT), 3);
            assertEquals("my_recipe", named.getId());
            assertTrue(named.toString().startsWith("Recipe my_recipe"));
            try {
                new Recipe(" ", TestItems.smelting().getInputs(), List.of(), new StateTransform(ItemState.ORE, ItemState.INGOT), 3);
                throw new AssertionError("expected IllegalArgumentException");
            } catch (IllegalArgumentException expected) {
                // blank id
            }
        } finally {
            ContentLoader.clearAll();
        }
    }
}
