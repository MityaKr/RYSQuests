package works.repka.rysquests.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import java.nio.file.Path;
import java.util.ArrayList;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import works.repka.ryscore.player.PlayerMoves;
import works.repka.ryscore.team.TeamsApi;
import works.repka.ryscore.testkit.PlayerMovesKit;
import works.repka.rysquests.data.ProgressMode;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.shop.ShopLimits;

/** A player whose UUID changed keeps the book (ADR-80): nothing is lost, nothing is paid twice, the team's own is not touched. */
class PlayerMoveTest {
    private static final ProgressMode MODE = ProgressMode.TEAM;
    private static final ResourceLocation PLAIN = ResourceLocation.parse("t:plain");
    private static final ResourceLocation DAILY = ResourceLocation.parse("t:daily");
    private static final String COIN = "coin";
    private static final Quest QUEST = Quest.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
            { "id": "t:daily", "title": "Daily", "tasks": [ { "type": "rysquests:checkbox" } ],
              "rewards": [ { "type": "rysquests:xp", "levels": 1 } ], "repeatable": { "cooldown_minutes": 0 } }
            """)).getOrThrow();

    /** What the providers below work on: RYSCore keeps those registered for good. */
    private static PlayerMoveTest current;
    private static final List<PlayerMoves.Done> DONE = new ArrayList<>();

    @TempDir
    Path world;
    /** What RYSTeams does at its turn, before the book's. */
    private Runnable teamsMove = () -> {};
    private final TeamsApi before = TeamsApi.get();
    private final ProgressStore store = new ProgressStore();
    private final UUID from = UUID.randomUUID();
    private final UUID to = UUID.randomUUID();
    private final UUID mate = UUID.randomUUID();
    private final UUID team = UUID.randomUUID();

    @BeforeAll
    static void providers() {
        PlayerMoves.register(new PlayerMoves.Provider() {
            @Override
            public String modId() {
                return "teams_for_test";
            }

            @Override
            public Component name() {
                return Component.literal("Teams");
            }

            @Override
            public int order() {
                return 10;
            }

            @Override
            public PlayerMoves.Findings preview(PlayerMoves.Context context) {
                return PlayerMoves.Findings.found(Component.literal("a team"));
            }

            @Override
            public PlayerMoves.Report move(PlayerMoves.Context context) {
                current.teamsMove.run();
                return PlayerMoves.Report.create();
            }
        });
        PlayerMoves.register(new PlayerMove(server -> current.store));
        PlayerMoves.listen(DONE::add);
    }

    /** The whole way of the command: shown, copied, the teams first, then the book. There is no server, so nobody is told after it. */
    private PlayerMoves.Done command() {
        current = this;
        DONE.clear();
        PlayerMovesKit.run(PlayerMovesKit.context(world, from, "Old", to, "New", false), null, "Server");
        return DONE.getFirst();
    }

    private static String book(List<PlayerMoves.Part> parts) {
        return parts.stream().filter(part -> part.modId().equals("rysquests")).flatMap(part -> part.lines().stream()).map(Component::getString)
                .collect(java.util.stream.Collectors.joining("; "));
    }

    @AfterEach
    void restore() {
        OwnTeams.replacedForTest = null;
        TeamsApi.provide(before);
    }

    private void inTeam(UUID... players) {
        Set<UUID> members = Set.of(players);
        OwnTeams.replacedForTest = true;
        TeamsApi.provide(new TeamsApi() {
            @Override
            public UUID teamOf(UUID player) {
                return members.contains(player) ? team : player;
            }

            @Override
            public Collection<UUID> members(UUID of) {
                return of.equals(team) ? members : List.of(of);
            }

            @Override
            public boolean can(UUID player, String permission) {
                return false;
            }

            @Override
            public void post(UUID of, Post post) {
            }
        });
    }

    private static QuestProgress done(long at, Integer... claimed) {
        return new QuestProgress(List.of(1), at, List.of(claimed));
    }

    private void move() {
        store.movePlayer(from, to, false, true, 1000);
    }

    private static boolean empty(ProgressStore.Held held) {
        return PlayerMove.lines(held, false).isEmpty() && PlayerMove.lines(held, true).isEmpty();
    }

    private int claim(UUID player) {
        UUID owner = store.teamOf(player, MODE);
        QuestProgress view = store.memberView(QUEST, DAILY, owner, player, store.get(owner, DAILY));
        if (!view.completed() || !view.claimed().isEmpty()) {
            return 0;
        }
        QuestProgress owed = store.owed(player, DAILY);
        if (owed != null) {
            store.setOwed(player, DAILY, TeamRewards.owedAfterClaim(QUEST, owed, List.of(0)));
        } else {
            store.put(owner, Map.of(DAILY, store.closeRound(QUEST, owner, player, List.of(0), MODE, 0)));
        }
        return 1;
    }

    @Test
    void everythingPersonalMovesAndNothingStays() {
        store.put(from, Map.of(PLAIN, done(5, 0)));
        store.addBalance(from, COIN, 50);
        store.addTitle(from, "t.title");
        store.setActiveTitle(from, "t.title");
        store.setPinned(from, List.of(PLAIN));
        store.setPinnedWays(from, List.of("a#b#c#d"));
        store.setStoryOff(from, true);
        store.setShopUsage(from, "t:offer", new ShopLimits.Usage(0, 2));
        store.addShopHistory(from, new ProgressStore.ShopLine(1, 50, COIN, "t:q", 0));
        store.deliveries().add(from, "t:goal", "minecraft:stone", 7);

        move();

        assertTrue(empty(store.held(from)));
        assertEquals(List.of(0), store.get(to, PLAIN).claimed());
        assertEquals(50, store.balance(to, COIN));
        assertEquals(Set.of("t.title"), store.titles(to));
        assertEquals("t.title", store.activeTitle(to));
        assertEquals(List.of(PLAIN), store.pinned(to));
        assertEquals(List.of("a#b#c#d"), store.pinnedWays(to));
        assertTrue(store.storyOff(to));
        assertEquals(2, store.shopUsage(to).get("t:offer").count());
        assertEquals(1, store.shopHistory(to).size());
        assertEquals(7, store.deliveries().count(to, "t:goal", "minecraft:stone"));
    }

    @Test
    void aSecondRunChangesNothing() {
        store.put(from, Map.of(PLAIN, done(5, 0)));
        store.addBalance(from, COIN, 50);
        store.setShopUsage(from, "t:offer", new ShopLimits.Usage(0, 2));
        move();
        ProgressStore.Held once = store.held(to);

        move();

        assertEquals(once, store.held(to));
        assertEquals(50, store.balance(to, COIN));
        assertEquals(2, store.shopUsage(to).get("t:offer").count());
    }

    @Test
    void whatTheNewOneHasAddsUp() {
        store.put(from, Map.of(PLAIN, done(5, 0)));
        store.put(to, Map.of(PLAIN, done(9, 1), DAILY, done(3)));
        store.addBalance(from, COIN, 50);
        store.addBalance(to, COIN, 8);
        store.addTitle(from, "t.a");
        store.addTitle(to, "t.b");
        store.setActiveTitle(from, "t.a");
        store.setActiveTitle(to, "t.b");
        store.setShopUsage(from, "t:offer", new ShopLimits.Usage(4, 2));
        store.setShopUsage(to, "t:offer", new ShopLimits.Usage(4, 1));

        move();

        assertEquals(List.of(0, 1), store.get(to, PLAIN).claimed(), "neither reward again");
        assertTrue(store.get(to, DAILY).completed());
        assertEquals(58, store.balance(to, COIN));
        assertEquals(Set.of("t.a", "t.b"), store.titles(to));
        assertEquals("t.b", store.activeTitle(to), "the new one's choice stands without a replacement");
        assertEquals(3, store.shopUsage(to).get("t:offer").count());
    }

    @Test
    void inATeamOnlyTheMarksOfTakenRewardsMove() {
        inTeam(from, mate);
        store.put(team, Map.of(PLAIN, done(5)));
        store.setOwnClaims(from, PLAIN, List.of(0));
        Map<ResourceLocation, QuestProgress> shared = new HashMap<>(store.team(team));

        // RYSTeams goes first: the new one stands in the team instead of the old.
        inTeam(to, mate);
        move();

        assertEquals(shared, store.team(team));
        assertEquals(List.of(0), store.get(to, PLAIN).claimed());
        assertEquals(List.of(), store.get(from, PLAIN).claimed());
    }

    @Test
    void aRoundTakenInTheTeamIsNotPaidToTheNewOne() {
        inTeam(from, mate);
        store.put(team, Map.of(DAILY, done(100)));
        assertEquals(1, claim(from));
        // The mate ends the round, the next is done too: one round to take for each.
        assertEquals(1, claim(mate));
        store.put(team, Map.of(DAILY, new QuestProgress(List.of(1), 200, List.of(), 0, 1)));

        inTeam(to, mate);
        move();

        assertEquals(1, claim(to), "the new round");
        assertEquals(0, claim(to));
        store.put(team, Map.of(DAILY, done(100)));
        assertEquals(0, claim(to), "an old copy of the first one");
    }

    @Test
    void whileTheOldOneIsStillInATeamItsMarksStay() {
        inTeam(from, mate);
        store.put(team, Map.of(PLAIN, done(5)));
        store.setOwnClaims(from, PLAIN, List.of(0));
        store.setShopUsage(from, "t:offer", new ShopLimits.Usage(0, 1));
        store.addBalance(from, COIN, 50);

        store.movePlayer(from, to, false, false, 1000);

        assertEquals(List.of(0), store.get(from, PLAIN).claimed());
        assertEquals(1, store.shopUsage(from).get("t:offer").count());
        assertEquals(50, store.balance(to, COIN));
        assertFalse(empty(store.held(from)), "a second run after the team moved takes the rest");
    }

    @Test
    void owedRoundsOfTheSameTeamAreNotPaidTwice() {
        inTeam(from, to, mate);
        for (int round = 1; round <= 3; round++) {
            store.put(team, Map.of(DAILY, new QuestProgress(List.of(1), round * 100L, List.of(), 0, round - 1)));
            assertEquals(1, claim(mate));
        }
        assertEquals(1, claim(from));

        move();

        assertEquals(2, claim(to) + claim(to) + claim(to) + claim(to), "three rounds, one of them taken under the old id");
        assertNull(store.owed(to, DAILY));
    }

    @Test
    void owedRoundsOfDifferentTeamsBothWait() {
        store.setOwed(from, DAILY, new QuestProgress(List.of(1), 100, List.of(), 0, 1));
        store.setOwed(to, DAILY, new QuestProgress(List.of(1), 50, List.of(), 0, 0));

        move();

        assertEquals(new QuestProgress(List.of(1), 50, List.of(), 0, 2), store.owed(to, DAILY));
    }

    @Test
    void theOwnerOfAnOldStyleTeamTakesItAlong() {
        OwnTeams.replacedForTest = false;
        store.setTeam(from, from);
        store.setTeam(mate, from);
        store.put(from, Map.of(PLAIN, done(5)));

        move();

        assertEquals(to, store.teamOf(mate, MODE));
        assertEquals(to, store.teamOf(to, MODE));
        assertTrue(store.get(store.teamOf(mate, MODE), PLAIN).completed());
        assertEquals(2, store.memberCount(to));
        assertFalse(PlayerMove.bothInOwnTeams(store, from, to));
    }

    @Test
    void twoOldStyleTeamsAreAConflict() {
        OwnTeams.replacedForTest = false;
        store.setTeam(from, mate);
        store.setTeam(to, to);
        assertTrue(PlayerMove.bothInOwnTeams(store, from, to));

        OwnTeams.replacedForTest = true;
        assertFalse(PlayerMove.bothInOwnTeams(store, from, to), "they no longer count beside a team mod");
    }

    @Test
    void theirWalletsAreNeverNobodys() {
        store.addBalance(from, COIN, 50);
        assertEquals(1, OrphanWallets.find(store, List.of(team), id -> false).size(), "a player nothing else is known of");

        move();
        assertTrue(OrphanWallets.find(store, List.of(team), id -> false).isEmpty());
        // A block in a chunk that was not loaded still paid the old one.
        store.addBalance(from, COIN, 5);
        assertTrue(OrphanWallets.find(store, List.of(team), id -> false).isEmpty());
    }

    @Test
    void aWalletHandedOverBeforeIsNotMovedAgain() {
        store.addBalance(from, COIN, 50);
        store.moveBalances(from, team);

        move();

        assertEquals(50, store.balance(team, COIN));
        assertEquals(0, store.balance(to, COIN));
    }

    @Test
    void blocksClaimedBeforeTheMoveFollowTheirOwner() {
        move();
        ProgressStore loaded = ProgressStore.load(store.save(new CompoundTag(), null), null);

        assertEquals(to, loaded.movedTo(from, 0));
        assertEquals(to, loaded.movedTo(from, 999));
        assertEquals(from, loaded.movedTo(from, 1001), "claimed later by whoever has the old id now");
        assertEquals(mate, loaded.movedTo(mate, 0));

        loaded.movePlayer(to, from, false, true, 2000);
        assertEquals(from, loaded.movedTo(from, 0), "there and back");
        assertEquals(from, loaded.movedTo(to, 1500));
    }

    @Test
    void whoPlayedAloneJoinsTheTeamOfTheNewIdWithTheirProgress() {
        inTeam(to, mate);
        store.put(from, Map.of(PLAIN, done(5, 0)));
        store.addBalance(from, COIN, 50);
        store.put(team, Map.of(DAILY, done(7)));

        PlayerMoves.Done done = command();

        assertTrue(store.get(team, PLAIN).completed(), "the team's book shows what they did");
        assertTrue(store.get(team, DAILY).completed());
        assertEquals(List.of(0), store.get(to, PLAIN).claimed(), "not to take again");
        assertEquals(50, store.balance(to, COIN), "a wallet is the player's own in a team too");
        assertTrue(empty(store.held(from)));
        assertTrue(book(done.moved()).contains("progress goes to the team"), book(done.moved()));
    }

    @Test
    void whatTheTeamAlreadyDidIsTakenOnceByWhoTookItAlone() {
        inTeam(to, mate);
        store.put(from, Map.of(DAILY, done(5, 0)));
        store.put(team, Map.of(DAILY, done(7)));

        command();

        assertEquals(0, claim(to));
    }

    @Test
    void whoWasInThisVeryTeamBringsOnlyTheirMarks() {
        inTeam(from, mate);
        store.put(team, Map.of(PLAIN, done(5)));
        // Done alone before joining without bringing it: the team is not to have it from a move.
        store.put(from, Map.of(DAILY, done(3), PLAIN, new QuestProgress(List.of(), 0, List.of(0))));
        Map<ResourceLocation, QuestProgress> shared = new HashMap<>(store.team(team));
        teamsMove = () -> inTeam(to, mate);

        PlayerMoves.Done done = command();

        assertEquals(shared, store.team(team));
        assertEquals(List.of(0), store.get(to, PLAIN).claimed());
        assertFalse(book(done.moved()).contains("progress goes to the team"));
    }

    @Test
    void whatFailsAfterTheMoveIsNotAFailedMove() {
        store.put(from, Map.of(PLAIN, done(5, 0)));

        // Telling the players online throws here: there is no server.
        PlayerMoves.Done done = command();

        assertEquals("", book(done.failed()));
        assertFalse(book(done.moved()).isEmpty());
        assertTrue(store.get(to, PLAIN).completed());
    }

    @Test
    void nothingToMoveSaysNothing() {
        assertTrue(empty(store.held(from)));
        assertFalse(store.save(new CompoundTag(), null).contains("moved_players"));
    }
}
