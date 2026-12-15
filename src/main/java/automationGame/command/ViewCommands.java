package automationGame.command;

import automationGame.Belt;
import automationGame.Factory;
import automationGame.InventoryAccess;
import automationGame.Machine;
import automationGame.Position;
import automationGame.WorldEntity;

/** Commands that show the factory or advance time. */
public final class ViewCommands {
    private ViewCommands() {}

    static void register(CommandRegistry r) {
        r.add(new Inspect());
        r.add(new Wait());
        r.add(new Tick());
        r.add(new Print());
        r.add(new Stats());
    }

    /** {@code inspect - - - <x> <y> <z>} */
    static final class Inspect extends Command {
        Inspect() {
            super("inspect", "- - - <x> <y> <z>", "show the inventories, links and status of the building at x y z", 6);
        }

        @Override
        public boolean run(CommandContext ctx) {
            Position pos = ctx.pos(3);
            WorldEntity e = ctx.factory().getEntityAt(pos);
            if (e == null) {
                ctx.println("Nothing at " + pos);
                return true;
            }
            ctx.println(Factory.formatEntity(e) + " at " + pos);
            if (e instanceof Machine m) ctx.println("Status: " + m.getStatus());
            if (e instanceof Belt b) ctx.println("Status: " + b.getStatus());
            if (e instanceof InventoryAccess ia) {
                if (ia.getInputInventory() == ia.getOutputInventory()) {
                    ctx.println("Inventory: " + ia.getInputInventory());
                } else {
                    if (ia.getInputInventory().getCapacity() > 0) ctx.println("Input " + ia.getInputInventory());
                    ctx.println("Output " + ia.getOutputInventory());
                }
            }
            if (e instanceof Belt b) {
                ctx.println("Pulls from: " + b.getInput() + "   Pushes to: " + b.getOutput());
            }
            return true;
        }
    }

    /** {@code wait <ticks>} */
    static final class Wait extends Command {
        Wait() {
            super("wait", "<ticks>", "advance the simulation and print layer 0", 1);
        }

        @Override
        public boolean run(CommandContext ctx) {
            int ticks = ctx.num(0, "ticks");
            if (ticks < 0) throw new CommandException("ticks must not be negative");
            ctx.factory().tick(ticks);
            ctx.print(ctx.factory().renderSliceAtY(0, true));
            return true;
        }
    }

    /** {@code tick <ticks>} */
    static final class Tick extends Command {
        Tick() {
            super("tick", "<ticks>", "advance the simulation without printing", 1);
        }

        @Override
        public boolean run(CommandContext ctx) {
            int ticks = ctx.num(0, "ticks");
            if (ticks < 0) throw new CommandException("ticks must not be negative");
            ctx.factory().tick(ticks);
            ctx.println("tick " + ctx.factory().getTickCount());
            return true;
        }
    }

    /** {@code print <y>} */
    static final class Print extends Command {
        Print() {
            super("print", "<y>", "print the layer at height y", 1);
        }

        @Override
        public boolean run(CommandContext ctx) {
            ctx.print(ctx.factory().renderSliceAtY(ctx.num(0, "y"), true));
            return true;
        }
    }

    /** {@code stats} */
    static final class Stats extends Command {
        Stats() {
            super("stats", "", "what the factory has mined, crafted, delivered, shipped and moved", 0);
        }

        @Override
        public boolean run(CommandContext ctx) {
            ctx.println(ctx.factory().getStatistics().summary());
            return true;
        }
    }
}
