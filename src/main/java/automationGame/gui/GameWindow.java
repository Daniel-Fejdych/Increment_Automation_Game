package automationGame.gui;

import automationGame.Factory;

import java.awt.Dimension;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/** Top-level window hosting a {@link GamePanel}. */
public class GameWindow extends JFrame {
    private static final long serialVersionUID = 1L;

    private final GamePanel panel;

    public GameWindow(GameController controller) {
        super("Increment Automation Game");
        panel = new GamePanel(controller);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setContentPane(panel);
        setMinimumSize(new Dimension(900, 600));
        setSize(1280, 820);
        setLocationRelativeTo(null);
    }

    public GamePanel panel() {
        return panel;
    }

    /** Opens the window on the Swing event thread. */
    public static void show(Factory factory) {
        show(factory, Styles.DEFAULT);
    }

    public static void show(Factory factory, GuiStyle style) {
        SwingUtilities.invokeLater(() -> {
            Ui.installLookAndFeel();
            GameController controller = new GameController(factory);
            controller.setStyle(style);
            GameWindow w = new GameWindow(controller);
            w.setVisible(true);
            w.panel().view().requestFocusInWindow();
        });
    }
}
