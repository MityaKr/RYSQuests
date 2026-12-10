package works.repka.rysquests.tools;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * The task {@code gradlew stampLayout -Pbook=<the book's rysquests folder>}: signs its {@code layout.json} with {@link LayoutStamp}.
 * Skipped in a plain {@code gradlew test}. A file that does not hold the whole map fails the task with the list of what is missing.
 */
class StampLayout {
    @Test
    void stamp() throws Exception {
        String folder = System.getProperty("rysquests.stampBook", "");
        assumeTrue(!folder.isBlank(), "stamping is asked with gradlew stampLayout -Pbook=<folder>");
        Path path = Path.of(folder);
        if (!Files.isDirectory(path)) {
            throw new AssertionError("no folder " + path);
        }
        try {
            System.out.println(LayoutStamp.stamp(path));
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
            throw new AssertionError(e.getMessage());
        }
    }
}
