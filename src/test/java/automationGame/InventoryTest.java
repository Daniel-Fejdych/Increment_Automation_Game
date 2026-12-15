package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class InventoryTest {

    private final Item iron = TestItems.iron();
    private final Item copper = TestItems.copper();
    private final Item pebble = TestItems.pebble(); // max stack 4

    @Test
    public void addItemStacksSameItemAndState() {
        Inventory inv = new Inventory(2);
        assertTrue(inv.addItem(iron, ItemState.ORE, 3));
        assertTrue(inv.addItem(iron, ItemState.ORE, 2));
        assertEquals(1, inv.getStacks().size());
        assertEquals(5, inv.getTotalItemCount());
    }

    @Test
    public void differentStatesUseSeparateStacks() {
        Inventory inv = new Inventory(2);
        assertTrue(inv.addItem(iron, ItemState.ORE, 1));
        assertTrue(inv.addItem(iron, ItemState.INGOT, 1));
        assertEquals(2, inv.getStacks().size());
    }

    @Test
    public void addItemRespectsMaxStackSizeBySplitting() {
        Inventory inv = new Inventory(3);
        assertTrue(inv.addItem(pebble, ItemState.RAW, 3));
        // 3 in stack one; adding 3 more must not overflow the 4-stack: 4 + 2
        assertTrue(inv.addItem(pebble, ItemState.RAW, 3));
        assertEquals(2, inv.getStacks().size());
        assertEquals(4, inv.getStacks().get(0).getQuantity());
        assertEquals(2, inv.getStacks().get(1).getQuantity());
        assertEquals(6, inv.getTotalItemCount());
    }

    @Test
    public void addItemIsAtomicWhenNotEverythingFits() {
        Inventory inv = new Inventory(1);
        assertTrue(inv.addItem(pebble, ItemState.RAW, 2));
        // 2 more would fit, 3 would not: reject and leave untouched
        assertFalse(inv.addItem(pebble, ItemState.RAW, 3));
        assertEquals(2, inv.getTotalItemCount());
        assertTrue(inv.addItem(pebble, ItemState.RAW, 2));
        assertEquals(4, inv.getTotalItemCount());
        assertTrue(inv.isFull());
    }

    @Test
    public void zeroCapacityInventoryAcceptsNothing() {
        Inventory inv = new Inventory(0);
        assertFalse(inv.exists());
        assertFalse(inv.canAdd(iron, ItemState.ORE, 1));
        assertFalse(inv.addItem(iron, ItemState.ORE, 1));
        assertFalse(inv.canInsert(new ItemStack(iron, ItemState.ORE, 1)));
    }

    @Test
    public void canAddRejectsUnsupportedState() {
        Inventory inv = new Inventory(5);
        assertFalse(inv.canAdd(iron, ItemState.GEM, 1));
        assertFalse(inv.addItem(iron, ItemState.GEM, 1));
    }

    @Test
    public void getRoomForCountsFreeSlotsAndPartialStacks() {
        Inventory inv = new Inventory(2);
        inv.addItem(pebble, ItemState.RAW, 1);
        assertEquals(3 + 4, inv.getRoomFor(pebble, ItemState.RAW));
    }

    @Test
    public void removeItemTakesAcrossStacksAndIsAtomic() {
        Inventory inv = new Inventory(3);
        inv.addItem(pebble, ItemState.RAW, 4);
        inv.addItem(pebble, ItemState.RAW, 2);
        assertFalse(inv.removeItem("pebble", 7)); // only 6 present
        assertEquals(6, inv.getTotalItemCount());
        assertTrue(inv.removeItem("pebble", 5));
        assertEquals(1, inv.getTotalItemCount());
        assertEquals(1, inv.getStacks().size());
    }

    @Test
    public void removeItemExactOnlyTouchesRequestedState() {
        Inventory inv = new Inventory(3);
        inv.addItem(iron, ItemState.ORE, 2);
        inv.addItem(iron, ItemState.INGOT, 2);
        assertFalse(inv.removeItemExact("iron", ItemState.ORE, 3));
        assertTrue(inv.removeItemExact("iron", ItemState.ORE, 2));
        assertTrue(inv.hasItem("iron", ItemState.INGOT, 2));
        assertFalse(inv.hasItem("iron", ItemState.ORE, 1));
    }

    @Test
    public void ingredientHelpersCountAndRemoveMatching() {
        Inventory inv = new Inventory(3);
        inv.addItem(iron, ItemState.ORE, 2);
        inv.addItem(copper, ItemState.ORE, 3);
        inv.addItem(iron, ItemState.INGOT, 1);

        Ingredient smeltable = new TagStateIngredient(TestItems.TAG_SMELTABLE, ItemState.ORE, 4);
        assertEquals(5, inv.countMatching(smeltable));
        assertEquals(2, inv.findMatching(smeltable).size());

        assertTrue(inv.removeMatching(smeltable));
        assertEquals(1, inv.countMatching(smeltable));
        assertFalse(inv.removeMatching(smeltable)); // only 1 left, needs 4
        assertEquals(1, inv.countMatching(smeltable));
        assertTrue(inv.hasItem("iron", ItemState.INGOT, 1));
    }

    @Test
    public void extractOneTakesFromFirstStack() {
        Inventory inv = new Inventory(2);
        inv.addItem(iron, ItemState.ORE, 2);
        inv.addItem(copper, ItemState.ORE, 1);

        assertTrue(inv.canExtract());
        ItemStack one = inv.extractOne();
        assertEquals("iron", one.getItem().getId());
        assertEquals(1, one.getQuantity());
        assertEquals(2, inv.getTotalItemCount());

        inv.extractOne();
        assertEquals("copper", inv.peek().getItem().getId());
        inv.extractOne();
        assertFalse(inv.canExtract());
        assertNull(inv.extractOne());
        assertNull(inv.peek());
        assertTrue(inv.isEmpty());
    }

    @Test
    public void insertOneReportsFailureWhenFull() {
        Inventory inv = new Inventory(1);
        ItemStack kind = new ItemStack(pebble, ItemState.RAW, 1);
        for (int i = 0; i < 4; i++) {
            assertTrue(inv.canInsert(kind));
            assertTrue(inv.insertOne(kind));
        }
        assertFalse(inv.canInsert(kind));
        assertFalse(inv.insertOne(kind));
        assertEquals(4, inv.getTotalItemCount());
        assertFalse(inv.insertOne(null));
    }

    @Test
    public void stacksViewIsReadOnly() {
        Inventory inv = new Inventory(1);
        inv.addItem(iron, ItemState.ORE, 1);
        try {
            inv.getStacks().clear();
            throw new AssertionError("expected UnsupportedOperationException");
        } catch (UnsupportedOperationException expected) {
            assertEquals(1, inv.getTotalItemCount());
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNegativeCapacity() {
        new Inventory(-1);
    }
}
