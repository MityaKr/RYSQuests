package works.repka.rysquests.tools;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;
import works.repka.rysquests.client.layout.CanvasLayout;
import works.repka.rysquests.client.layout.MapBook;
import works.repka.rysquests.data.BookLayout;
import works.repka.rysquests.data.BookParser;
import works.repka.rysquests.data.BookReport;
import works.repka.rysquests.data.BookValidator;
import works.repka.rysquests.data.Chapter;
import works.repka.rysquests.data.MapForms;
import works.repka.rysquests.data.QuestBook;
import works.repka.rysquests.data.TestBooks;
import works.repka.rysquests.editor.EditorFiles;

/**
 * Signs a {@code layout.json} that a pack's generator or its author wrote: reads the book beside it as the server does, checks
 * that the file holds the whole map and puts the book's layout hash into it. Without the right hash the mod never takes the file.
 * Test code only: it is run by {@code gradlew stampLayout -Pbook=<folder>} and never goes into the mod's jar.
 */
public final class LayoutStamp {
    /** Nodes closer than this, in canvas units, overlap on the map. */
    public static final double MIN_GAP = 11;
    private static final Pattern HASH = Pattern.compile("\"hash\"\\s*:\\s*\"[^\"]*\"");
    private static final int SHOWN = 40;

    private LayoutStamp() {
    }

    /**
     * What the check found.
     *
     * @param missing what keeps the mod from taking the file: the stamp is refused
     * @param warnings what the mod passes over, said all the same
     */
    public record Check(List<String> missing, List<String> warnings) {
        public boolean whole() {
            return missing.isEmpty();
        }
    }

    /** The book as the server links it, every item taken to exist, item components left out (the pack's mods are absent here). */
    public static BookValidator.Result read(Path rysquests) throws IOException {
        Map<ResourceLocation, JsonElement> files = TestBooks.folder(rysquests, namespace(rysquests));
        files.values().forEach(LayoutStamp::stripComponents);
        return BookValidator.validate(BookParser.parse(files, JsonOps.INSTANCE), id -> true, JsonOps.INSTANCE);
    }

    /** The namespace of {@code data/<namespace>/rysquests}, else {@code book}. */
    static String namespace(Path rysquests) {
        Path parent = rysquests.toAbsolutePath().getParent();
        return rysquests.getFileName().toString().equals("rysquests") && parent != null ? parent.getFileName().toString() : "book";
    }

    /** Whether the layout holds the whole map of the book, and what it holds that the mod passes over. */
    public static Check check(QuestBook book, BookLayout layout) {
        List<String> missing = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        var expected = MapForms.choose(book).form();
        if (layout.form() != expected) {
            missing.add("form: the file says \"" + layout.form().getSerializedName() + "\", the book is drawn as \"" + expected.getSerializedName() + "\"");
        }
        MapBook map = MapBook.of(book);
        List<String> noNode = new ArrayList<>();
        for (MapBook.Q quest : map.quests()) {
            if (!layout.nodes().containsKey(quest.id().toString())) {
                noNode.add(quest.id().toString());
            }
        }
        list(missing, "no node for quest", noNode);
        List<String> noRegion = new ArrayList<>();
        List<String> noLabel = new ArrayList<>();
        for (MapBook.Chap chapter : map.chapters()) {
            List<Float> region = layout.decor().regions().get(chapter.id().toString());
            if (region == null || !regionWhole(region)) {
                noRegion.add(chapter.id().toString());
            }
            List<Float> label = layout.decor().labels().get(chapter.id().toString());
            if (label == null || label.size() < 3) {
                noLabel.add(chapter.id().toString());
            }
        }
        list(missing, "no region for chapter", noRegion);
        list(missing, "no label for chapter", noLabel);
        List<String> close = new ArrayList<>();
        List<MapBook.Q> placed = map.quests().stream().filter(q -> layout.nodes().containsKey(q.id().toString())).toList();
        for (int i = 0; i < placed.size(); i++) {
            BookLayout.Point a = layout.nodes().get(placed.get(i).id().toString());
            for (int j = i + 1; j < placed.size(); j++) {
                BookLayout.Point b = layout.nodes().get(placed.get(j).id().toString());
                double d = Math.hypot(a.x() - b.x(), a.y() - b.y());
                if (d < MIN_GAP) {
                    close.add(placed.get(i).id() + " and " + placed.get(j).id() + String.format(java.util.Locale.ROOT, " (%.1f)", d));
                }
            }
        }
        list(missing, "nodes closer than " + (int) MIN_GAP, close);
        // what the mod only passes over
        List<String> extra = new ArrayList<>();
        for (String id : layout.nodes().keySet()) {
            ResourceLocation quest = ResourceLocation.tryParse(id);
            if (quest == null || map.quest(quest) < 0) {
                extra.add(id);
            }
        }
        list(warnings, "node of a quest not on the map", extra);
        List<String> badMains = layout.decor().mains().stream().filter(id -> ResourceLocation.tryParse(id) == null || map.quest(ResourceLocation.tryParse(id)) < 0).toList();
        list(warnings, "main quest not on the map", badMains);
        int chapters = map.chapters().size();
        List<String> badRows = new ArrayList<>();
        for (List<Float> row : layout.decor().frames()) {
            if (row.size() < 5 || !inRange(row.get(0), chapters)) {
                badRows.add("frame " + row);
            }
        }
        for (List<Float> row : layout.decor().buses()) {
            if (row.size() < 2 || !inRange(row.get(0), chapters)) {
                badRows.add("bus " + row);
            }
        }
        for (BookLayout.Road road : layout.decor().roads()) {
            ResourceLocation from = ResourceLocation.tryParse(road.from());
            ResourceLocation to = ResourceLocation.tryParse(road.to());
            int a = from == null ? -1 : map.quest(from);
            int b = to == null ? -1 : map.quest(to);
            if (a < 0 || b < 0 || map.edges().stream().noneMatch(edge -> edge.from() == a && edge.to() == b)) {
                badRows.add("road " + road.from() + " -> " + road.to());
            }
        }
        for (List<Float> row : layout.decor().captions()) {
            if (row.size() < 4 || !inRange(row.get(0), chapters)) {
                badRows.add("caption " + row);
                continue;
            }
            Chapter chapter = book.chapters().get(map.chapters().get(Math.round(row.get(0))).id());
            if (chapter == null || !inRange(row.get(1), chapter.groups().size())) {
                badRows.add("caption of a group the chapter lacks " + row);
            }
        }
        for (List<Float> row : layout.decor().lines()) {
            if (row.size() < 6 || row.size() % 2 != 0 || BookLayout.LineStyle.of(Math.round(row.get(0))) == null) {
                badRows.add("line " + row.subList(0, Math.min(row.size(), 4)) + (row.size() > 4 ? "..." : ""));
            }
        }
        for (List<Float> row : layout.decor().wheels()) {
            if (row.size() < 3 || !inRange(row.get(2), chapters)) {
                badRows.add("wheel " + row);
            }
        }
        list(warnings, "row passed over", badRows);
        return new Check(missing, warnings);
    }

