package works.repka.rysquests.progress;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Copies of {@code data/rysquests_progress.dat} beside it (ADR-77), whole files the game reads when put in its place: one before the
 * first start with another version of the mod, one before a changed book touches the progress. The last three of each kind stay.
 */
public final class ProgressCopies {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProgressCopies.class);
    static final int KEPT = 3;
    static final String UPDATE = "before-update";
    static final String BOOK = "before-book";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private ProgressCopies() {
    }

    /**
     * The world was saved by another version of the mod (or by one from before 0.2.42, which left no name): the file is still as that
     * version wrote it, so it is copied byte by byte, with whatever this version would not read. Small enough for the main thread.
     */
    public static void beforeUpdate(MinecraftServer server, String version) {
        ProgressStore store = ProgressStore.get(server);
        if (store.writtenBy().equals(version)) {
            return;
        }
        Path file = ProgressStore.file(server);
        if (Files.isRegularFile(file)) {
            write(file, UPDATE, version, temporary -> Files.copy(file, temporary, StandardCopyOption.REPLACE_EXISTING));
        }
        store.setWrittenBy(version);
    }

    /** The book changed ids or lists that players have progress in: the store as it is now, written off the main thread. */
    static void beforeBook(MinecraftServer server, String version) {
        CompoundTag root = ProgressStore.get(server).fileTag(server.registryAccess());
        Path file = ProgressStore.file(server);
        Util.ioPool().execute(() -> write(file, BOOK, version, temporary -> NbtIo.writeCompressed(root, temporary)));
    }

    interface Writer {
        void write(Path temporary) throws IOException;
    }

    /** Whole or not at all: written under another name first. */
    static void write(Path file, String kind, String version, Writer writer) {
        String plain = version.replaceAll("[^A-Za-z0-9.+_-]", "_");
        Path copy = file.resolveSibling(prefix(file, kind) + LocalDateTime.now().format(STAMP) + "-v" + plain + ".dat");
        Path temporary = copy.resolveSibling(copy.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            writer.write(temporary);
            replace(temporary, copy);
            LOGGER.info("Quest progress copied to {}", copy.getFileName());
            prune(file, kind);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not copy quest progress to {}", copy, e);
        }
    }

    static void replace(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String prefix(Path file, String kind) {
        String name = file.getFileName().toString();
        return name.substring(0, name.length() - ".dat".length()) + '.' + kind + '-';
    }

    /** Only files this class named are ever removed; the stamp in the name puts them in order. */
    private static void prune(Path file, String kind) throws IOException {
        Pattern own = Pattern.compile(Pattern.quote(prefix(file, kind)) + "\\d{8}-\\d{6}-\\d{3}-v.*\\.dat");
        List<Path> copies;
        try (Stream<Path> files = Files.list(file.getParent())) {
            copies = files.filter(path -> own.matcher(path.getFileName().toString()).matches())
                    .sorted(Comparator.comparing((Path path) -> path.getFileName().toString()).reversed()).toList();
        }
        for (Path old : copies.subList(Math.min(KEPT, copies.size()), copies.size())) {
            Files.deleteIfExists(old);
        }
    }
}
