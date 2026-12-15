package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PositionDirectionTest {

    @Test
    public void adjacentReturnsSixNeighbours() {
        Position p = new Position(1, 2, 3);
        assertEquals(6, p.adjacent().size());
        for (Position a : p.adjacent()) {
            assertTrue(p.isAdjacentTo(a));
            assertTrue(a.isAdjacentTo(p));
        }
        assertFalse(p.isAdjacentTo(p));
        assertFalse(p.isAdjacentTo(new Position(2, 3, 3)));
    }

    @Test
    public void directionOffsetsAndOpposites() {
        Position p = new Position(0, 0, 0);
        assertEquals(new Position(1, 0, 0), Direction.POS_X.offset(p));
        assertEquals(new Position(0, -1, 0), Direction.NEG_Y.offset(p));
        for (Direction d : Direction.values()) {
            assertEquals(p, d.opposite().offset(d.offset(p)));
        }
    }

    @Test
    public void betweenFindsDirection() {
        Position a = new Position(4, 0, 2);
        assertEquals(Direction.POS_Z, Direction.between(a, new Position(4, 0, 3)));
        assertEquals(Direction.NEG_X, Direction.between(a, new Position(3, 0, 2)));
    }

    @Test(expected = IllegalArgumentException.class)
    public void betweenRejectsNonAdjacent() {
        Direction.between(new Position(0, 0, 0), new Position(2, 0, 0));
    }
}
