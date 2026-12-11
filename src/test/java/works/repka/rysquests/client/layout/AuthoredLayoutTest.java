package works.repka.rysquests.client.layout;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import works.repka.rysquests.data.BookLayout;
import works.repka.rysquests.data.BookValidator;
import works.repka.rysquests.data.MapForm;
import works.repka.rysquests.data.MapForms;
import works.repka.rysquests.data.QuestBook;
import works.repka.rysquests.data.TestBooks;
import works.repka.rysquests.editor.EditorFiles;
import works.repka.rysquests.tools.LayoutStamp;

/**
 * The form {@code authored} (plan of the Engine of Destruction's book, stage 1): a book drawn only from its own {@code layout.json},
 * with the main tiles, frames, captions, lines and words of the file; without a fresh file it falls back to the automatic form.
 * The stamp tool signs such a file and refuses one that does not hold the whole map.
 */
class AuthoredLayoutTest {
    @TempDir
    Path root;

    private static final String CHECKBOX = "\"tasks\":[{\"type\":\"rysquests:checkbox\"}]";

    /** Two chapters of two epochs; the first has two groups, the second ends in a milestone. */
    private Path book(boolean authored) throws IOException {
        Path folder = root.resolve("data/t/rysquests");
        write(folder.resolve("book.json"), "{\"title\":\"book.t.title\"" + (authored ? ",\"map_form\":\"authored\"" : "")
                + ",\"epochs\":[{\"title\":\"e1\"},{\"title\":\"e2\"}],\"chapter_order\":[\"t:c1\",\"t:c2\"]}");
        write(folder.resolve("chapters/c1/_chapter.json"), "{\"id\":\"t:c1\",\"title\":\"c1\",\"epoch\":1,"
                + "\"groups\":[{\"id\":\"acid\",\"title\":\"Acids\"},{\"id\":\"reactor\",\"title\":\"Reactor\"}]}");
        write(folder.resolve("chapters/c1/a.json"), "{\"id\":\"t:c1/a\",\"title\":\"a\",\"group\":\"acid\"," + CHECKBOX + "}");
        write(folder.resolve("chapters/c1/b.json"), "{\"id\":\"t:c1/b\",\"title\":\"b\",\"group\":\"acid\",\"requires\":[\"t:c1/a\"]," + CHECKBOX + "}");
        write(folder.resolve("chapters/c1/c.json"), "{\"id\":\"t:c1/c\",\"title\":\"c\",\"group\":\"reactor\",\"requires\":[\"t:c1/b\"]," + CHECKBOX + "}");
        write(folder.resolve("chapters/c2/_chapter.json"), "{\"id\":\"t:c2\",\"title\":\"c2\",\"epoch\":2}");
        write(folder.resolve("chapters/c2/d.json"), "{\"id\":\"t:c2/d\",\"title\":\"d\",\"requires\":[\"t:c1/c\"]," + CHECKBOX + "}");
        write(folder.resolve("chapters/c2/e.json"), "{\"id\":\"t:c2/e\",\"title\":\"e\",\"requires\":[\"t:c2/d\"],\"milestone\":true," + CHECKBOX + "}");
        return folder;
    }

