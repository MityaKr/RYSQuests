package works.repka.rysquests.progress;

import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.CommandEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.ryscore.team.TeamsApi;
import works.repka.rysquests.data.BookHolder;
import works.repka.rysquests.data.ProgressMode;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.QuestBook;
import works.repka.rysquests.shop.ShopService;

/**
 * The book's own small teams, {@code /rysquests team} (ADR-78): they are there only while no team mod is. With RYSTeams the command is
 * neither offered nor run, and a team made with it earlier no longer counts: it is taken apart when its player comes.
 */
public final class OwnTeams {
    private static final Logger LOGGER = LoggerFactory.getLogger(OwnTeams.class);
    private static final String COMMAND = "rysquests team";
    /** For tests, which have no mod list. */
    @Nullable
    static Boolean replacedForTest;

    private OwnTeams() {
    }

    /** Whether a team mod decides who plays together. */
    public static boolean replaced() {
        if (replacedForTest != null) {
            return replacedForTest;
        }
        ModList mods = ModList.get();
        return mods != null && mods.isLoaded("rysteams");
    }

    /**
     * The command is not registered then, so chat does not suggest it. Whoever types it from memory hears where teams are now rather
     * than "unknown command".
     */
    public static void onCommand(CommandEvent event) {
        if (replaced() && asksForTeam(event.getParseResults().getReader().getString())) {
            event.getParseResults().getContext().getSource().sendFailure(Component.translatable("rysquests.team.moved"));
            event.setCanceled(true);
        }
    }

    /**
     * A player with an owner other than themselves goes on with a copy of what the team did, as whoever leaves a real team does. In a
     * real team they already see that team's progress, so there the old one only disappears.
     *
     * @param shared whether the book shares progress in teams: otherwise the owner's record is the owner's alone
     * @param quests the book's quests by id, null for one it no longer has
     * @param carryLimits what the old team bought once per team stays bought for the player; not asked for in a real team, whose limits
     *                    are counted there
     * @return the owner of the team the player was in, or null for none
     */
    @Nullable
    static UUID leave(ProgressStore store, UUID player, boolean shared, Function<ResourceLocation, Quest> quests, Consumer<UUID> carryLimits) {
        UUID owner = store.ownTeam(player);
        if (owner != null) {
            if (!owner.equals(player) && alone(player)) {
                if (shared) {
                    store.copyOwnTeam(owner, player, quests);
                }
                carryLimits.accept(owner);
            }
            store.leaveTeam(player);
        }
        return owner;
    }

    private static boolean alone(UUID player) {
        return TeamsApi.get().teamOf(player).equals(player);
    }

    static boolean asksForTeam(String typed) {
        String command = (typed.startsWith("/") ? typed.substring(1) : typed).trim().replaceAll("\\s+", " ");
        return command.equals(COMMAND) || command.startsWith(COMMAND + ' ');
    }

    /**
     * Takes a player's old team apart, once. What was done together stays the owner's, whose own record it always was, and the player
     * gets a copy of it added to their own, with what they took in the team still taken.
     */
    public static void settle(ServerPlayer player) {
        if (!replaced()) {
            return;
        }
        UUID id = player.getUUID();
        QuestBook book = BookHolder.current().book();
        boolean shared = book.meta().progressMode() == ProgressMode.TEAM;
        UUID owner = leave(ProgressStore.get(player.server), id, shared, book.quests()::get, team -> ShopService.leftTeam(player.server, team, id));
        if (owner == null) {
            return;
        }
        boolean alone = alone(id);
        if (alone) {
            // The book was sent before this, with the player's old record in it.
            ProgressService.invalidateAll();
            ProgressService.sendAll(player);
        }
        LOGGER.info("{} is no longer in a team made with /rysquests team, its owner was {}", player.getGameProfile().getName(), owner);
        if (alone) {
            player.sendSystemMessage(Component.translatable(!shared ? "rysquests.team.moved"
                    : owner.equals(id) ? "rysquests.team.settled_owner" : "rysquests.team.settled"));
        }
    }
}
