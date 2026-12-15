package automationGame.command;

import automationGame.Belt;
import automationGame.Chest;
import automationGame.Depot;
import automationGame.Factory;
import automationGame.Item;
import automationGame.ItemAmounts;
import automationGame.ItemRegistry;
import automationGame.ItemState;
import automationGame.Machine;
import automationGame.MachineRegistry;
import automationGame.Position;
import automationGame.WorldEntity;

import java.util.List;

/** Commands that place, connect, upgrade and remove buildings. */
public final class BuildCommands {
    private BuildCommands() {}

    static void register(CommandRegistry r) {
        r.add(new Craft());
        r.add(new Prod());
        r.add(new ChestCmd());
        r.add(new BeltCmd());
        r.add(new Connect());
        r.add(new Upgrade());
        r.add(new Delete());
    }

    /** {@code craft <machine> <tier> - <x> <y> <z>} */
    static final class Craft extends Command {
        Craft() {
            super("craft", "<machine> <tier> - <x> <y> <z>",
                    "place a machine (furnace, press, depot, lab, ...)", 6);
        }

        @Override
        public boolean run(CommandContext ctx) {
            String machineName = ctx.arg(0);
            int tier = ctx.num(1, "tier");
            Position pos = ctx.pos(3);
            Factory f = ctx.factory();

            ctx.locked(f.getUnlocks().checkMachine(machineName, tier));
            Machine m = MachineRegistry.create(machineName, pos, tier);
            ItemAmounts cost = ctx.affordable(machineName, tier, 1);
            f.addEntity(m);
            ctx.pay(cost);
            ctx.println("Placed " + machineName + " (tier " + tier + ") at " + pos + CommandContext.paid(cost));
            return true;
        }
    }

    /** {@code prod <item> <baseTime> <tier> <x> <y> <z>} */
    static final class Prod extends Command {
        Prod() {
            super("prod", "<item> <baseTime> <tier> <x> <y> <z>",
                    "place a miner for <item> ore (baseTime '-' = default; fixed in a campaign)", 6);
        }

        @Override
        public boolean run(CommandContext ctx) {
            String itemId = ctx.arg(0);
            int baseTime = ctx.baseTime("miner", 1);
            int tier = ctx.num(2, "tier");
            Position pos = ctx.pos(3);
            Factory f = ctx.factory();

            Item item = ItemRegistry.get(itemId);
            if (item == null) {
                throw new CommandException("Unknown item '" + itemId + "'. Known items: "
                        + ItemRegistry.all().stream().map(Item::getId).toList());
            }
            ctx.locked(f.getUnlocks().checkMinable(itemId));
            ctx.locked(f.getUnlocks().checkMachine("miner", tier));
            Machine m = MachineRegistry.createP("miner", pos, item, ItemState.ORE, baseTime, tier);
            ItemAmounts cost = ctx.affordable("miner", tier, 1);
            f.addEntity(m);
            ctx.pay(cost);
            ctx.println("Placed " + item.getName() + " miner (tier " + tier + ", every " + baseTime + " ticks) at "
                    + pos + CommandContext.paid(cost));
            return true;
        }
    }

    /** {@code chest <slots> - - <x> <y> <z>} */
    static final class ChestCmd extends Command {
        ChestCmd() {
            super("chest", "<slots> - - <x> <y> <z>", "place a chest", 6);
        }

        @Override
        public boolean run(CommandContext ctx) {
            int size = ctx.num(0, "slots");
            Position pos = ctx.pos(3);
            Factory f = ctx.factory();

            ctx.locked(f.getUnlocks().checkChest(size));
            ItemAmounts cost = ctx.affordable("chest", 1, 1);
            f.addEntity(new Chest(pos, size));
            ctx.pay(cost);
            ctx.println("Placed chest (" + size + " slots) at " + pos + CommandContext.paid(cost));
            return true;
        }
    }

    /** {@code belt <baseTime> <tier> - <x> <y> <z>} */
    static final class BeltCmd extends Command {
        BeltCmd() {
            super("belt", "<baseTime> <tier> - <x> <y> <z>",
                    "place one belt, it links to its neighbours (baseTime '-' = default)", 6);
        }

        @Override
        public boolean run(CommandContext ctx) {
            int baseTime = ctx.baseTime(Belt.TYPE_ID, 0);
            int tier = ctx.num(1, "tier");
            Position pos = ctx.pos(3);
            Factory f = ctx.factory();

            ctx.locked(f.getUnlocks().checkBelt(tier));
            Belt belt = new Belt(pos, baseTime, tier);
            ItemAmounts cost = ctx.affordable(Belt.TYPE_ID, tier, 1);
            f.addEntity(belt);
            ctx.pay(cost);
            ctx.println("Placed belt (tier " + tier + ", " + baseTime + " ticks/step) at " + pos
                    + (belt.getInput() == null || belt.getOutput() == null ? " - not yet connected" : "")
                    + CommandContext.paid(cost));
            return true;
        }
    }

