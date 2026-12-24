package works.repka.rysquests.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.google.gson.JsonElement;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import works.repka.rysquests.client.screen.ChapterOrder;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.QuestBook;
import works.repka.rysquests.data.TestBooks;

/** 0.2.37: one answer to "what now" for the whole book, step numbers that grow along it, and counts without "0 из 0". */
class OneStepTest {
    private final Map<ResourceLocation, QuestProgress> done = new HashMap<>();

    private static ResourceLocation id(String path) {
        return ResourceLocation.parse("t:" + path);
    }

    private static void quest(Map<ResourceLocation, JsonElement> files, String chapter, String name, String more) {
        files.put(id("chapters/" + chapter + "/" + name), TestBooks.json(
                "{\"id\": \"t:" + chapter + "/" + name + "\", \"title\": \"" + name + "\", \"tasks\": [ {\"type\": \"rysquests:checkbox\"} ]" + more + "}"));
    }

    /** As in the day run of 24.12: the book's own order puts the console first, the story leads to the wind. */
    private static QuestBook book(String story) {
        Map<ResourceLocation, JsonElement> files = new HashMap<>();
        files.put(id("book"), TestBooks.json("{\"chapter_order\": [\"t:bed\", \"t:kora\", \"t:wrecks\"]" + story + "}"));
        for (String chapter : List.of("bed", "kora", "wrecks")) {
            files.put(id("chapters/" + chapter + "/_chapter"), TestBooks.json("{\"id\": \"t:" + chapter + "\", \"title\": \"" + chapter + "\"}"));
        }
        quest(files, "bed", "bed", "");
        quest(files, "kora", "target", ", \"requires\": [\"t:bed/bed\"]");
        quest(files, "kora", "a_console", ", \"requires\": [\"t:kora/target\"]");
        quest(files, "kora", "b_flywheel", ", \"requires\": [\"t:kora/target\"]");
        quest(files, "kora", "z_wind", ", \"requires\": [\"t:kora/target\"]");
        quest(files, "kora", "breach", ", \"requires\": [\"t:kora/a_console\", \"t:kora/b_flywheel\", \"t:kora/z_wind\"]");
        quest(files, "wrecks", "bolt", ", \"optional\": true");
        quest(files, "wrecks", "rotor", ", \"optional\": true");
        return TestBooks.book(files);
    }

    private static final String STORY = ", \"hud\": {\"story\": [\"t:bed/bed\", \"t:kora/z_wind\", \"t:kora/b_flywheel\", \"t:kora\"]}";
    private static final List<ResourceLocation> CHAPTERS = List.of(id("bed"), id("kora"));

    private static Function<ResourceLocation, List<Quest>> chapterOrder(QuestBook book) {
        Map<ResourceLocation, List<Quest>> orders = new HashMap<>();
        return chapter -> orders.computeIfAbsent(chapter, key -> ChapterOrder.of(book, key));
    }

    private QuestProgress progress(ResourceLocation id) {
        return done.getOrDefault(id, QuestProgress.EMPTY);
    }

    private void finish(ResourceLocation id) {
        done.put(id, new QuestProgress(List.of(1), 1, List.of()));
    }

    private Optional<NextStep.Result> now(QuestBook book, List<ResourceLocation> chapters, Optional<ResourceLocation> last) {
        Predicate<Quest> open = quest -> {
            QuestStatus status = QuestLogic.status(quest, this::progress);
            return status == QuestStatus.AVAILABLE || status == QuestStatus.IN_PROGRESS;
        };
        Function<ResourceLocation, List<Quest>> order = chapterOrder(book);
        return NextStep.now(StoryPath.current(StoryPath.steps(book, order), this::progress, open), last, order, chapters, this::progress, open);
    }

    private static String name(Optional<NextStep.Result> step) {
        return step.map(result -> result.quest().id().getPath()).orElse("none");
    }

    @Test
    void theStoryAnswersBeforeTheChapterOfTheLastQuest() {
        QuestBook book = book(STORY);
        finish(id("bed/bed"));
        finish(id("kora/target"));
        assertEquals("kora/z_wind", name(now(book, CHAPTERS, Optional.of(id("kora")))));
        finish(id("kora/z_wind"));
        assertEquals("kora/b_flywheel", name(now(book, CHAPTERS, Optional.of(id("kora")))));
    }

    @Test
    void withoutAStoryTheOldRuleStands() {
        QuestBook book = book("");
        assertEquals("bed/bed", name(now(book, CHAPTERS, Optional.empty())));
        finish(id("bed/bed"));
        finish(id("kora/target"));
        Optional<NextStep.Result> step = now(book, CHAPTERS, Optional.of(id("kora")));
        assertEquals("kora/a_console", name(step), "the first open main quest of the chapter, in chapter order");
        assertTrue(step.orElseThrow().fromLast());
    }

