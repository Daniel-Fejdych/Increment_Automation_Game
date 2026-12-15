package automationGame.command;

import automationGame.ProgressionPack;
import automationGame.ProgressionPacks;
import automationGame.SaveGame;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Commands that save and load games. */
public final class SaveCommands {
    private SaveCommands() {}

    static void register(CommandRegistry r) {
        r.add(new Save());
        r.add(new Load());
        r.add(new Saves());
    }

    static final class Save extends Command {
        Save() {
            super("save", "<name or file>", "save the game (saves/<progression>/<name>.json, or a path)", 1);
        }

        @Override
        public boolean run(CommandContext ctx) {
            Path file = ProgressionPacks.saveFile(ProgressionPacks.current(), ctx.arg(0));
            try {
                if (file.getParent() != null) Files.createDirectories(file.getParent());
                SaveGame.save(ctx.factory(), file);
                ctx.println("Saved to " + file);
            } catch (IOException e) {
                throw new CommandException("Could not save: " + e.getMessage());
            }
            return true;
        }
    }

    static final class Load extends Command {
        Load() {
            super("load", "<name or file>", "load a save of this progression", 1);
        }

        @Override
        public boolean run(CommandContext ctx) {
            Path file = ProgressionPacks.saveFile(ProgressionPacks.current(), ctx.arg(0));
            try {
                SaveGame.load(ctx.factory(), file);
                ctx.println("Loaded " + file + " (tick " + ctx.factory().getTickCount() + ", "
                        + ctx.factory().getEntities().size() + " buildings)");
            } catch (IOException | SaveGame.SaveException e) {
                throw new CommandException("Could not load: " + e.getMessage());
            }
            return true;
        }
    }

    static final class Saves extends Command {
        Saves() {
            super("saves", "", "list the saves of this progression", 0);
        }

        @Override
        public boolean run(CommandContext ctx) {
            ProgressionPack pack = ProgressionPacks.current();
            if (pack == null) {
                ctx.println("No progression loaded.");
                return true;
            }
            List<Path> saves = ProgressionPacks.listSaves(pack);
            ctx.println("Saves of '" + pack.id() + "' in " + ProgressionPacks.savesDirOf(pack) + ":");
            if (saves.isEmpty()) ctx.println("  (none)");
            for (Path p : saves) ctx.println("  " + p.getFileName());
            return true;
        }
    }
}
