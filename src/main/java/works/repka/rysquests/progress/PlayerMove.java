package works.repka.rysquests.progress;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.ryscore.player.PlayerMoves;
import works.repka.ryscore.team.TeamsApi;
import works.repka.rysquests.RYSQuests;
import works.repka.rysquests.shop.ShopService;

/**
 * A player whose UUID changed takes the book along (ADR-80): {@code /rys player move} of RYSCore. Everything kept under the player's
 * own id moves, the marks of the rewards they took in a team among it; a team's progress lies under the team's id and stays there. What
 * the new id already has adds up with it, and nothing remains under the old one, so a second run finds nothing.
 *
 * <p>A player who was alone and is in a team under the new id joins it with their progress, as anyone alone does: a book whose team has
 * not got it would look as if nothing had moved.
 */
public final class PlayerMove implements PlayerMoves.Provider {
    private static final Logger LOGGER = LoggerFactory.getLogger(PlayerMove.class);

    private final Function<MinecraftServer, ProgressStore> stores;
    /** The move under way whose old id played alone while the new one is in a team already, see {@link #flush}. */
    @Nullable
    private PlayerMoves.Context joining;

    public PlayerMove() {
        this(ProgressStore::get);
    }

    /** For tests, which have no server. */
    PlayerMove(Function<MinecraftServer, ProgressStore> stores) {
        this.stores = stores;
    }

    @Override
    public String modId() {
        return RYSQuests.MODID;
    }

    @Override
    public Component name() {
        return Component.translatableWithFallback("rysquests.move.name", "Quest book");
    }

    /** After the teams (10): whether the old id is still in one decides what may move. */
    @Override
    public int order() {
        return 20;
    }

    /**
     * RYSCore calls this for every mod before the first of them moves anything: later, with the teams done, a player who was alone and
     * one who was in this very team look the same.
     */
    @Override
    public void flush(PlayerMoves.Context context) {
        joining = joins(context) ? context : null;
    }

    private static boolean joins(PlayerMoves.Context context) {
        return !inTeam(context.from()) && inTeam(context.to());
    }

    private static Component joinLine(UUID player) {
        return Component.translatableWithFallback("rysquests.move.joins", "progress goes to the team %s", TeamsApi.get().name(TeamsApi.get().teamOf(player)));
    }

    @Override
    public PlayerMoves.Findings preview(PlayerMoves.Context context) {
        ProgressStore store = stores.apply(context.server());
        List<Component> old = lines(store.held(context.from()), inTeam(context.from()));
        if (old.isEmpty()) {
            return PlayerMoves.Findings.nothing();
        }
        PlayerMoves.Findings findings = PlayerMoves.Findings.found(old.getFirst());
        old.stream().skip(1).forEach(findings::andFound);
        if (joins(context) && store.hasProgress(context.from())) {
            findings.andFound(joinLine(context.to()));
        }
        lines(store.held(context.to()), inTeam(context.to())).forEach(findings::kept);
        if (bothInOwnTeams(store, context.from(), context.to())) {
            findings.conflict(Component.translatableWithFallback("rysquests.move.own_team", "a team made with /rysquests team"));
        }
        return findings;
    }

    @Override
    public PlayerMoves.Report move(PlayerMoves.Context context) {
        ProgressStore store = stores.apply(context.server());
        UUID from = context.from();
        UUID to = context.to();
        List<Component> moved = lines(store.held(from), inTeam(from));
        boolean stays = inTeam(from);
        UUID team = TeamsApi.get().teamOf(to);
        boolean joins = context == joining && !stays && !team.equals(to) && store.hasProgress(from);
        joining = null;
        if (joins) {
            // Only what the old id did: what the new one did before joining stayed out of the team by its own choice.
            store.mergeInto(from, team);
        }
        store.movePlayer(from, to, context.replace(), !stays, System.currentTimeMillis());
        PlayerMoves.Report report = PlayerMoves.Report.create();
        moved.forEach(report::line);
        if (joins) {
            report.line(joinLine(to));
        }
        MemberStats.forget(from);
        MemberStats.forget(to);
        ProgressService.invalidateAll();
        try {
            if (!stays && !team.equals(to)) {
                // No event of joining comes with a move: what the team does not count yet of the player's own purchases joins it here.
                ShopService.joinedTeam(store, team, to);
            }
            context.server().getPlayerList().getPlayers().forEach(ProgressService::sendAll);
        } catch (RuntimeException e) {
            // The records have moved: calling that a failure would send the operator after something that is not there.
            LOGGER.warn("Quest progress of {} moved to {}, but the team's limits or the books of players online may be behind until they rejoin", from, to, e);
        }
        if (stays) {
            report.left(Component.translatableWithFallback("rysquests.move.left",
                    "progress and shop limits: the old player is still in a team. Move the team and run this again"));
        }
        return report;
    }

    /** Whether the team mod still has this id in somebody's team. */
    private static boolean inTeam(UUID player) {
        return !TeamsApi.get().teamOf(player).equals(player);
    }

    /** Teams made with our own command, while they count: a player cannot be in two. */
    static boolean bothInOwnTeams(ProgressStore store, UUID from, UUID to) {
        UUID old = store.ownTeam(from);
        UUID own = store.ownTeam(to);
        return !OwnTeams.replaced() && old != null && own != null && !old.equals(own);
    }

    /** What is kept under a player's id, in words; empty for nothing. */
    static List<Component> lines(ProgressStore.Held held, boolean inTeam) {
        List<Component> lines = new ArrayList<>();
        if (held.quests() > 0) {
            lines.add(Component.translatableWithFallback("rysquests.move.quests", "quests done: %s", held.quests()));
        }
        if (held.claims() > 0 && inTeam) {
            lines.add(Component.translatableWithFallback("rysquests.move.claims", "quests with rewards taken in the team: %s", held.claims()));
        }
        for (Map.Entry<String, Long> coins : held.coins().entrySet()) {
            MutableComponent currency = Component.translatableWithFallback("rysquests.currency." + coins.getKey(), coins.getKey());
            lines.add(currency.append(": " + coins.getValue()));
        }
        if (held.titles() > 0) {
            lines.add(Component.translatableWithFallback("rysquests.move.titles", "titles: %s", held.titles()));
        }
        if (held.pins() > 0) {
            lines.add(Component.translatableWithFallback("rysquests.move.pins", "pinned: %s", held.pins()));
        }
        if (held.other()) {
            lines.add(Component.translatableWithFallback("rysquests.move.other", "shop limits and history, pages read"));
        }
        return lines;
    }
}
