package automationGame.gui;

import automationGame.Belt;
import automationGame.Chest;
import automationGame.CommandProcessor;
import automationGame.CrafterMachine;
import automationGame.Depot;
import automationGame.InventoryAccess;
import automationGame.Item;
import automationGame.ItemRegistry;
import automationGame.ItemState;
import automationGame.Lab;
import automationGame.MachineDefinition;
import automationGame.MachineRegistry;
import automationGame.Position;
import automationGame.ProducerMachine;
import automationGame.WorldEntity;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;

/** The standard tool set: select, the four building types, connect and delete. */
public final class Tools {
    private Tools() {}

    static final List<String> TIERS = List.of("1", "2", "3", "4", "5");
    /** "-" = the content default (always used in a campaign). */
    static final List<String> TIMES = List.of("-", "1", "2", "5", "10", "20", "30", "60", "120");
    static final List<String> SLOTS = List.of("1", "2", "4", "8", "16", "32");

    public static List<Tool> standard() {
        return List.of(new SelectTool(), new MinerTool(), new CrafterTool(), new ChestTool(),
                new BeltTool(), new ConnectTool(), new DeleteTool(), new DepotTool(), new LabTool());
    }

    /** "costs ..." for the status bar, or "" in the sandbox. */
    static String costHint(GameController c, String typeId, int tier) {
        if (c == null || !c.factory().isCampaign()) return "";
        return " - costs " + c.factory().getProgression().cost(typeId, tier, 1).describe();
    }

    /**
     * Selects the tool that places more buildings like {@code e} and copies
     * its parameters (type, tier, mined item, chest size) into the options.
     *
     * @return true if a matching tool was found
     */
    public static boolean pickLike(GameController c, WorldEntity e) {
        for (Tool t : c.tools()) {
            if (e instanceof ProducerMachine p && t instanceof MinerTool m) {
                m.options().select("Item", p.getProducedItem().getId());
                m.options().select("Tier", String.valueOf(p.getTier()));
                c.setTool(t);
                return true;
            }
            if (e instanceof Depot && t instanceof DepotTool) {
                c.setTool(t);
                return true;
            }
            if (e instanceof Lab l && t instanceof LabTool lt) {
                lt.options().select("Tier", String.valueOf(l.getTier()));
                c.setTool(t);
                return true;
            }
            if (e instanceof Chest ch && t instanceof ChestTool ct) {
                ct.options().select("Slots", String.valueOf(ch.getSize()));
                c.setTool(t);
                return true;
            }
            if (e instanceof Belt b && t instanceof BeltTool bt) {
                bt.options().select("Tier", String.valueOf(b.getTier()));
                c.setTool(t);
                return true;
            }
            if (e instanceof CrafterMachine m && t instanceof CrafterTool ct) {
                ct.options().select("Machine", m.getTypeId());
                ct.options().select("Tier", String.valueOf(m.getTier()));
                c.setTool(t);
                return true;
            }
        }
        return false;
    }

    /** Items that can be mined (they support the ORE state). */
    static List<String> minableItems() {
        List<String> ids = new ArrayList<>();
        for (Item i : ItemRegistry.all()) {
            if (i.supportsState(ItemState.ORE)) ids.add(i.getId());
        }
        return ids;
    }

    /** Machine definitions that are crafters (depots, labs, miners, chests and belts have their own tools). */
    static List<String> crafterMachines() {
        List<String> ids = new ArrayList<>();
        for (MachineDefinition d : MachineRegistry.ofKind(MachineDefinition.Kind.CRAFTER)) ids.add(d.getId());
        return ids;
    }

    /** Clicking an existing entity with a placement tool selects it instead. */
    private static boolean occupied(GameController c, Position pos) {
        if (c.entityAt(pos) != null) {
            c.select(pos);
            return true;
        }
        return false;
    }

    // -----------------------------------------------------------------

    public static class SelectTool extends Tool {
        public SelectTool() {
            super("Select", '1', "Click a cell to inspect it");
        }

        @Override
        public void pressed(GameController c, Position pos) {
            c.select(pos);
        }
    }

    /** Base for tools that place a building: options panel + command line. */
    public abstract static class PlaceTool extends Tool {
        protected OptionsPanel options;

        protected PlaceTool(String name, char key, String hint) {
            super(name, key, hint);
        }

        protected PlaceTool(String name, char key, String hint, String description) {
            super(name, key, hint, description);
        }

        protected abstract OptionsPanel buildOptions();

        /** The command line that places this building at {@code pos}. */
        public abstract String command(Position pos);

        protected OptionsPanel options() {
            if (options == null) options = buildOptions();
            return options;
        }

        @Override
        public JComponent createOptions() {
            return options();
        }

        @Override
        public void pressed(GameController c, Position pos) {
            if (occupied(c, pos)) return;
            c.run(command(pos));
            c.select(pos);
        }

        /** Type id and tier of what would be placed, for cost hints. */
        protected abstract String typeId();

        protected int tier() {
            return 1;
        }

        @Override
        public String hint(GameController c) {
            return hint() + costHint(c, typeId(), tier());
        }

        protected static String xyz(Position p) {
            return p.x() + " " + p.y() + " " + p.z();
        }
    }

    public static class MinerTool extends PlaceTool {
        public MinerTool() {
            super("Miner", '2', "Click an empty cell to place a miner");
        }

        @Override
        protected OptionsPanel buildOptions() {
            return new OptionsPanel()
                    .choice("Item", Tools::minableItems, "iron")
                    .choice("Ticks/item", TIMES, "-")
                    .choice("Tier", TIERS, "1");
        }

        @Override
        public String command(Position pos) {
            OptionsPanel o = options();
            return CommandProcessor.buildCommandLine("prod", o.value("Item"), o.value("Ticks/item"),
                    o.value("Tier")) + " " + xyz(pos);
        }

