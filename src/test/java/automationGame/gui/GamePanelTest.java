package automationGame.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import automationGame.Chest;
import automationGame.ContentLoader;
import automationGame.Factory;
import automationGame.Position;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class GamePanelTest {

    private Factory factory;
    private GameController c;
    private GamePanel panel;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        ContentLoader.loadDefaults();
        factory = new Factory();
        c = new GameController(factory);
        panel = new GamePanel(c);
        panel.setSize(1200, 800);
        StyleGallery.layoutAll(panel);
    }

    @After
    public void tearDown() {
        panel.dispose();
        ContentLoader.clearAll();
    }

    @Test
    public void buildsAllPartsAndReflectsState() {
        assertTrue(panel.statusLabel().getText().contains("tick 0"));
        assertTrue(panel.statusLabel().getText().contains("layer y=0"));
        assertTrue(panel.inspectorText().getText().contains("Nothing selected"));
        assertTrue(panel.logText().getText().contains("Welcome"));
        assertTrue(panel.styleButton().getText().toLowerCase().contains("phosphor"));

        c.run("chest 4 - - 2 0 2");
        c.select(new Position(2, 0, 2));
        assertTrue(panel.inspectorText().getText().contains("C[0 | 0/4 slots]"));
        assertTrue(panel.logText().getText().contains("Placed chest"));

        c.layerUp();
        assertTrue(panel.statusLabel().getText().contains("layer y=1"));
        c.tick(3);
        assertTrue(panel.statusLabel().getText().contains("tick 3"));
    }

    @Test
    public void toolButtonsFollowTheController() {
        Tool belt = c.tools().get(4);
        panel.toolButton(belt).doClick();
        assertTrue(c.tool() instanceof Tools.BeltTool);
        assertTrue(panel.toolButton(belt).isSelected());
        assertTrue(panel.statusLabel().getText().contains("Belt"));

        c.setTool(c.tools().get(0));
        assertTrue(panel.toolButton(c.tools().get(0)).isSelected());
        assertFalse(panel.toolButton(belt).isSelected());
    }

    @Test
    public void commandFieldRunsCommands() {
        panel.commandField().setText("chest 2 - - 5 0 5");
        panel.commandField().postActionEvent();
        assertTrue(factory.getEntityAt(new Position(5, 0, 5)) instanceof Chest);
        assertEquals("", panel.commandField().getText());
        panel.commandField().setText("   ");
        panel.commandField().postActionEvent(); // blank: ignored
    }

    @Test
    public void clicksOnTheMapUseTheActiveTool() {
        FactoryView view = panel.view();
        view.centerOn(0, 0);
        c.setTool(c.tools().get(3)); // chest
        var r = view.cellRect(new Position(0, 0, 0));
        panel.cellPressed(new Position(0, 0, 0), new MouseEvent(view, MouseEvent.MOUSE_PRESSED, 0,
                MouseEvent.BUTTON1_DOWN_MASK, r.x + 5, r.y + 5, 1, false, MouseEvent.BUTTON1));
        assertTrue(factory.getEntityAt(new Position(0, 0, 0)) instanceof Chest);

        c.setTool(c.tools().get(4)); // belt
        panel.cellDragged(new Position(1, 0, 0), null);
        assertEquals(1, factory.getBelts().size());

        // right click opens a popup (not shown headless) and does not place anything
        panel.cellPressed(new Position(2, 0, 0), new MouseEvent(view, MouseEvent.MOUSE_PRESSED, 0,
                MouseEvent.BUTTON3_DOWN_MASK, 5, 5, 1, true, MouseEvent.BUTTON3));
        assertNull(factory.getEntityAt(new Position(2, 0, 0)));
        panel.cellHovered(new Position(2, 0, 0));
    }

    @Test
    public void popupMenuActions() {
        c.run("prod iron 5 1 0 0 0");
        c.run("chest 4 - - 3 0 0");

        JPopupMenu menu = panel.popupFor(new Position(0, 0, 0));
        List<JMenuItem> items = menuItems(menu);
        assertTrue(items.get(0).getText().startsWith("Inspect"));
        assertTrue(items.get(1).getText().startsWith("Build more"));
        assertTrue(items.get(2).getText().startsWith("Upgrade to tier 2"));
        assertTrue(items.get(3).isEnabled()); // delete
        assertTrue(items.get(4).isEnabled()); // connect from here
        assertFalse("no source yet", items.get(5).isEnabled());

        items.get(0).doClick();
        assertEquals(new Position(0, 0, 0), c.selected());
        items.get(1).doClick(); // build more like this: the miner tool with iron selected
        assertTrue(c.tool() instanceof Tools.MinerTool);
        items.get(4).doClick();
        assertEquals(new Position(0, 0, 0), c.connectSource());
        assertTrue(c.tool() instanceof Tools.ConnectTool);

        JPopupMenu menu2 = panel.popupFor(new Position(3, 0, 0));
        List<JMenuItem> items2 = menuItems(menu2);
        assertTrue(items2.get(5).getText().contains("(0, 0, 0)"));
        items2.get(5).doClick(); // connect to here
        assertEquals(2, factory.getBelts().size());
        assertNull(c.connectSource());

        JPopupMenu empty = panel.popupFor(new Position(9, 0, 9));
        List<JMenuItem> items3 = menuItems(empty);
        assertFalse(items3.get(1).isEnabled());
        assertFalse(items3.get(2).isEnabled());
        assertFalse(items3.get(3).isEnabled());
        assertFalse(items3.get(4).isEnabled());
        items3.get(items3.size() - 1).doClick(); // centre view here
        assertNotNull(panel.view().cellRect(new Position(9, 0, 9)));

        c.setConnectSource(new Position(3, 0, 0));
        JPopupMenu withCancel = panel.popupFor(new Position(0, 0, 0));
        for (JMenuItem mi : menuItems(withCancel)) {
            if (mi.getText().startsWith("Cancel")) mi.doClick();
        }
        assertNull(c.connectSource());

        c.select(new Position(3, 0, 0));
        JPopupMenu del = panel.popupFor(new Position(3, 0, 0));
        menuItems(del).get(3).doClick();
        assertNull(factory.getEntityAt(new Position(3, 0, 0)));
    }

    private static List<JMenuItem> menuItems(JPopupMenu menu) {
        List<JMenuItem> items = new ArrayList<>();
        for (Component comp : menu.getComponents()) {
            if (comp instanceof JMenuItem mi) items.add(mi);
        }
        return items;
    }

    @Test
    public void switchingStyleRebuildsEveryLayoutWithoutLosingState() {
        c.run("chest 4 - - 1 0 1");
        c.select(new Position(1, 0, 1));
        panel.commandField().setText("keep me");
        for (GuiStyle style : Styles.ALL) {
            c.setStyle(style);
            StyleGallery.layoutAll(panel);
            assertTrue(style.name(), panel.styleButton().getText().toLowerCase().contains(style.name().toLowerCase()));
            assertTrue(panel.inspectorText().getText().contains("C[0 | 0/4 slots]"));
            assertEquals("keep me", panel.commandField().getText());
            assertTrue("view is part of the tree", contains(panel, panel.view()));
            assertTrue("palette visible", contains(panel, panel.toolButton(c.tool())));
            assertEquals(style.palette().panel, panel.getBackground());
            assertEquals(style.cellSize(), panel.view().cellSize());
            assertTrue(panel.view().getWidth() > 300);
            assertTrue(panel.view().getHeight() > 200);

            BufferedImage img = new BufferedImage(1200, 800, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            panel.print(g);
            g.dispose();
        }
        panel.styleButton().doClick();
        assertEquals(Styles.ALL.get(0), c.style()); // wrapped around from the last style
    }

    private static boolean contains(Container root, Component target) {
        for (Component comp : root.getComponents()) {
            if (comp == target) return true;
            if (comp instanceof Container inner && contains(inner, target)) return true;
        }
        return false;
    }

    @Test
    public void runAndGhostControlsStayInSync() {
        c.setRunning(true);
        assertTrue(panel.statusLabel() != null);
        c.setRunning(false);
        c.setGhostLayers(false);
        c.setTicksPerSecond(60);
        StyleGallery.layoutAll(panel);
        assertFalse(c.ghostLayers());
    }

    @Test
    public void wrapLayoutGrowsInHeightWhenNarrow() {
        JPanel bar = new JPanel(new WrapLayout(java.awt.FlowLayout.LEFT, 4, 2));
        for (int i = 0; i < 10; i++) {
            JPanel b = new JPanel();
            b.setPreferredSize(new Dimension(100, 20));
            bar.add(b);
        }
        bar.setSize(1200, 30);
        Dimension wide = bar.getLayout().preferredLayoutSize(bar);
        bar.setSize(350, 30);
        Dimension narrow = bar.getLayout().preferredLayoutSize(bar);
        assertTrue(narrow.height > wide.height);
        assertTrue(narrow.width <= 350);
        assertEquals(4 * 20 + 3 * 2 + 2 * 2, narrow.height); // 10 x 100px in 350px -> 4 rows
        assertEquals(20 + 2 * 2, wide.height);
    }

    @Test
    public void galleryRendersAStyle() {
        BufferedImage img = StyleGallery.render(StyleGallery.demoFactory(), Styles.BLUEPRINT, 640, 480);
        assertEquals(640, img.getWidth());
        assertEquals("blueprint", StyleGallery.fileName(Styles.BLUEPRINT));
        assertEquals("dos-panel", StyleGallery.fileName(Styles.DOS));
    }

    @Test
    public void campaignPanelShowsProgressAndDrivesResearch() {
        assertTrue(panel.campaignText().getText().contains("Sandbox"));
        assertFalse(panel.researchButton().isEnabled());

        automationGame.Progression p = automationGame.Progression.start(factory);
        c.tick(1); // any change refreshes the panel
        assertTrue(panel.campaignText().getText(), panel.campaignText().getText().contains("Milestone 1/6"));
        assertTrue(panel.campaignText().getText().contains("Stockpile: 40 iron ingot"));
        assertTrue(panel.logText().getText(), panel.logText().getText().contains("* CAMPAIGN STARTED"));
        assertEquals(1, panel.researchCombo().getItemCount());
        assertTrue(panel.researchCombo().getItemAt(0).startsWith("Basic metallurgy"));
        assertTrue(panel.researchButton().isEnabled());

        panel.researchButton().doClick();
        assertTrue(p.research().isActive());
        assertTrue(panel.logText().getText().contains("Researching Basic metallurgy"));
        assertTrue(panel.campaignText().getText().contains("Research: Basic metallurgy 0%"));
        assertEquals("an active research is no longer offered", 0, panel.researchCombo().getItemCount());

        panel.guideButton().doClick();
        assertTrue(panel.logText().getText().contains("THE THREE 'GLOBAL' THINGS"));

        // progression messages produced by ticking reach the log
        automationGame.Depot depot = new automationGame.Depot(new Position(1, 0, 1), 8);
        factory.addEntity(depot);
        depot.getInputInventory().addItem(automationGame.ItemRegistry.require("iron"), automationGame.ItemState.INGOT, 10);
        c.tick(1);
        assertTrue(panel.logText().getText(), panel.logText().getText().contains("* MILESTONE 1/6 COMPLETE"));
        assertTrue(panel.campaignText().getText().contains("Milestone 2/6"));

        // tool hints carry costs in a campaign
        c.setTool(c.tools().get(1));
        assertTrue(panel.statusLabel().getText(), panel.statusLabel().getText().contains("costs 5 iron ingot"));
    }

    @Test
    public void lockedLandIsPaintedAndReportedInACampaign() {
        automationGame.Progression.start(factory);
        FactoryView view = panel.view();
        view.setSize(800, 500);
        view.centerOn(8, 0); // straddles the edge of the starting plots
        BufferedImage img = new BufferedImage(800, 500, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        view.paintView(g, 800, 500);
        g.dispose();
        var inside = view.cellRect(new Position(7, 0, 0));
        var outside = view.cellRect(new Position(9, 0, 0));
        assertNotNull(inside);
        assertNotNull(outside);
        int insideRgb = img.getRGB(inside.x + inside.width / 2, inside.y + inside.height / 2);
        int outsideRgb = img.getRGB(outside.x + outside.width / 2, outside.y + outside.height / 2);
        assertTrue("locked land is drawn differently", insideRgb != outsideRgb);

        view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_MOVED, 0, 0,
                outside.x + 5, outside.y + 5, 0, false, MouseEvent.NOBUTTON));
        assertTrue(view.describeHover(), view.describeHover().contains("[locked land]"));
        assertTrue(c.run("chest 4 - - 9 0 0").contains("Locked: no land"));
    }

    @Test
    public void cellInfoForDepotAndLab() {
        automationGame.Progression.start(factory);
        c.run("craft depot 1 - 0 0 0");
        c.run("craft lab 1 - 1 0 0");
        CellInfo d = c.cellInfo(new Position(0, 0, 0));
        assertEquals(CellKind.DEPOT, d.kind());
        assertEquals("depot", d.title());
        assertEquals("D", d.symbol());
        CellInfo l = c.cellInfo(new Position(1, 0, 0));
        assertEquals(CellKind.LAB, l.kind());
        assertTrue(l.lines().contains("no research"));
        assertTrue(c.describe(new Position(0, 0, 0)).contains("DEPOT:"));
        assertTrue(c.describe(new Position(1, 0, 0)).contains("LAB:"));
        for (GuiStyle style : Styles.ALL) {
            assertNotNull(style.palette().fill(CellKind.DEPOT));
            assertNotNull(style.palette().ink(CellKind.LAB));
        }
    }
}
