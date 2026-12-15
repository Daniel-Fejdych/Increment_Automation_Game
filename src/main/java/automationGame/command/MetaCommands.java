package automationGame.command;

import automationGame.CommandProcessor;

/** help and exit. */
public final class MetaCommands {
    private MetaCommands() {}

    static void register(CommandRegistry r) {
        r.add(new Help(r));
        r.add(new Exit());
    }

    static final class Help extends Command {
        private final CommandRegistry registry;

        Help(CommandRegistry registry) {
            super("help", "[command]", "show this help, or the help of one command", 0);
            this.registry = registry;
        }

        @Override
        public String[] aliases() {
            return new String[] {"?"};
        }

        @Override
        public boolean run(CommandContext ctx) {
            ctx.println(ctx.blank(0) ? CommandProcessor.HELP : registry.help(ctx.arg(0)));
            return true;
        }
    }

    static final class Exit extends Command {
        Exit() {
            super("exit", "", "quit", 0);
        }

        @Override
        public String[] aliases() {
            return new String[] {"quit"};
        }

        @Override
        public boolean run(CommandContext ctx) {
            ctx.println("Exiting program...");
            return false;
        }
    }
}
