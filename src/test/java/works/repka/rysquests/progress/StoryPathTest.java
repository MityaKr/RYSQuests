package works.repka.rysquests.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import works.repka.rysquests.client.screen.ChapterOrder;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.QuestBook;
import works.repka.rysquests.data.TestBooks;

/** The story's step (ADR-72): what the list of the book means, what counts as passed, and what is never put on the screen. */
class StoryPathTest {
    private final Map<ResourceLocation, QuestProgress> done = new HashMap<>();
    private final Set<ResourceLocation> secret = new HashSet<>();

    private static ResourceLocation id(String path) {
        return ResourceLocation.parse("t:" + path);
    }

    private static void quest(Map<ResourceLocation, JsonElement> files, String chapter, String name, String more) {
        files.put(id("chapters/" + chapter + "/" + name), TestBooks.json(
                "{\"id\": \"t:" + chapter + "/" + name + "\", \"title\": \"" + name + "\", \"tasks\": [ {\"type\": \"rysquests:checkbox\"} ]" + more + "}"));
    }

    private static QuestBook book(String hud) {
        Map<ResourceLocation, JsonElement> files = new HashMap<>();
        files.put(id("book"), TestBooks.json("{" + hud + "}"));
        files.put(id("chapters/start/_chapter"), TestBooks.json("{\"id\": \"t:start\", \"title\": \"Start\"}"));
        files.put(id("chapters/later/_chapter"), TestBooks.json("{\"id\": \"t:later\", \"title\": \"Later\"}"));
        quest(files, "start", "z_first", "");
        quest(files, "start", "side", ", \"optional\": true");
        quest(files, "start", "second", ", \"requires\": [\"t:start/z_first\"]");
        quest(files, "start", "a_third", ", \"requires\": [\"t:start/second\"]");
        quest(files, "start", "draft", ", \"draft\": true");
        quest(files, "later", "walk", ", \"requires\": [\"t:start/a_third\"], \"optional\": true");
        quest(files, "later", "end", ", \"requires\": [\"t:start/a_third\"]");
        return TestBooks.book(files);
    }

    private static List<String> names(List<Quest> quests) {
        return quests.stream().map(quest -> quest.id().getPath()).toList();
    }

    private static List<Quest> steps(QuestBook book) {
        return StoryPath.steps(book, chapter -> ChapterOrder.of(book, chapter));
    }

    private void finish(String... quests) {
        for (String quest : quests) {
            done.put(id(quest), new QuestProgress(List.of(1), 1, List.of()));
        }
    }

    private Optional<String> current(QuestBook book) {
        Predicate<Quest> open = quest -> {
            QuestStatus status = QuestLogic.status(quest, key -> done.getOrDefault(key, QuestProgress.EMPTY));
            return (status == QuestStatus.AVAILABLE || status == QuestStatus.IN_PROGRESS) && !secret.contains(quest.id());
        };
        return StoryPath.current(steps(book), key -> done.getOrDefault(key, QuestProgress.EMPTY), open).map(quest -> quest.id().getPath());
    }

    @Test
    void aBookWithoutTheFieldHasNoStory() {
        QuestBook old = book("\"hud\": {\"max_pinned\": 3}");
        assertEquals(List.of(), steps(old));
        assertEquals(Optional.empty(), current(old));
        assertEquals(List.of(), steps(book("\"title\": \"no hud at all\"")));
    }

    @Test
    void aChapterStandsForItsMainQuestsInTheirOrder() {
        assertEquals(List.of("start/z_first", "start/second", "start/a_third", "later/end"), names(steps(book("\"hud\": {\"story\": [\"t:start\", \"t:later\"]}"))));
        assertEquals(List.of("start/side", "start/z_first", "start/second", "start/a_third"),
                names(steps(book("\"hud\": {\"story\": [\"t:start/side\", \"t:start/z_first\", \"t:nothing\", \"t:start/draft\", \"t:start\"]}"))),
                "a quest is named once, an unknown name and a draft are left out, a side quest counts when named itself");
    }

    @Test
    void oneStepAfterAnother() {
        QuestBook book = book("\"hud\": {\"story\": [\"t:start\", \"t:later/walk\", \"t:later/end\"]}");
        assertEquals(Optional.of("start/z_first"), current(book));
        finish("start/z_first");
        assertEquals(Optional.of("start/second"), current(book));
        finish("start/second", "start/a_third");
        assertEquals(Optional.of("later/walk"), current(book), "a side quest is offered like any step");
        finish("later/end");
        assertEquals(Optional.empty(), current(book), "the player went on without the side quest: the story is over");
    }

    @Test
    void aLateComerStandsWhereTheTeamDoes() {
        QuestBook book = book("\"hud\": {\"story\": [\"t:start\", \"t:later\"]}");
        finish("start/z_first", "start/second");
        assertEquals(Optional.of("start/a_third"), current(book));
        done.remove(id("start/z_first"));
        assertEquals(Optional.of("start/z_first"), current(book), "a reset step comes back");
        done.clear();
        assertEquals(Optional.of("start/z_first"), current(book));
    }

    @Test
    void lockedAndSecretStepsAreNeverShown() {
        QuestBook book = book("\"hud\": {\"story\": [\"t:start/second\", \"t:start/z_first\"]}");
        assertEquals(Optional.of("start/z_first"), current(book), "a locked step does not hold the chain up");
        secret.add(id("start/z_first"));
        assertEquals(Optional.empty(), current(book), "nothing can be done: nothing is shown");
    }

    @Test
    void theChoiceOfThePlayerIsKept() {
        UUID player = new UUID(1, 2);
        ProgressStore store = new ProgressStore();
        assertFalse(store.storyOff(player));
        assertFalse(store.save(new CompoundTag(), null).contains("story_off"), "nothing is written for books without a story");
        store.setStoryOff(player, true);
        ProgressStore loaded = ProgressStore.load(store.save(new CompoundTag(), null), null);
        assertTrue(loaded.storyOff(player));
        assertFalse(loaded.storyOff(new UUID(3, 4)));
        loaded.setStoryOff(player, false);
        assertFalse(ProgressStore.load(loaded.save(new CompoundTag(), null), null).storyOff(player));
    }
}
