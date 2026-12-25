package works.repka.rysquests.progress;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.ryscore.team.TeamsApi;

/**
 * Wallets nobody opens any more (ADR-79): the treasury of a team that is gone. Before 0.2.39 a merge left the coins on the merged team's
 * id. RYSTeams keeps no record of who took that team in, so nothing moves by itself: an operator sees such wallets and hands them over.
 */
public final class OrphanWallets {
    private static final Logger LOGGER = LoggerFactory.getLogger(OrphanWallets.class);

    /** @param heir the team that seems to have taken the owner in, a hint for the operator and never a reason to move anything */
    public record Orphan(UUID owner, Map<String, Long> coins, Optional<Heir> heir) {
    }

    /**
     * @param same how many quests of the gone team this one finished at the very same moment, which only shared progress brings
     * @param of how many quests the gone team had finished
     */
    public record Heir(UUID team, int same, int of) {
    }

    private OrphanWallets() {
    }

    /** Whether the team mod answers with its teams. When it is gone or has not read its data, every treasury would look like nobody's. */
    public static boolean teamsKnown() {
        return !TeamsApi.get().teams().isEmpty();
    }

    /** The wallets of neither a player nor a team: those with a hint first, then by id. */
    public static List<Orphan> find(MinecraftServer server) {
        return find(ProgressStore.get(server), TeamsApi.get().teams(), id -> isPlayer(server, id));
    }

    static List<Orphan> find(ProgressStore store, Collection<UUID> teams, Predicate<UUID> player) {
        List<Orphan> found = new ArrayList<>();
        store.filledWallets().forEach((owner, coins) -> {
            if (!teams.contains(owner) && !store.knowsPlayer(owner) && !player.test(owner)) {
                found.add(new Orphan(owner, coins, Optional.ofNullable(heir(store, owner, teams))));
            }
        });
        found.sort(Comparator.comparing((Orphan orphan) -> orphan.heir().isEmpty()).thenComparing(Orphan::owner));
        return List.copyOf(found);
    }

    /** Anyone who ever was on this server: online, in the cache of names, or with a save of their own. */
    private static boolean isPlayer(MinecraftServer server, UUID id) {
        return server.getPlayerList().getPlayer(id) != null
                || server.getProfileCache() != null && server.getProfileCache().get(id).isPresent()
                || Files.exists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id + ".dat"))
                || TeamsApi.get().teams().stream().anyMatch(team -> TeamsApi.get().members(team).contains(id));
    }

    @Nullable
    private static Heir heir(ProgressStore store, UUID owner, Collection<UUID> teams) {
        Map<ResourceLocation, QuestProgress> theirs = store.allProgress().getOrDefault(owner, Map.of());
        int done = (int) theirs.values().stream().filter(QuestProgress::completed).count();
        Heir best = null;
        for (UUID team : teams) {
            Map<ResourceLocation, QuestProgress> row = store.allProgress().getOrDefault(team, Map.of());
            int same = (int) theirs.entrySet().stream().filter(entry -> entry.getValue().completed() && row.containsKey(entry.getKey())
                    && row.get(entry.getKey()).completedAt() == entry.getValue().completedAt()).count();
            if (same > 0 && (best == null || same > best.same())) {
                best = new Heir(team, same, done);
            }
        }
        return best;
    }

    /** One line in the log at the start of a server that has such wallets. */
    public static void report(MinecraftServer server) {
        if (teamsKnown()) {
            int count = find(server).size();
            if (count > 0) {
                LOGGER.info("{} wallets belong to no player and no team: /rysquests wallet orphans", count);
            }
        }
    }
}
