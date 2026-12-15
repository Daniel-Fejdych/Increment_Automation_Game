package automationGame.gui.render;

import automationGame.gui.CellInfo;
import automationGame.gui.CellRenderer;
import automationGame.gui.GuiStyle;
import automationGame.gui.Palette;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Tiny-window look: every cell is a little window with a solid title bar
 * (kind colour, inverted text) and a body showing the info lines; progress
 * is a bar along the bottom edge of the window.
 */
public class CardRenderer implements CellRenderer {

    @Override
    public String id() {
        return "card";
    }

    @Override
    public void paint(Graphics2D g, CellInfo cell, Rectangle r, GuiStyle style, Flags flags) {
        Palette p = style.palette();
        if (cell.isEmpty()) return;

        Color fill = p.fill(cell.kind());
        Color ink = p.ink(cell.kind());
        FontMetrics fm = g.getFontMetrics();
        Rectangle win = Draw.inset(r, Math.max(2, r.width / 16));
        int titleH = fm.getHeight() + 2;

        // body
        g.setColor(flags.hovered() ? Palette.mix(fill, ink, 0.12) : fill);
        g.fillRect(win.x, win.y, win.width, win.height);
        if (cell.flowIn() != null || cell.flowOut() != null) {
            Rectangle lane = new Rectangle(win.x, win.y + titleH, win.width, win.height - titleH);
            Draw.flow(g, lane, cell.flowIn(), cell.flowOut(), Palette.alpha(ink, 90), 2f);
        }
        // title bar
        g.setColor(ink);
        g.fillRect(win.x, win.y, win.width, titleH);
        g.setColor(fill);
        g.drawString(Draw.fit(cell.title(), fm, win.width - 6), win.x + 3, win.y + fm.getAscent() + 1);
        // frame
        g.setColor(ink);
        g.drawRect(win.x, win.y, win.width, win.height);

        int barH = cell.progress() >= 0 ? Math.max(3, r.height / 14) : 0;
        Rectangle body = new Rectangle(win.x, win.y + titleH, win.width, win.height - titleH - barH);
        g.setColor(ink);
        Draw.lines(g, cell.lines(), body, Math.max(3, r.width / 16), false);

        if (barH > 0) {
            Rectangle bar = new Rectangle(win.x + 1, win.y + win.height - barH, win.width - 1, barH);
            Draw.bar(g, bar, cell.progress(), ink, Palette.mix(fill, ink, 0.25));
        }
    }
}
