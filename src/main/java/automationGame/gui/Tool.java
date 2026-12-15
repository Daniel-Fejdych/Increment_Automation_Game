package automationGame.gui;

import automationGame.Position;

import javax.swing.JComponent;

/**
 * Something the user can do to a grid cell by clicking it. Tools appear as
 * toggle buttons on the palette; the active tool receives clicks and drags
 * from the {@link FactoryView}. A tool may expose an options panel (drop-downs
 * for tier, size, ...) that is shown while it is active.
 * <p>
 * Adding a new building type means adding a new {@code Tool} (see
 * {@link Tools}); nothing else in the GUI needs to change.
 */
public abstract class Tool {
    private final String name;
    private final char key;
    private final String hint;
    private final String description;

    protected Tool(String name, char key, String hint) {
        this(name, key, hint, "");
    }

    protected Tool(String name, char key, String hint, String description) {
        this.name = name;
        this.key = key;
        this.hint = hint;
        this.description = description == null ? "" : description;
    }

    /** Longer explanation shown on the palette (may be empty). */
    public String description() {
        return description;
    }

    /** Caption on the palette button. */
    public String name() {
        return name;
    }

    /** Keyboard shortcut (a digit or letter), or 0 for none. */
    public char key() {
        return key;
    }

    /** One-line help shown in the status bar while the tool is active. */
    public String hint() {
        return hint;
    }

    /** Context-aware hint (e.g. with the current build cost); defaults to {@link #hint()}. */
    public String hint(GameController controller) {
        return hint;
    }

    /** Primary (left) click on a cell. */
    public abstract void pressed(GameController c, Position pos);

    /** The mouse moved onto a new cell while the button was held. Default: nothing. */
    public void dragged(GameController c, Position pos) {
    }

    /** Options panel shown while the tool is active, or {@code null}. Created once, cached by the caller. */
    public JComponent createOptions() {
        return null;
    }

    @Override
    public String toString() {
        return name;
    }
}
