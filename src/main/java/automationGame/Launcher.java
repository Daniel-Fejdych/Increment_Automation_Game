package automationGame;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;

/**
 * The choice made before a game starts: which {@link ProgressionPack} to
 * play, and whether to start a campaign, a sandbox, or continue a save.
 * {@link #console} presents the menu on a terminal; the GUI version is
 * {@code automationGame.gui.LauncherDialog}. {@link #apply} turns the choice
 * into a ready {@link Factory}.
 */
public final class Launcher {

    public enum Mode { CAMPAIGN, SANDBOX, LOAD }

    /** A launch choice; {@code saveFile} is only set for {@link Mode#LOAD}. */
    public record Launch(ProgressionPack pack, Mode mode, Path saveFile) {
        public Launch {
            if (pack == null) throw new IllegalArgumentException("pack must not be null");
            if (mode == null) throw new IllegalArgumentException("mode must not be null");
            if (mode == Mode.LOAD && saveFile == null) throw new IllegalArgumentException("LOAD needs a save file");
        }

        public static Launch campaign(ProgressionPack pack) {
            return new Launch(pack, Mode.CAMPAIGN, null);
        }

        public static Launch sandbox(ProgressionPack pack) {
            return new Launch(pack, Mode.SANDBOX, null);
        }

        public static Launch load(ProgressionPack pack, Path save) {
            return new Launch(pack, Mode.LOAD, save);
        }

        public String describe() {
            return switch (mode) {
                case CAMPAIGN -> "new campaign of '" + pack.id() + "'";
                case SANDBOX -> "sandbox with the content of '" + pack.id() + "'";
                case LOAD -> "'" + pack.id() + "' from " + saveFile;
            };
        }
    }

    private Launcher() {}

    /**
     * Loads the chosen pack and prepares the factory: a fresh campaign, a
     * sandbox, or the saved game.
     */
    public static Factory apply(Launch launch) throws ContentLoader.ContentException, IOException, SaveGame.SaveException {
        ProgressionPacks.load(launch.pack());
        Factory factory = new Factory();
        switch (launch.mode()) {
            case CAMPAIGN -> {
                if (MilestoneRegistry.isEmpty()) {
                    throw new ContentLoader.ContentException("Progression '" + launch.pack().id()
                            + "' has no milestones - it can only be played as a sandbox");
                }
                Progression.start(factory);
            }
            case SANDBOX -> { /* everything unlocked, nothing to do */ }
            case LOAD -> SaveGame.load(factory, launch.saveFile());
        }
        return factory;
    }

    /** A launch for a save file: reads the pack id from the file (old files default to the standard pack). */
    public static Launch forSave(Path save) throws IOException, SaveGame.SaveException, ContentLoader.ContentException {
        String id = SaveGame.peekPack(save);
        ProgressionPack pack = ProgressionPacks.get(id == null ? ProgressionPacks.DEFAULT_PACK : id);
        if (pack == null) {
            throw new ContentLoader.ContentException("Save " + save + " needs progression '" + id + "', which is not installed");
        }
        return Launch.load(pack, save);
    }

    /**
     * Text menu: pick a progression, then new campaign / sandbox / a save.
     *
     * @return the choice, or {@code null} if the player quit or the input ended
     */
    public static Launch console(Scanner in, PrintStream out) {
        List<ProgressionPack> packs = ProgressionPacks.all();
        if (packs.isEmpty()) {
            out.println("No progressions found (neither bundled nor in " + ProgressionPacks.externalDir() + ").");
            return null;
        }
        while (true) {
            out.println();
            out.println("=== INCREMENT AUTOMATION GAME - choose a progression ===");
            for (int i = 0; i < packs.size(); i++) {
                ProgressionPack p = packs.get(i);
                out.println("  " + (i + 1) + ". " + p.name() + " [" + p.id() + "]" + (p.isBundled() ? "" : " (external)")
                        + (p.hasCampaign() ? "" : " (sandbox only)"));
                if (!p.description().isEmpty()) out.println("       " + p.description());
            }
            out.println("  q. quit");
            out.print("> ");
            out.flush();
            String line = next(in);
            if (line == null || line.equalsIgnoreCase("q")) return null;
            int idx = parseIndex(line, packs.size());
            if (idx < 0) {
                out.println("Please enter a number between 1 and " + packs.size() + ".");
                continue;
            }
            Launch launch = consoleMode(packs.get(idx), in, out);
            if (launch != null) return launch;
        }
    }

    private static Launch consoleMode(ProgressionPack pack, Scanner in, PrintStream out) {
        List<Path> saves = ProgressionPacks.listSaves(pack);
        while (true) {
            out.println();
            out.println("--- " + pack.name() + " ---");
            out.println("  1. new campaign" + (pack.hasCampaign() ? "" : " (not available: no milestones)"));
            out.println("  2. sandbox (everything unlocked, free)");
            for (int i = 0; i < saves.size(); i++) {
                out.println("  " + (i + 3) + ". load " + saves.get(i).getFileName());
            }
            if (saves.isEmpty()) out.println("  (no saves in " + ProgressionPacks.savesDirOf(pack) + ")");
            out.println("  b. back");
            out.print("> ");
            out.flush();
            String line = next(in);
            if (line == null) return null;
            if (line.equalsIgnoreCase("b")) return null;
            int idx = parseIndex(line, saves.size() + 2);
            if (idx == 0) {
                if (!pack.hasCampaign()) {
                    out.println("This progression has no milestones; choose the sandbox.");
                    continue;
                }
                return Launch.campaign(pack);
            }
            if (idx == 1) return Launch.sandbox(pack);
            if (idx >= 2) return Launch.load(pack, saves.get(idx - 2));
            out.println("Please enter one of the numbers shown.");
        }
    }

    private static String next(Scanner in) {
        try {
            return in.hasNextLine() ? in.nextLine().trim() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static int parseIndex(String line, int count) {
        try {
            int n = Integer.parseInt(line.trim());
            return n >= 1 && n <= count ? n - 1 : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
