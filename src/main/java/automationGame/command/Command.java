package automationGame.command;

/**
 * One console command. Commands are registered in {@link CommandRegistry};
 * the help text is generated from {@link #usage()} and {@link #help()}.
 * <p>
 * To add a command: subclass this (see {@link BuildCommands} for examples),
 * and add an instance to {@link CommandRegistry#standard()}.
 */
public abstract class Command {

    private final String name;
    private final String usage;
    private final String help;
    private final int minArgs;

    /**
     * @param name    the word the player types (lower case)
     * @param usage   the argument layout shown in the help, e.g. {@code "<tier> - <x> <y> <z>"}
     * @param help    one line of explanation
     * @param minArgs how many arguments must be present (a usage error is printed otherwise)
     */
    protected Command(String name, String usage, String help, int minArgs) {
        this.name = name;
        this.usage = usage;
        this.help = help;
        this.minArgs = minArgs;
    }

    public String name() {
        return name;
    }

    public String usage() {
        return usage;
    }

    public String help() {
        return help;
    }

    public int minArgs() {
        return minArgs;
    }

    /** Other words that run this command (e.g. {@code ?} for {@code help}). */
    public String[] aliases() {
        return new String[0];
    }

    /**
     * Executes the command.
     *
     * @return {@code false} if the game should stop (only {@code exit} does that)
     * @throws CommandException for user errors; the message is shown to the player
     */
    public abstract boolean run(CommandContext ctx);

    /** The complete usage line, {@code name usage}. */
    public String usageLine() {
        return usage.isEmpty() ? name : name + " " + usage;
    }
}
