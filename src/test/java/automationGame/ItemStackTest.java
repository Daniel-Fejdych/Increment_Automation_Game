package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ItemStackTest {

    @Test
    public void createsStackInSupportedState() {
        ItemStack s = new ItemStack(TestItems.iron(), ItemState.ORE, 5);
        assertEquals("iron", s.getItem().getId());
        assertEquals(ItemState.ORE, s.getState());
        assertEquals(5, s.getQuantity());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnsupportedState() {
        new ItemStack(TestItems.iron(), ItemState.WIRE, 1);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNegativeQuantity() {
        new ItemStack(TestItems.iron(), ItemState.ORE, -1);
    }

    @Test
    public void addAndRemoveChangeQuantity() {
        ItemStack s = new ItemStack(TestItems.iron(), ItemState.ORE, 5);
        s.add(3);
        assertEquals(8, s.getQuantity());
        s.remove(8);
        assertEquals(0, s.getQuantity());
    }

    @Test(expected = IllegalArgumentException.class)
    public void removeMoreThanHeldIsRejected() {
        ItemStack s = new ItemStack(TestItems.iron(), ItemState.ORE, 2);
        s.remove(3);
    }

    @Test
    public void setStateValidates() {
        ItemStack s = new ItemStack(TestItems.iron(), ItemState.ORE, 1);
        s.setState(ItemState.INGOT);
        assertEquals(ItemState.INGOT, s.getState());
        try {
            s.setState(ItemState.WIRE);
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertEquals(ItemState.INGOT, s.getState());
        }
    }

    @Test
    public void isSameKindComparesItemAndState() {
        ItemStack a = new ItemStack(TestItems.iron(), ItemState.ORE, 1);
        ItemStack b = new ItemStack(TestItems.iron(), ItemState.ORE, 7);
        ItemStack c = new ItemStack(TestItems.iron(), ItemState.INGOT, 1);
        ItemStack d = new ItemStack(TestItems.copper(), ItemState.ORE, 1);
        assertTrue(a.isSameKind(b));
        assertFalse(a.isSameKind(c));
        assertFalse(a.isSameKind(d));
        assertFalse(a.isSameKind(null));
    }
}
