package automationGame;

import automationGame.command.Command;
import automationGame.command.CommandContext;
import automationGame.command.CommandException;
import automationGame.command.CommandRegistry;

import java.io.PrintStream;
import java.util.Arrays;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Parses and executes text commands against a {@link Factory}.
 * <p>
 * Commands are positional: {@code <command> <arg1> <arg2> ...}. Arguments that
 * a command does not use are written as {@code -} so that the same nine-slot
 * layout works for the console and the Swing GUI. The commands themselves
 * live in {@link automationGame.command}; {@code help} lists them.
 * <p>
 * All command execution is synchronised on the factory so the console thread
 * and the Swing event thread can both issue commands safely. Progression
 * messages (milestones, research, contracts) queued while a command ran are
 * printed after it.
 */
public final class CommandProcessor {

    /** The standard command set. */
    public static final CommandRegistry COMMANDS = CommandRegistry.standard();

    /** The help text, generated from the registered commands. */
    public static final String HELP = COMMANDS.help();

    private CommandProcessor() {}

    /**
     * Reads one line from {@code scanner} and executes it.
     *
     * @return {@code false} when the game should stop (exit command or end of input)
     */
    public static boolean processUserInput(Factory factory, Scanner scanner) {
        System.out.print("Enter command: ");
        System.out.flush();

        String input;
        try {
            if (!scanner.hasNextLine()) {
                System.out.println();
                System.out.println("End of input - exiting.");
                return false;
            }
            input = scanner.nextLine();
        } catch (NoSuchElementException | IllegalStateException e) {
            System.out.println("Input closed - exiting.");
            return false;
        }

        if (input.trim().isEmpty()) {
            System.out.println("No input provided.");
            return true;
        }
        return processUserInput(factory, input);
    }

    /** Executes a single command line, printing to {@link System#out}. */
    public static boolean processUserInput(Factory factory, String input) {
        return processUserInput(factory, input, System.out);
    }

    /**
     * Executes a single command line.
     *
     * @return {@code false} if the command was {@code exit}, {@code true} otherwise
     */
    public static boolean processUserInput(Factory factory, String input, PrintStream out) {
        if (input == null || input.isBlank()) {
            out.println("No input provided.");
            return true;
        }

        String trimmed = input.strip();
        int firstSpace = trimmed.indexOf(' ');
        String name = (firstSpace < 0 ? trimmed : trimmed.substring(0, firstSpace)).toLowerCase();
        // Split the remainder on single spaces so that "-" placeholders and blank slots keep their position.
        String[] args = firstSpace < 0 ? new String[0] : trimmed.substring(firstSpace + 1).split(" ");

        boolean keepRunning = true;
        synchronized (factory) {
            try {
                Command command = COMMANDS.get(name);
                if (command == null) {
                    out.println("Unknown command: " + name + " (type 'help' for a list)");
                } else if (args.length < command.minArgs()) {
                    out.println("Usage: " + command.usageLine());
                } else {
                    keepRunning = command.run(new CommandContext(factory, args, out, trimmed));
                }
            } catch (CommandException | IllegalArgumentException | IllegalStateException e) {
                out.println("Error: " + e.getMessage());
            }
            printAnnouncements(factory, out);
        }
        return keepRunning;
    }

    /** Prints progression messages (milestones, research, contracts) queued since the last command. */
    public static void printAnnouncements(Factory factory, PrintStream out) {
        Progression p = factory.getProgression();
        if (p == null) return;
        for (String msg : p.drainMessages()) {
            out.println("* " + msg.replace("\n", System.lineSeparator() + "  "));
        }
    }

    /** Joins GUI form fields into a command line, replacing blanks with "-". */
    public static String buildCommandLine(String command, String... fields) {
        String[] parts = new String[fields.length];
        for (int i = 0; i < fields.length; i++) {
            String f = fields[i] == null ? "" : fields[i].trim();
            parts[i] = f.isEmpty() ? "-" : f.replace(' ', '_');
        }
        return command + (parts.length == 0 ? "" : " " + String.join(" ", Arrays.asList(parts)));
    }
}
