package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import org.junit.Test;

public class ChestTest {

    @Test
    public void inputAndOutputAreTheSameInventory() {
        Chest c = new Chest(new Position(1, 2, 3), 5);
        assertSame(c.getInputInventory(), c.getOutputInventory());
        assertEquals(5, c.getSize());
        assertEquals(5, c.getInputInventory().getCapacity());
        assertEquals(new Position(1, 2, 3), c.getPosition());
    }

    @Test
    public void chestIsAlwaysTierOne() {
        // Regression: the chest size used to be passed as the tier.
        Chest c = new Chest(new Position(0, 0, 0), 8);
        assertEquals(1, c.getTier());
        assertEquals(1.0, c.getSpeedMultiplier(), 1e-9);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsZeroSize() {
        new Chest(new Position(0, 0, 0), 0);
    }
}
