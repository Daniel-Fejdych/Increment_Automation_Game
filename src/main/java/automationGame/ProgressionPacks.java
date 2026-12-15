package automationGame;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Finds and loads {@link ProgressionPack}s - the mod loader.
 * <ul>
 *   <li><b>Bundled</b> packs live on the classpath under
 *       {@code /automationGame/progressions/<id>/} and are listed in
 *       {@code /automationGame/progressions/index.json}.</li>
 *   <li><b>External</b> packs are sub-folders of the progressions directory
 *       (default {@code ./progressions}, or {@code -Dautomationgame.progressions=<dir>})
 *       that contain a {@code progression.json}. An external pack with the
 *       same id as a bundled one replaces it.</li>
 * </ul>
 * Each pack's saves live in {@code <saves dir>/<pack id>/} (default
 * {@code ./saves}, or {@code -Dautomationgame.saves=<dir>}).
 */
public final class ProgressionPacks {

    public static final String INDEX_RESOURCE = "/automationGame/progressions/index.json";
    public static final String RESOURCE_BASE = "/automationGame/progressions";
    public static final String DEFAULT_PACK = "ore-to-orbit";

    private static Path externalDir = Path.of(System.getProperty("automationgame.progressions", "progressions"));
    private static Path savesDir = Path.of(System.getProperty("automationgame.saves", "saves"));
    private static ProgressionPack current;

    private ProgressionPacks() {}

    // -----------------------------
    // Locations
    // -----------------------------

    public static Path externalDir() {
        return externalDir;
    }

    public static void setExternalDir(Path dir) {
        externalDir = dir;
    }

    public static Path savesDir() {
        return savesDir;
    }

    public static void setSavesDir(Path dir) {
        savesDir = dir;
    }

    /** The folder where saves of {@code pack} are kept (created on demand by {@link #saveFile}). */
    public static Path savesDirOf(ProgressionPack pack) {
        return savesDir.resolve(pack.id());
    }

    /**
     * Resolves a save name typed by the player: a bare name (no separator)
     * becomes {@code <saves>/<pack>/<name>.json}; anything with a path
     * separator is used as given.
     */
    public static Path saveFile(ProgressionPack pack, String nameOrPath) {
        String s = nameOrPath.trim();
        if (pack == null || s.contains("/") || s.contains("\\")) return Path.of(s);
        if (!s.endsWith(".json")) s += ".json";
        return savesDirOf(pack).resolve(s);
    }

    /** Save files of a pack, newest first. */
    public static List<Path> listSaves(ProgressionPack pack) {
        Path dir = savesDirOf(pack);
        if (!Files.isDirectory(dir)) return List.of();
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(p -> p.toString().endsWith(".json"))
                    .sorted((a, b) -> {
                        try {
                            return Files.getLastModifiedTime(b).compareTo(Files.getLastModifiedTime(a));
                        } catch (IOException e) {
                            return a.compareTo(b);
                        }
                    })
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    // -----------------------------
    // Discovery
    // -----------------------------

    /** Packs inside the jar, in index order. */
    public static List<ProgressionPack> bundled() {
        List<ProgressionPack> packs = new ArrayList<>();
        try (InputStream in = ProgressionPacks.class.getResourceAsStream(INDEX_RESOURCE)) {
            if (in == null) return packs;
            JsonObject index = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray ids = index.getAsJsonArray("progressions");
            for (JsonElement e : ids) {
                String id = e.getAsString();
                String base = RESOURCE_BASE + "/" + id;
                try (InputStream meta = ProgressionPacks.class.getResourceAsStream(base + "/" + ProgressionPack.META_FILE)) {
                    if (meta == null) continue;
                    JsonObject m = JsonParser.parseReader(new InputStreamReader(meta, StandardCharsets.UTF_8)).getAsJsonObject();
                    packs.add(ProgressionPack.bundled(id, str(m, "name"), str(m, "description"), str(m, "author"),
                            str(m, "version"), base));
                }
            }
        } catch (IOException | RuntimeException e) {
            // a broken index just means no bundled packs
        }
        return packs;
    }

    /** Packs in the external progressions directory, sorted by id. */
    public static List<ProgressionPack> external() {
        return externalIn(externalDir);
    }

    public static List<ProgressionPack> externalIn(Path dir) {
        List<ProgressionPack> packs = new ArrayList<>();
        if (dir == null || !Files.isDirectory(dir)) return packs;
        try (Stream<Path> dirs = Files.list(dir)) {
            for (Path sub : dirs.sorted().toList()) {
                ProgressionPack p = readExternal(sub);
                if (p != null) packs.add(p);
            }
        } catch (IOException e) {
            // unreadable directory: no external packs
        }
        return packs;
    }

    /** Reads one external pack folder, or {@code null} if it is not a pack. */
    public static ProgressionPack readExternal(Path folder) {
        Path meta = folder.resolve(ProgressionPack.META_FILE);
        if (!Files.isDirectory(folder) || !Files.isRegularFile(meta)) return null;
        try (Reader r = Files.newBufferedReader(meta, StandardCharsets.UTF_8)) {
            JsonObject m = JsonParser.parseReader(r).getAsJsonObject();
            String id = m.has("id") ? m.get("id").getAsString() : folder.getFileName().toString();
            return ProgressionPack.external(id, str(m, "name"), str(m, "description"), str(m, "author"),
                    str(m, "version"), folder);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** All packs: bundled ones, with external packs of the same id replacing them, then the other external ones. */
    public static List<ProgressionPack> all() {
        Map<String, ProgressionPack> byId = new LinkedHashMap<>();
        for (ProgressionPack p : bundled()) byId.put(p.id(), p);
        for (ProgressionPack p : external()) byId.put(p.id(), p);
        return List.copyOf(byId.values());
    }

    public static ProgressionPack get(String id) {
        for (ProgressionPack p : all()) {
            if (p.id().equals(id)) return p;
        }
        return null;
    }

    // -----------------------------
    // Loading
    // -----------------------------

    /** The pack whose content is loaded, or {@code null}. */
    public static ProgressionPack current() {
        return current;
    }

    /** Replaces the loaded content with the pack's. */
    public static void load(ProgressionPack pack) throws ContentLoader.ContentException {
        ContentLoader.clearAll();
        current = null;
        ContentLoader.loadPack(pack);
        current = pack;
    }

    /** Loads the pack with {@code id}; throws if unknown. */
    public static ProgressionPack load(String id) throws ContentLoader.ContentException {
        ProgressionPack pack = get(id);
        if (pack == null) {
            throw new ContentLoader.ContentException("Unknown progression '" + id + "'. Available: "
                    + all().stream().map(ProgressionPack::id).toList());
        }
        load(pack);
        return pack;
    }

    static void setCurrent(ProgressionPack pack) {
        current = pack;
    }

    private static String str(JsonObject o, String field) {
        return o.has(field) && !o.get(field).isJsonNull() ? o.get(field).getAsString() : "";
    }
}
