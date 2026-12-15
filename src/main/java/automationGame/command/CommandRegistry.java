package automationGame.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The set of commands the console understands, and the help text built from them. */
public final class CommandRegistry {

    private final Map<String, Command> byName = new LinkedHashMap<>();
    private final List<Command> commands = new ArrayList<>();

    /** The game's standard command set. */
    public static CommandRegistry standard() {
        CommandRegistry r = new CommandRegistry();
        BuildCommands.register(r);
        ViewCommands.register(r);
        CampaignCommands.register(r);
        SaveCommands.register(r);
        MetaCommands.register(r);
        return r;
    }

    public void add(Command c) {
        if (byName.containsKey(c.name())) throw new IllegalArgumentException("Duplicate command " + c.name());
        byName.put(c.name(), c);
        for (String alias : c.aliases()) byName.put(alias, c);
        commands.add(c);
    }

    public Command get(String name) {
        return byName.get(name.toLowerCase());
    }

    public List<Command> all() {
        return Collections.unmodifiableList(commands);
    }

    /** The full help text: one line per command, aligned. */
    public String help() {
        int width = 0;
        for (Command c : commands) width = Math.max(width, c.usageLine().length());
        StringBuilder sb = new StringBuilder("Commands (use '-' for unused slots):");
        for (Command c : commands) {
            sb.append(System.lineSeparator()).append("  ")
              .append(String.format("%-" + width + "s", c.usageLine())).append("  ").append(c.help());
        }
        return sb.toString();
    }

    /** Help for a single command. */
    public String help(String name) {
        Command c = get(name);
        if (c == null) return "Unknown command '" + name + "'";
        return c.usageLine() + System.lineSeparator() + "  " + c.help();
    }
}
