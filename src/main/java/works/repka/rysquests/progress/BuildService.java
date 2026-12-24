package works.repka.rysquests.progress;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import works.repka.ryscore.builds.Builds;
import works.repka.ryscore.team.TeamsApi;
import works.repka.rysquests.data.BookHolder;
import works.repka.rysquests.data.ProgressMode;
import works.repka.rysquests.network.BuildKey;
import works.repka.rysquests.network.BuildProgressPayload;
import works.repka.rysquests.task.BuildTask;

/**
 * The "build" tasks on the server (ADR-74): who has built what comes from RYSCore's {@code Builds}, which a mod with multiblock
 * machines answers. Nothing is asked every tick: a message about a building sends the players it concerns to the next poll, and the
 * count of blocks goes only to those who have the building on their screen. Main thread only.
 */
public final class BuildService implements Builds.Listener {
    /** What each player looks at, see {@link works.repka.rysquests.network.WatchBuildsPayload}. */
    private static final Map<UUID, Set<BuildKey>> WATCHED = new HashMap<>();

    @Override
    public void onBuilt(UUID team, ResourceLocation build, int stage) {
        for (ServerPlayer player : sharing(team)) {
            ProgressService.readBuilds(player);
            sendWatched(player, build);
        }
    }

    @Override
    public void onProgress(UUID team, ResourceLocation build) {
        for (ServerPlayer player : sharing(team)) {
            sendWatched(player, build);
        }
    }

    /** The online players whose progress the buildings of a team (or of a player alone) count for. */
    private static List<ServerPlayer> sharing(UUID team) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return List.of();
        }
        ProgressMode mode = mode();
        List<ServerPlayer> online = server.getPlayerList().getPlayers();
        if (mode == ProgressMode.SERVER) {
            return online;
        }
        UUID shared = ProgressStore.get(server).teamOf(team, mode);
        return online.stream().filter(player -> player.getUUID().equals(team) || TeamsApi.get().teamOf(player.getUUID()).equals(team)
                || ProgressService.owner(player).equals(shared)).toList();
    }

    private static ProgressMode mode() {
        return BookHolder.current().book().meta().progressMode();
    }

    private static BuildOwners owners(ServerPlayer player) {
        return BuildOwners.of(ProgressStore.get(player.server), player.getUUID(), mode());
    }

    /** The value of a "build" task: 1 once the player's side has built it, else what it was. */
    static int value(ServerPlayer player, BuildTask task, int current) {
        return owners(player).value(task, current);
    }

    /** The player looks at other buildings now: each is sent at once, and then whenever it changes. */
    public static void watch(ServerPlayer player, Collection<BuildKey> builds) {
        if (builds.isEmpty() || !ProgressService.counts(player)) {
            WATCHED.remove(player.getUUID());
            return;
        }
        WATCHED.put(player.getUUID(), new LinkedHashSet<>(builds));
        // A machine without an owner tells no one that it was built, so a book of the whole server asks when its quest is looked at.
        ProgressService.readBuilds(player);
        BuildOwners owners = owners(player);
        WATCHED.get(player.getUUID()).forEach(key -> send(player, owners, key));
    }

    private static void sendWatched(ServerPlayer player, ResourceLocation build) {
        for (BuildKey key : WATCHED.getOrDefault(player.getUUID(), Set.of())) {
            if (key.build().equals(build)) {
                send(player, owners(player), key);
            }
        }
    }

    private static void send(ServerPlayer player, BuildOwners owners, BuildKey key) {
        PacketDistributor.sendToPlayer(player, new BuildProgressPayload(key, Optional.ofNullable(owners.progress(key.build(), key.stage()))));
    }

    public static void show(ServerPlayer player, BuildKey key) {
        if (ProgressService.counts(player) && Builds.show(player, key.build(), key.stage()) == Builds.Shown.NOTHING) {
            // the book is closed by now, so its message line would not be seen
            player.displayClientMessage(Component.translatable("rysquests.build.unknown"), true);
        }
    }

    /** After a change of team or a reload: what the player looks at is told again. */
    static void refresh(ServerPlayer player) {
        Set<BuildKey> watched = WATCHED.get(player.getUUID());
        if (watched != null) {
            BuildOwners owners = owners(player);
            watched.forEach(key -> send(player, owners, key));
        }
    }

    static void forget(ServerPlayer player) {
        WATCHED.remove(player.getUUID());
    }

    static void clear() {
        WATCHED.clear();
    }
}
