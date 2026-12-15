package automationGame;

/** ANSI terminal colour escape codes used by the text renderer. */
public final class Ansi {
    private Ansi() {}

    public static final String RESET = "\u001B[0m";

    public static final String GRAY = "\u001B[90m";
    public static final String WHITE = "\u001B[97m";

    public static final String GREEN = "\u001B[32m";
    public static final String YELLOW = "\u001B[33m";
    public static final String BLUE = "\u001B[34m";
    public static final String CYAN = "\u001B[36m";

    public static final String RED = "\u001B[31m";
}
