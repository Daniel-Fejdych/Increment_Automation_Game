package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BeltTest {

    private final Item iron = TestItems.iron();
    private final Item pebble = TestItems.pebble();

    @Test
    public void movesItemsFromProducerToChest() {
        Factory f = new Factory();
        ProducerMachine miner = new ProducerMachine("miner", new Position(0, 0, 0), 8, iron, ItemState.ORE, 1, 1);
        Belt belt = new Belt(new Position(1, 0, 0), 2, 1);
        Chest chest = new Chest(new Position(2, 0, 0), 4);
        f.addEntity(miner);
        f.addEntity(chest);
        f.addEntity(belt);

        assertSame("belt auto-connects: miner is the best source", miner, belt.getInput());
        assertSame("belt auto-connects: chest is the best target", chest, belt.getOutput());

        // base move time 2: pull at tick 2, push at tick 4
        f.tick(3);
        assertEquals(0, chest.getInputInventory().getTotalItemCount());
        assertEquals(1, belt.getOutputInventory().getTotalItemCount());
        f.tick(1);
        assertEquals(1, chest.getInputInventory().getTotalItemCount());
        assertEquals(ItemState.ORE, chest.getInputInventory().peek().getState());

        f.tick(40);
        assertEquals(11, chest.getInputInventory().getTotalItemCount());
    }

    @Test
    public void tierSpeedsUpBelts() {
        Factory f = new Factory();
        ProducerMachine miner = new ProducerMachine("miner", new Position(0, 0, 0), 8, iron, ItemState.ORE, 1, 1);
        Belt belt = new Belt(new Position(1, 0, 0), 2, 2); // x2 => one step per tick
        Chest chest = new Chest(new Position(2, 0, 0), 4);
        f.addEntity(miner);
        f.addEntity(chest);
        f.addEntity(belt);

        f.tick(2);
        assertEquals(1, chest.getInputInventory().getTotalItemCount());
    }

    @Test
    public void beltChainDeliversEverythingWithoutLoss() {
        Factory f = new Factory();
        Chest source = new Chest(new Position(0, 0, 0), 4);
        Chest sink = new Chest(new Position(4, 0, 0), 4);
        f.addEntity(source);
        f.addEntity(sink);
        source.getInputInventory().addItem(iron, ItemState.ORE, 7);

        f.connectMachinesWithBelts(source.getPosition(), sink.getPosition(), 1, 1);
        assertEquals(3, f.getBelts().size());

        f.tick(40);

        assertEquals(7, sink.getInputInventory().getTotalItemCount());
        assertTrue(source.getInputInventory().isEmpty());
        for (Belt b : f.getBelts()) {
            assertTrue(b.getOutputInventory().isEmpty());
        }
    }

    @Test
    public void beltBufferHoldsAtMostOneItemAndBlocksWhenTargetIsFull() {
        Factory f = new Factory();
        Chest source = new Chest(new Position(0, 0, 0), 4);
        Chest sink = new Chest(new Position(2, 0, 0), 1); // 1 slot, pebbles stack to 4
        f.addEntity(source);
        f.addEntity(sink);
        source.getInputInventory().addItem(pebble, ItemState.RAW, 10);

        f.connectMachinesWithBelts(source.getPosition(), sink.getPosition(), 1, 1);
        Belt belt = f.getBelts().get(0);

        f.tick(50);

        assertEquals(4, sink.getInputInventory().getTotalItemCount());
        assertEquals(1, belt.getOutputInventory().getTotalItemCount());
        assertEquals(5, source.getInputInventory().getTotalItemCount());
        assertFalse(belt.getInputInventory().canInsert(new ItemStack(pebble, ItemState.RAW, 1)));

        // Drain the sink: flow resumes, nothing was lost.
        sink.getInputInventory().removeItem("pebble", 4);
        f.tick(50);
        assertEquals(4, sink.getInputInventory().getTotalItemCount());
        assertEquals(10, 4 + 4 + belt.getOutputInventory().getTotalItemCount()
                + source.getInputInventory().getTotalItemCount());
    }

    @Test
    public void beltWithSingleNeighbourStaysIdleInsteadOfLooping() {
        Factory f = new Factory();
        Chest chest = new Chest(new Position(0, 0, 0), 4);
        chest.getInputInventory().addItem(iron, ItemState.ORE, 3);
        Belt belt = new Belt(new Position(1, 0, 0), 1, 1);
        f.addEntity(chest);
        f.addEntity(belt);

        assertSame(chest, belt.getInput());
        assertNull(belt.getOutput());

        f.tick(10);
        assertEquals(3, chest.getInputInventory().getTotalItemCount());
        assertTrue(belt.getOutputInventory().isEmpty());
        assertEquals(0.0, belt.getProgressPercent(), 1e-9);
    }

    @Test
    public void preferredDirectionsOverrideAutomaticChoice() {
        Factory f = new Factory();
        Chest west = new Chest(new Position(0, 0, 0), 4);
        Chest east = new Chest(new Position(2, 0, 0), 4);
        Belt belt = new Belt(new Position(1, 0, 0), 1, 1);
        f.addEntity(west);
        f.addEntity(east);
        f.addEntity(belt);

        belt.setPreferredInput(Direction.POS_X, f);
        belt.setPreferredOutput(Direction.NEG_X, f);
        assertSame(east, belt.getInput());
        assertSame(west, belt.getOutput());

        belt.setPreferredInput(Direction.NEG_X, f);
        belt.setPreferredOutput(Direction.POS_X, f);
        assertSame(west, belt.getInput());
        assertSame(east, belt.getOutput());

        // A preferred direction pointing at nothing falls back to auto selection.
        belt.setPreferredInput(Direction.POS_Y, f);
        assertSame(west, belt.getInput());
        assertSame(east, belt.getOutput());
    }

    @Test
    public void removingANeighbourDisconnectsTheBelt() {
        Factory f = new Factory();
        ProducerMachine miner = new ProducerMachine("miner", new Position(0, 0, 0), 8, iron, ItemState.ORE, 1, 1);
        Belt belt = new Belt(new Position(1, 0, 0), 1, 1);
        Chest chest = new Chest(new Position(2, 0, 0), 4);
        f.addEntity(miner);
        f.addEntity(chest);
        f.addEntity(belt);

        f.removeEntity(chest.getPosition());
        assertNull(belt.getOutput());
        f.tick(5);
        assertTrue(belt.getOutputInventory().isEmpty());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsZeroMoveTime() {
        new Belt(new Position(0, 0, 0), 0, 1);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsTierZero() {
        new Belt(new Position(0, 0, 0), 1, 0);
    }

    @Test
    public void manuallyPlacedBeltChainResolvesDirectionFromTheSource() {
        // Regression: a chest scored higher than a belt as input, so the second
        // belt pulled from the chest and pushed backwards into the first belt.
        for (boolean reverseOrder : new boolean[] {false, true}) {
            Factory f = new Factory();
            ProducerMachine miner = new ProducerMachine("miner", new Position(0, 0, 0), 8, iron, ItemState.ORE, 1, 1);
            Chest chest = new Chest(new Position(3, 0, 0), 4);
            Belt b1 = new Belt(new Position(1, 0, 0), 1, 1);
            Belt b2 = new Belt(new Position(2, 0, 0), 1, 1);
            f.addEntity(miner);
            f.addEntity(chest);
            if (reverseOrder) {
                f.addEntity(b2);
                f.addEntity(b1);
            } else {
                f.addEntity(b1);
                f.addEntity(b2);
            }

            String order = reverseOrder ? "reverse order" : "forward order";
            assertSame(order, miner, b1.getInput());
            assertSame(order, b2, b1.getOutput());
            assertSame(order, b1, b2.getInput());
            assertSame(order, chest, b2.getOutput());

            f.tick(10);
            assertTrue(order, chest.getInputInventory().getTotalItemCount() > 0);
        }
    }

    @Test
    public void beltNeverTargetsAnEntityWithoutInputSlots() {
        Factory f = new Factory();
        ProducerMachine a = new ProducerMachine("miner", new Position(0, 0, 0), 8, iron, ItemState.ORE, 1, 1);
        ProducerMachine b = new ProducerMachine("miner", new Position(2, 0, 0), 8, iron, ItemState.ORE, 1, 1);
        Belt belt = new Belt(new Position(1, 0, 0), 1, 1);
        f.addEntity(a);
        f.addEntity(b);
        f.addEntity(belt);

        assertNotNull(belt.getInput());
        assertNull("producers have no input inventory", belt.getOutput());
    }

    @Test
    public void flowsTowardFollowsTheStraightLineFromTheInput() {
        Factory f = new Factory();
        Chest source = new Chest(new Position(0, 0, 0), 1);
        Belt belt = new Belt(new Position(1, 0, 0), 1, 1);
        f.addEntity(source);
        f.addEntity(belt);

        assertTrue(belt.flowsToward(new Position(2, 0, 0)));
        assertFalse(belt.flowsToward(new Position(1, 0, 1)));
        assertFalse(new Belt(new Position(5, 5, 5), 1, 1).flowsToward(new Position(6, 5, 5)));
    }
}