        @Override
        protected String typeId() {
            return "miner";
        }

        @Override
        protected int tier() {
            return Integer.parseInt(options().value("Tier"));
        }
    }

    public static class CrafterTool extends PlaceTool {
        public CrafterTool() {
            super("Machine", '3', "Click an empty cell to place a crafting machine");
        }

        @Override
        protected OptionsPanel buildOptions() {
            return new OptionsPanel()
                    .choice("Machine", Tools::crafterMachines, "furnace")
                    .choice("Tier", TIERS, "1");
        }

        @Override
        public String command(Position pos) {
            OptionsPanel o = options();
            return CommandProcessor.buildCommandLine("craft", o.value("Machine"), o.value("Tier"), "")
                    + " " + xyz(pos);
        }

        @Override
        protected String typeId() {
            return options().value("Machine");
        }

        @Override
        protected int tier() {
            return Integer.parseInt(options().value("Tier"));
        }

        @Override
        public String hint(GameController c) {
            MachineDefinition d = MachineRegistry.get(typeId());
            String desc = d == null || d.getDescription().isEmpty() ? "" : " - " + d.getDescription();
            return hint() + desc + costHint(c, typeId(), tier());
        }
    }

    public static class ChestTool extends PlaceTool {
        public ChestTool() {
            super("Chest", '4', "Click an empty cell to place a chest");
        }

        @Override
        protected OptionsPanel buildOptions() {
            return new OptionsPanel().choice("Slots", SLOTS, "8");
        }

        @Override
        public String command(Position pos) {
            return CommandProcessor.buildCommandLine("chest", options().value("Slots"), "", "") + " " + xyz(pos);
        }

        @Override
        protected String typeId() {
            return "chest";
        }
    }

    public static class BeltTool extends PlaceTool {
        public BeltTool() {
            super("Belt", '5', "Click or drag over empty cells to lay belts");
        }

        @Override
        protected OptionsPanel buildOptions() {
            return new OptionsPanel()
                    .choice("Ticks/step", TIMES, "-")
                    .choice("Tier", TIERS, "1");
        }

        @Override
        public String command(Position pos) {
            OptionsPanel o = options();
            return CommandProcessor.buildCommandLine("belt", o.value("Ticks/step"), o.value("Tier"), "")
                    + " " + xyz(pos);
        }

        @Override
        protected String typeId() {
            return "belt";
        }

        @Override
        protected int tier() {
            return Integer.parseInt(options().value("Tier"));
        }

        @Override
        public void dragged(GameController c, Position pos) {
            if (c.entityAt(pos) == null) {
                c.run(command(pos));
            }
        }
    }

    public static class ConnectTool extends Tool {
        private OptionsPanel options;

        public ConnectTool() {
            super("Connect", '6', "Click the source machine, then the target machine");
        }

        @Override
        public JComponent createOptions() {
            if (options == null) {
                options = new OptionsPanel()
                        .choice("Ticks/step", TIMES, "-")
                        .choice("Tier", TIERS, "1");
            }
            return options;
        }

        @Override
        public String hint(GameController c) {
            createOptions();
            return hint() + costHint(c, "belt", Integer.parseInt(options.value("Tier"))) + " per belt";
        }

        @Override
        public void pressed(GameController c, Position pos) {
            createOptions();
            if (!(c.entityAt(pos) instanceof InventoryAccess)) {
                c.log("Connect: " + pos + " has no inventory - click a machine or chest.");
                return;
            }
            Position source = c.connectSource();
            if (source == null) {
                c.setConnectSource(pos);
                c.select(pos);
                c.log("Connect: source " + pos + " - now click the target.");
                return;
            }
            if (source.equals(pos)) {
                c.setConnectSource(null);
                c.log("Connect: cancelled.");
                return;
            }
            c.run(CommandProcessor.buildCommandLine("connect", options.value("Ticks/step"), options.value("Tier"), "")
                    + " " + source.x() + " " + source.y() + " " + source.z()
                    + " " + pos.x() + " " + pos.y() + " " + pos.z());
            c.setConnectSource(null);
            c.select(pos);
        }
    }

    public static class DeleteTool extends Tool {
        public DeleteTool() {
            super("Delete", '7', "Click or drag over buildings to remove them");
        }

        @Override
        public void pressed(GameController c, Position pos) {
            if (c.entityAt(pos) == null) return;
            c.run("delete - - - " + pos.x() + " " + pos.y() + " " + pos.z());
            if (pos.equals(c.selected())) c.select(null);
        }

        @Override
        public void dragged(GameController c, Position pos) {
            pressed(c, pos);
        }
    }

    public static class DepotTool extends PlaceTool {
        public DepotTool() {
            super("Depot", '8', "Click an empty cell to place a shipping depot", Depot.DESCRIPTION);
        }

        @Override
        protected OptionsPanel buildOptions() {
            return new OptionsPanel();
        }

        @Override
        public String command(Position pos) {
            return "craft depot 1 - " + xyz(pos);
        }

        @Override
        protected String typeId() {
            return "depot";
        }
    }

    public static class LabTool extends PlaceTool {
        public LabTool() {
            super("Lab", '9', "Click an empty cell to place a research lab", Lab.DESCRIPTION);
        }

        @Override
        protected OptionsPanel buildOptions() {
            return new OptionsPanel().choice("Tier", TIERS, "1");
        }

        @Override
        public String command(Position pos) {
            return "craft lab " + options().value("Tier") + " - " + xyz(pos);
        }

        @Override
        protected String typeId() {
            return "lab";
        }

        @Override
        protected int tier() {
            return Integer.parseInt(options().value("Tier"));
        }
    }
}
