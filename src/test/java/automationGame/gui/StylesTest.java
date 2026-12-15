package automationGame.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import automationGame.Direction;
import automationGame.Position;
import automationGame.gui.render.Draw;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

public class StylesTest {

    @Test
    public void stylesHaveUniqueNamesAndAllParts() {
        Set<String> names = new HashSet<>();
        Set<CellRenderer> renderers = new HashSet<>();
        Set<PanelLayout> layouts = new HashSet<>();
        for (GuiStyle s : Styles.ALL) {
            assertTrue("duplicate style name " + s.name(), names.add(s.name().toLowerCase()));
            assertNotNull(s.palette());
            assertNotNull(s.renderer());
            assertNotNull(s.layout());
            assertFalse(s.description().isBlank());
            assertNotNull(s.uiFont());
            assertNotNull(s.textFont());
            assertNotNull(s.cellFont(s.cellSize()));
            renderers.add(s.renderer());
            layouts.add(s.layout());
        }
        assertTrue("at least 10 experiments", Styles.ALL.size() >= 10);
        assertTrue("several different renderers", renderers.size() >= 6);
        assertTrue("several different arrangements", layouts.size() >= 5);
    }

    @Test
    public void lookupAndCycling() {
        assertSame(Styles.PHOSPHOR, Styles.byName("phosphor"));
        assertSame(Styles.DOS, Styles.byName(" DOS Panel "));
        assertNull(Styles.byName("nope"));
        assertNull(Styles.byName(null));

        GuiStyle first = Styles.ALL.get(0);
        GuiStyle last = Styles.ALL.get(Styles.ALL.size() - 1);
        assertSame(Styles.ALL.get(1), Styles.next(first, 1));
        assertSame(last, Styles.next(first, -1));
        assertSame(first, Styles.next(last, 1));
        assertSame(first, Styles.next(null, 1)); // unknown current -> start
    }

    @Test
    public void builderValidates() {
        try {
            GuiStyle.builder("x").build();
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // missing palette / renderer
        }
        try {
            Styles.PHOSPHOR.derive("tiny").cellSize(4).build();
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // cell too small
        }
        GuiStyle derived = Styles.PHOSPHOR.derive("Phosphor XL").cellSize(160).build();
        assertEquals("Phosphor XL", derived.name());
        assertEquals(160, derived.cellSize());
        assertSame(Styles.PHOSPHOR.palette(), derived.palette());
        assertEquals("PHOSPHOR", derived.caption("Phosphor"));
        assertEquals("Paper", Styles.PAPER.caption("Paper"));
    }

    @Test
    public void cellFontScalesWithZoom() {
        GuiStyle s = Styles.MINIMAL;
        Font base = s.cellFont(s.cellSize());
        Font zoomed = s.cellFont(s.cellSize() * 2);
        assertEquals(s.cellFontSize(), base.getSize());
        assertEquals(s.cellFontSize() * 2, zoomed.getSize());
        assertTrue(s.cellFont(8).getSize() >= 7);
    }

    @Test
    public void paletteDefaultsAndMixing() {
        Palette p = Palette.builder().background(Color.BLACK).text(Color.WHITE).build();
        for (CellKind k : CellKind.values()) {
            assertEquals(Color.BLACK, p.fill(k));
            assertEquals(Color.WHITE, p.ink(k));
        }
        assertNotNull(p.field);
        assertEquals(new Color(128, 128, 128), Palette.mix(Color.BLACK, Color.WHITE, 0.5));
        assertEquals(Color.BLACK, Palette.mix(Color.BLACK, Color.WHITE, -1));
        assertEquals(Color.WHITE, Palette.mix(Color.BLACK, Color.WHITE, 2));
        assertEquals(77, Palette.alpha(Color.RED, 77).getAlpha());
        assertEquals(255, Palette.alpha(Color.RED, 999).getAlpha());
    }

