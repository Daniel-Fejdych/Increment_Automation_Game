package automationGame;

import java.util.List;

/**
 * An integer cell coordinate in the factory. {@code y} is the vertical
 * "layer"; the text renderer shows one y-layer at a time as an x/z grid.
 */
public record Position(int x, int y, int z) {

    /** The six face-adjacent positions. */
    public List<Position> adjacent() {
        return List.of(
            new Position(x + 1, y, z),
            new Position(x - 1, y, z),
            new Position(x, y + 1, z),
            new Position(x, y - 1, z),
            new Position(x, y, z + 1),
            new Position(x, y, z - 1)
        );
    }

    public boolean isAdjacentTo(Position other) {
        int d = Math.abs(x - other.x) + Math.abs(y - other.y) + Math.abs(z - other.z);
        return d == 1;
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ", " + z + ")";
    }
}
