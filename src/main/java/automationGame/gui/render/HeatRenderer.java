package automationGame.gui.render;

import automationGame.gui.CellInfo;
import automationGame.gui.CellRenderer;
import automationGame.gui.GuiStyle;
import automationGame.gui.Palette;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Gauge look: the cell fills up from the bottom with the kind's colour in
 * proportion to the job progress (chests: how full they are), so the state
 * of the whole factory can be read at a glance. Text sits on top.
 */
public class HeatRenderer implements CellRenderer {

    @Override
    public String id() {
        return "heat";
    }

    @Override
    public void paint(Graphics2D g, CellInfo cell, Rectangle r, GuiStyle style, Flags flags) {
        Palette p = style.palette();
        if (cell.isEmpty()) return;

        Color fill = p.fill(cell.kind());
        Color ink = p.ink(cell.kind());
        Rectangle box = Draw.inset(r, 1);

        double level = cell.progress();
        if (level < 0) {
            // chests and idle machines: show the amount held, 20 items = full
            level = Math.min(1.0, cell.items() / 20.0);
        }
        g.setColor(Palette.mix(p.background, fill, 0.25));
        g.fillRect(box.x, box.y, box.width, box.height);
        int h = (int) Math.round(box.height * level);
        g.setColor(flags.hovered() ? Palette.mix(fill, ink, 0.2) : fill);
        g.fillRect(box.x, box.y + box.height - h, box.width, h);
        if (cell.flowIn() != null || cell.flowOut() != null) {
            Draw.flow(g, Draw.inset(box, 3), cell.flowIn(), cell.flowOut(), Palette.alpha(p.text, 110), 2f);
        }
        g.setColor(Palette.alpha(ink, 160));
        g.drawRect(box.x, box.y, box.width - 1, box.height - 1);

        // Light text reads on both the dark empty part and the bright filled part.
        g.setColor(p.text);
        Draw.lines(g, Draw.allLines(cell.title(), cell.lines()), box, Math.max(3, r.width / 14), false);
    }
}
