package works.repka.rysquests.client;

import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import works.repka.rysquests.client.integration.ItemLinkIndex;
import works.repka.rysquests.client.screen.ChapterOrder;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.QuestBook;
import works.repka.rysquests.network.QuestActionPayload;
import works.repka.rysquests.progress.QuestLogic;
import works.repka.rysquests.progress.QuestStatus;
import works.repka.rysquests.progress.StoryPath;

/**
 * The story's step on the client (ADR-69), worked out from the book and the progress the client already has, so the next step takes
 * its place in the very update that finished the last one. The server only remembers whether the player took the story off the screen.
 * A book without {@code hud.story} has no steps, and nothing here shows.
 */
public final class ClientStory {
    @Nullable
    private static QuestBook stepsBook;
    private static List<Quest> steps = List.of();
    @Nullable
    private static QuestBook currentBook;
    private static int currentVersion = -1;
    private static Optional<Quest> current = Optional.empty();

    private ClientStory() {
    }

    /** Whether the book leads the player through a story at all. */
    public static boolean present() {
        return !steps().isEmpty();
    }

    /** The story's steps in their order, empty in a book without a story. */
    public static List<Quest> steps() {
        QuestBook book = ClientBook.current();
        if (stepsBook != book) {
            steps = StoryPath.steps(book, chapter -> ChapterOrder.of(book, chapter));
            stepsBook = book;
        }
        return steps;
    }

    /** What the story asks for now, whether or not its card is on the screen. */
    public static Optional<Quest> step() {
        QuestBook book = ClientBook.current();
        if (currentBook != book || currentVersion != ClientProgress.statusVersion()) {
            current = StoryPath.current(steps(), ClientProgress::get, ClientStory::open);
            currentBook = book;
            currentVersion = ClientProgress.statusVersion();
        }
        return current;
    }

    private static boolean open(Quest quest) {
        QuestStatus status = QuestLogic.status(quest, ClientProgress::get);
        return (status == QuestStatus.AVAILABLE || status == QuestStatus.IN_PROGRESS)
                && ItemLinkIndex.shownNow(quest, ClientProgress::get, ClientProgress::isStageLocked);
    }

    /** The step the book holds on the screen: the current one, unless the player took the story off or pinned that very quest. */
    public static Optional<Quest> pinned() {
        return ClientProgress.storyOff() ? Optional.empty() : step().filter(quest -> !ClientProgress.pinned().contains(quest.id()));
    }

    /** Whether the quest's card is on the board, by the player's own pin or as the story's step. */
    public static boolean isPinned(ResourceLocation quest) {
        return ClientProgress.pinned().contains(quest) || isStep(quest);
    }

    /** Whether the quest hangs there as the story's step, not by the player's pin. */
    public static boolean isStep(ResourceLocation quest) {
        return pinned().filter(step -> step.id().equals(quest)).isPresent();
    }

    /** Takes the story off the screen for good, or puts it back; the server keeps the choice with the player. */
    public static void follow(boolean on) {
        PacketDistributor.sendToServer(new QuestActionPayload(QuestActionPayload.STORY, QuestActionPayload.ALL, on ? 1 : 0, List.of()));
    }

    /**
     * The pin of a quest was pressed, wherever it is drawn. On the story's step it takes the story off; the player's own pin of that
     * same quest goes with it, so one press always clears the card.
     */
    public static void togglePin(ResourceLocation quest) {
        boolean own = ClientProgress.pinned().contains(quest);
        boolean step = !ClientProgress.storyOff() && step().filter(found -> found.id().equals(quest)).isPresent();
        if (step) {
            follow(false);
        }
        if (own || !step) {
            PacketDistributor.sendToServer(new QuestActionPayload(QuestActionPayload.PIN, quest, 0, List.of()));
        }
    }
}
