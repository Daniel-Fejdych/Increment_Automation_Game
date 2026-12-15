package automationGame.command;

import automationGame.Belt;
import automationGame.Factory;
import automationGame.ItemAmounts;
import automationGame.MachineDefinition;
import automationGame.MachineRegistry;
import automationGame.Position;
import automationGame.Progression;
import automationGame.Stockpile;

import java.io.PrintStream;

/**
 * Everything a {@link Command} needs: the factory, the parsed arguments, the
 * output stream, plus the argument-parsing and campaign helpers (costs,
 * unlocks) that most commands share.
 */
public final class CommandContext {

    private final Factory factory;
    private final String[] args;
    private final PrintStream out;
    private final String line;

    public CommandContext(Factory factory, String[] args, PrintStream out, String line) {
        this.factory = factory;
        this.args = args;
        this.out = out;
        this.line = line;
    }

    public Factory factory() {
        return factory;
    }

    public String[] args() {
        return args;
    }

    public PrintStream out() {
        return out;
    }

    /** The whole command line as typed. */
    public String line() {
        return line;
    }

    public void println(String s) {
        out.println(s);
    }

    public void print(String s) {
        out.print(s);
    }

    // -----------------------------
    // Argument parsing
    // -----------------------------

    /** Raw argument {@code index}, or "" if absent. */
    public String arg(int index) {
        return index < args.length ? args[index].trim() : "";
    }

    /** True if the argument is absent or the "-" placeholder. */
    public boolean blank(int index) {
        String a = arg(index);
        return a.isEmpty() || a.equals("-");
    }

    public int num(int index, String label) {
        String raw = arg(index);
        if (raw.isEmpty() || raw.equals("-")) {
            throw new CommandException("Missing value for " + label);
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw new CommandException(label + " must be a whole number, got '" + raw + "'");
        }
    }

    /** A number, or {@code fallback} when the argument is blank or "-". */
    public int numOr(int index, String label, int fallback) {
        return blank(index) ? fallback : num(index, label);
    }

    public Position pos(int index) {
        return new Position(num(index, "x"), num(index + 1, "y"), num(index + 2, "z"));
    }

    /**
     * The base time of a miner or belt: the content default when the argument
     * is "-" and always the content value in a campaign (speed comes from
     * tiers and research, not from a free parameter).
     */
    public int baseTime(String typeId, int index) {
        MachineDefinition def = MachineRegistry.get(typeId);
        int fixed = def == null ? (typeId.equals(Belt.TYPE_ID) ? 5 : 10) : def.getBaseTime();
        if (factory.isCampaign() || blank(index)) return fixed;
        return num(index, "baseTime");
    }

    // -----------------------------
    // Campaign helpers
    // -----------------------------

    /** Throws a user-facing error if {@code reason} (from {@code Unlocks}) is not null. */
    public void locked(String reason) {
        if (reason != null) throw new CommandException("Locked: " + reason);
    }

    /** The campaign, or an error in sandbox mode. */
    public Progression campaign() {
        if (factory.getProgression() == null) {
            throw new CommandException("No campaign running (sandbox mode). Pick a campaign in the launcher.");
        }
        return factory.getProgression();
    }

    /** The cost of building {@code count} of a type at a tier, if the stockpile can pay it (none in sandbox). */
    public ItemAmounts affordable(String typeId, int tier, int count) {
        if (!factory.isCampaign() || count == 0) return ItemAmounts.NONE;
        ItemAmounts cost = factory.getProgression().cost(typeId, tier, count);
        Stockpile stock = factory.getStockpile();
        if (!stock.has(cost)) {
            throw new CommandException("Cannot afford " + (count > 1 ? count + " x " : "") + typeId
                    + (tier > 1 ? " tier " + tier : "") + ": costs " + cost.describe()
                    + ", missing " + stock.missing(cost).describe() + " (ship items through a depot)");
        }
        return cost;
    }

    public void pay(ItemAmounts cost) {
        if (!cost.isEmpty()) factory.getStockpile().take(cost);
    }

    public void refund(ItemAmounts amount) {
        if (!amount.isEmpty()) factory.getStockpile().add(amount);
    }

    /** " for <cost>" or "" for messages. */
    public static String paid(ItemAmounts cost) {
        return cost.isEmpty() ? "" : " for " + cost.describe();
    }
}