    /** A whole authored file, as stage 2's generator writes it: every new part once, the hash left for the stamp. */
    private static final String LAYOUT = """
            {
              "form": "authored",
              "hash": "",
              "nodes": {
                "t:c1/a": [0, 0], "t:c1/b": [30, 0], "t:c1/c": [60, -30],
                "t:c2/d": [140, 0], "t:c2/e": [170, 0]
              },
              "decor": {
                "regions": {"t:c1": [0, -20, -60, 110, 90], "t:c2": [0, 115, -20, 80, 50]},
                "labels": {"t:c1": [-10, -50, 100], "t:c2": [125, -30, 70]},
                "wheels": [[60, -30, 0, 12]],
                "turns": [[90, 0, 115, 0]],
                "mains": ["t:c1/c", "t:c2/d", "t:nowhere"],
                "frames": [[0, -12, -12, 54, 24, 0], [0, 48, -42, 24, 24, 1], [7, 0, 0, 1, 1, 0]],
                "captions": [[0, 0, -12, -18], [0, 1, 48, -48]],
                "lines": [[2, 6, -10, 0, 180, 0], [1, 0.4, 100, -50, 100, 30], [3, 0.4, 105, -50, 110, -40, 105, -30], [4, 0.3, 60, -30, 140, 0], [0, 0.2, 0, 10, 30, 10]],
                "texts": [
                  {"at": [40, -70], "key": "book.t.belt1", "kind": "belt"},
                  {"at": [100, -56], "key": "book.t.breach", "kind": "wall"},
                  {"at": [20, 20], "key": "book.t.note"}
                ],
                "buses": [[0, 0], [1, 0], [9, 5]],
                "roads": [
                  {"from": "t:c1/a", "to": "t:c1/b", "via": [0, 12.5, 30, 12.5]},
                  {"from": "t:c1/b", "to": "t:c1/c", "hidden": true},
                  {"from": "t:c1/a", "to": "t:gone"}
                ]
              }
            }
            """;

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    @Test
    void anAuthoredBookWithItsStampedFileIsDrawnFromIt() throws IOException {
        Path folder = book(true);
        write(folder.resolve("layout.json"), LAYOUT);
        String report = LayoutStamp.stamp(folder);
        assertTrue(report.contains("stamped"), report);
        assertTrue(report.contains("main quest not on the map (1): t:nowhere"), "a main quest off the map is said, not refused: " + report);
        assertTrue(report.contains("frame [7.0"), "a frame of a chapter not on the map is said: " + report);
        String stamped = Files.readString(folder.resolve("layout.json"));
        assertTrue(stamped.contains("\"t:c1/a\": [0, 0], \"t:c1/b\": [30, 0]"), "the stamp only puts the hash in, the rest stays as written");

        BookValidator.Result result = LayoutStamp.read(folder);
        QuestBook book = result.book();
        assertTrue(result.report().issues().stream().noneMatch(issue -> issue.code().equals("layout_stale")), "fresh after the stamp");
        assertEquals(MapForm.AUTHORED, MapForms.choose(book).form());
        MapBook map = MapBook.of(book);
        CanvasLayout layout = CanvasLayout.authored(book, map);
        assertNotNull(layout, "the authored map is read from the file");
        assertEquals(MapForm.AUTHORED, layout.form);
        assertEquals(30, layout.x[map.quest(ResourceLocation.parse("t:c1/b"))]);
        assertTrue(layout.hub(map.quest(ResourceLocation.parse("t:c1/c"))), "main tiles come from mains");
        assertTrue(layout.hub(map.quest(ResourceLocation.parse("t:c2/d"))));
        assertFalse(layout.hub(map.quest(ResourceLocation.parse("t:c1/a"))), "a quest not in mains is no main tile, whatever the wheels would say");
        assertTrue(layout.milestone(map.quest(ResourceLocation.parse("t:c2/e"))), "milestones still come from the book");
        assertEquals(2, layout.extras.frames().size(), "the frame of a chapter not on the map is left out");
        assertTrue(layout.extras.frames().get(1).dashed());
        assertEquals(2, layout.extras.captions().size());
        assertEquals(1, layout.extras.captions().get(1).group());
        assertEquals(5, layout.extras.lines().size());
        assertEquals(List.of(BookLayout.LineStyle.RIBBON, BookLayout.LineStyle.WALL, BookLayout.LineStyle.FAULT, BookLayout.LineStyle.BELT, BookLayout.LineStyle.THIN),
                layout.extras.lines().stream().map(CanvasLayout.Line::style).toList());
        assertEquals(3, layout.extras.notes().size());
        assertEquals(BookLayout.NoteKind.NOTE, layout.extras.notes().get(2).kind(), "a word without a kind is a note");
        assertEquals(1, layout.rings.size());
        assertEquals(1, layout.turns.size());
        assertEquals(2, layout.extras.buses().size(), "the trunk row of a chapter not on the map is left out");
        assertEquals(1, layout.extras.busesOf(0).length);
        assertEquals(0, layout.extras.busesOf(5).length);
        assertEquals(2, layout.extras.roads().size(), "a road to a quest not on the map is left out");
        assertEquals(List.of(0f, 12.5f, 30f, 12.5f), layout.extras.roads().get(0).via());
        assertTrue(layout.extras.roads().get(1).hidden());
        assertTrue(report.contains("road t:c1/a -> t:gone"), "a road no dependency draws is said: " + report);
        assertTrue(report.contains("bus [9.0"), "a trunk row of a chapter not on the map is said: " + report);

        // what an operator's client keeps and sends is the same canvas again
        BookLayout baked = layout.toBaked(map);
        assertTrue(layout.sameAs(CanvasLayout.fromBaked(map, baked)), "toBaked and fromBaked keep every part");
        BookLayout reread = BookLayout.CODEC.parse(JsonOps.INSTANCE, TestBooks.json(EditorFiles.layoutText(baked))).getOrThrow();
        assertTrue(layout.sameAs(CanvasLayout.fromBaked(map, reread)), "the writer keeps every part: " + EditorFiles.layoutText(baked));
    }