    private static List<String> led(QuestBook book, List<ResourceLocation> chapters) {
        Function<ResourceLocation, List<Quest>> order = chapterOrder(book);
        return StoryPath.order(book, StoryPath.steps(book, order), chapters, order).stream().map(quest -> quest.id().getPath()).toList();
    }

    @Test
    void theNumbersFollowTheStoryAndTheRestComesAfter() {
        assertEquals(List.of("bed/bed", "kora/target", "kora/z_wind", "kora/b_flywheel", "kora/a_console", "kora/breach"), led(book(STORY), CHAPTERS));
    }

    /** Plays the book as it leads: every next quest of a chapter has a greater number than the ones before it. */
    private void walk(QuestBook book, List<ResourceLocation> chapters, int quests) {
        List<String> led = led(book, chapters);
        assertEquals(quests, led.size(), "every main quest has a number");
        Map<ResourceLocation, Integer> reached = new HashMap<>();
        Optional<ResourceLocation> last = Optional.empty();
        List<String> wrong = new ArrayList<>();
        for (int i = 0; i < quests * 2; i++) {
            Optional<NextStep.Result> step = now(book, chapters, last);
            if (step.isEmpty()) {
                break;
            }
            Quest quest = step.get().quest();
            int number = led.indexOf(quest.id().getPath());
            if (number >= 0 && number < reached.getOrDefault(step.get().chapter(), -1)) {
                wrong.add(quest.id() + " is " + number + " after " + reached.get(step.get().chapter()));
            }
            reached.merge(step.get().chapter(), number, Math::max);
            finish(quest.id());
            last = Optional.of(step.get().chapter());
        }
        assertEquals(List.of(), wrong);
        assertEquals(Optional.empty(), now(book, chapters, last), "the walk reaches the end of the book");
    }

    @Test
    void theNumberOfTheStepOnlyGrows() {
        walk(book(STORY), CHAPTERS, 6);
    }

    @Test
    void theNumberOfTheStepOnlyGrowsInTheBookOfEngineOfDestruction() throws Exception {
        Path folder = Path.of(System.getProperty("rysquests.eodBook", "../../modpacks/EngineOfDestruction/_work/pack/kubejs/data/eod/rysquests"));
        assumeTrue(Files.isDirectory(folder), "no book at " + folder);
        QuestBook book = TestBooks.book(TestBooks.folder(folder, "eod"));
        List<ResourceLocation> chapters = book.chapters().values().stream().filter(chapter -> chapter.isStory() && !chapter.hidden() && !chapter.offMap())
                .map(works.repka.rysquests.data.Chapter::id).toList();
        // side quests that main ones wait for are done along the way
        book.quests().values().stream().filter(quest -> quest.options().optional()).forEach(quest -> finish(quest.id()));
        long mains = book.quests().values().stream().filter(quest -> NextStep.isMain(quest) && quest.chapter().filter(chapters::contains).isPresent()).count();
        List<String> kora = led(book, chapters).stream().filter(name -> name.startsWith("kora/")).toList();
        assertTrue(kora.indexOf("kora/wind") < kora.indexOf("kora/stressometer") && kora.indexOf("kora/stressometer") < kora.indexOf("kora/console_outlet"), kora.toString());
        walk(book, chapters, (int) mains);
    }

    // --- counts ---

    private static BookCounts.Counts counts(int main, int mainDone, int side, int sideDone) {
        return new BookCounts.Counts(new BookCounts.Count(mainDone, main), new BookCounts.Count(sideDone, side));
    }

    @Test
    void aChapterOfSideQuestsCountsThem() {
        assertEquals(Optional.of(new BookCounts.Count(1, 9)), counts(0, 0, 9, 1).shown(false));
        assertEquals(Optional.of(new BookCounts.Count(3, 28)), counts(28, 3, 9, 1).shown(false));
        assertEquals(Optional.of(new BookCounts.Count(4, 37)), counts(28, 3, 9, 1).shown(true));
        assertEquals(Optional.empty(), counts(0, 0, 0, 0).shown(false), "nothing to count, nothing said");
    }

    @Test
    void theWrecksOfTheTestBookHaveTwo() {
        QuestBook book = book(STORY);
        finish(id("wrecks/bolt"));
        BookCounts.Counts counts = BookCounts.of(ChapterOrder.of(book, id("wrecks")), this::progress);
        assertEquals(Optional.of(new BookCounts.Count(1, 2)), counts.shown(false));
    }
}
