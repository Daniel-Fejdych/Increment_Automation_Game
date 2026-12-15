package automationGame;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Writes the game to {@code saves/<progression>/autosave.json} every
 * {@code interval} ticks (and on demand). Installed by the game at start-up
 * unless {@code --no-autosave} is given.
 */
public final class AutoSave implements FactoryListener {

    public static final String FILE_NAME = "autosave.json";
    public static final int DEFAULT_INTERVAL = 3000;

    private final long interval;
    private final Path file;
    private long lastSaveTick;
    private String lastError;

    private AutoSave(long interval, Path file) {
        this.interval = interval;
        this.file = file;
    }

    /** Installs autosaving on the factory; returns the installed instance (or null without a loaded pack). */
    public static AutoSave install(Factory factory, long interval) {
        ProgressionPack pack = ProgressionPacks.current();
        if (pack == null) return null;
        AutoSave a = new AutoSave(interval, ProgressionPacks.savesDirOf(pack).resolve(FILE_NAME));
        a.lastSaveTick = factory.getTickCount();
        factory.addListener(a);
        return a;
    }

    public Path file() {
        return file;
    }

    /** The last failure message, or null. */
    public String lastError() {
        return lastError;
    }

    @Override
    public void onTick(Factory factory, long tick) {
        if (tick - lastSaveTick >= interval) save(factory);
    }

    /** Saves now; errors are remembered (see {@link #lastError()}) instead of thrown. */
    public boolean save(Factory factory) {
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            SaveGame.save(factory, file);
            lastSaveTick = factory.getTickCount();
            lastError = null;
            return true;
        } catch (IOException | RuntimeException e) {
            lastError = e.getMessage();
            return false;
        }
    }
}
