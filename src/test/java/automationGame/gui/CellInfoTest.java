package automationGame.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import automationGame.Belt;
import automationGame.Chest;
import automationGame.CrafterMachine;
import automationGame.Direction;
import automationGame.Factory;
import automationGame.ItemState;
import automationGame.Position;
import automationGame.ProducerMachine;
import automationGame.TestItems;

import java.util.List;

import org.junit.Test;

public class CellInfoTest {

    private static final Position P = new Position(1, 0, 2);

    @Test
    public void emptyCell() {
        CellInfo c = CellInfo.of(null, P);
        assertTrue(c.isEmpty());
        assertEquals(CellKind.EMPTY, c.kind());
        assertEquals(-1, c.progress(), 1e-9);
        assertEquals(P, c.pos());
    }

    @Test
    public void producer() {
        ProducerMachine m = new ProducerMachine("miner", P, 8, TestItems.iron(), ItemState.ORE, 10, 2);
        m.tick();
        m.tick();
        CellInfo c = CellInfo.of(m, P);
        assertEquals(CellKind.PRODUCER, c.kind());
        assertEquals("P", c.symbol());
        assertEquals("miner t2", c.title());
        assertEquals(List.of("iron", "O:0", "40%"), c.lines());
        assertEquals(0.4, c.progress(), 1e-9);
    }

    @Test
    public void crafterIdleAndBusy() {
        CrafterMachine m = new CrafterMachine("furnace", P, 4, 4, List.of(TestItems.smelting()), 1);
        CellInfo idle = CellInfo.of(m, P);
        assertEquals(CellKind.CRAFTER_IDLE, idle.kind());
        assertEquals("furnace t1", idle.title());
        assertEquals(List.of("I:0 O:0", "idle"), idle.lines());
        assertEquals(-1, idle.progress(), 1e-9);

        m.getInputInventory().addItem(TestItems.iron(), ItemState.ORE, 1);
        m.tick();
        CellInfo busy = CellInfo.of(m, P);
        assertEquals(CellKind.CRAFTER, busy.kind());
        assertEquals(List.of("I:1 O:0", "10%"), busy.lines());
        assertEquals(0.1, busy.progress(), 1e-9);
        assertEquals(1, busy.items());
    }

    @Test
    public void chest() {
        Chest ch = new Chest(P, 4);
        ch.getInputInventory().addItem(TestItems.iron(), ItemState.ORE, 3);
        CellInfo c = CellInfo.of(ch, P);
        assertEquals(CellKind.CHEST, c.kind());
        assertEquals("chest", c.title());
        assertEquals(List.of("3 items", "1/4 slots"), c.lines());
        assertEquals(3, c.items());
        assertNull(c.flowIn());
    }

    @Test
    public void beltConnectedAndDisconnected() {
        Factory f = new Factory();
        Chest a = new Chest(new Position(0, 0, 0), 2);
        Chest b = new Chest(new Position(2, 0, 0), 2);
        Belt belt = new Belt(new Position(1, 0, 0), 5, 1);
        f.addEntity(a);
        f.addEntity(b);
        f.addEntity(belt);
        belt.setPreferredInput(Direction.NEG_X, f);
        belt.setPreferredOutput(Direction.POS_X, f);

        CellInfo c = CellInfo.of(belt, belt.getPosition());
        assertEquals(CellKind.BELT, c.kind());
        assertEquals("belt t1", c.title());
        assertEquals(Direction.NEG_X, c.flowIn());
        assertEquals(Direction.POS_X, c.flowOut());
        assertEquals("< >", c.lines().get(0));
        assertEquals(0.0, c.progress(), 1e-9);

        f.removeEntity(b.getPosition());
        CellInfo d = CellInfo.of(belt, belt.getPosition());
        assertEquals(CellKind.BELT_DISCONNECTED, d.kind());
        assertEquals("unlinked", d.lines().get(0));
        assertEquals(-1, d.progress(), 1e-9);
    }

    @Test
    public void arrows() {
        assertEquals(">", CellInfo.arrow(Direction.POS_X));
        assertEquals("<", CellInfo.arrow(Direction.NEG_X));
        assertEquals("^", CellInfo.arrow(Direction.POS_Z));
        assertEquals("v", CellInfo.arrow(Direction.NEG_Z));
        assertEquals("+", CellInfo.arrow(Direction.POS_Y));
        assertEquals("-", CellInfo.arrow(Direction.NEG_Y));
        assertEquals("?", CellInfo.arrow(null));
    }
}
