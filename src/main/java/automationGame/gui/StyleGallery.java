package automationGame.gui;

import automationGame.CommandProcessor;
import automationGame.ContentLoader;
import automationGame.Factory;
import automationGame.ItemAmounts;
import automationGame.MilestoneRegistry;
import automationGame.Position;
import automationGame.Progression;
import automationGame.Rewards;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;

/**
 * Developer tool: renders every style to a PNG without opening a window
 * (works headless), so styles can be compared side by side and the README
 * screenshots regenerated.
 * <p>
 * Usage: {@code java ... automationGame.gui.StyleGallery [outputDir] [width height]}
 */
public final class StyleGallery {
    private StyleGallery() {}

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "docs/screenshots");
        int width = args.length > 2 ? Integer.parseInt(args[1]) : 1280;
        int height = args.length > 2 ? Integer.parseInt(args[2]) : 820;
        dir.mkdirs();

        ContentLoader.clearAll();
        ContentLoader.loadDefaults();
        Factory factory = demoFactory();

        for (GuiStyle style : Styles.ALL) {
            File out = new File(dir, fileName(style) + ".png");
            ImageIO.write(render(factory, style, width, height), "png", out);
            System.out.println("wrote " + out);
        }
        File launcher = new File(dir, "launcher.png");
        ImageIO.write(renderLauncher(Styles.DEFAULT, 900, 480), "png", launcher);
        System.out.println("wrote " + launcher);
        // Swing timers started by the panels keep the AWT thread alive; end explicitly.
        System.exit(0);
    }

    /** A small but complete campaign factory that shows every cell kind, locked land and the campaign panel. */
    public static Factory demoFactory() {
        Factory factory = new Factory();
        if (!MilestoneRegistry.isEmpty()) {
            Progression.start(factory);
            // grant what the demo layout needs (a real player would research/ship for these)
            Rewards.none().machine("press").recipe("ingot_to_plate").plot(1, 0, 0)
                    .stockpile(ItemAmounts.of("iron:INGOT", 200)).apply(factory);
            factory.getProgression().drainMessages();
        }
        run(factory, "prod iron 10 1 0 0 0");
        run(factory, "prod copper 10 2 0 0 2");
        run(factory, "craft furnace 1 - 4 0 0");
        run(factory, "craft press 2 - 4 0 3");
        run(factory, "craft depot 1 - 7 0 3");
        run(factory, "craft lab 1 - 7 0 0");
        run(factory, "connect 5 1 - 4 0 0 7 0 0");
        run(factory, "research basic_metallurgy");
        run(factory, "connect 5 1 - 0 0 0 4 0 0");
        run(factory, "connect 5 1 - 4 0 0 4 0 3");
        run(factory, "connect 5 1 - 4 0 3 7 0 3");
        run(factory, "belt 5 1 - 2 0 2");
        run(factory, "chest 2 - - 2 1 1");
        run(factory, "craft furnace 1 - 6 0 1");
        factory.tick(333);
        if (factory.getProgression() != null) factory.getProgression().drainMessages();
        return factory;
    }

    private static void run(Factory factory, String command) {
        CommandProcessor.processUserInput(factory, command, new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
    }

    /** Renders the full game panel in the given style to an image (headless-safe). */
    public static BufferedImage render(Factory factory, GuiStyle style, int width, int height) {
        Ui.installLookAndFeel();
        GameController controller = new GameController(factory);
        controller.setStyle(style);
        controller.select(new Position(4, 0, 0));
        controller.setTool(controller.tools().get(4)); // belt tool, so its options are visible
        GamePanel panel = new GamePanel(controller);
        panel.setSize(width, height);
        layoutAll(panel);
        panel.view().fitLayer();
        panel.view().pan(2, 1); // show some locked land at the edge of the starting plots
        // a second pass so that components sized by the first pass settle
        layoutAll(panel);

        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            panel.print(g);
        } finally {
            g.dispose();
            panel.dispose();
        }
        return img;
    }

    /** Renders the launcher panel (headless-safe). */
    public static BufferedImage renderLauncher(GuiStyle style, int width, int height) {
        Ui.installLookAndFeel();
        LauncherPanel panel = new LauncherPanel(style, l -> { }, () -> { });
        panel.setSize(width, height);
        layoutAll(panel);
        layoutAll(panel);
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            panel.print(g);
        } finally {
            g.dispose();
        }
        return img;
    }

    /** Lays out a component tree that has no window (doLayout works without a peer). */
    static void layoutAll(Component c) {
        c.doLayout();
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                layoutAll(child);
            }
        }
    }

    static String fileName(GuiStyle style) {
        return style.name().toLowerCase().replaceAll("[^a-z0-9]+", "-");
    }
}
