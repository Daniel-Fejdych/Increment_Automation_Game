package automationGame.gui.render;

import automationGame.gui.CellInfo;
import automationGame.gui.CellRenderer;
import automationGame.gui.GuiStyle;
import automationGame.gui.Palette;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Text-mode "panel" look: the whole cell is a solid block of the kind's
 * colour with the text in the contrasting ink, like DOS-era file managers.
 * Progress is a lighter band growing along the bottom of the block.
 */
public class BlockRenderer implements CellRenderer {

    @Override
    public String id() {
        return "block";
    }

    @Override
    public void paint(Graphics2D g, CellInfo cell, Rectangle r, GuiStyle style, Flags flags) {
        Palette p = style.palette();
        if (cell.isEmpty()) {
            g.setColor(p.textDim);
            Draw.centered(g, "\u00B7", r);
            return;
        }

        Color fill = p.fill(cell.kind());
        Color ink = p.ink(cell.kind());
        if (flags.hovered()) fill = Palette.mix(fill, ink, 0.15);

        Rectangle block = Draw.inset(r, 1);
        g.setColor(fill);
        g.fillRect(block.x, block.y, block.width, block.height);
        if (cell.flowIn() != null || cell.flowOut() != null) {
            Draw.flow(g, Draw.inset(block, 2), cell.flowIn(), cell.flowOut(), Palette.alpha(ink, 90), 3f);
        }

        int bandH = Math.max(4, r.height / 8);
        if (cell.progress() >= 0) {
            Rectangle band = new Rectangle(block.x, block.y + block.height - bandH, block.width, bandH);
            Draw.bar(g, band, cell.progress(), Palette.mix(fill, ink, 0.6), Palette.mix(fill, ink, 0.2));
        }

        g.setColor(ink);
        Rectangle text = new Rectangle(block.x, block.y, block.width, block.height - bandH);
        Draw.lines(g, Draw.allLines(cell.title(), cell.lines()), text, Math.max(3, r.width / 12), true);
    }
}
