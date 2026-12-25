package works.repka.rysquests.progress;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import works.repka.ryscore.player.PlayerMoves;
import works.repka.ryscore.team.TeamsApi;
import works.repka.rysquests.RYSQuests;
import works.repka.rysquests.shop.ShopService;

/**
 * A player whose UUID changed takes the book along (ADR-80): {@code /rys player move} of RYSCore. Everything kept under the player's
 * own id moves, the marks of the rewards they took in a team among it; a team's progress lies under the team's id and stays there. What
 * the new id already has adds up with it, and nothing remains under the old one, so a second run finds nothing.
 */
public final class PlayerMove implements PlayerMoves.Provider {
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

    @Override
    public PlayerMoves.Findings preview(PlayerMoves.Context context) {
        ProgressStore store = ProgressStore.get(context.server());
        List<Component> old = lines(store.held(context.from()), inTeam(context.from()));
        if (old.isEmpty()) {
            return PlayerMoves.Findings.nothing();
        }
        PlayerMoves.Findings findings = PlayerMoves.Findings.found(old.getFirst());
        old.stream().skip(1).forEach(findings::andFound);
        lines(store.held(context.to()), inTeam(context.to())).forEach(findings::kept);
        if (bothInOwnTeams(store, context.from(), context.to())) {
            findings.conflict(Component.translatableWithFallback("rysquests.move.own_team", "a team made with /rysquests team"));
        }
        return findings;
    }

    @Override
    public PlayerMoves.Report move(PlayerMoves.Context context) {
        ProgressStore store = ProgressStore.get(context.server());
        UUID from = context.from();
        UUID to = context.to();
        List<Component> moved = lines(store.held(from), inTeam(from));
        boolean stays = inTeam(from);
        store.movePlayer(from, to, context.replace(), !stays, System.currentTimeMillis());
        UUID team = TeamsApi.get().teamOf(to);
        if (!stays && !team.equals(to)) {
            // No event of joining comes with a move: what the team does not count yet of the player's own purchases joins it here.
            ShopService.joinedTeam(context.server(), team, to);
        }
        MemberStats.forget(from);
        MemberStats.forget(to);
        ProgressService.invalidateAll();
        context.server().getPlayerList().getPlayers().forEach(ProgressService::sendAll);
        PlayerMoves.Report report = PlayerMoves.Report.create();
        moved.forEach(report::line);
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
