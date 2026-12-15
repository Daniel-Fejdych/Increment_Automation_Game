package automationGame.gui;

import automationGame.Launcher;

import java.awt.Dimension;

import javax.swing.JDialog;
import javax.swing.WindowConstants;

/** Modal window around {@link LauncherPanel}; {@link #choose} blocks until the player decides. */
@SuppressWarnings("serial")
public class LauncherDialog extends JDialog {

    private Launcher.Launch result;

    public LauncherDialog(GuiStyle style) {
        super((java.awt.Frame) null, "Increment Automation Game", true);
        LauncherPanel panel = new LauncherPanel(style, launch -> {
            result = launch;
            dispose();
        }, this::dispose);
        setContentPane(panel);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(860, 460));
        pack();
        setLocationRelativeTo(null);
    }

    /** Shows the dialog and returns the choice, or {@code null} if it was closed. */
    public static Launcher.Launch choose(GuiStyle style) {
        Ui.installLookAndFeel();
        LauncherDialog d = new LauncherDialog(style);
        d.setVisible(true); // modal: returns when disposed
        return d.result;
    }
}
