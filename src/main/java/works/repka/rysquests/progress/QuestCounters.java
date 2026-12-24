package works.repka.rysquests.progress;

import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;
import works.repka.ryscore.quest.QuestsApi;

/**
 * The book behind RYSCore's {@code quest.QuestsApi} (task 8.4 of the Engine of Destruction): other mods of the family, such as
 * RYSMachines and the Breach, set counters and task progress without depending on this mod. Without a running server reads answer
 * nothing and writes do nothing, as without the book. The calls of RYSCore 1.30 that open the book belong to the client: it hands
 * them over at its start ({@link #screen}), and a dedicated server answers that there is no book to open.
 */
public final class QuestCounters implements QuestsApi {
    public static final QuestCounters INSTANCE = new QuestCounters();

    /** The book on the player's screen, for the calls only a client can answer. */
    public interface Screen {
        boolean openBook();

        boolean openQuest(ResourceLocation quest);

        @Nullable
        ResourceLocation storyStep();

        @Nullable
        StoryCard storyCard();

        @Nullable
        QuestRef questFor(ResourceLocation build);
    }

    @Nullable
    private static volatile Screen screen;

    private QuestCounters() {
    }

    /** Called by the client's entry point. */
    public static void screen(Screen client) {
        screen = client;
    }

    @Override
    public boolean openBook() {
        Screen client = screen;
        return client != null && client.openBook();
    }

    @Override
    public boolean openQuest(ResourceLocation quest) {
        Screen client = screen;
        return client != null && quest != null && client.openQuest(quest);
    }

    @Override
    @Nullable
    public ResourceLocation storyStep() {
        Screen client = screen;
        return client == null ? null : client.storyStep();
    }

    @Override
    @Nullable
    public StoryCard storyCard() {
        Screen client = screen;
        return client == null ? null : client.storyCard();
    }

    @Override
    @Nullable
    public QuestRef questFor(ResourceLocation build) {
        Screen client = screen;
        return client == null ? null : client.questFor(build);
    }

    @Override
    public boolean present() {
        return true;
    }

    @Override
    public UUID ownerOf(ServerPlayer player) {
        return ProgressService.owner(player);
    }

    private static MinecraftServer server() {
        return ServerLifecycleHooks.getCurrentServer();
    }

    @Override
    public long counter(UUID owner, ResourceLocation counter) {
        MinecraftServer server = server();
        return server == null || owner == null ? 0 : ProgressService.counter(server, owner, counter);
    }

    @Override
    public long setCounter(UUID owner, ResourceLocation counter, long value) {
        MinecraftServer server = server();
        return server == null || owner == null ? 0 : ProgressService.setCounter(server, owner, counter, value);
    }

    @Override
    public long addCounter(UUID owner, ResourceLocation counter, long delta) {
        MinecraftServer server = server();
        return server == null || owner == null ? 0 : ProgressService.addCounter(server, owner, counter, delta);
    }

    @Override
    public int taskProgress(UUID owner, ResourceLocation quest, int task) {
        MinecraftServer server = server();
        return server == null || owner == null ? -1 : ProgressService.taskProgress(server, owner, quest, task);
    }

    @Override
    public boolean setTaskProgress(UUID owner, ResourceLocation quest, int task, int value) {
        MinecraftServer server = server();
        return server != null && owner != null && ProgressService.setTaskProgress(server, owner, quest, task, value);
    }

    @Override
    public boolean addTaskProgress(UUID owner, ResourceLocation quest, int task, int delta) {
        MinecraftServer server = server();
        return server != null && owner != null && ProgressService.addTaskProgress(server, owner, quest, task, delta);
    }
}
