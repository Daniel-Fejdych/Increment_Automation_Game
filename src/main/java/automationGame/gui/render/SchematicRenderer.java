package automationGame.gui.render;

import automationGame.gui.CellInfo;
import automationGame.gui.CellKind;
import automationGame.gui.CellRenderer;
import automationGame.gui.GuiStyle;
import automationGame.gui.Palette;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;

/**
 * Wiring-diagram look: machines are labelled boxes, belts are drawn purely
 * as arrows running through the cell (with a dot for the item they carry),
 * so item flow is the dominant visual. Uses little text per cell; details
 * live in the inspector.
 */
public class SchematicRenderer implements CellRenderer {

    @Override
    public String id() {
        return "schematic";
    }

    @Override
    public void paint(Graphics2D g, CellInfo cell, Rectangle r, GuiStyle style, Flags flags) {
        Palette p = style.palette();
        if (cell.isEmpty()) return;

        Color ink = p.ink(cell.kind());
        Color fill = p.fill(cell.kind());

        if (cell.kind() == CellKind.BELT || cell.kind() == CellKind.BELT_DISCONNECTED) {
            Rectangle lane = Draw.inset(r, r.width / 5);
            g.setColor(Palette.alpha(fill, 90));
            g.fillRect(lane.x, lane.y, lane.width, lane.height);
            if (cell.kind() == CellKind.BELT_DISCONNECTED) {
                g.setColor(ink);
                var old = g.getStroke();
                g.setStroke(Draw.DASHED);
                g.drawRect(lane.x, lane.y, lane.width, lane.height);
                g.setStroke(old);
                Draw.centered(g, "?", lane);
            } else {
                Draw.flow(g, Draw.inset(r, 2), cell.flowIn(), cell.flowOut(), ink, Math.max(2f, r.width / 12f));
            }
            if (cell.items() > 0) {
                int d = Math.max(5, r.width / 5);
                g.setColor(p.text);
                g.fillOval(r.x + (r.width - d) / 2, r.y + (r.height - d) / 2, d, d);
                g.setColor(ink);
                g.drawOval(r.x + (r.width - d) / 2, r.y + (r.height - d) / 2, d, d);
            }
            return;
        }

        Rectangle box = Draw.inset(r, Math.max(3, r.width / 16));
        g.setColor(fill);
        g.fillRect(box.x, box.y, box.width, box.height);
        g.setColor(flags.hovered() ? Palette.mix(ink, p.text, 0.3) : ink);
        g.drawRect(box.x, box.y, box.width, box.height);
        if (cell.kind() == CellKind.CHEST) {
            // a lid line makes chests recognisable at a glance
            g.drawLine(box.x, box.y + box.height / 3, box.x + box.width, box.y + box.height / 3);
        }

        g.setColor(ink);
        String second = cell.lines().isEmpty() ? "" : cell.lines().get(0);
        Draw.lines(g, List.of(cell.title(), second), box, Math.max(3, r.width / 14), true);

        if (cell.progress() >= 0) {
            int barH = Math.max(2, r.height / 16);
            Rectangle bar = new Rectangle(box.x + 2, box.y + box.height - barH - 2, box.width - 4, barH);
            Draw.bar(g, bar, cell.progress(), ink, Palette.mix(fill, ink, 0.2));
        }
    }
}
