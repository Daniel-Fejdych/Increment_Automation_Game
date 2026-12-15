package automationGame.gui.render;

import automationGame.Direction;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Stroke;
import java.util.ArrayList;
import java.util.List;

/** Small drawing primitives shared by the cell renderers. */
public final class Draw {
    private Draw() {}

    public static final Stroke DASHED = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
            10f, new float[] {3f, 3f}, 0f);

    /** Shortens {@code s} with an ellipsis until it fits {@code width} pixels. */
    public static String fit(String s, FontMetrics fm, int width) {
        if (s == null) return "";
        if (fm.stringWidth(s) <= width) return s;
        String ell = "\u2026";
        if (fm.stringWidth(ell) > width) ell = "";
        int n = s.length();
        while (n > 0 && fm.stringWidth(s.substring(0, n) + ell) > width) n--;
        return n == 0 ? "" : s.substring(0, n) + ell;
    }

    /**
     * Draws as many of {@code lines} as fit vertically in {@code r} (after
     * {@code pad} pixels of padding), left aligned or centred.
     *
     * @return the number of lines drawn
     */
    public static int lines(Graphics2D g, List<String> lines, Rectangle r, int pad, boolean centered) {
        FontMetrics fm = g.getFontMetrics();
        // Pixel fonts report a line height equal to the glyph height, so add a little leading.
        int lineHeight = fm.getHeight() + Math.max(1, fm.getHeight() / 8);
        int width = r.width - 2 * pad;
        int y = r.y + pad + fm.getAscent();
        int drawn = 0;
        for (String line : lines) {
            if (y + fm.getDescent() > r.y + r.height - pad) break;
            String text = fit(line, fm, width);
            int x = centered ? r.x + (r.width - fm.stringWidth(text)) / 2 : r.x + pad;
            g.drawString(text, x, y);
            y += lineHeight;
            drawn++;
        }
        return drawn;
    }

    /** Draws {@code text} centred in {@code r}. */
    public static void centered(Graphics2D g, String text, Rectangle r) {
        FontMetrics fm = g.getFontMetrics();
        String t = fit(text, fm, r.width - 2);
        int x = r.x + (r.width - fm.stringWidth(t)) / 2;
        int y = r.y + (r.height - fm.getHeight()) / 2 + fm.getAscent();
        g.drawString(t, x, y);
    }

    /** A horizontal progress bar filling {@code r}. */
    public static void bar(Graphics2D g, Rectangle r, double progress, Color fg, Color bg) {
        if (r.width <= 0 || r.height <= 0) return;
        g.setColor(bg);
        g.fillRect(r.x, r.y, r.width, r.height);
        int w = (int) Math.round(r.width * Math.max(0, Math.min(1, progress)));
        g.setColor(fg);
        g.fillRect(r.x, r.y, w, r.height);
    }

    /** A text progress bar such as {@code [###...]} of the given width in characters. */
    public static String textBar(double progress, int chars, char on, char off) {
        int n = (int) Math.round(chars * Math.max(0, Math.min(1, progress)));
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < chars; i++) sb.append(i < n ? on : off);
        return sb.append(']').toString();
    }

    /** Centre of the edge of {@code r} facing {@code d} (on the x/z map, z is up). */
    public static Point edge(Rectangle r, Direction d) {
        int cx = r.x + r.width / 2;
        int cy = r.y + r.height / 2;
        return switch (d) {
            case POS_X -> new Point(r.x + r.width, cy);
            case NEG_X -> new Point(r.x, cy);
            case POS_Z -> new Point(cx, r.y);
            case NEG_Z -> new Point(cx, r.y + r.height);
            case POS_Y, NEG_Y -> new Point(cx, cy);
        };
    }

    /**
     * Draws the flow of a belt: a line from the input edge through the centre
     * to the output edge, with an arrow head at the output edge.
     */
    public static void flow(Graphics2D g, Rectangle r, Direction in, Direction out, Color c, float width) {
        Point centre = new Point(r.x + r.width / 2, r.y + r.height / 2);
        Stroke old = g.getStroke();
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(c);
        if (in != null) {
            Point p = edge(r, in);
            g.drawLine(p.x, p.y, centre.x, centre.y);
        }
        if (out != null) {
            Point p = edge(r, out);
            g.drawLine(centre.x, centre.y, p.x, p.y);
            arrowHead(g, centre, p, Math.max(4, r.width / 6));
        }
        g.setStroke(old);
    }

    /** Draws a filled arrow head at {@code tip} pointing away from {@code from}. */
    public static void arrowHead(Graphics2D g, Point from, Point tip, int size) {
        double angle = Math.atan2(tip.y - from.y, tip.x - from.x);
        // pull the tip slightly inside so the head is fully visible in the cell
        int tx = (int) Math.round(tip.x - Math.cos(angle) * 1);
        int ty = (int) Math.round(tip.y - Math.sin(angle) * 1);
        int[] xs = new int[3];
        int[] ys = new int[3];
        xs[0] = tx;
        ys[0] = ty;
        xs[1] = (int) Math.round(tx - size * Math.cos(angle - Math.PI / 6));
        ys[1] = (int) Math.round(ty - size * Math.sin(angle - Math.PI / 6));
        xs[2] = (int) Math.round(tx - size * Math.cos(angle + Math.PI / 6));
        ys[2] = (int) Math.round(ty - size * Math.sin(angle + Math.PI / 6));
        g.fillPolygon(xs, ys, 3);
    }

    /** {@code r} shrunk by {@code n} pixels on every side. */
    public static Rectangle inset(Rectangle r, int n) {
        return new Rectangle(r.x + n, r.y + n, Math.max(0, r.width - 2 * n), Math.max(0, r.height - 2 * n));
    }

    /** Title followed by the info lines, as one list. */
    public static List<String> allLines(String title, List<String> lines) {
        List<String> all = new ArrayList<>(lines.size() + 1);
        all.add(title);
        all.addAll(lines);
        return all;
    }
}
