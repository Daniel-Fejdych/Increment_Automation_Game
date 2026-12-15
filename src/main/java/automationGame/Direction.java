package automationGame;

/** The six axis-aligned directions on the factory grid. */
public enum Direction {
    POS_X(1, 0, 0),
    NEG_X(-1, 0, 0),
    POS_Y(0, 1, 0),
    NEG_Y(0, -1, 0),
    POS_Z(0, 0, 1),
    NEG_Z(0, 0, -1);

    public final int dx, dy, dz;

    Direction(int dx, int dy, int dz) {
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
    }

    public Position offset(Position p) {
        return new Position(p.x() + dx, p.y() + dy, p.z() + dz);
    }

    public Direction opposite() {
        return switch (this) {
            case POS_X -> NEG_X;
            case NEG_X -> POS_X;
            case POS_Y -> NEG_Y;
            case NEG_Y -> POS_Y;
            case POS_Z -> NEG_Z;
            case NEG_Z -> POS_Z;
        };
    }

    /**
     * The direction that leads from {@code from} to the adjacent position {@code to}.
     *
     * @throws IllegalArgumentException if the positions are not face-adjacent
     */
    public static Direction between(Position from, Position to) {
        int dx = to.x() - from.x();
        int dy = to.y() - from.y();
        int dz = to.z() - from.z();
        for (Direction d : values()) {
            if (d.dx == dx && d.dy == dy && d.dz == dz) return d;
        }
        throw new IllegalArgumentException("Positions are not adjacent: " + from + " and " + to);
    }
}