    /** {@code connect <baseTime> <tier> - <x1> <y1> <z1> <x2> <y2> <z2>} */
    static final class Connect extends Command {
        Connect() {
            super("connect", "<baseTime> <tier> - <x1> <y1> <z1> <x2> <y2> <z2>",
                    "lay belts from the building at 1 to the building at 2 (X first, then Z)", 9);
        }

        @Override
        public boolean run(CommandContext ctx) {
            int baseTime = ctx.baseTime(Belt.TYPE_ID, 0);
            int tier = ctx.num(1, "tier");
            Position from = ctx.pos(3);
            Position to = ctx.pos(6);
            Factory f = ctx.factory();

            ctx.locked(f.getUnlocks().checkBelt(tier));
            List<Position> path = f.planBeltPath(from, to);
            ItemAmounts cost = ctx.affordable(Belt.TYPE_ID, tier, path.size());
            ItemAmounts refund = ItemAmounts.NONE;
            if (f.isCampaign()) {
                for (Position p : path) {
                    WorldEntity inWay = f.getEntityAt(p);
                    if (inWay != null) refund = refund.plus(f.getProgression().costOf(inWay));
                }
            }
            f.connectMachinesWithBelts(from, to, baseTime, tier);
            ctx.pay(cost);
            ctx.refund(refund);
            ctx.println("Connected " + from + " -> " + to + " with " + path.size() + " belt"
                    + (path.size() == 1 ? "" : "s") + CommandContext.paid(cost));
            return true;
        }
    }

    /** {@code upgrade <tier> - - <x> <y> <z>} */
    static final class Upgrade extends Command {
        Upgrade() {
            super("upgrade", "<tier> - - <x> <y> <z>",
                    "rebuild the building at x y z at another tier, keeping its contents and links (pays the difference)", 6);
        }

        @Override
        public boolean run(CommandContext ctx) {
            int tier = ctx.num(0, "tier");
            Position pos = ctx.pos(3);
            Factory f = ctx.factory();
            WorldEntity e = f.getEntityAt(pos);
            if (e == null) throw new CommandException("Nothing at " + pos);

            String typeId;
            int oldTier;
            if (e instanceof Belt b) {
                typeId = Belt.TYPE_ID;
                oldTier = b.getTier();
                ctx.locked(f.getUnlocks().checkBelt(tier));
            } else if (e instanceof Machine m && !(e instanceof Chest) && !(e instanceof Depot)) {
                typeId = m.getTypeId();
                oldTier = m.getTier();
                ctx.locked(f.getUnlocks().checkMachine(typeId, tier));
            } else {
                throw new CommandException(Factory.formatEntity(e) + " has no tier to upgrade");
            }
            if (tier == oldTier) throw new CommandException(typeId + " at " + pos + " already is tier " + tier);

            ItemAmounts cost = ItemAmounts.NONE;
            ItemAmounts refund = ItemAmounts.NONE;
            if (f.isCampaign()) {
                ItemAmounts newCost = f.getProgression().cost(typeId, tier, 1);
                ItemAmounts oldCost = f.getProgression().cost(typeId, oldTier, 1);
                if (tier > oldTier) {
                    cost = newCost.minus(oldCost);
                    if (!f.getStockpile().has(cost)) {
                        throw new CommandException("Cannot afford the upgrade: costs " + cost.describe() + ", missing "
                                + f.getStockpile().missing(cost).describe());
                    }
                } else {
                    refund = oldCost.minus(newCost);
                }
            }
            WorldEntity rebuilt = f.rebuildAtTier(pos, tier);
            ctx.pay(cost);
            ctx.refund(refund);
            ctx.println((tier > oldTier ? "Upgraded " : "Downgraded ") + typeId + " at " + pos + " to tier " + tier
                    + CommandContext.paid(cost) + (refund.isEmpty() ? "" : " (refunded " + refund.describe() + ")")
                    + ": " + Factory.formatEntity(rebuilt));
            return true;
        }
    }

    /** {@code delete - - - <x> <y> <z>} */
    static final class Delete extends Command {
        Delete() {
            super("delete", "- - - <x> <y> <z>", "remove whatever is at x y z (refunds its cost)", 6);
        }

        @Override
        public boolean run(CommandContext ctx) {
            Position pos = ctx.pos(3);
            Factory f = ctx.factory();
            WorldEntity removed = f.removeEntity(pos);
            if (removed == null) {
                ctx.println("Nothing at " + pos);
                return true;
            }
            String refunded = "";
            if (f.isCampaign()) {
                ItemAmounts back = f.getProgression().costOf(removed);
                ctx.refund(back);
                if (!back.isEmpty()) refunded = " (refunded " + back.describe() + ")";
            }
            ctx.println("Removed " + removed + refunded);
            return true;
        }
    }
}