    private static boolean regionWhole(List<Float> region) {
        if (region.isEmpty()) {
            return false;
        }
        return switch (Math.round(region.getFirst())) {
            case 0 -> region.size() >= 5;
            case 1, 2 -> region.size() >= 4;
            default -> false;
        };
    }

    private static boolean inRange(float v, int size) {
        int i = Math.round(v);
        return i == v && i >= 0 && i < size;
    }

    private static void list(List<String> out, String what, List<String> items) {
        if (items.isEmpty()) {
            return;
        }
        String shown = String.join(", ", items.subList(0, Math.min(SHOWN, items.size())));
        out.add(what + " (" + items.size() + "): " + shown + (items.size() > SHOWN ? ", ..." : ""));
    }

    /**
     * Stamps the {@code layout.json} of a {@code rysquests} folder in place.
     *
     * @return the report printed for the user
     * @throws IllegalStateException with the list of what is missing when the file does not hold the whole map
     */
    public static String stamp(Path rysquests) throws IOException {
        Path file = rysquests.resolve("layout.json");
        if (!Files.isRegularFile(rysquests.resolve("book.json"))) {
            throw new IllegalStateException("no book.json in " + rysquests);
        }
        if (!Files.isRegularFile(file)) {
            throw new IllegalStateException("no layout.json in " + rysquests);
        }
        String text = Files.readString(file, StandardCharsets.UTF_8);
        JsonObject json = JsonParser.parseString(text).getAsJsonObject();
        if (!json.has("hash")) {
            json.addProperty("hash", "");
        }
        BookLayout layout = BookLayout.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(error -> new IllegalStateException("layout.json does not read: " + error));
        BookValidator.Result result = read(rysquests);
        QuestBook book = result.book();
        StringBuilder report = new StringBuilder();
        List<BookReport.Issue> errors = result.report().issues().stream().filter(issue -> issue.severity() == BookReport.Severity.ERROR).toList();
        if (!errors.isEmpty()) {
            report.append("the book has ").append(errors.size()).append(" error(s), the first: ").append(errors.getFirst()).append('\n');
        }
        Check check = check(book, layout);
        check.warnings().forEach(warning -> report.append("warning: ").append(warning).append('\n'));
        if (!check.whole()) {
            throw new IllegalStateException(report + "layout.json is not whole, not stamped:\n  " + String.join("\n  ", check.missing()));
        }
        String hash = book.layoutHash();
        BookLayout signed = new BookLayout(layout.form(), hash, layout.nodes(), layout.areas(), layout.decor());
        MapBook map = MapBook.of(book);
        CanvasLayout read = CanvasLayout.fromBaked(map, signed);
        if (read == null || book.withLayout(Optional.of(signed)).freshLayout().isEmpty()) {
            throw new IllegalStateException(report + "the mod would not take the stamped file");
        }
        Matcher matcher = HASH.matcher(text);
        String out = matcher.find() ? text.substring(0, matcher.start()) + "\"hash\": \"" + hash + "\"" + text.substring(matcher.end()) : EditorFiles.layoutText(signed);
        Files.writeString(file, out, StandardCharsets.UTF_8);
        long mains = java.util.stream.IntStream.range(0, read.kind.length).filter(read::hub).count();
        report.append(String.format("stamped %s: form %s, %d quests in %d chapters, %d main tiles, %d frames, %d captions, %d lines, %d words, %d trunk rows, %d roads, hash %s",
                file, signed.form().getSerializedName(), map.quests().size(), map.chapters().size(), mains, read.extras.frames().size(), read.extras.captions().size(),
                read.extras.lines().size(), read.extras.notes().size(), read.extras.buses().size(), read.extras.roads().size(), hash));
        return report.toString();
    }

    private static void stripComponents(JsonElement element) {
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            object.remove("components");
            object.remove("nbt");
            object.entrySet().forEach(entry -> stripComponents(entry.getValue()));
        } else if (element.isJsonArray()) {
            element.getAsJsonArray().forEach(LayoutStamp::stripComponents);
        }
    }
}
