package automationGame;

import automationGame.gui.GameWindow;
import automationGame.gui.GuiStyle;
import automationGame.gui.LauncherDialog;
import automationGame.gui.Styles;

import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.util.Scanner;

/**
 * Entry point. A launcher menu (window, or text menu with {@code --nogui})
 * picks a progression pack and whether to start a campaign, a sandbox or a
 * save; then the game runs with the console and (unless headless or
 * {@code --nogui}) the Swing window on the same factory.
 * <p>
 * Usage: {@code java -jar increment-automation-game.jar [options]}
 * <ul>
 *   <li>{@code --nogui}: console only (the launcher becomes a text menu).</li>
 *   <li>{@code --progression <id>}: skip the menu and play this pack ({@code --sandbox} for free play).</li>
 *   <li>{@code --load <file>}: skip the menu and continue a saved game (its pack is read from the file).</li>
 *   <li>{@code --progressions <dir>}: where external packs live (default {@code ./progressions}).</li>
 *   <li>{@code --saves <dir>}: where saves live, one sub-folder per pack (default {@code ./saves}).</li>
 *   <li>{@code --content <dir>}: play the content files in {@code <dir>} directly (a pack folder).</li>
 *   <li>{@code --style <name>}: start the GUI in the given style (see {@link Styles}).</li>
 *   <li>{@code --no-autosave}: do not write {@code saves/<pack>/autosave.json} every 3000 ticks and on exit.</li>
 * </ul>
 */
public class Game {

    public static void main(String[] args) {
        boolean gui = true;
        boolean sandbox = false;
        boolean autosave = true;
        String contentDir = null;
        String loadFile = null;
        String progressionId = null;
        GuiStyle style = Styles.DEFAULT;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--nogui" -> gui = false;
                case "--sandbox" -> sandbox = true;
                case "--no-autosave" -> autosave = false;
                case "--load" -> loadFile = value(args, ++i, "--load requires a file");
                case "--progression" -> progressionId = value(args, ++i, "--progression requires an id");
                case "--progressions" -> ProgressionPacks.setExternalDir(Path.of(value(args, ++i, "--progressions requires a directory")));
                case "--saves" -> ProgressionPacks.setSavesDir(Path.of(value(args, ++i, "--saves requires a directory")));
                case "--content" -> contentDir = value(args, ++i, "--content requires a directory");
                case "--style" -> {
                    style = Styles.byName(value(args, ++i, "--style requires a style name"));
                    if (style == null) {
                        System.err.println("Unknown style '" + args[i] + "'. Available: "
                                + Styles.ALL.stream().map(GuiStyle::name).toList());
                        System.exit(2);
                    }
                }
                case "--help", "-h" -> {
                    System.out.println("Usage: Game [--nogui] [--progression <id> [--sandbox]] [--load <file>]"
                            + " [--progressions <dir>] [--saves <dir>] [--content <dir>] [--style <name>] [--no-autosave]");
                    System.out.println("Progressions: " + ProgressionPacks.all().stream().map(ProgressionPack::id).toList());
                    System.out.println("Styles: " + Styles.ALL.stream().map(GuiStyle::name).toList());
                    System.out.println();
                    System.out.println(CommandProcessor.HELP);
                    return;
                }
                default -> {
                    System.err.println("Unknown option: " + args[i]);
                    System.exit(2);
                }
            }
        }

        boolean window = gui && !GraphicsEnvironment.isHeadless();
        // One scanner for the launcher menu and the game: a second Scanner on System.in
        // would lose whatever the first one buffered.
        Scanner scanner = new Scanner(System.in);
        Factory factory;
        try {
            Launcher.Launch launch;
            if (contentDir != null) {
                ContentLoader.loadDirectory(Path.of(contentDir));
                ProgressionPack pack = ProgressionPacks.current();
                launch = sandbox || !pack.hasCampaign() ? Launcher.Launch.sandbox(pack) : Launcher.Launch.campaign(pack);
            } else if (loadFile != null) {
                launch = Launcher.forSave(Path.of(loadFile));
            } else if (progressionId != null) {
                ProgressionPack pack = ProgressionPacks.get(progressionId);
                if (pack == null) {
                    System.err.println("Unknown progression '" + progressionId + "'. Available: "
                            + ProgressionPacks.all().stream().map(ProgressionPack::id).toList());
                    System.exit(2);
                }
                launch = sandbox || !pack.hasCampaign() ? Launcher.Launch.sandbox(pack) : Launcher.Launch.campaign(pack);
            } else if (window) {
                launch = LauncherDialog.choose(style);
                if (launch == null) return;
            } else {
                launch = Launcher.console(scanner, System.out);
                if (launch == null) {
                    System.out.println("Bye.");
                    return;
                }
            }
            System.out.println("Starting " + launch.describe());
            factory = Launcher.apply(launch);
        } catch (ContentLoader.ContentException | SaveGame.SaveException | java.io.IOException e) {
            System.err.println("Failed to start: " + e.getMessage());
            System.exit(1);
            return;
        }

        AutoSave saver = autosave ? AutoSave.install(factory, AutoSave.DEFAULT_INTERVAL) : null;
        if (saver != null) System.out.println("Autosave: " + saver.file() + " every " + AutoSave.DEFAULT_INTERVAL + " ticks");

        if (window) {
            GameWindow.show(factory, style);
        } else if (gui) {
            System.out.println("(no display available - running in console mode)");
        }

        System.out.println("Increment Automation Game - type 'help' for commands"
                + (factory.isCampaign() ? ", 'guide' for how the campaign works." : " (sandbox)."));
        CommandProcessor.printAnnouncements(factory, System.out);

        boolean ongoing = true;
        while (ongoing) {
            ongoing = CommandProcessor.processUserInput(factory, scanner);
        }
        scanner.close();
        if (saver != null) {
            synchronized (factory) {
                System.out.println(saver.save(factory) ? "Autosaved to " + saver.file() : "Autosave failed: " + saver.lastError());
            }
        }
        System.exit(0); // also closes the Swing window if it is open
    }

    private static String value(String[] args, int i, String error) {
        if (i >= args.length) {
            System.err.println(error);
            System.exit(2);
        }
        return args[i];
    }
}
