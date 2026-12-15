package automationGame;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MachineTierTest {

    @Test
    public void speedDoublesPerTier() {
        assertEquals(1.0, new MachineTier(1).getSpeedMultiplier(), 1e-9);
        assertEquals(2.0, new MachineTier(2).getSpeedMultiplier(), 1e-9);
        assertEquals(4.0, new MachineTier(3).getSpeedMultiplier(), 1e-9);
        assertEquals(3, new MachineTier(3).getTier());
    }

    @Test(expected = IllegalArgumentException.class)
    public void tierZeroIsRejected() {
        new MachineTier(0);
    }
}
