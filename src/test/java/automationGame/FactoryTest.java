package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class FactoryTest {

    private final Item iron = TestItems.iron();

    @Test
    public void addAndRemoveEntities() {
        Factory f = new Factory();
        Chest chest = new Chest(new Position(0, 0, 0), 2);
        f.addEntity(chest);

        assertSame(chest, f.getEntityAt(chest.getPosition()));
        assertTrue(f.isOccupied(chest.getPosition()));
        assertEquals(1, f.getMachines().size());

        assertSame(chest, f.removeEntity(chest.getPosition()));
        assertNull(f.getEntityAt(chest.getPosition()));
        assertTrue(f.getMachines().isEmpty());
        assertNull(f.removeEntity(chest.getPosition()));
    }

    @Test
    public void placingOnAnOccupiedCellIsRejectedAndKeepsTheOriginal() {
        // Regression: the old code silently replaced the entity but kept the
        // replaced machine ticking in its internal list.
        Factory f = new Factory();
        Chest first = new Chest(new Position(0, 0, 0), 2);
        f.addEntity(first);
        try {
            f.addEntity(new Chest(new Position(0, 0, 0), 9));
            throw new AssertionError("expected IllegalStateException");
        } catch (IllegalStateException expected) {
            assertSame(first, f.getEntityAt(first.getPosition()));
            assertEquals(1, f.getMachines().size());
        }
    }

    @Test
    public void tickAdvancesMachinesAndCounter() {
        Factory f = new Factory();
        ProducerMachine miner = new ProducerMachine("miner", new Position(0, 0, 0), 8, iron, ItemState.ORE, 2, 1);
        f.addEntity(miner);
        f.tick(6);
        assertEquals(6, f.getTickCount());
        assertEquals(3, miner.getOutputInventory().getTotalItemCount());
    }

    @Test
    public void connectLaysBeltsAlongXThenZWithExplicitDirections() {
        Factory f = new Factory();
        Chest a = new Chest(new Position(0, 0, 0), 2);
        Chest b = new Chest(new Position(2, 0, 2), 2);
        f.addEntity(a);
        f.addEntity(b);

        f.connectMachinesWithBelts(a.getPosition(), b.getPosition(), 3, 2);

        List<Position> expected = List.of(
                new Position(1, 0, 0), new Position(2, 0, 0), new Position(2, 0, 1));
        assertEquals(expected.size(), f.getBelts().size());
        for (Position p : expected) {
            assertTrue("belt at " + p, f.getEntityAt(p) instanceof Belt);
        }

        Belt first = (Belt) f.getEntityAt(new Position(1, 0, 0));
        Belt corner = (Belt) f.getEntityAt(new Position(2, 0, 0));
        Belt last = (Belt) f.getEntityAt(new Position(2, 0, 1));

        assertEquals(Direction.NEG_X, first.getPreferredInput());
        assertEquals(Direction.POS_X, first.getPreferredOutput());
        assertEquals(Direction.NEG_X, corner.getPreferredInput());
        assertEquals(Direction.POS_Z, corner.getPreferredOutput());
        assertEquals(Direction.NEG_Z, last.getPreferredInput());
        assertEquals(Direction.POS_Z, last.getPreferredOutput());

        assertSame(a, first.getInput());
        assertSame(corner, first.getOutput());
        assertSame(first, corner.getInput());
        assertSame(last, corner.getOutput());
        assertSame(corner, last.getInput());
        assertSame(b, last.getOutput());
        assertEquals(2, first.getTier());
        assertEquals(3, first.getBaseMoveTime());
    }

    @Test
    public void connectReplacesBeltsButRefusesToCrossBuildings() {
        Factory f = new Factory();
        Chest a = new Chest(new Position(0, 0, 0), 2);
        Chest b = new Chest(new Position(3, 0, 0), 2);
        Chest blocker = new Chest(new Position(2, 0, 0), 2);
        f.addEntity(a);
        f.addEntity(b);
        f.addEntity(blocker);
        f.addEntity(new Belt(new Position(1, 0, 0), 9, 1));

        try {
            f.connectMachinesWithBelts(a.getPosition(), b.getPosition(), 1, 1);
            throw new AssertionError("expected IllegalStateException");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("Path blocked by Chest@(2, 0, 0)"));
        }
        assertSame("nothing changed", blocker, f.getEntityAt(blocker.getPosition()));
        assertEquals(9, ((Belt) f.getEntityAt(new Position(1, 0, 0))).getBaseMoveTime());

        f.removeEntity(blocker.getPosition());
        f.connectMachinesWithBelts(a.getPosition(), b.getPosition(), 1, 1);
        assertEquals("old belt replaced", 1, ((Belt) f.getEntityAt(new Position(1, 0, 0))).getBaseMoveTime());
        assertTrue(f.getEntityAt(new Position(2, 0, 0)) instanceof Belt);
        assertNull(f.pathBlocker(new Position(1, 0, 0)));
        assertNotNull(f.pathBlocker(a.getPosition()));
    }

    @Test
    public void connectAdjacentMachinesPlacesNoBelts() {
        Factory f = new Factory();
        Chest a = new Chest(new Position(0, 0, 0), 2);
        Chest b = new Chest(new Position(1, 0, 0), 2);
        f.addEntity(a);
        f.addEntity(b);
        f.connectMachinesWithBelts(a.getPosition(), b.getPosition(), 1, 1);
        assertTrue(f.getBelts().isEmpty());
    }

    @Test
    public void connectValidatesEndpoints() {
        Factory f = new Factory();
        Chest a = new Chest(new Position(0, 0, 0), 2);
        Chest up = new Chest(new Position(3, 1, 0), 2);
        f.addEntity(a);
        f.addEntity(up);

        assertThrowsIAE(() -> f.connectMachinesWithBelts(a.getPosition(), new Position(5, 0, 0), 1, 1));
        assertThrowsIAE(() -> f.connectMachinesWithBelts(a.getPosition(), up.getPosition(), 1, 1));
        assertThrowsIAE(() -> f.connectMachinesWithBelts(a.getPosition(), a.getPosition(), 1, 1));
        assertThrowsIAE(() -> f.connectMachinesWithBelts(a.getPosition(), a.getPosition(), 0, 1));
        assertTrue("world untouched after failed connects", f.getBelts().isEmpty());
    }

    @Test
    public void renderShowsEveryEntityTypeDistinctly() {
        Factory f = new Factory();
        f.addEntity(new ProducerMachine("miner", new Position(0, 0, 0), 8, iron, ItemState.ORE, 5, 1));
        f.addEntity(new Belt(new Position(1, 0, 0), 1, 1));
        f.addEntity(new Chest(new Position(2, 0, 0), 2));
        f.addEntity(new CrafterMachine("furnace", new Position(0, 0, 1), 8, 8, List.of(TestItems.smelting()), 3));

        String text = f.renderSliceAtY(0, false);
        String[] lines = text.split("\\R");
        assertEquals(3, lines.length); // header + z=1 row + z=0 row
        assertTrue(lines[0].contains("slice at y = 0"));
        assertTrue("z grows upwards", lines[1].startsWith("M[furnace t3"));
        assertTrue(lines[2].startsWith("M[Iron miner t1"));
        assertTrue(lines[2].contains("B["));
        // Regression: chests used to be rendered as generic machines ("M[Chest ...").
        assertTrue(lines[2].contains("C[0 | 0/2 slots]"));
        assertFalse(text.contains("M[Chest"));
        assertFalse("no colour codes when colored=false", text.contains("\u001B["));

        assertTrue(f.renderSliceAtY(0, true).contains(Ansi.RESET));
        assertEquals("No entities at y = 7" + System.lineSeparator(), f.renderSliceAtY(7, false));
    }

    @Test
    public void formatEntityHandlesNull() {
        assertEquals(".", Factory.formatEntity(null));
        assertNotNull(Factory.formatEntity(new Chest(new Position(0, 0, 0), 1)));
    }

    private static void assertThrowsIAE(Runnable r) {
        try {
            r.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("expected IllegalArgumentException");
    }
}
