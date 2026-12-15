package automationGame.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import automationGame.Belt;
import automationGame.Chest;
import automationGame.ContentLoader;
import automationGame.CrafterMachine;
import automationGame.Factory;
import automationGame.Position;
import automationGame.ProducerMachine;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class ToolsTest {

    private Factory factory;
    private GameController c;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        ContentLoader.loadDefaults();
        factory = new Factory();
        c = new GameController(factory);
    }

    @After
    public void tearDown() {
        ContentLoader.clearAll();
    }

    private <T extends Tool> T tool(Class<T> type) {
        for (Tool t : c.tools()) {
            if (type.isInstance(t)) return type.cast(t);
        }
        throw new AssertionError("no tool " + type);
    }

    @Test
    public void standardToolSetHasUniqueKeys() {
        var keys = new java.util.HashSet<Character>();
        for (Tool t : Tools.standard()) {
            assertTrue("duplicate key " + t.key(), keys.add(t.key()));
            assertNotNull(t.hint());
        }
        assertEquals(9, Tools.standard().size());
    }

    @Test
    public void minerToolBuildsProdCommandFromOptions() {
        Tools.MinerTool t = tool(Tools.MinerTool.class);
        t.createOptions();
        assertEquals("prod iron - 1 2 0 3", t.command(new Position(2, 0, 3)));
        t.options().select("Item", "copper");
        t.options().select("Tier", "3");
        t.options().select("Ticks/item", "20");
        assertEquals("prod copper 20 3 2 0 3", t.command(new Position(2, 0, 3)));

        t.pressed(c, new Position(2, 0, 3));
        assertTrue(factory.getEntityAt(new Position(2, 0, 3)) instanceof ProducerMachine);
        assertEquals(new Position(2, 0, 3), c.selected());
    }

    @Test
    public void minableItemsExcludeItemsWithoutOre() {
        assertTrue(Tools.minableItems().contains("iron"));
        assertTrue("stone has no ORE state", !Tools.minableItems().contains("stone"));
        assertTrue(Tools.crafterMachines().contains("furnace"));
        assertTrue(!Tools.crafterMachines().contains("miner"));
        assertTrue("depots and labs have their own tools", !Tools.crafterMachines().contains("depot"));
        assertTrue(!Tools.crafterMachines().contains("lab"));
    }

    @Test
    public void crafterChestAndBeltTools() {
        Tools.CrafterTool crafter = tool(Tools.CrafterTool.class);
        crafter.createOptions();
        assertEquals("craft furnace 1 - 0 0 0", crafter.command(new Position(0, 0, 0)));
        crafter.options().select("Machine", "press");
        crafter.options().select("Tier", "2");
        crafter.pressed(c, new Position(0, 0, 0));
        assertTrue(factory.getEntityAt(new Position(0, 0, 0)) instanceof CrafterMachine);
        assertEquals(2, ((CrafterMachine) factory.getEntityAt(new Position(0, 0, 0))).getTier());

        Tools.ChestTool chest = tool(Tools.ChestTool.class);
        chest.createOptions();
        assertEquals("chest 8 - - 1 0 0", chest.command(new Position(1, 0, 0)));
        chest.pressed(c, new Position(1, 0, 0));
        assertTrue(factory.getEntityAt(new Position(1, 0, 0)) instanceof Chest);

        Tools.BeltTool belt = tool(Tools.BeltTool.class);
        belt.createOptions();
        assertEquals("belt - 1 - 2 0 0", belt.command(new Position(2, 0, 0)));
        belt.pressed(c, new Position(2, 0, 0));
        belt.dragged(c, new Position(3, 0, 0));
        belt.dragged(c, new Position(3, 0, 0)); // occupied now: no error, no duplicate
        assertTrue(factory.getEntityAt(new Position(2, 0, 0)) instanceof Belt);
        assertTrue(factory.getEntityAt(new Position(3, 0, 0)) instanceof Belt);
        assertEquals(2, factory.getBelts().size());
    }

    @Test
    public void placingOnAnOccupiedCellSelectsInstead() {
        c.run("chest 4 - - 0 0 0");
        Tools.MinerTool t = tool(Tools.MinerTool.class);
        int logSize = c.log().size();
        t.pressed(c, new Position(0, 0, 0));
        assertTrue(factory.getEntityAt(new Position(0, 0, 0)) instanceof Chest);
        assertEquals(new Position(0, 0, 0), c.selected());
        assertEquals("no command was run", logSize, c.log().size());
    }

    @Test
    public void connectToolIsTwoStep() {
        c.run("prod iron 5 1 0 0 0");
        c.run("chest 4 - - 4 0 0");
        Tools.ConnectTool t = tool(Tools.ConnectTool.class);
        c.setTool(t);

        t.pressed(c, new Position(2, 0, 0)); // empty: refused
        assertNull(c.connectSource());
        assertTrue(c.log().get(c.log().size() - 1).contains("no inventory"));

        t.pressed(c, new Position(0, 0, 0));
        assertEquals(new Position(0, 0, 0), c.connectSource());

        t.pressed(c, new Position(0, 0, 0)); // same cell again cancels
        assertNull(c.connectSource());

        t.pressed(c, new Position(0, 0, 0));
        t.pressed(c, new Position(4, 0, 0));
        assertNull(c.connectSource());
        assertEquals(3, factory.getBelts().size());
        assertEquals(new Position(4, 0, 0), c.selected());
    }

    @Test
    public void deleteToolRemovesAndClearsSelection() {
        c.run("chest 4 - - 0 0 0");
        c.run("chest 4 - - 1 0 0");
        c.select(new Position(0, 0, 0));
        Tools.DeleteTool t = tool(Tools.DeleteTool.class);
        t.pressed(c, new Position(0, 0, 0));
        assertNull(factory.getEntityAt(new Position(0, 0, 0)));
        assertNull(c.selected());
        t.dragged(c, new Position(1, 0, 0));
        assertNull(factory.getEntityAt(new Position(1, 0, 0)));
        int logSize = c.log().size();
        t.pressed(c, new Position(9, 9, 9)); // empty: nothing happens
        assertEquals(logSize, c.log().size());
    }

    @Test
    public void optionsPanelRefreshKeepsSelection() {
        OptionsPanel p = new OptionsPanel().choice("Item", Tools::minableItems, "copper");
        assertEquals("copper", p.value("Item"));
        p.select("Item", "coal");
        p.refresh();
        assertEquals("coal", p.value("Item"));
        assertNotNull(p.combos().get("Item"));
        try {
            p.value("Nope");
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // unknown option
        }
    }

    @Test
    public void depotAndLabToolsPlaceTheirBuildings() {
        Tools.DepotTool depot = tool(Tools.DepotTool.class);
        assertEquals("craft depot 1 - 1 0 1", depot.command(new Position(1, 0, 1)));
        depot.pressed(c, new Position(1, 0, 1));
        assertTrue(factory.getEntityAt(new Position(1, 0, 1)) instanceof automationGame.Depot);

        Tools.LabTool lab = tool(Tools.LabTool.class);
        lab.createOptions();
        lab.options().select("Tier", "2");
        assertEquals("craft lab 2 - 2 0 1", lab.command(new Position(2, 0, 1)));
        lab.pressed(c, new Position(2, 0, 1));
        assertTrue(factory.getEntityAt(new Position(2, 0, 1)) instanceof automationGame.Lab);
        assertEquals(2, ((automationGame.Machine) factory.getEntityAt(new Position(2, 0, 1))).getTier());
        assertTrue(lab.hint(c).contains("research"));
        assertEquals("sandbox: no cost in the hint", lab.hint(), lab.hint(c));
    }

    @Test
    public void hintsShowCostsInACampaign() {
        automationGame.Progression.start(factory);
        Tools.MinerTool miner = tool(Tools.MinerTool.class);
        miner.createOptions();
        assertTrue(miner.hint(c), miner.hint(c).contains("costs 5 iron ingot"));
        miner.options().select("Tier", "2");
        assertTrue(miner.hint(c), miner.hint(c).contains("costs 10 iron ingot"));
        Tools.CrafterTool crafter = tool(Tools.CrafterTool.class);
        crafter.createOptions();
        assertTrue(crafter.hint(c), crafter.hint(c).contains("Smelts ore"));
        assertTrue(crafter.hint(c), crafter.hint(c).contains("costs 6 iron ingot"));
        Tools.ConnectTool connect = tool(Tools.ConnectTool.class);
        assertTrue(connect.hint(c), connect.hint(c).contains("per belt"));
    }
}
