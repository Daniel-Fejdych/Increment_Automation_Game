package automationGame.gui;

import automationGame.Position;
import automationGame.Unlocks;
import automationGame.WorldEntity;
import automationGame.gui.render.Draw;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * The interactive map: paints one horizontal layer (y) of the factory as an
 * x/z grid using the current {@link GuiStyle}'s {@link CellRenderer}, with
 * rulers, hover/selection highlights and faint "ghosts" of the layers above
 * and below. Mouse clicks are translated to grid positions and handed to
 * {@link CellListener}s (the {@link GamePanel} routes them to the active
 * {@link Tool}).
 * <p>
 * Keyboard: arrows pan, PageUp/PageDown change layer, +/- zoom, Home centres
 * on the buildings, digits pick tools, Escape returns to the Select tool.
 */
@SuppressWarnings("serial") // Swing components are never serialised by this application
public class FactoryView extends JComponent implements GameController.Listener {
    private static final long serialVersionUID = 1L;

    public interface CellListener {
        void cellPressed(Position pos, MouseEvent e);

        void cellDragged(Position pos, MouseEvent e);

        void cellHovered(Position pos);
    }

    public static final int MIN_CELL = 24;
    public static final int MAX_CELL = 256;
    /** Width of the left ruler and height of the bottom ruler, in pixels. */
    static final int RULER = 22;

    private final GameController controller;
    private final List<CellListener> listeners = new CopyOnWriteArrayList<>();

    private GuiStyle style;
    private int cellSize;
    /** Grid coordinates of the bottom-left visible cell. */
    private int originX = -3;
    private int originZ = -2;
    private Position hover;
    private Position lastDrag;

