package works.repka.rysquests.progress;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.rysquests.RYSQuests;

/**
 * Copies of {@code data/rysquests_progress.dat} in {@code data/rysquests_copies} (ADR-77), whole files the game reads when put in its
 * place: one before the first start with another version of the mod, one before a changed book touches the progress, one before
 * migrations and imports. The last three of each kind stay, and the earliest of the last day. A folder of their own, because RYSCore
 * copies every {@code data/rys*.dat} when a player moves to another UUID.
 */
public final class ProgressCopies {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProgressCopies.class);
    static final int KEPT = 3;
    static final String UPDATE = "before-update";
    static final String BOOK = "before-book";
    static final String MIGRATION = "before-migration";
    static final String FOLDER = "rysquests_copies";
    private static final Session SESSION = new Session();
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
        gather(file);
        if (Files.isRegularFile(file)) {
            write(file, UPDATE, version, temporary -> Files.copy(file, temporary, StandardCopyOption.REPLACE_EXISTING));
        }
        store.setWrittenBy(version);
    }

    /**
     * The book changed ids or lists that players have progress in: the store as it is now, written off the main thread. An author who
     * saves the book again and again is one session with one copy, the one from before all of it.
     */
    static void beforeBook(MinecraftServer server) {
        if (!SESSION.starts(System.currentTimeMillis())) {
            return;
        }
        CompoundTag root = ProgressStore.get(server).fileTag(server.registryAccess());
        Path file = ProgressStore.file(server);
        String version = version();
        Util.ioPool().execute(() -> write(file, BOOK, version, temporary -> NbtIo.writeCompressed(root, temporary)));
    }

    /** Migrations or an import are about to replace or add records: written here and now, before they do. */
    public static void beforeMigration(MinecraftServer server) {
        CompoundTag root = ProgressStore.get(server).fileTag(server.registryAccess());
        write(ProgressStore.file(server), MIGRATION, version(), temporary -> NbtIo.writeCompressed(root, temporary));
    }

    /** Another run of the server, or another world in single player, is another session. */
    static void forgetSession() {
        SESSION.last = 0;
    }

    private static String version() {
        return ModList.get().getModContainerById(RYSQuests.MODID).map(mod -> mod.getModInfo().getVersion().toString()).orElse("");
    }

    /** Changes of the book with no more than an hour between them. */
    static final class Session {
        static final long PAUSE = 60 * 60 * 1000L;
        private long last;

        /** Notes a change. @return whether it is the first of its session */
        boolean starts(long now) {
            boolean first = last == 0 || now - last > PAUSE;
            last = now;
            return first;
        }
    }

    /** Copies that versions before 0.2.43 left beside the file go to the folder; nothing is removed. */
    static void gather(Path file) {
        Pattern old = Pattern.compile(Pattern.quote(name(file)) + "\\.(backup-\\d+|before-(update|book)-\\d{8}-.*)\\.dat");
        if (!Files.isDirectory(file.getParent())) {
            return;
        }
        try (Stream<Path> files = Files.list(file.getParent())) {
            for (Path copy : files.filter(path -> old.matcher(path.getFileName().toString()).matches()).toList()) {
                Files.createDirectories(folder(file));
                Files.move(copy, folder(file).resolve(copy.getFileName()));
            }
        } catch (IOException e) {
            LOGGER.warn("Could not move old copies of quest progress to {}", folder(file), e);
        }
    }

    private static Path folder(Path file) {
        return file.resolveSibling(FOLDER);
    }

    interface Writer {
        void write(Path temporary) throws IOException;
    }

    /** Whole or not at all: written under another name first. */
    static void write(Path file, String kind, String version, Writer writer) {
        String plain = version.replaceAll("[^A-Za-z0-9.+_-]", "_");
        Path copy = folder(file).resolve(prefix(file, kind) + LocalDateTime.now().format(STAMP) + "-v" + plain + ".dat");
        Path temporary = copy.resolveSibling(copy.getFileName() + ".tmp");
        try {
            Files.createDirectories(folder(file));
            writer.write(temporary);
            replace(temporary, copy);
            LOGGER.info("Quest progress copied to {}/{}", FOLDER, copy.getFileName());
            prune(file, kind, LocalDateTime.now());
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

    private static String name(Path file) {
        String name = file.getFileName().toString();
        return name.substring(0, name.length() - ".dat".length());
    }

    private static String prefix(Path file, String kind) {
        return name(file) + '.' + kind + '-';
    }

    /** Only files this class named are ever removed; the stamp in the name puts them in order. */
    static void prune(Path file, String kind, LocalDateTime now) throws IOException {
        Pattern own = Pattern.compile(Pattern.quote(prefix(file, kind)) + "(\\d{8}-\\d{6}-\\d{3})-v.*\\.dat");
        TreeMap<String, Path> copies = new TreeMap<>();
        try (Stream<Path> files = Files.list(folder(file))) {
            files.forEach(path -> {
                Matcher matcher = own.matcher(path.getFileName().toString());
                if (matcher.matches()) {
                    copies.put(matcher.group(1) + path.getFileName(), path);
                }
            });
        }
        // How things stood before a day of trying outlives all the tries.
        String first = copies.ceilingKey(now.minusDays(1).format(STAMP));
        List<String> keys = List.copyOf(copies.keySet());
        for (String key : keys.subList(0, Math.max(0, keys.size() - KEPT))) {
            if (!key.equals(first)) {
                Files.deleteIfExists(copies.get(key));
            }
        }
    }
}
