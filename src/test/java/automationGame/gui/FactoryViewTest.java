package automationGame.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import automationGame.ContentLoader;
import automationGame.Factory;
import automationGame.Position;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class FactoryViewTest {

    private Factory factory;
    private GameController c;
    private FactoryView view;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        ContentLoader.loadDefaults();
        factory = new Factory();
        c = new GameController(factory);
        view = new FactoryView(c);
        view.setSize(FactoryView.RULER + 96 * 8, 96 * 5 + FactoryView.RULER); // 8 x 5 cells
    }

    @After
    public void tearDown() {
        ContentLoader.clearAll();
    }

    @Test
    public void geometryRoundTrips() {
        assertEquals(8, view.cols());
        assertEquals(5, view.rows());
        assertEquals(96, view.cellSize());
        view.centerOn(0, 0);
        assertEquals(-4, view.originX());
        assertEquals(-2, view.originZ());

        for (int col = 0; col < view.cols(); col++) {
            for (int row = 0; row < view.rows(); row++) {
                Point px = new Point(FactoryView.RULER + col * 96 + 10, row * 96 + 10);
                Position pos = view.cellAt(px);
                assertNotNull(pos);
                assertEquals(c.layer(), pos.y());
                Rectangle r = view.cellRect(pos);
                assertTrue(r.contains(px));
                assertEquals(96, r.width);
            }
        }
        // bottom-left cell is the origin of the viewport; z grows upwards
        assertEquals(new Position(-4, 0, -2), view.cellAt(new Point(FactoryView.RULER + 1, 96 * 5 - 1)));
        assertEquals(new Position(-4, 0, 2), view.cellAt(new Point(FactoryView.RULER + 1, 1)));

        assertNull("ruler is not a cell", view.cellAt(new Point(3, 3)));
        assertNull("below the grid", view.cellAt(new Point(FactoryView.RULER + 1, 96 * 5 + 5)));
        assertNull("other layer is never visible", view.cellRect(new Position(0, 1, 0)));
        assertNull(view.cellRect(new Position(50, 0, 0)));
    }

    @Test
    public void panZoomAndFit() {
        view.centerOn(0, 0);
        view.pan(2, -1);
        assertEquals(-2, view.originX());
        assertEquals(-3, view.originZ());

        view.zoom(1);
        assertEquals(120, view.cellSize());
        view.zoom(-1);
        assertEquals(96, view.cellSize());
        view.zoom(-20);
        assertEquals(FactoryView.MIN_CELL, view.cellSize());
        view.zoom(40);
        assertEquals(FactoryView.MAX_CELL, view.cellSize());
        view.setCellSize(96);

        c.run("chest 1 - - 10 0 10");
        c.run("chest 1 - - 13 0 12");
        view.fitLayer();
        assertNotNull("both chests visible after fit", view.cellRect(new Position(10, 0, 10)));
        assertNotNull(view.cellRect(new Position(13, 0, 12)));

        c.run("chest 1 - - 40 0 10"); // far away: fit has to zoom out
        view.fitLayer();
        assertTrue(view.cellSize() < 96);
        assertNotNull(view.cellRect(new Position(10, 0, 10)));
        assertNotNull(view.cellRect(new Position(40, 0, 10)));

        c.setLayer(7);
        view.fitLayer(); // empty layer -> origin
        assertNotNull(view.cellRect(new Position(0, 7, 0)));
    }

    @Test
    public void mouseEventsReachListeners() {
        List<String> events = new ArrayList<>();
        view.addCellListener(new FactoryView.CellListener() {
            @Override
            public void cellPressed(Position pos, MouseEvent e) {
                events.add("press " + pos);
            }

            @Override
            public void cellDragged(Position pos, MouseEvent e) {
                events.add("drag " + pos);
            }

            @Override
            public void cellHovered(Position pos) {
                events.add("hover " + pos);
            }
        });
        view.centerOn(0, 0);
        Rectangle origin = view.cellRect(new Position(0, 0, 0));
        Rectangle right = view.cellRect(new Position(1, 0, 0));

        view.dispatchEvent(mouse(MouseEvent.MOUSE_MOVED, origin, 0));
        view.dispatchEvent(mouse(MouseEvent.MOUSE_PRESSED, origin, MouseEvent.BUTTON1_DOWN_MASK));
        view.dispatchEvent(mouse(MouseEvent.MOUSE_DRAGGED, origin, MouseEvent.BUTTON1_DOWN_MASK)); // same cell: ignored
        view.dispatchEvent(mouse(MouseEvent.MOUSE_DRAGGED, right, MouseEvent.BUTTON1_DOWN_MASK));
        view.dispatchEvent(mouse(MouseEvent.MOUSE_EXITED, right, 0));

        assertEquals(List.of("hover (0, 0, 0)", "press (0, 0, 0)", "hover (1, 0, 0)", "drag (1, 0, 0)", "hover null"),
                events);
        assertNull(view.hover());
        assertEquals("", view.describeHover());

        view.dispatchEvent(mouse(MouseEvent.MOUSE_MOVED, new Rectangle(0, 0, 4, 4), 0)); // ruler
        assertNull(view.hover());
    }

    private MouseEvent mouse(int id, Rectangle cell, int modifiers) {
        int x = cell.x + cell.width / 2;
        int y = cell.y + cell.height / 2;
        int button = id == MouseEvent.MOUSE_PRESSED ? MouseEvent.BUTTON1 : MouseEvent.NOBUTTON;
        return new MouseEvent(view, id, System.currentTimeMillis(), modifiers, x, y, 1, false, button);
    }

    @Test
    public void keyBindings() {
        view.centerOn(0, 0);
        int ox = view.originX();
        view.pressKey("RIGHT");
        assertEquals(ox + 1, view.originX());
        view.pressKey("LEFT");
        view.pressKey("UP");
        assertEquals(-1, view.originZ());
        view.pressKey("DOWN");
        view.pressKey("PAGE_UP");
        assertEquals(1, c.layer());
        view.pressKey("PAGE_DOWN");
        assertEquals(0, c.layer());
        view.pressKey("PLUS");
        assertEquals(120, view.cellSize());
        view.pressKey("MINUS");
        assertEquals(96, view.cellSize());
        view.pressKey("5");
        assertTrue(c.tool() instanceof Tools.BeltTool);
        view.pressKey("ESCAPE");
        assertTrue(c.tool() instanceof Tools.SelectTool);
        view.pressKey("SPACE");
        assertTrue(c.isRunning());
        view.pressKey("SPACE");
        assertFalse(c.isRunning());

        c.run("chest 4 - - 0 0 0");
        c.select(new Position(0, 0, 0));
        view.pressKey("DELETE");
        assertNull(factory.getEntityAt(new Position(0, 0, 0)));
        view.pressKey("HOME");
        view.pressKey("F24"); // unbound key: ignored
    }

    @Test
    public void paintsEveryStyleWithAFullFactory() {
        Factory demo = StyleGallery.demoFactory();
        GameController ctl = new GameController(demo);
        FactoryView v = new FactoryView(ctl);
        v.setSize(800, 500);
        ctl.select(new Position(4, 0, 0));
        ctl.setConnectSource(new Position(0, 0, 0));
        for (GuiStyle style : Styles.ALL) {
            ctl.setStyle(style);
            assertEquals(style.cellSize(), v.cellSize());
            v.fitLayer();
            for (boolean ghosts : new boolean[] {true, false}) {
                ctl.setGhostLayers(ghosts);
                BufferedImage img = new BufferedImage(800, 500, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = img.createGraphics();
                v.paintView(g, 800, 500);
                g.dispose();
                assertTrue(style.name(), img.getRGB(400, 250) != 0 || img.getRGB(10, 10) != 0);
            }
        }
        ctl.setLayer(1);
        BufferedImage img = new BufferedImage(800, 500, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        v.paintView(g, 800, 500); // layer with the chest at y=1 and ghosts of y=0 below
        g.dispose();
        assertTrue(v.describeHover().isEmpty());
    }

    @Test
    public void describeHoverShowsCellSummary() {
        c.run("chest 4 - - 0 0 0");
        view.centerOn(0, 0);
        Rectangle r = view.cellRect(new Position(0, 0, 0));
        view.dispatchEvent(mouse(MouseEvent.MOUSE_MOVED, r, 0));
        assertEquals(new Position(0, 0, 0), view.hover());
        assertTrue(view.describeHover(), view.describeHover().contains("chest"));
        assertTrue(view.describeHover().contains("0/4 slots"));
    }
}
