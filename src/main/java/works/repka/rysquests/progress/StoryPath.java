package works.repka.rysquests.progress;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.QuestBook;

/**
 * The story of the book, one step at a time (ADR-69): {@code hud.story} of {@code book.json} names quests, and chapters whose main
 * quests stand for them, in the order the player takes them. The current step is the first one that can be done now:
 *
 * <ul>
 *     <li>a step done, by the player, a teammate or long ago, is passed;</li>
 *     <li>a side quest among the steps is passed as soon as any later step is done: the player went on without it;</li>
 *     <li>a step that is locked, secret or behind a stage does not hold the chain up while a later one is open. When none is open there
 *     is no step at all: nothing is shown rather than something that cannot be done.</li>
 * </ul>
 *
 * <p>Nothing is remembered, so a reset, another team or a new version of the book simply gives another answer.
 */
public final class StoryPath {
    private StoryPath() {
    }

    /**
     * The quests of the story in their order, each once. Names that are neither a quest nor a chapter of the book are left out.
     *
     * @param questsOf the quests of a chapter in chapter order (dependencies first)
     */
    public static List<Quest> steps(QuestBook book, Function<ResourceLocation, List<Quest>> questsOf) {
        List<Quest> steps = new ArrayList<>();
        Set<ResourceLocation> seen = new HashSet<>();
        for (ResourceLocation id : book.meta().hud().story()) {
            Quest quest = book.quests().get(id);
            if (quest != null) {
                if (QuestLogic.isLive(quest) && seen.add(id)) {
                    steps.add(quest);
                }
            } else if (book.chapters().containsKey(id)) {
                for (Quest main : questsOf.apply(id)) {
                    if (NextStep.isMain(main) && !book.isEpochReward(main.id()) && seen.add(main.id())) {
                        steps.add(main);
                    }
                }
            }
        }
        return List.copyOf(steps);
    }

    /**
     * The main quests in the order the book leads a player through them who does each step as it is named: the numbers of
     * "шаг 7 из 15" are taken from it, so that they only grow along the story. It is the rule of {@link NextStep#now} walked from an
     * empty book. Side quests are taken for done here: they hold nobody back from a number.
     *
     * @param steps    the story, {@link #steps}
     * @param chapters the chapters on the map in book order
     * @param questsOf the quests of a chapter in chapter order (dependencies first)
     */
    public static List<Quest> order(QuestBook book, List<Quest> steps, List<ResourceLocation> chapters, Function<ResourceLocation, List<Quest>> questsOf) {
        QuestProgress finished = new QuestProgress(List.of(), 1, List.of());
        Set<ResourceLocation> done = new HashSet<>();
        Function<ResourceLocation, QuestProgress> progress = id -> {
            Quest quest = book.quests().get(id);
            return done.contains(id) || quest != null && quest.options().optional() ? finished : QuestProgress.EMPTY;
        };
        Predicate<Quest> open = quest -> !progress.apply(quest.id()).everDone() && QuestLogic.isUnlocked(quest, progress);
        List<Quest> order = new ArrayList<>();
        Optional<ResourceLocation> last = Optional.empty();
        while (true) {
            Optional<NextStep.Result> next = NextStep.now(current(steps, progress, open), last, questsOf, chapters, progress, open);
            if (next.isEmpty() || !done.add(next.get().quest().id())) {
                return List.copyOf(order);
            }
            order.add(next.get().quest());
            last = Optional.of(next.get().chapter());
        }
    }

    /**
     * @param progress the team's progress
     * @param open     whether the player can do the quest now and may know about it
     */
    public static Optional<Quest> current(List<Quest> steps, Function<ResourceLocation, QuestProgress> progress, Predicate<Quest> open) {
        int lastDone = -1;
        for (int i = 0; i < steps.size(); i++) {
            if (progress.apply(steps.get(i).id()).everDone()) {
                lastDone = i;
            }
        }
        for (int i = 0; i < steps.size(); i++) {
            Quest step = steps.get(i);
            boolean passed = progress.apply(step.id()).everDone() || step.options().optional() && i < lastDone;
            if (!passed && open.test(step)) {
                return Optional.of(step);
            }
        }
        return Optional.empty();
    }
}
