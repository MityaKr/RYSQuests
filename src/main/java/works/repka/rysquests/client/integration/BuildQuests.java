package works.repka.rysquests.client.integration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import works.repka.ryscore.builds.ClientBuilds;
import works.repka.ryscore.quest.QuestsApi.QuestRef;
import works.repka.rysquests.client.ClientBook;
import works.repka.rysquests.client.ClientProgress;
import works.repka.rysquests.client.ClientStory;
import works.repka.rysquests.client.screen.ChapterOrder;
import works.repka.rysquests.client.screen.TaskText;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.QuestBook;
import works.repka.rysquests.data.TaskDef;
import works.repka.rysquests.progress.QuestLogic;
import works.repka.rysquests.progress.QuestStatus;
import works.repka.rysquests.task.BuildTask;
import works.repka.rysquests.task.ItemTask;

/**
 * Which quest asks for a building, for the "Задание" chip in a machine's window ({@code QuestsApi.questFor}, ADR-74): a "build" task
 * names it, and so does an item task that shows a machine's controller, the way books asked for machines before. The map is made once
 * per book and per set of machines; the machine's window asks every second. Main thread.
 */
public final class BuildQuests {
    /** A task that asks for a building, by its place in the quest. */
    private record Ask(Quest quest, int task) {
    }

    private static Map<ResourceLocation, List<Ask>> asks = Map.of();
    @Nullable
    private static QuestBook builtBook;
    private static int builtVersion = -1;

    private BuildQuests() {
    }

    /** The step of the story when it asks for the building, else the first quest of the book that does; null when none is open. */
    @Nullable
    public static QuestRef questFor(@Nullable ResourceLocation build) {
        if (build == null) {
            return null;
        }
        ResourceLocation step = ClientStory.step().map(Quest::id).orElse(null);
        Quest found = null;
        for (Ask ask : asks().getOrDefault(build, List.of())) {
            if (!waits(ask)) {
                continue;
            }
            if (ask.quest().id().equals(step)) {
                found = ask.quest();
                break;
            }
            found = found == null ? ask.quest() : found;
        }
        return found == null ? null : new QuestRef(found.id(), Component.translatable(found.title()));
    }

    private static boolean waits(Ask ask) {
        Quest quest = ask.quest();
        QuestStatus status = QuestLogic.status(quest, ClientProgress::get);
        return (status == QuestStatus.AVAILABLE || status == QuestStatus.IN_PROGRESS)
                && ClientProgress.get(quest.id()).task(ask.task()) < quest.tasks().get(ask.task()).target()
                && ItemLinkIndex.shownNow(quest, ClientProgress::get, ClientProgress::isStageLocked);
    }

    private static Map<ResourceLocation, List<Ask>> asks() {
        QuestBook book = ClientBook.current();
        int version = ClientBuilds.version();
        if (book != builtBook || version != builtVersion) {
            Map<ResourceLocation, List<Ask>> built = new HashMap<>();
            Set<ResourceLocation> chapters = ItemLinkIndex.shownChapters(book);
            for (ResourceLocation chapter : book.chapters().keySet()) {
                if (!chapters.contains(chapter)) {
                    continue;
                }
                for (Quest quest : ChapterOrder.of(book, chapter)) {
                    if (!ItemLinkIndex.listed(book, chapters, quest)) {
                        continue;
                    }
                    for (int i = 0; i < quest.tasks().size(); i++) {
                        ResourceLocation build = buildOf(quest.tasks().get(i));
                        if (build != null) {
                            built.computeIfAbsent(build, key -> new ArrayList<>()).add(new Ask(quest, i));
                        }
                    }
                }
            }
            asks = built;
            builtBook = book;
            builtVersion = version;
        }
        return asks;
    }

    @Nullable
    private static ResourceLocation buildOf(TaskDef task) {
        if (task instanceof BuildTask build) {
            return build.build();
        }
        // Only a controller told apart by its components is one machine; the bare item would be all of them.
        return task instanceof ItemTask item && item.nbt().flatMap(ItemTask.ComponentMatch::components).isPresent() ? ClientBuilds.of(TaskText.icon(item)) : null;
    }
}
