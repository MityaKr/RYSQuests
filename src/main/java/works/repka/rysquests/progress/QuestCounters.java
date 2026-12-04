package works.repka.rysquests.progress;

import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import works.repka.ryscore.quest.QuestsApi;

/**
 * The book behind RYSCore's {@code quest.QuestsApi} (task 8.4 of the Engine of Destruction): other mods of the family, such as
 * RYSMachines and the Breach, set counters and task progress without depending on this mod. Without a running server reads answer
 * nothing and writes do nothing, as without the book.
 */
public final class QuestCounters implements QuestsApi {
    public static final QuestCounters INSTANCE = new QuestCounters();

    private QuestCounters() {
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
