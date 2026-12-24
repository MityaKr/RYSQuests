package works.repka.rysquests.client;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import works.repka.ryscore.builds.BuildProgress;
import works.repka.rysquests.network.BuildKey;
import works.repka.rysquests.network.BuildProgressPayload;
import works.repka.rysquests.network.WatchBuildsPayload;
import works.repka.rysquests.task.BuildTask;

/**
 * How far the team has come with the buildings on the player's screen (ADR-74). Whoever draws one asks for it here every frame; the
 * server is told only when the set of them changes, and answers with each and with every change of it. Render thread.
 */
public final class ClientBuildProgress {
    /** A building nobody has drawn for this long is no longer looked at; longer than a slow frame. */
    private static final int FORGET_TICKS = 20;

    private static final Map<BuildKey, Integer> WANTED = new HashMap<>();
    private static final Map<BuildKey, BuildProgress> KNOWN = new HashMap<>();
    private static final Map<BuildKey, List<BuildNeeds.Line>> NEEDS = new HashMap<>();
    private static Set<BuildKey> sent = Set.of();
    private static int ticks;

    private ClientBuildProgress() {
    }

    public static BuildKey key(BuildTask task) {
        return new BuildKey(task.build(), task.stage());
    }

    /** Asks for the task's building and gives what is known: null until the server answers, or when no mod knows the building. */
    @Nullable
    public static BuildProgress watch(BuildTask task) {
        BuildKey key = key(task);
        WANTED.put(key, ticks);
        return KNOWN.get(key);
    }

    /** What the task's building lacks, worked out against the inventory at most once a tick. */
    public static List<BuildNeeds.Line> needs(BuildTask task) {
        BuildProgress progress = KNOWN.get(key(task));
        var player = Minecraft.getInstance().player;
        if (progress == null || progress.done() || player == null) {
            return List.of();
        }
        return NEEDS.computeIfAbsent(key(task), key -> {
            var inventory = player.getInventory();
            return BuildNeeds.of(progress, java.util.stream.IntStream.range(0, inventory.getContainerSize()).mapToObj(inventory::getItem).filter(stack -> !stack.isEmpty()).toList());
        });
    }

    public static void tick() {
        ticks++;
        NEEDS.clear();
        if (Minecraft.getInstance().getConnection() == null || WANTED.isEmpty() && sent.isEmpty()) {
            return;
        }
        WANTED.values().removeIf(seen -> ticks - seen > FORGET_TICKS);
        Set<BuildKey> wanted = new LinkedHashSet<>(WANTED.keySet().stream().limit(WatchBuildsPayload.LIMIT).toList());
        if (!wanted.equals(sent)) {
            // What went out of sight is kept until it is looked at again: the server then sends it afresh.
            sent = wanted;
            PacketDistributor.sendToServer(new WatchBuildsPayload(List.copyOf(wanted)));
        }
    }

    public static void receive(BuildProgressPayload payload) {
        Optional<BuildProgress> progress = payload.progress();
        if (progress.isPresent()) {
            KNOWN.put(payload.build(), progress.get());
        } else {
            KNOWN.remove(payload.build());
        }
        NEEDS.remove(payload.build());
    }

    public static void clear() {
        WANTED.clear();
        KNOWN.clear();
        NEEDS.clear();
        sent = Set.of();
    }
}
