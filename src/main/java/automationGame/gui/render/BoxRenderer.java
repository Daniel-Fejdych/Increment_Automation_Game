package automationGame.gui.render;

import automationGame.gui.CellInfo;
import automationGame.gui.CellRenderer;
import automationGame.gui.GuiStyle;
import automationGame.gui.Palette;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Flat rounded "card" inside the cell: filled with the kind's colour, framed
 * in its ink, with the title and info lines and a thin progress bar at the
 * bottom. The default, most readable renderer.
 */
public class BoxRenderer implements CellRenderer {

    @Override
    public String id() {
        return "box";
    }

    @Override
    public void paint(Graphics2D g, CellInfo cell, Rectangle r, GuiStyle style, Flags flags) {
        Palette p = style.palette();
        if (cell.isEmpty()) return;

        Rectangle box = Draw.inset(r, Math.max(2, r.width / 16));
        int arc = Math.max(4, r.width / 8);
        Color fill = p.fill(cell.kind());
        Color ink = p.ink(cell.kind());
        if (flags.hovered()) fill = Palette.mix(fill, ink, 0.12);

        g.setColor(fill);
        g.fillRoundRect(box.x, box.y, box.width, box.height, arc, arc);
        if (cell.flowIn() != null || cell.flowOut() != null) {
            Draw.flow(g, Draw.inset(box, 1), cell.flowIn(), cell.flowOut(), Palette.alpha(ink, 90), 2f);
        }
        g.setColor(ink);
        g.drawRoundRect(box.x, box.y, box.width, box.height, arc, arc);

        int barH = Math.max(3, r.height / 14);
        Rectangle text = new Rectangle(box.x, box.y, box.width, box.height - barH - 2);
        g.setColor(ink);
        Draw.lines(g, Draw.allLines(cell.title(), cell.lines()), text, Math.max(3, r.width / 14), false);

        if (cell.progress() >= 0) {
            Rectangle bar = new Rectangle(box.x + 3, box.y + box.height - barH - 2, box.width - 6, barH);
            Draw.bar(g, bar, cell.progress(), ink, Palette.mix(fill, ink, 0.25));
        }
    }
}
