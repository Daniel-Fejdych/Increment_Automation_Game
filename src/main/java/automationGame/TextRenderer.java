package automationGame;

import java.util.HashMap;
import java.util.Map;

/**
 * Renders one layer of a {@link Factory} as aligned text, optionally with
 * ANSI colours - the console {@code print} view. Also provides the short
 * per-building cell text ({@link #formatEntity}) that the GUI and the tools
 * reuse.
 */
public final class TextRenderer {
    private TextRenderer() {}

    /**
     * Renders the x/z grid of layer {@code y}. X grows to the right, Z grows
     * upwards. Empty cells are drawn as ".".
     *
     * @param colored whether to wrap cells in ANSI colour codes
     */
    public static String render(Factory factory, int y, boolean colored) {
        Map<Position, WorldEntity> slice = new HashMap<>();
        for (var entry : factory.getEntities().entrySet()) {
            if (entry.getKey().y() == y) slice.put(entry.getKey(), entry.getValue());
        }
        if (slice.isEmpty()) {
            return "No entities at y = " + y + System.lineSeparator();
        }

        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (Position p : slice.keySet()) {
            minX = Math.min(minX, p.x());
            maxX = Math.max(maxX, p.x());
            minZ = Math.min(minZ, p.z());
            maxZ = Math.max(maxZ, p.z());
        }
        int width = maxX - minX + 1;
        int height = maxZ - minZ + 1;

        String[][] grid = new String[height][width];
        WorldEntity[][] entityGrid = new WorldEntity[height][width];
        int[] columnWidths = new int[width];

        for (int z = maxZ; z >= minZ; z--) {
            for (int x = minX; x <= maxX; x++) {
                int row = maxZ - z;
                int col = x - minX;
                WorldEntity entity = slice.get(new Position(x, y, z));
                String raw = formatEntity(entity);
                grid[row][col] = raw;
                entityGrid[row][col] = entity;
                columnWidths[col] = Math.max(columnWidths[col], raw.length());
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("=== Factory slice at y = ").append(y)
          .append(" (tick ").append(factory.getTickCount()).append(") ===").append(System.lineSeparator());
        for (int row = 0; row < height; row++) {
            for (int col = 0; col < width; col++) {
                String raw = grid[row][col];
                int pad = columnWidths[col] - raw.length();
                sb.append(colored ? colorize(entityGrid[row][col], raw) : raw);
                if (col < width - 1) sb.append(" ".repeat(pad + 2));
            }
            sb.append(System.lineSeparator());
        }
        return sb.toString();
    }

    /** Short textual representation of an entity for the grid view. */
    public static String formatEntity(WorldEntity entity) {
        if (entity == null) return ".";
        // Chest, Depot and Lab extend Machine, so they must be checked first.
        if (entity instanceof Chest c) {
            return String.format("C[%d | %d/%d slots]", c.getInputInventory().getTotalItemCount(),
                    c.getInputInventory().getStacks().size(), c.getSize());
        }
        if (entity instanceof Depot d) {
            return String.format("D[shipped %d | %d waiting]", d.getShippedTotal(), d.getInputInventory().getTotalItemCount());
        }
        if (entity instanceof Lab l) {
            return String.format("L[t%d | %d waiting | %s]", l.getTier(), l.getInputInventory().getTotalItemCount(),
                    l.getProgressPercent() < 0 ? "no research" : Math.round(l.getProgressPercent()) + "%");
        }
        if (entity instanceof Machine m) {
            return String.format("M[%s t%d | I:%d O:%d | %.0f%%]", m.getName(), m.getTier(),
                    m.getInputInventory().getTotalItemCount(), m.getOutputInventory().getTotalItemCount(),
                    m.getProgressPercent());
        }
        if (entity instanceof Belt b) {
            String arrow = (b.getInput() == null || b.getOutput() == null) ? "x" : "->";
            return String.format("B[%s %d | %.0f%%]", arrow, b.getOutputInventory().getTotalItemCount(), b.getProgressPercent());
        }
        return "?";
    }

    private static String colorize(WorldEntity entity, String raw) {
        if (entity == null) return Ansi.GRAY + raw + Ansi.RESET;
        if (entity instanceof Chest || entity instanceof Depot) return Ansi.BLUE + raw + Ansi.RESET;
        if (entity instanceof Lab) return Ansi.CYAN + raw + Ansi.RESET;
        if (entity instanceof CrafterMachine m) {
            return (m.getActiveRecipe() == null ? Ansi.RED : Ansi.CYAN) + raw + Ansi.RESET;
        }
        if (entity instanceof ProducerMachine) return Ansi.GREEN + raw + Ansi.RESET;
        if (entity instanceof Belt b) {
            return ((b.getInput() == null || b.getOutput() == null) ? Ansi.RED : Ansi.YELLOW) + raw + Ansi.RESET;
        }
        return Ansi.WHITE + raw + Ansi.RESET;
    }
}
