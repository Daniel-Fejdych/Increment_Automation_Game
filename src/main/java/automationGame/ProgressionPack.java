package automationGame;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * A <em>progression pack</em>: one complete set of content files (items,
 * recipes, machines, milestones, research, contracts) plus a
 * {@code progression.json} describing it. Packs work like mods: the game
 * ships some inside the jar, players can drop their own into the
 * {@code progressions/} folder, and the launcher lets you pick one. Every
 * pack has its own save folder.
 */
public final class ProgressionPack {

    public static final String META_FILE = "progression.json";
    public static final List<String> REQUIRED_FILES = List.of("items.json", "recipes.json", "machines.json");
    public static final List<String> CAMPAIGN_FILES = List.of("milestones.json", "research.json", "contracts.json");
    public static final List<String> ALL_FILES = List.of("items.json", "recipes.json", "machines.json",
            "milestones.json", "research.json", "contracts.json");

    private final String id;
    private final String name;
    private final String description;
    private final String author;
    private final String version;
    /** Classpath folder (bundled) or {@code null}. */
    private final String resourceBase;
    /** Filesystem folder (external) or {@code null}. */
    private final Path directory;

    private ProgressionPack(String id, String name, String description, String author, String version,
                            String resourceBase, Path directory) {
        if (!isValidId(id)) throw new IllegalArgumentException("Invalid progression id '" + id + "'");
        this.id = id;
        this.name = name == null || name.isBlank() ? id : name;
        this.description = description == null ? "" : description;
        this.author = author == null ? "" : author;
        this.version = version == null ? "" : version;
        this.resourceBase = resourceBase;
        this.directory = directory;
    }

    /** Ids are folder names: lower-case letters, digits, '-' and '_'. */
    public static boolean isValidId(String id) {
        return id != null && id.matches("[a-z0-9][a-z0-9_-]{0,63}");
    }

    public static ProgressionPack bundled(String id, String name, String description, String author, String version,
                                          String resourceBase) {
        return new ProgressionPack(id, name, description, author, version, resourceBase, null);
    }

    public static ProgressionPack external(String id, String name, String description, String author, String version,
                                           Path directory) {
        return new ProgressionPack(id, name, description, author, version, null, directory);
    }

    public String id() { return id; }
    public String name() { return name; }
    public String description() { return description; }
    public String author() { return author; }
    public String version() { return version; }

    public boolean isBundled() {
        return resourceBase != null;
    }

    /** The folder of an external pack, or {@code null} for a bundled one. */
    public Path directory() {
        return directory;
    }

    public boolean has(String fileName) {
        if (directory != null) return Files.isRegularFile(directory.resolve(fileName));
        try (InputStream in = ProgressionPack.class.getResourceAsStream(resourceBase + "/" + fileName)) {
            return in != null;
        } catch (IOException e) {
            return false;
        }
    }

    /** True if the pack has milestones, i.e. can run as a campaign (not only as a sandbox). */
    public boolean hasCampaign() {
        return has("milestones.json");
    }

    /** Opens a content file; the caller closes the reader. */
    public Reader open(String fileName) throws IOException {
        if (directory != null) {
            return Files.newBufferedReader(directory.resolve(fileName), StandardCharsets.UTF_8);
        }
        InputStream in = ProgressionPack.class.getResourceAsStream(resourceBase + "/" + fileName);
        if (in == null) throw new IOException("Progression '" + id + "' has no " + fileName);
        return new InputStreamReader(in, StandardCharsets.UTF_8);
    }

    /** Reads a content file completely (used when copying / exporting packs). */
    public String read(String fileName) throws IOException {
        try (Reader r = open(fileName)) {
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[8192];
            int n;
            while ((n = r.read(buf)) >= 0) sb.append(buf, 0, n);
            return sb.toString();
        }
    }

    @Override
    public String toString() {
        return name + " [" + id + "]" + (isBundled() ? " (bundled)" : "");
    }
}