    public FactoryView(GameController controller) {
        this.controller = controller;
        setStyle(controller.style());
        setFocusable(true);
        setPreferredSize(new Dimension(720, 480));
        setOpaque(true);

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                Position pos = cellAt(e.getPoint());
                if (pos == null) return;
                lastDrag = pos;
                for (CellListener l : listeners) l.cellPressed(pos, e);
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) return;
                Position pos = cellAt(e.getPoint());
                if (pos == null || pos.equals(lastDrag)) return;
                lastDrag = pos;
                setHover(pos);
                for (CellListener l : listeners) l.cellDragged(pos, e);
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                setHover(cellAt(e.getPoint()));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                setHover(null);
            }

            @Override
            public void mouseWheelMoved(java.awt.event.MouseWheelEvent e) {
                zoom(-e.getWheelRotation());
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);
        installKeyBindings();
        controller.addListener(this);
    }

    public void addCellListener(CellListener l) {
        listeners.add(l);
    }

    // -----------------------------
    // Controller events
    // -----------------------------

    @Override
    public void changed(GameController.Change change) {
        if (change == GameController.Change.STYLE) {
            setStyle(controller.style());
        } else if (change == GameController.Change.LAYER) {
            hover = null;
        }
        repaint();
    }

    public void setStyle(GuiStyle s) {
        style = s;
        cellSize = s.cellSize();
        setBackground(s.palette().background);
        revalidate();
        repaint();
    }

    public GuiStyle style() {
        return style;
    }

    // -----------------------------
    // Geometry
    // -----------------------------

    public int cellSize() {
        return cellSize;
    }

    public int originX() {
        return originX;
    }

    public int originZ() {
        return originZ;
    }

    public int cols() {
        return Math.max(1, (getWidth() - RULER) / cellSize);
    }

    public int rows() {
        return Math.max(1, (getHeight() - RULER) / cellSize);
    }

    /** Screen rectangle of a cell on the current layer, or {@code null} if it is not visible. */
    public Rectangle cellRect(Position p) {
        if (p == null || p.y() != controller.layer()) return null;
        int col = p.x() - originX;
        int row = rows() - 1 - (p.z() - originZ);
        if (col < 0 || col >= cols() || row < 0 || row >= rows()) return null;
        return new Rectangle(RULER + col * cellSize, row * cellSize, cellSize, cellSize);
    }

    /** The cell under a pixel, or {@code null} if the point is on a ruler or outside the grid. */
    public Position cellAt(Point pt) {
        if (pt.x < RULER || pt.y < 0) return null;
        int col = (pt.x - RULER) / cellSize;
        int row = pt.y / cellSize;
        if (col >= cols() || row >= rows()) return null;
        return new Position(originX + col, controller.layer(), originZ + (rows() - 1 - row));
    }

    public void pan(int dx, int dz) {
        originX += dx;
        originZ += dz;
        repaint();
    }

    /** Zooms in ({@code steps > 0}) or out, keeping the cell size within limits. */
    public void zoom(int steps) {
        int size = cellSize;
        for (int i = 0; i < Math.abs(steps); i++) {
            size = steps > 0 ? (int) Math.round(size * 1.25) : (int) Math.round(size / 1.25);
        }
        setCellSize(size);
    }

    public void setCellSize(int size) {
        int clamped = Math.max(MIN_CELL, Math.min(MAX_CELL, size));
        if (clamped == cellSize) return;
        // keep the centre cell in place
        int cx = originX + cols() / 2;
        int cz = originZ + rows() / 2;
        cellSize = clamped;
        centerOn(cx, cz);
    }

    public void centerOn(int x, int z) {
        originX = x - cols() / 2;
        originZ = z - rows() / 2;
        repaint();
    }

    /**
     * Centres the view on the buildings of the current layer (or on the
     * origin if it is empty), zooming out as far as needed - but never below
     * {@link #MIN_CELL} - so that all of them are visible.
     */
    public void fitLayer() {
        int[] b = controller.layerBounds(controller.layer());
        if (b == null) {
            centerOn(0, 0);
            return;
        }
        int needX = b[1] - b[0] + 1;
        int needZ = b[3] - b[2] + 1;
        int w = Math.max(1, getWidth() - RULER);
        int h = Math.max(1, getHeight() - RULER);
        int fitting = Math.min(w / needX, h / needZ);
        int size = Math.min(style.cellSize(), fitting);
        cellSize = Math.max(MIN_CELL, Math.min(MAX_CELL, size));
        centerOn((b[0] + b[1]) / 2, (b[2] + b[3]) / 2);
    }

    public Position hover() {
        return hover;
    }

    private void setHover(Position pos) {
        if (pos == null ? hover == null : pos.equals(hover)) return;
        hover = pos;
        repaint();
        for (CellListener l : listeners) l.cellHovered(pos);
    }

    // -----------------------------
    // Keyboard
    // -----------------------------

    private void installKeyBindings() {
        bind("LEFT", () -> pan(-1, 0));
        bind("RIGHT", () -> pan(1, 0));
        bind("UP", () -> pan(0, 1));
        bind("DOWN", () -> pan(0, -1));
        bind("PAGE_UP", controller::layerUp);
        bind("PAGE_DOWN", controller::layerDown);
        bind("HOME", this::fitLayer);
        bind("PLUS", () -> zoom(1));
        bind("EQUALS", () -> zoom(1));
        bind("ADD", () -> zoom(1));
        bind("MINUS", () -> zoom(-1));
        bind("SUBTRACT", () -> zoom(-1));
        bind("SPACE", controller::toggleRunning);
        bind("ESCAPE", () -> controller.setTool(controller.tools().get(0)));
        bind("DELETE", this::deleteSelected);
        bind("BACK_SPACE", this::deleteSelected);
        for (Tool t : controller.tools()) {
            if (t.key() != 0) {
                char k = t.key();
                bind(String.valueOf(Character.toUpperCase(k)), () -> controller.setTool(t));
            }
        }
    }

    private void bind(String key, Runnable action) {
        KeyStroke ks = KeyStroke.getKeyStroke(key);
        if (ks == null) return;
        getInputMap(WHEN_FOCUSED).put(ks, "view." + key);
        getActionMap().put("view." + key, new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private void deleteSelected() {
        Position p = controller.selected();
        if (p != null && controller.entityAt(p) != null) {
            controller.run("delete - - - " + p.x() + " " + p.y() + " " + p.z());
        }
    }

    // -----------------------------
    // Painting
    // -----------------------------

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        try {
            paintView(g, getWidth(), getHeight());
        } finally {
            g.dispose();
        }
    }

    /** Paints the whole view into {@code g}; also used for off-screen screenshots. */
    public void paintView(Graphics2D g, int width, int height) {
        Palette p = style.palette();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        g.setColor(p.background);
        g.fillRect(0, 0, width, height);

        int cols = cols();
        int rows = rows();
        int layer = controller.layer();
        Rectangle grid = new Rectangle(RULER, 0, cols * cellSize, rows * cellSize);
        Font cellFont = style.cellFont(cellSize);

        // ---- grid lines ----
        if (style.showGrid()) {
            g.setColor(p.grid);
            var old = g.getStroke();
            if (style.dashedGrid()) g.setStroke(Draw.DASHED);
            for (int c = 0; c <= cols; c++) {
                int x = grid.x + c * cellSize;
                g.drawLine(x, grid.y, x, grid.y + grid.height);
            }
            for (int r = 0; r <= rows; r++) {
                int y = grid.y + r * cellSize;
                g.drawLine(grid.x, y, grid.x + grid.width, y);
            }
            g.setStroke(old);
            // axes through the origin, slightly stronger
            g.setColor(Palette.mix(p.grid, p.text, 0.35));
            Rectangle ox = cellRect(new Position(0, layer, originZ));
            if (ox != null) g.drawLine(ox.x, grid.y, ox.x, grid.y + grid.height);
            Rectangle oz = cellRect(new Position(originX, layer, 0));
            if (oz != null) g.drawLine(grid.x, oz.y + cellSize, grid.x + grid.width, oz.y + cellSize);
        }

        // ---- ghosts of the layers above and below ----
        if (controller.ghostLayers()) {
            paintGhosts(g, layer, cellFont);
        }

        // ---- cells ----
        g.setFont(cellFont);
        CellRenderer renderer = style.renderer();
        Position selected = controller.selected();
        Position source = controller.connectSource();
        List<Position> visible = new ArrayList<>(cols * rows);
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                visible.add(new Position(originX + col, layer, originZ + (rows - 1 - row)));
            }
        }
        for (Position pos : visible) {
            Rectangle r = cellRect(pos);
            CellInfo info = controller.cellInfo(pos);
            CellRenderer.Flags flags = new CellRenderer.Flags(
                    pos.equals(selected), pos.equals(hover), pos.equals(source), false);
            g.setClip(r);
            g.setFont(cellFont);
            g.setStroke(new BasicStroke(1f));
            renderer.paint(g, info, r, style, flags);
        }
        g.setClip(null);

        // ---- locked land (campaign) ----
        paintLockedLand(g, visible);

        // ---- connect preview: the belts that a click would lay ----
        if (source != null && hover != null && !hover.equals(source) && controller.tool() instanceof Tools.ConnectTool) {
            try {
                for (Position cell : controller.factory().planBeltPath(source, hover)) {
                    Rectangle r = cellRect(cell);
                    if (r == null) continue;
                    boolean blocked = controller.factory().pathBlocker(cell) != null
                            || !controller.factory().getUnlocks().canBuildAt(cell);
                    Color c = blocked ? p.ink(CellKind.BELT_DISCONNECTED) : p.accent;
                    g.setColor(Palette.alpha(c, 70));
                    g.fillRect(r.x, r.y, r.width, r.height);
                    outline(g, r, c, 1, true);
                }
            } catch (IllegalArgumentException notConnectable) {
                // hovering something without an inventory or on another layer: no preview
            }
        }

        // ---- highlights ----
        if (hover != null) outline(g, cellRect(hover), p.hover, 1, false);
        if (source != null) outline(g, cellRect(source), p.accent, 2, true);
        if (selected != null) outline(g, cellRect(selected), p.selection, 2, false);

        // ---- rulers ----
        paintRulers(g, grid, cols, rows, cellFont);
    }

    /** Dims cells outside the unlocked plots and hatches them, so the buildable area is obvious. */
    private void paintLockedLand(Graphics2D g, List<Position> visible) {
        Unlocks unlocks = controller.factory().getUnlocks();
        if (unlocks.unrestricted()) return;
        Palette p = style.palette();
        Color bg = p.background;
        double luminance = 0.299 * bg.getRed() + 0.587 * bg.getGreen() + 0.114 * bg.getBlue();
        var oldComposite = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f));
        // darken light backgrounds, lighten dark ones, so locked land always stands out
        g.setColor(luminance < 110 ? Palette.mix(bg, p.text, 0.25) : Palette.mix(bg, Color.BLACK, 0.2));
        for (Position pos : visible) {
            if (unlocks.canBuildAt(pos)) continue;
            Rectangle r = cellRect(pos);
            if (r == null) continue;
            g.fillRect(r.x, r.y, r.width, r.height);
        }
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f));
        g.setColor(luminance < 110 ? p.text : p.textDim);
        g.setStroke(new BasicStroke(1f));
        for (Position pos : visible) {
            if (unlocks.canBuildAt(pos)) continue;
            Rectangle r = cellRect(pos);
            if (r == null) continue;
            g.setClip(r);
            for (int d = -r.height; d < r.width; d += Math.max(6, cellSize / 6)) {
                g.drawLine(r.x + d, r.y + r.height, r.x + d + r.height, r.y);
            }
        }
        g.setClip(null);
        g.setComposite(oldComposite);
    }

    private void paintGhosts(Graphics2D g, int layer, Font cellFont) {
        Palette p = style.palette();
        Map<Position, WorldEntity> entities;
        synchronized (controller.factory()) {
            entities = Map.copyOf(controller.factory().getEntities());
        }
        var oldComposite = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.3f));
        g.setFont(cellFont.deriveFont(Font.BOLD));
        FontMetrics fm = g.getFontMetrics();
        for (var e : entities.entrySet()) {
            Position pos = e.getKey();
            int dy = pos.y() - layer;
            if (dy != 1 && dy != -1) continue;
            Rectangle r = cellRect(new Position(pos.x(), layer, pos.z()));
            if (r == null) continue;
            if (controller.entityAt(new Position(pos.x(), layer, pos.z())) != null) continue; // covered
            CellInfo info = CellInfo.of(e.getValue(), pos);
            Rectangle box = Draw.inset(r, Math.max(3, cellSize / 6));
            g.setColor(p.fill(info.kind()).equals(p.background) ? p.ink(info.kind()) : p.fill(info.kind()));
            g.fillRect(box.x, box.y, box.width, box.height);
            g.setColor(p.ink(info.kind()));
            g.drawRect(box.x, box.y, box.width, box.height);
            String label = info.symbol() + (dy > 0 ? " +1" : " -1");
            g.drawString(label, box.x + (box.width - fm.stringWidth(label)) / 2,
                    box.y + (box.height + fm.getAscent() - fm.getDescent()) / 2);
        }
        g.setComposite(oldComposite);
    }

    private void paintRulers(Graphics2D g, Rectangle grid, int cols, int rows, Font cellFont) {
        Palette p = style.palette();
        g.setColor(p.panel);
        g.fillRect(0, 0, RULER, getHeightOr(grid.height + RULER));
        g.fillRect(0, grid.y + grid.height, grid.x + grid.width, RULER);
        g.setColor(Palette.mix(p.panelText, p.panel, 0.35));
        g.setFont(cellFont.deriveFont((float) Math.max(9, Math.min(12, cellFont.getSize()))));
        FontMetrics fm = g.getFontMetrics();
        for (int c = 0; c < cols; c++) {
            String s = String.valueOf(originX + c);
            int x = grid.x + c * cellSize + (cellSize - fm.stringWidth(s)) / 2;
            g.drawString(s, x, grid.y + grid.height + fm.getAscent() + 3);
        }
        for (int r = 0; r < rows; r++) {
            String s = String.valueOf(originZ + (rows - 1 - r));
            int y = grid.y + r * cellSize + (cellSize + fm.getAscent()) / 2;
            g.drawString(s, Math.max(1, RULER - 3 - fm.stringWidth(s)), y);
        }
        g.setColor(p.border);
        g.drawLine(RULER - 1, 0, RULER - 1, grid.y + grid.height);
        g.drawLine(RULER - 1, grid.y + grid.height, grid.x + grid.width, grid.y + grid.height);
    }

    private int getHeightOr(int fallback) {
        int h = getHeight();
        return h > 0 ? h : fallback;
    }

    private static void outline(Graphics2D g, Rectangle r, Color color, int width, boolean dashed) {
        if (r == null) return;
        var old = g.getStroke();
        g.setStroke(dashed
                ? new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[] {4f, 4f}, 0f)
                : new BasicStroke(width));
        g.setColor(color);
        g.drawRect(r.x + width / 2, r.y + width / 2, r.width - width, r.height - width);
        g.setStroke(old);
    }

    /** Status-bar text for a hovered cell. */
    public String describeHover() {
        if (hover == null) return "";
        CellInfo info = controller.cellInfo(hover);
        String locked = controller.factory().getUnlocks().canBuildAt(hover) ? "" : " [locked land]";
        return hover + (info.isEmpty() ? "" : ": " + info.title() + " " + String.join(" ", info.lines())) + locked;
    }

    /** Simulates a key press (used by tests). */
    void pressKey(String key) {
        KeyStroke ks = KeyStroke.getKeyStroke(key);
        Object name = getInputMap(WHEN_FOCUSED).get(ks);
        if (name != null) getActionMap().get(name).actionPerformed(new ActionEvent(this, KeyEvent.KEY_PRESSED, key));
    }
}