    /** Every renderer must paint every kind of cell, at several sizes, without throwing. */
    @Test
    public void everyRendererPaintsEveryCellKind() {
        List<CellInfo> cells = List.of(
                CellInfo.empty(new Position(0, 0, 0)),
                new CellInfo(new Position(0, 0, 0), CellKind.PRODUCER, "P", "miner t1", List.of("iron", "O:3", "50%"), 0.5, null, null, 3),
                new CellInfo(new Position(0, 0, 0), CellKind.CRAFTER, "M", "furnace t2", List.of("I:1 O:0", "75%"), 0.75, null, null, 1),
                new CellInfo(new Position(0, 0, 0), CellKind.CRAFTER_IDLE, "M", "press t1", List.of("I:0 O:0", "idle"), -1, null, null, 0),
                new CellInfo(new Position(0, 0, 0), CellKind.CHEST, "C", "chest", List.of("9 items", "1/4 slots"), -1, null, null, 9),
                new CellInfo(new Position(0, 0, 0), CellKind.BELT, "B", "belt t1", List.of("< >", "1 item", "20%"), 0.2, Direction.NEG_X, Direction.POS_X, 1),
                new CellInfo(new Position(0, 0, 0), CellKind.BELT, "B", "belt t3", List.of("v ^", "0 items", "0%"), 0.0, Direction.NEG_Z, Direction.POS_Z, 0),
                new CellInfo(new Position(0, 0, 0), CellKind.BELT, "B", "belt t1", List.of("? >", "0 items", "0%"), 0.0, null, Direction.POS_X, 0),
                new CellInfo(new Position(0, 0, 0), CellKind.BELT_DISCONNECTED, "B", "belt t1", List.of("unlinked", "0 items", "0%"), -1, null, null, 0),
                new CellInfo(new Position(0, 0, 0), CellKind.OTHER, "?", "thing with a very long name", List.of(), -1, null, null, 0));
        CellRenderer.Flags[] flags = {
                CellRenderer.Flags.NONE,
                new CellRenderer.Flags(true, true, true, false)};

        for (GuiStyle style : Styles.ALL) {
            for (int size : new int[] {FactoryView.MIN_CELL, style.cellSize(), FactoryView.MAX_CELL}) {
                BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
                for (CellInfo cell : cells) {
                    for (CellRenderer.Flags f : flags) {
                        Graphics2D g = img.createGraphics();
                        g.setColor(style.palette().background);
                        g.fillRect(0, 0, size, size);
                        g.setFont(style.cellFont(size));
                        g.setClip(0, 0, size, size);
                        style.renderer().paint(g, cell, new Rectangle(0, 0, size, size), style, f);
                        g.dispose();
                        if (!cell.isEmpty()) {
                            assertTrue(style.name() + "/" + style.renderer().id() + " drew nothing for " + cell.kind()
                                    + " at " + size, paintedSomething(img, style.palette().background));
                        }
                    }
                }
            }
        }
    }

    private static boolean paintedSomething(BufferedImage img, Color background) {
        int bg = background.getRGB();
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (img.getRGB(x, y) != bg) return true;
            }
        }
        return false;
    }

    @Test
    public void drawHelpers() {
        assertEquals("[###.....]", Draw.textBar(0.375, 8, '#', '.'));
        assertEquals("[........]", Draw.textBar(-1, 8, '#', '.'));
        assertEquals("[########]", Draw.textBar(5, 8, '#', '.'));
        assertEquals(List.of("t", "a", "b"), Draw.allLines("t", List.of("a", "b")));
        Rectangle r = Draw.inset(new Rectangle(10, 10, 20, 20), 5);
        assertEquals(new Rectangle(15, 15, 10, 10), r);
        assertEquals(0, Draw.inset(new Rectangle(0, 0, 4, 4), 5).width);
        assertEquals(new java.awt.Point(30, 20), Draw.edge(new Rectangle(10, 10, 20, 20), Direction.POS_X));
        assertEquals(new java.awt.Point(20, 10), Draw.edge(new Rectangle(10, 10, 20, 20), Direction.POS_Z));

        BufferedImage img = new BufferedImage(50, 50, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        assertEquals("", Draw.fit(null, g.getFontMetrics(), 100));
        assertEquals("abc", Draw.fit("abc", g.getFontMetrics(), 100));
        String fitted = Draw.fit("a very long string indeed", g.getFontMetrics(), 40);
        assertTrue(fitted.endsWith("\u2026"));
        assertTrue(g.getFontMetrics().stringWidth(fitted) <= 40);
        int lh = g.getFontMetrics().getHeight() + Math.max(1, g.getFontMetrics().getHeight() / 8);
        assertEquals(2, Draw.lines(g, List.of("a", "b", "c", "d"), new Rectangle(0, 0, 50, 2 * lh + 4), 2, false));
        g.dispose();
    }

    @Test
    public void panelLayoutValidates() {
        try {
            new PanelLayout(PanelLayout.Side.EAST, PanelLayout.Side.WEST, PanelLayout.Side.SOUTH, false);
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // toolbar must be north/south
        }
        try {
            new PanelLayout(PanelLayout.Side.NORTH, PanelLayout.Side.NORTH, PanelLayout.Side.SOUTH, false);
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // palette must not be north
        }
        try {
            new PanelLayout(PanelLayout.Side.NORTH, PanelLayout.Side.WEST, PanelLayout.Side.WEST, false);
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // inspector must be east/south
        }
    }
}
