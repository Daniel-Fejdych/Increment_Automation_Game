package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Set;

import org.junit.Test;

public class ItemTest {

    @Test
    public void exposesTagsAndStates() {
        Item iron = TestItems.iron();
        assertTrue(iron.hasTag(TestItems.TAG_SMELTABLE));
        assertFalse(iron.hasTag("nope"));
        assertTrue(iron.supportsState(ItemState.ORE));
        assertFalse(iron.supportsState(ItemState.GEM));
        assertEquals("Iron", iron.getName());
        assertEquals(100, iron.getMaxStackSize());
    }

    @Test
    public void nullTagsBecomeEmpty() {
        Item i = new Item("x", "X", 1, null, Set.of(ItemState.RAW));
        assertTrue(i.getTags().isEmpty());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsBlankId() {
        new Item(" ", "X", 1, Set.of(), Set.of(ItemState.RAW));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsZeroStackSize() {
        new Item("x", "X", 0, Set.of(), Set.of(ItemState.RAW));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNoStates() {
        new Item("x", "X", 1, Set.of(), Set.of());
    }
}
