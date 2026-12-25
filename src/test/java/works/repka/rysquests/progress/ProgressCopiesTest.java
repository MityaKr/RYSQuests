package works.repka.rysquests.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Copies of the saved progress before an update or a changed book: whole, three of a kind, and nobody else's file is touched. */
class ProgressCopiesTest {
    @TempDir
    Path folder;

    @BeforeAll
    static void version() {
        net.minecraft.SharedConstants.tryDetectVersion();
    }

    private Path file() {
        return folder.resolve("rysquests_progress.dat");
    }

    private List<String> names(String part) throws IOException {
        Path copies = folder.resolve(ProgressCopies.FOLDER);
        if (!Files.isDirectory(copies)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(copies)) {
            return files.map(path -> path.getFileName().toString()).filter(name -> name.contains(part)).sorted().toList();
        }
    }

    private void copy(String kind, String text) throws Exception {
        ProgressCopies.write(file(), kind, "0.2.42", temporary -> Files.writeString(temporary, text));
        Thread.sleep(2); // the stamp counts milliseconds
    }

    @Test
    void theLastThreeOfEachKindStay() throws Exception {
        Path copies = Files.createDirectories(folder.resolve(ProgressCopies.FOLDER));
        Files.writeString(copies.resolve("rysquests_progress.backup-1.dat"), "a migration's");
        Files.writeString(copies.resolve("rysquests_progress.before-update-mine.dat"), "the owner's");
        // Older than a day, so none of today's is the one from before a day of trying.
        for (int i = 0; i < 3; i++) {
            Files.writeString(copies.resolve("rysquests_progress.before-update-20200101-00000" + i + "-000-v0.2.42.dat"), "old");
        }
        for (int i = 0; i < 5; i++) {
            copy(ProgressCopies.UPDATE, "update " + i);
        }
        copy(ProgressCopies.BOOK, "book");

        List<String> updates = names("before-update-2");
        assertEquals(4, updates.size(), "the last three and the earliest of the day");
        assertEquals("update 0", Files.readString(copies.resolve(updates.getFirst())));
        assertEquals("update 2", Files.readString(copies.resolve(updates.get(1))));
        assertEquals("update 4", Files.readString(copies.resolve(updates.getLast())));
        assertTrue(updates.getLast().endsWith("-v0.2.42.dat"));
        assertEquals(1, names("before-book-").size());
        assertEquals(1, names("backup-1").size());
        assertEquals(1, names("before-update-mine").size());
        assertEquals(0, names(".tmp").size());
    }

    @Test
    void aFailedCopyLeavesTheOthersAlone() throws Exception {
        for (int i = 0; i < 3; i++) {
            copy(ProgressCopies.UPDATE, "update " + i);
        }

        ProgressCopies.write(file(), ProgressCopies.UPDATE, "0.2.42", temporary -> {
            throw new IOException("disk full");
        });

        assertEquals(3, names("before-update-").size());
    }

    @Test
    void anEveningOfEditingIsOneCopy() {
        ProgressCopies.Session session = new ProgressCopies.Session();
        long minute = 60_000;
        assertTrue(session.starts(1000));
        for (int save = 1; save <= 40; save++) {
            assertFalse(session.starts(1000 + save * 10 * minute), "still the same session");
        }
        assertTrue(session.starts(1000 + 400 * minute + 61 * minute), "came back later");
    }

    @Test
    void copiesOfEarlierVersionsLeaveTheFolderRysCoreCopies() throws Exception {
        List<String> old = List.of("rysquests_progress.backup-1766600000000.dat", "rysquests_progress.before-book-20261225-101010-123-v0.2.42.dat");
        List<String> others = List.of("rysquests_progress.dat", "rysquests_progress.backup-mine.dat", "ryscore_state.dat");
        for (String name : Stream.concat(old.stream(), others.stream()).toList()) {
            Files.writeString(folder.resolve(name), name);
        }

        ProgressCopies.gather(file());

        for (String name : old) {
            assertFalse(Files.exists(folder.resolve(name)));
            assertEquals(name, Files.readString(folder.resolve(ProgressCopies.FOLDER).resolve(name)));
        }
        for (String name : others) {
            assertTrue(Files.exists(folder.resolve(name)));
        }
    }

    @Test
    void aCopyIsReadWhenPutInPlace() throws Exception {
        ProgressStore store = new ProgressStore();
        UUID player = UUID.randomUUID();
        ResourceLocation quest = ResourceLocation.parse("t:q");
        store.put(player, Map.of(quest, new QuestProgress(List.of(1), 5, List.of(0))));
        CompoundTag root = store.fileTag(null);

        ProgressCopies.write(file(), ProgressCopies.BOOK, "0.2.42", temporary -> NbtIo.writeCompressed(root, temporary));

        CompoundTag read = NbtIo.readCompressed(folder.resolve(ProgressCopies.FOLDER).resolve(names("before-book-").getFirst()), NbtAccounter.unlimitedHeap());
        assertTrue(read.contains("DataVersion"));
        assertEquals(List.of(0), ProgressStore.load(read.getCompound("data"), null).get(player, quest).claimed());
    }
}
