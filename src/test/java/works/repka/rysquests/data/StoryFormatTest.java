package works.repka.rysquests.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import works.repka.rysquests.editor.EditorFiles;
import works.repka.rysquests.editor.QuestEdits;

/** The fields of ADR-72: {@code hud.story} of the book and {@code pointer} of a quest; old files read and are written as before. */
class StoryFormatTest {
    private static Quest quest(String more) {
        return Quest.CODEC.parse(JsonOps.INSTANCE, TestBooks.json("{\"id\": \"t:a\", \"title\": \"A\"" + more + "}")).getOrThrow();
    }

    private static JsonElement pointer(Quest quest) {
        return Quest.CODEC.encodeStart(JsonOps.INSTANCE, quest).getOrThrow().getAsJsonObject().get("pointer");
    }

    @Test
    void storyRoundTripsAndIsNotWrittenWhenAbsent() {
        BookMeta meta = BookMeta.CODEC.parse(JsonOps.INSTANCE, TestBooks.json("{\"hud\": {\"max_pinned\": 2, \"story\": [\"t:a\", \"t:start\"]}}")).getOrThrow();
        assertEquals(List.of(ResourceLocation.parse("t:a"), ResourceLocation.parse("t:start")), meta.hud().story());
        assertEquals(2, meta.hud().maxPinned());
        assertEquals(meta, BookMeta.CODEC.parse(JsonOps.INSTANCE, EditorFiles.encodeMeta(meta)).getOrThrow());
        BookMeta old = BookMeta.CODEC.parse(JsonOps.INSTANCE, TestBooks.json("{\"hud\": {\"max_pinned\": 2}}")).getOrThrow();
        assertEquals(List.of(), old.hud().story());
        JsonObject written = EditorFiles.encodeMeta(old).getAsJsonObject();
        assertFalse(written.getAsJsonObject("hud").has("story"), written.toString());
    }

    @Test
    void aPointerIsANameOrAPosition() {
        assertEquals(Optional.empty(), quest("").options().pointer());
        assertEquals(null, pointer(quest("")));

        Quest named = quest(", \"pointer\": \"mod:rock\"");
        assertEquals(PointerDef.named(ResourceLocation.parse("mod:rock")), named.options().pointer().orElseThrow());
        assertEquals("mod:rock", pointer(named).getAsString(), "a bare name is written as a name");
        assertEquals(named.options().pointer(), quest(", \"pointer\": {\"place\": \"mod:rock\"}").options().pointer());

        Quest full = quest(", \"pointer\": {\"pos\": [10, 64, -20], \"dimension\": \"minecraft:the_nether\", \"label\": \"book.t.rock\", \"radius\": 12}");
        PointerDef def = full.options().pointer().orElseThrow();
        assertEquals(List.of(10, 64, -20), def.pos().orElseThrow());
        assertEquals(12, def.radius());
        assertEquals(full.options().pointer(), Quest.CODEC.parse(JsonOps.INSTANCE, Quest.CODEC.encodeStart(JsonOps.INSTANCE, full).getOrThrow()).getOrThrow().options().pointer());
    }

    @Test
    void aBrokenPointerIsAnErrorOfItsFile() {
        for (String broken : List.of("{}", "{\"pos\": [1, 2]}", "{\"label\": \"x\"}", "{\"place\": \"mod:rock\", \"radius\": 0}")) {
            assertTrue(Quest.CODEC.parse(JsonOps.INSTANCE, TestBooks.json("{\"id\": \"t:a\", \"title\": \"A\", \"pointer\": " + broken + "}")).error().isPresent(), broken);
        }
    }

    @Test
    void theEditorKeepsThePointer() {
        Quest quest = quest(", \"pointer\": \"mod:rock\"");
        Optional<PointerDef> pointer = quest.options().pointer();
        assertEquals(pointer, QuestEdits.withHidden(quest, true).options().pointer());
        assertEquals(pointer, QuestEdits.withRepeatable(quest, true).options().pointer());
        assertEquals(pointer, QuestEdits.withArchived(quest, true).options().pointer());
        assertEquals(pointer, QuestEdits.withKind(quest, QuestEdits.Kind.SIDE).options().pointer());
        assertEquals(pointer, QuestEdits.moved(quest, 24, 24).options().pointer());
        assertEquals(pointer, quest.options().withDraft(true).withPreComplete(Optional.of(true)).pointer());
    }

    @Test
    void theCheckNamesBrokenSteps() {
        Map<ResourceLocation, JsonElement> files = new HashMap<>();
        files.put(ResourceLocation.parse("t:book"), TestBooks.json("{\"hud\": {\"story\": [\"t:start\", \"t:start/a\", \"t:start/a\", \"t:start/b\", \"t:nothing\"]}}"));
        files.put(ResourceLocation.parse("t:chapters/start/_chapter"), TestBooks.json("{\"id\": \"t:start\", \"title\": \"Start\"}"));
        files.put(ResourceLocation.parse("t:chapters/start/a"), TestBooks.json("{\"id\": \"t:start/a\", \"title\": \"A\", \"tasks\": [ {\"type\": \"rysquests:checkbox\"} ]}"));
        files.put(ResourceLocation.parse("t:chapters/start/b"), TestBooks.json("{\"id\": \"t:start/b\", \"title\": \"B\", \"draft\": true, \"tasks\": [ {\"type\": \"rysquests:checkbox\"} ]}"));
        Map<String, String> found = TestBooks.validate(files).report().issues().stream().filter(issue -> issue.code().startsWith("story_"))
                .collect(Collectors.toMap(BookReport.Issue::code, BookReport.Issue::subject));
        assertEquals(Map.of("story_twice", "t:start/a", "story_hidden", "t:start/b", "story_unknown", "t:nothing"), found);
    }
}
