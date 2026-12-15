package automationGame.gui.render;

import automationGame.gui.CellInfo;
import automationGame.gui.CellKind;
import automationGame.gui.CellRenderer;
import automationGame.gui.GuiStyle;
import automationGame.gui.Palette;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Overview look for big factories: one large symbol per cell (P miner,
 * M crafter, C chest, arrows for belts), a small item count in the corner
 * and a hairline progress bar. Everything else is in the inspector.
 */
public class CompactRenderer implements CellRenderer {

    @Override
    public String id() {
        return "compact";
    }

    @Override
    public void paint(Graphics2D g, CellInfo cell, Rectangle r, GuiStyle style, Flags flags) {
        Palette p = style.palette();
        if (cell.isEmpty()) return;

        Color fill = p.fill(cell.kind());
        Color ink = p.ink(cell.kind());
        Rectangle box = Draw.inset(r, 2);
        g.setColor(flags.hovered() ? Palette.mix(fill, ink, 0.15) : fill);
        g.fillRect(box.x, box.y, box.width, box.height);
        g.setColor(ink);
        g.drawRect(box.x, box.y, box.width - 1, box.height - 1);

        Font small = g.getFont();
        Font big = small.deriveFont(Font.BOLD, (float) Math.max(10, r.height * 0.45));
        g.setFont(big);
        String glyph;
        if (cell.kind() == CellKind.BELT) {
            glyph = CellInfo.arrow(cell.flowOut());
            if (glyph.equals("?")) glyph = CellInfo.arrow(cell.flowIn());
        } else if (cell.kind() == CellKind.BELT_DISCONNECTED) {
            glyph = "x";
        } else {
            glyph = cell.symbol();
        }
        Draw.centered(g, glyph, new Rectangle(box.x, box.y, box.width, box.height - 4));

        g.setFont(small);
        FontMetrics fm = g.getFontMetrics();
        String count = String.valueOf(cell.items());
        g.drawString(count, box.x + box.width - fm.stringWidth(count) - 3, box.y + fm.getAscent() + 1);
        String tier = cell.title().contains(" t") ? cell.title().substring(cell.title().lastIndexOf(" t") + 1) : "";
        if (!tier.isEmpty()) g.drawString(tier, box.x + 3, box.y + fm.getAscent() + 1);

        if (cell.progress() >= 0) {
            Rectangle bar = new Rectangle(box.x + 2, box.y + box.height - 4, box.width - 4, 2);
            Draw.bar(g, bar, cell.progress(), ink, Palette.mix(fill, ink, 0.25));
        }
    }
}
