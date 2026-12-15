package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class CrafterMachineTest {

    private static final Position P = new Position(0, 0, 0);
    private final Item iron = TestItems.iron();
    private final Item copper = TestItems.copper();

    private static void tick(Machine m, int n) {
        for (int i = 0; i < n; i++) m.tick();
    }

    @Test
    public void idleWithoutInputs() {
        CrafterMachine furnace = new CrafterMachine("furnace", P, 4, 4, List.of(TestItems.smelting()), 1);
        tick(furnace, 50);
        assertNull(furnace.getActiveRecipe());
        assertEquals(0.0, furnace.getProgressPercent(), 1e-9);
        assertTrue(furnace.getOutputInventory().isEmpty());
    }

    @Test
    public void smeltsOreIntoIngotAfterCraftTime() {
        CrafterMachine furnace = new CrafterMachine("furnace", P, 4, 4, List.of(TestItems.smelting()), 1);
        furnace.getInputInventory().addItem(iron, ItemState.ORE, 3);

        tick(furnace, 9);
        assertNotNull(furnace.getActiveRecipe());
        assertEquals(90.0, furnace.getProgressPercent(), 1e-9);
        assertTrue(furnace.getOutputInventory().isEmpty());

        tick(furnace, 1);
        assertEquals(1, furnace.getOutputInventory().getTotalItemCount());
        assertTrue(furnace.getOutputInventory().hasItem("iron", ItemState.INGOT, 1));
        assertTrue(furnace.getInputInventory().hasItem("iron", ItemState.ORE, 2));

        tick(furnace, 20);
        assertEquals(3, furnace.getOutputInventory().getTotalItemCount());
        assertTrue(furnace.getInputInventory().isEmpty());
        assertNull(furnace.getActiveRecipe());
    }

    @Test
    public void tierSpeedsUpCrafting() {
        CrafterMachine furnace = new CrafterMachine("furnace", P, 4, 4, List.of(TestItems.smelting()), 2);
        furnace.getInputInventory().addItem(iron, ItemState.ORE, 1);
        tick(furnace, 5);
        assertEquals(1, furnace.getOutputInventory().getTotalItemCount());
    }

    @Test
    public void stateTransformUsesTheStackThatMatchesTheIngredient() {
        // Regression: the press recipe needs 2x "Can be made into plates" INGOT.
        // Copper ingots are in the input too (they do not carry the tag and
        // cannot become plates); the old code picked the first INGOT stack
        // regardless of the ingredient and crashed producing a copper PLATE.
        CrafterMachine press = new CrafterMachine("press", P, 4, 4, List.of(TestItems.pressing()), 1);
        press.getInputInventory().addItem(copper, ItemState.INGOT, 5);
        press.getInputInventory().addItem(iron, ItemState.INGOT, 2);

        tick(press, 6);

        assertTrue(press.getOutputInventory().hasItem("iron", ItemState.PLATE, 1));
        assertEquals(1, press.getOutputInventory().getTotalItemCount());
        assertTrue("copper untouched", press.getInputInventory().hasItem("copper", ItemState.INGOT, 5));
        assertFalse("2 iron ingots consumed", press.getInputInventory().hasItem("iron", ItemState.INGOT, 1));
    }

    @Test
    public void explicitOutputsAreProducedInTheirOwnState() {
        CrafterMachine m = new CrafterMachine("wiremill", P, 4, 4,
                List.of(TestItems.ironToCopperWire(iron, copper)), 1);
        m.getInputInventory().addItem(iron, ItemState.INGOT, 1);

        tick(m, 4);

        assertTrue(m.getOutputInventory().hasItem("copper", ItemState.WIRE, 2));
        assertTrue(m.getInputInventory().isEmpty());
    }

    @Test
    public void firstCraftableRecipeWins() {
        CrafterMachine m = new CrafterMachine("multi", P, 4, 4,
                List.of(TestItems.pressing(), TestItems.smelting()), 1);
        m.getInputInventory().addItem(iron, ItemState.ORE, 1);
        m.tick();
        assertEquals(10, m.getActiveRecipe().getCraftTimeTicks()); // smelting, pressing not craftable
    }

    @Test
    public void stallsWhenOutputIsFullAndResumesLater() {
        // output: 1 slot of pebbles? Pebbles can't be smelted, use iron with a 0-slot output.
        CrafterMachine furnace = new CrafterMachine("furnace", P, 4, 0, List.of(TestItems.smelting()), 1);
        furnace.getInputInventory().addItem(iron, ItemState.ORE, 1);

        tick(furnace, 30);

        assertEquals("inputs must not be consumed", 1, furnace.getInputInventory().getTotalItemCount());
        assertEquals(100.0, furnace.getProgressPercent(), 1e-9);
        assertNotNull(furnace.getActiveRecipe());
    }

    @Test
    public void stalledCrafterCompletesOnceRoomAppears() {
        Inventory out;
        CrafterMachine furnace = new CrafterMachine("furnace", P, 4, 1, List.of(TestItems.smelting()), 1);
        out = furnace.getOutputInventory();
        // Block the single output slot with something else.
        out.addItem(copper, ItemState.WIRE, 1);
        furnace.getInputInventory().addItem(iron, ItemState.ORE, 1);

        tick(furnace, 15);
        assertEquals(1, furnace.getInputInventory().getTotalItemCount());

        out.removeItem("copper", 1);
        furnace.tick();
        assertTrue(out.hasItem("iron", ItemState.INGOT, 1));
        assertTrue(furnace.getInputInventory().isEmpty());
    }

    @Test
    public void dropsJobIfInputsDisappearMidCraft() {
        CrafterMachine furnace = new CrafterMachine("furnace", P, 4, 4, List.of(TestItems.smelting()), 1);
        furnace.getInputInventory().addItem(iron, ItemState.ORE, 1);
        tick(furnace, 5);
        furnace.getInputInventory().removeItem("iron", 1);
        tick(furnace, 10);
        assertNull(furnace.getActiveRecipe());
        assertTrue(furnace.getOutputInventory().isEmpty());
    }
}
