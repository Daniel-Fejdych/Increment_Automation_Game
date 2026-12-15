package automationGame.gui.render;

import automationGame.gui.CellInfo;
import automationGame.gui.CellKind;
import automationGame.gui.CellRenderer;
import automationGame.gui.GuiStyle;
import automationGame.gui.Palette;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * Terminal look: no fills, everything is coloured text. Cells are framed
 * with a one pixel line (standing in for {@code +---+} box drawing), progress
 * is a {@code [####....]} text bar and belts are arrow characters. Closest to
 * the console {@code print} command.
 */
public class AsciiRenderer implements CellRenderer {

    @Override
    public String id() {
        return "ascii";
    }

    @Override
    public void paint(Graphics2D g, CellInfo cell, Rectangle r, GuiStyle style, Flags flags) {
        Palette p = style.palette();
        FontMetrics fm = g.getFontMetrics();

        if (cell.isEmpty()) {
            g.setColor(p.textDim);
            Draw.centered(g, ".", r);
            return;
        }

        Color ink = p.ink(cell.kind());
        Rectangle box = Draw.inset(r, 2);
        g.setColor(flags.hovered() ? Palette.mix(ink, p.text, 0.4) : ink);
        if (cell.kind() == CellKind.BELT_DISCONNECTED) {
            var old = g.getStroke();
            g.setStroke(Draw.DASHED);
            g.drawRect(box.x, box.y, box.width - 1, box.height - 1);
            g.setStroke(old);
        } else {
            g.drawRect(box.x, box.y, box.width - 1, box.height - 1);
        }

        List<String> lines = new ArrayList<>();
        if (cell.flowIn() != null || cell.flowOut() != null) {
            lines.add(CellInfo.arrow(cell.flowIn()) + " B " + CellInfo.arrow(cell.flowOut()));
            lines.add(cell.items() + (cell.items() == 1 ? " item" : " items"));
        } else {
            lines.add(cell.symbol() + " " + cell.title());
            lines.addAll(cell.lines().subList(0, Math.max(0, cell.lines().size() - (cell.progress() >= 0 ? 1 : 0))));
        }
        if (cell.progress() >= 0) {
            int chars = Math.max(4, (box.width - 8) / Math.max(1, fm.charWidth('#')) - 2);
            lines.add(Draw.textBar(cell.progress(), Math.min(chars, 12), '#', '.'));
        }
        g.setColor(ink);
        Draw.lines(g, lines, box, 4, false);
    }
}
