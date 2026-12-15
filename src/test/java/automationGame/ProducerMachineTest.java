package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ProducerMachineTest {

    private static final Position P = new Position(0, 0, 0);

    @Test
    public void producesOneItemEveryBaseTimeTicks() {
        ProducerMachine miner = new ProducerMachine("miner", P, 8, TestItems.iron(), ItemState.ORE, 10, 1);

        for (int i = 0; i < 9; i++) miner.tick();
        assertEquals(0, miner.getOutputInventory().getTotalItemCount());
        assertEquals(90.0, miner.getProgressPercent(), 1e-9);

        miner.tick();
        assertEquals(1, miner.getOutputInventory().getTotalItemCount());
        assertEquals(ItemState.ORE, miner.getOutputInventory().peek().getState());

        for (int i = 0; i < 30; i++) miner.tick();
        assertEquals(4, miner.getOutputInventory().getTotalItemCount());
    }

    @Test
    public void higherTierProducesFaster() {
        ProducerMachine t1 = new ProducerMachine("miner", P, 8, TestItems.iron(), ItemState.ORE, 10, 1);
        ProducerMachine t3 = new ProducerMachine("miner", P, 8, TestItems.iron(), ItemState.ORE, 10, 3);
        for (int i = 0; i < 40; i++) {
            t1.tick();
            t3.tick();
        }
        assertEquals(4, t1.getOutputInventory().getTotalItemCount());
        assertEquals(16, t3.getOutputInventory().getTotalItemCount());
    }

    @Test
    public void veryHighTierCanProduceSeveralItemsPerTick() {
        // tier 5 = x16 speed with base time 4 => 4 items per tick
        ProducerMachine m = new ProducerMachine("miner", P, 8, TestItems.iron(), ItemState.ORE, 4, 5);
        m.tick();
        assertEquals(4, m.getOutputInventory().getTotalItemCount());
    }

    @Test
    public void stallsInsteadOfLosingItemsWhenOutputIsFull() {
        // 1 slot of pebbles (max stack 4), one pebble every 2 ticks
        ProducerMachine m = new ProducerMachine("miner", P, 1, TestItems.pebble(), ItemState.RAW, 2, 1);
        for (int i = 0; i < 20; i++) m.tick();
        assertEquals(4, m.getOutputInventory().getTotalItemCount());
        assertEquals("holds one finished item", 100.0, m.getProgressPercent(), 1e-9);

        // Free up space: the pending item appears on the very next tick and
        // production continues at the normal rate afterwards.
        m.getOutputInventory().removeItem("pebble", 2);
        m.tick();
        assertEquals(3, m.getOutputInventory().getTotalItemCount());
        m.tick();
        assertEquals(4, m.getOutputInventory().getTotalItemCount());
        m.tick();
        assertEquals(50.0, m.getProgressPercent(), 1e-9);
        m.tick();
        assertEquals("full again: stalled, not lost", 4, m.getOutputInventory().getTotalItemCount());
        assertEquals(100.0, m.getProgressPercent(), 1e-9);
    }

    @Test
    public void hasNoInputInventory() {
        ProducerMachine m = new ProducerMachine("miner", P, 8, TestItems.iron(), ItemState.ORE, 10, 1);
        assertEquals(0, m.getInputInventory().getCapacity());
        assertTrue(m.getInputPriority() > m.getOutputPriority());
        assertEquals("Iron miner", m.getName());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsStateTheItemDoesNotSupport() {
        new ProducerMachine("miner", P, 8, TestItems.stone(), ItemState.ORE, 10, 1);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsZeroProductionTime() {
        new ProducerMachine("miner", P, 8, TestItems.iron(), ItemState.ORE, 0, 1);
    }
}
