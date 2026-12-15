package automationGame.command;

/** A user error while running a command; the message is shown to the player as {@code Error: ...}. */
public class CommandException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public CommandException(String message) {
        super(message);
    }
}
