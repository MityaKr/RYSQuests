package works.repka.rysquests.client.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import works.repka.rysquests.client.ClientProgress;
import works.repka.rysquests.client.ClientStory;
import works.repka.rysquests.data.Chapter;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.QuestBook;
import works.repka.rysquests.progress.NextStep;
import works.repka.rysquests.progress.StoryPath;

/**
 * The one answer of the book to "what now": "Now", "you are here" and "К моему квесту" on the map, "Продолжить" on a chapter's card,
 * the panel of the list, the sidebar's dot and the numbers of "шаг 7 из 15" all ask here, and the card on the screen follows the same
 * {@link ClientStory#step}. In a book with a story it is the story's step, else the rule of {@link NextStep#choose}. Nothing else in
 * the book may choose a next quest of its own.
 */
final class CurrentStep {
    private static Optional<NextStep.Result> cached = Optional.empty();
    private static int version = -1;
    @Nullable
    private static QuestBook cachedFor;
    @Nullable
    private static QuestBook rankedFor;
    private static Map<ResourceLocation, Integer> ranks = Map.of();

    private CurrentStep() {
    }

    /** The step, worked out once per book and progress. */
    static Optional<NextStep.Result> now() {
        if (cachedFor != BookData.book() || version != ClientProgress.statusVersion()) {
            cachedFor = BookData.book();
            version = ClientProgress.statusVersion();
            // With nothing done (a reset, a new team) the mark is stale: the rule's second half, as for a new player.
            Optional<ResourceLocation> last = ClientProgress.lastChapter().filter(id -> BookData.book().chapters().containsKey(id)
                    && BookData.book().chapters().get(id).isStory() && started());
            cached = NextStep.now(ClientStory.step(), last, CurrentStep::questsOf, chapters(), ClientProgress::get, Epochs::isOpen);
        }
        return cached;
    }

    @Nullable
    static Quest quest() {
        return now().map(NextStep.Result::quest).orElse(null);
    }

    /** The step for the map: the same one, and only when it stands off the map the nearest one the map can point at. */
    @Nullable
    static ResourceLocation onMap(Predicate<ResourceLocation> chapterShown) {
        return now().filter(step -> chapterShown.test(step.chapter()))
                .or(() -> NextStep.choose(Optional.empty(), CurrentStep::questsOf, chapters().stream().filter(chapterShown).toList(), ClientProgress::get, Epochs::isOpen))
                .map(step -> step.quest().id()).orElse(null);
    }

    /** Where to go on in one chapter: the step itself when it is there, else the chapter's nearest main quest; null when all are done. */
    @Nullable
    static Quest inChapter(ResourceLocation chapter) {
        return now().filter(step -> step.chapter().equals(chapter)).map(NextStep.Result::quest)
                .orElseGet(() -> NextStep.nearest(questsOf(chapter), ClientProgress::get, Epochs::isOpen));
    }

    /** Quests of a chapter in the order the book leads through them: by the story where there is one, else the chapter's own order. */
    static List<Quest> questsOf(ResourceLocation chapter) {
        List<Quest> quests = BookTallies.questsOf(chapter);
        if (!ClientStory.present()) {
            return quests;
        }
        Map<ResourceLocation, Integer> led = ranks();
        List<Quest> sorted = new ArrayList<>(quests);
        sorted.sort(Comparator.comparingInt(quest -> led.getOrDefault(quest.id(), Integer.MAX_VALUE)));
        return sorted;
    }

    private static Map<ResourceLocation, Integer> ranks() {
        QuestBook book = BookData.book();
        if (rankedFor != book) {
            Map<ResourceLocation, List<Quest>> ordered = new HashMap<>();
            Map<ResourceLocation, Integer> made = new HashMap<>();
            for (Quest quest : StoryPath.order(book, ClientStory.steps(), chapters(), id -> ordered.computeIfAbsent(id, key -> ChapterOrder.of(book, key).stream()
                    .filter(other -> !book.isEpochReward(other.id())).toList()))) {
                made.put(quest.id(), made.size());
            }
            ranks = made;
            rankedFor = book;
        }
        return ranks;
    }

    /** The chapters on the map in book order: the ones the second half of the rule walks. */
    private static List<ResourceLocation> chapters() {
        return BookData.chapters().stream().filter(chapter -> !Sidebar.isOffMap(chapter)).map(Chapter::id).toList();
    }

    /** Whether the player has completed anything in this book: before that, "Now" is the start of the way. */
    static boolean started() {
        for (Quest quest : BookData.book().quests().values()) {
            if (ClientProgress.get(quest.id()).everDone()) {
                return true;
            }
        }
        return false;
    }
}