    @Test
    void aRoadToTheTrunkRunsAlongItsRow() {
        float[] rows = {0, 80};
        assertArrayEquals(new float[] {30, 0}, CanvasLayout.elbow(rows, 30, -40, 100, 0), "from a workshop down to the row, then along it");
        assertArrayEquals(new float[] {60, 80}, CanvasLayout.elbow(rows, 10, 80, 60, 120), "from the second row along it, then out to the workshop");
        assertNull(CanvasLayout.elbow(rows, 0, 0, 50, 0), "along the row itself: straight");
        assertNull(CanvasLayout.elbow(rows, 0, 0, 50, 80), "from row to row: straight");
        assertNull(CanvasLayout.elbow(rows, 0, -30, 50, -50), "inside a workshop: straight");
        assertNull(CanvasLayout.elbow(rows, 20, -30, 20, 0), "right over the row: straight down");
        assertNull(CanvasLayout.elbow(new float[0], 0, -30, 50, 0), "a chapter without rows: straight");
    }

    @Test
    void anAuthoredBookWithoutItsFileFallsBackToTheAutomaticForm() throws IOException {
        QuestBook book = LayoutStamp.read(book(true)).book();
        assertEquals(MapForm.AUTHORED, MapForms.choose(book).form());
        MapBook map = MapBook.of(book);
        assertNull(CanvasLayout.authored(book, map), "nothing to draw an authored map from");
        MapForm fallback = MapForms.drawable(book, MapForm.AUTHORED);
        assertEquals(MapForm.SERPENTINE, fallback, "every chapter has an epoch: the rule gives the serpentine");
        CanvasLayout laid = new LayoutEngine().lay(map, fallback);
        assertEquals(map.quests().size(), laid.x.length, "the fallback lays the whole book out");
        assertTrue(laid.extras.frames().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new LayoutEngine().lay(map, MapForm.AUTHORED), "the engine never lays an authored map out");
    }

    @Test
    void aStaleAuthoredFileFallsBackAndTheCheckSaysSo() throws IOException {
        Path folder = book(true);
        write(folder.resolve("layout.json"), LAYOUT.replace("\"hash\": \"\"", "\"hash\": \"not-this-book\""));
        BookValidator.Result result = LayoutStamp.read(folder);
        assertTrue(result.book().layout().isPresent());
        assertNull(CanvasLayout.authored(result.book(), MapBook.of(result.book())), "a stale file is not drawn");
        assertTrue(result.report().issues().stream().anyMatch(issue -> issue.code().equals("layout_stale")));
    }

    @Test
    void theStampRefusesAFileThatDoesNotHoldTheWholeMap() throws IOException {
        Path folder = book(true);
        String broken = LAYOUT.replace("\"t:c2/e\": [170, 0]", "\"t:c2/x\": [175, 0]").replace("\"t:c1/b\": [30, 0]", "\"t:c1/b\": [5, 3]")
                .replace(", \"t:c2\": [125, -30, 70]", "");
        write(folder.resolve("layout.json"), broken);
        IllegalStateException refused = assertThrows(IllegalStateException.class, () -> LayoutStamp.stamp(folder));
        assertTrue(refused.getMessage().contains("no node for quest (1): t:c2/e"), refused.getMessage());
        assertTrue(refused.getMessage().contains("no label for chapter (1): t:c2"), refused.getMessage());
        assertTrue(refused.getMessage().contains("nodes closer than 11 (1): t:c1/a and t:c1/b"), refused.getMessage());
        assertEquals(broken, Files.readString(folder.resolve("layout.json")), "a refused file is left as it was");
    }

    @Test
    void theStampRefusesAFileOfAnotherForm() throws IOException {
        Path folder = book(false);
        write(folder.resolve("layout.json"), LAYOUT);
        IllegalStateException refused = assertThrows(IllegalStateException.class, () -> LayoutStamp.stamp(folder));
        assertTrue(refused.getMessage().contains("the book is drawn as \"serpentine\""), refused.getMessage());
    }

    @Test
    void aFileOfAnEngineFormReadsAsBefore() {
        String old = """
                {"form": "serpentine", "hash": "h", "nodes": {"t:a": [1, 2]},
                 "decor": {"regions": {"t:c": [0, 0, 0, 10, 10]}, "labels": {"t:c": [1, 1, 5]}, "wheels": [], "marks": [], "arms": [], "turns": []}}
                """;
        BookLayout layout = BookLayout.CODEC.parse(JsonOps.INSTANCE, TestBooks.json(old)).getOrThrow();
        assertFalse(layout.decor().authoredParts());
        assertTrue(layout.decor().mains().isEmpty() && layout.decor().texts().isEmpty());
        String written = EditorFiles.layoutText(layout);
        assertFalse(written.contains("mains") || written.contains("frames"), "a file without the new parts is written as before: " + written);
    }
}
