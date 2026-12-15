package automationGame;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/** File helpers for tests. */
public final class TestFiles {
    private TestFiles() {}

    public static void deleteRecursively(Path dir) throws IOException {
        if (dir == null || !Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path p : walk.sorted((a, b) -> b.compareTo(a)).toList()) Files.deleteIfExists(p);
        }
    }

    /** Copies every content file (and the metadata) of a pack into {@code dir}. */
    public static void copyPack(ProgressionPack pack, Path dir) throws IOException {
        Files.createDirectories(dir);
        for (String f : ProgressionPack.ALL_FILES) {
            if (pack.has(f)) Files.writeString(dir.resolve(f), pack.read(f), StandardCharsets.UTF_8);
        }
        Files.writeString(dir.resolve(ProgressionPack.META_FILE), pack.read(ProgressionPack.META_FILE), StandardCharsets.UTF_8);
    }
}
