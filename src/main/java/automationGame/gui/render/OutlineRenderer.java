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

/**
 * Blueprint / paper look: cells are thin outlined rectangles on the plain
 * background, the title is underlined and progress is shown as a row of
 * small squares. Disconnected belts get a dashed outline.
 */
public class OutlineRenderer implements CellRenderer {

    @Override
    public String id() {
        return "outline";
    }

    @Override
    public void paint(Graphics2D g, CellInfo cell, Rectangle r, GuiStyle style, Flags flags) {
        Palette p = style.palette();
        if (cell.isEmpty()) {
            if (flags.hovered()) {
                g.setColor(p.textDim);
                Draw.centered(g, "+", r);
            }
            return;
        }

        Color ink = p.ink(cell.kind());
        Rectangle box = Draw.inset(r, Math.max(3, r.width / 16));
        if (cell.flowIn() != null || cell.flowOut() != null) {
            Draw.flow(g, box, cell.flowIn(), cell.flowOut(), Palette.alpha(ink, 70), 1.5f);
        }
        g.setColor(flags.hovered() ? Palette.mix(ink, p.text, 0.3) : ink);
        var old = g.getStroke();
        if (cell.kind() == CellKind.BELT_DISCONNECTED) g.setStroke(Draw.DASHED);
        g.drawRect(box.x, box.y, box.width, box.height);
        g.setStroke(old);

        FontMetrics fm = g.getFontMetrics();
        int pad = Math.max(3, r.width / 16);
        // Title with underline
        String title = Draw.fit(cell.title(), fm, box.width - 2 * pad);
        int ty = box.y + pad + fm.getAscent();
        g.setColor(ink);
        g.drawString(title, box.x + pad, ty);
        g.drawLine(box.x + pad, ty + 2, box.x + pad + fm.stringWidth(title), ty + 2);

        // Progress squares along the bottom edge; the body text stops above them.
        int n = 8;
        int sq = cell.progress() >= 0 ? Math.max(3, (box.width - 2 * pad) / n - 2) : 0;
        int squaresTop = box.y + box.height - pad - sq;
        Rectangle body = new Rectangle(box.x, ty + 4, box.width, squaresTop - (ty + 4) - (sq > 0 ? 2 : 0));
        Draw.lines(g, cell.lines(), body, pad, false);

        if (sq > 0) {
            int filled = (int) Math.round(n * cell.progress());
            for (int i = 0; i < n; i++) {
                int x = box.x + pad + i * (sq + 2);
                if (i < filled) g.fillRect(x, squaresTop, sq, sq);
                else g.drawRect(x, squaresTop, sq - 1, sq - 1);
            }
        }
    }
}
