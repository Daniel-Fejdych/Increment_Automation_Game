package automationGame.gui;

import automationGame.Belt;
import automationGame.Chest;
import automationGame.CrafterMachine;
import automationGame.Depot;
import automationGame.Direction;
import automationGame.InventoryAccess;
import automationGame.Lab;
import automationGame.Machine;
import automationGame.Position;
import automationGame.ProducerMachine;
import automationGame.WorldEntity;

import java.util.List;

/**
 * Everything a {@link CellRenderer} needs to draw one cell, extracted from the
 * game entity once per repaint. Keeping renderers on this plain record makes
 * new styles independent of the game classes and easy to unit test.
 *
 * @param pos      grid position
 * @param kind     visual category
 * @param symbol   one or two characters used by compact renderers ("M", "B", "C", ...)
 * @param title    short name, e.g. "furnace t1"
 * @param lines    extra info lines, most important first (e.g. "I:3 O:1", "55%")
 * @param progress 0..1 job progress, or -1 if not applicable
 * @param flowIn   for belts: direction the belt pulls from, else null
 * @param flowOut  for belts: direction the belt pushes to, else null
 * @param items    total number of items held
 */
public record CellInfo(Position pos,
                       CellKind kind,
                       String symbol,
                       String title,
                       List<String> lines,
                       double progress,
                       Direction flowIn,
                       Direction flowOut,
                       int items) {

    public static CellInfo empty(Position pos) {
        return new CellInfo(pos, CellKind.EMPTY, "", "", List.of(), -1, null, null, 0);
    }

    /** Builds the cell description for whatever sits at {@code pos}. */
    public static CellInfo of(WorldEntity e, Position pos) {
        if (e == null) return empty(pos);

        if (e instanceof Chest c) {
            int items = c.getInputInventory().getTotalItemCount();
            return new CellInfo(pos, CellKind.CHEST, "C", "chest",
                    List.of(items + " items",
                            c.getInputInventory().getStacks().size() + "/" + c.getSize() + " slots"),
                    -1, null, null, items);
        }
        if (e instanceof Depot d) {
            int waiting = d.getInputInventory().getTotalItemCount();
            return new CellInfo(pos, CellKind.DEPOT, "D", "depot",
                    List.of("shipped " + d.getShippedTotal(), waiting == 0 ? "ships all" : waiting + " waiting"),
                    -1, null, null, waiting);
        }
        if (e instanceof Lab l) {
            int waiting = l.getInputInventory().getTotalItemCount();
            boolean researching = l.getProgressPercent() >= 0;
            return new CellInfo(pos, CellKind.LAB, "L", "lab t" + l.getTier(),
                    List.of(researching ? "researching" : "no research", waiting + " waiting",
                            researching ? pct(l.getProgressPercent()) : "idle"),
                    researching ? l.getProgressPercent() / 100.0 : -1, null, null, waiting);
        }
        if (e instanceof Belt b) {
            boolean connected = b.getInput() != null && b.getOutput() != null;
            int items = b.getOutputInventory().getTotalItemCount();
            Direction in = b.getInput() instanceof WorldEntity w ? dir(pos, w.getPosition()) : null;
            Direction out = b.getOutput() instanceof WorldEntity w ? dir(pos, w.getPosition()) : null;
            return new CellInfo(pos,
                    connected ? CellKind.BELT : CellKind.BELT_DISCONNECTED,
                    "B", "belt t" + b.getTier(),
                    List.of(connected ? arrow(in) + " " + arrow(out) : "unlinked",
                            items + " item" + (items == 1 ? "" : "s"),
                            pct(b.getProgressPercent())),
                    connected ? b.getProgressPercent() / 100.0 : -1,
                    in, out, items);
        }
        if (e instanceof ProducerMachine p) {
            int items = p.getOutputInventory().getTotalItemCount();
            return new CellInfo(pos, CellKind.PRODUCER, "P",
                    "miner t" + p.getTier(),
                    List.of(p.getProducedItem().getName().toLowerCase(), "O:" + items, pct(p.getProgressPercent())),
                    p.getProgressPercent() / 100.0, null, null, items);
        }
        if (e instanceof CrafterMachine m) {
            boolean idle = m.getActiveRecipe() == null;
            int in = m.getInputInventory().getTotalItemCount();
            int out = m.getOutputInventory().getTotalItemCount();
            return new CellInfo(pos, idle ? CellKind.CRAFTER_IDLE : CellKind.CRAFTER, "M",
                    m.getName() + " t" + m.getTier(),
                    List.of("I:" + in + " O:" + out, idle ? "idle" : pct(m.getProgressPercent())),
                    idle ? -1 : m.getProgressPercent() / 100.0, null, null, in + out);
        }
        if (e instanceof Machine m) {
            return new CellInfo(pos, CellKind.OTHER, "?", m.getName(),
                    List.of("I:" + m.getInputInventory().getTotalItemCount()
                            + " O:" + m.getOutputInventory().getTotalItemCount()),
                    -1, null, null, 0);
        }
        if (e instanceof InventoryAccess ia) {
            return new CellInfo(pos, CellKind.OTHER, "?", e.getClass().getSimpleName(),
                    List.of("I:" + ia.getInputInventory().getTotalItemCount()), -1, null, null, 0);
        }
        return new CellInfo(pos, CellKind.OTHER, "?", e.getClass().getSimpleName(), List.of(), -1, null, null, 0);
    }

    public boolean isEmpty() {
        return kind == CellKind.EMPTY;
    }

    private static Direction dir(Position from, Position to) {
        return from.isAdjacentTo(to) ? Direction.between(from, to) : null;
    }

    private static String pct(double p) {
        return Math.round(p) + "%";
    }

    /** Arrow glyph for a direction as seen on the x/z map (z grows upwards). */
    public static String arrow(Direction d) {
        if (d == null) return "?";
        return switch (d) {
            case POS_X -> ">";
            case NEG_X -> "<";
            case POS_Z -> "^";
            case NEG_Z -> "v";
            case POS_Y -> "+";
            case NEG_Y -> "-";
        };
    }
}
