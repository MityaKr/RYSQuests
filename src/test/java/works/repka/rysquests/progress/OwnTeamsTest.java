package works.repka.rysquests.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import works.repka.ryscore.team.TeamsApi;
import works.repka.rysquests.data.ProgressMode;
import works.repka.rysquests.data.Quest;

/** Teams made with /rysquests team beside a team mod (ADR-78): they no longer count, and taking one apart loses and doubles nothing. */
class OwnTeamsTest {
    private static final ProgressMode MODE = ProgressMode.TEAM;
    private static final ResourceLocation PLAIN = ResourceLocation.parse("t:plain");
    private static final ResourceLocation DAILY = ResourceLocation.parse("t:daily");
    private static final Quest QUEST = Quest.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
            { "id": "t:daily", "title": "Daily", "tasks": [ { "type": "rysquests:checkbox" } ],
              "rewards": [ { "type": "rysquests:xp", "levels": 1 } ], "repeatable": { "cooldown_minutes": 0 } }
            """)).getOrThrow();
    /** The first reward is everyone's, the second goes to one of the team. */
    private static final Quest PLAIN_QUEST = Quest.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
            { "id": "t:plain", "title": "Plain", "tasks": [ { "type": "rysquests:checkbox" } ],
              "rewards": [ { "type": "rysquests:xp", "levels": 1 }, { "type": "rysquests:xp", "levels": 2, "team_mode": "once" } ] }
            """)).getOrThrow();
    private static final Map<ResourceLocation, Quest> BOOK = Map.of(PLAIN, PLAIN_QUEST, DAILY, QUEST);

    private final TeamsApi before = TeamsApi.get();
    private final ProgressStore store = new ProgressStore();
    private final UUID owner = UUID.randomUUID();
    private final UUID mate = UUID.randomUUID();
    private final UUID real = UUID.randomUUID();

    OwnTeamsTest() {
        store.setTeam(owner, owner);
        store.setTeam(mate, owner);
    }

    @AfterEach
    void restore() {
        OwnTeams.replacedForTest = null;
        TeamsApi.provide(before);
    }

    /** RYSTeams stands, with these players in one team of its own and everyone else alone. */
    private void teamMod(UUID... together) {
        Set<UUID> members = Set.of(together);
        OwnTeams.replacedForTest = true;
        TeamsApi.provide(new TeamsApi() {
            @Override
            public UUID teamOf(UUID player) {
                return members.contains(player) ? real : player;
            }

            @Override
            public Collection<UUID> members(UUID team) {
                return team.equals(real) ? members : List.of(team);
            }

            @Override
            public boolean can(UUID player, String permission) {
                return false;
            }

            @Override
            public void post(UUID team, Post post) {
            }
        });
    }

    private UUID leave(UUID player, List<UUID> limits) {
        return OwnTeams.leave(store, player, true, id -> BOOK.get(id), limits::add);
    }

    private QuestProgress view(UUID player) {
        UUID team = store.teamOf(player, MODE);
        return store.memberView(QUEST, DAILY, team, player, store.get(team, DAILY));
    }

    private int claim(UUID player) {
        QuestProgress view = view(player);
        if (!view.completed() || !view.claimed().isEmpty()) {
            return 0;
        }
        QuestProgress owed = store.owed(player, DAILY);
        if (owed != null) {
            store.setOwed(player, DAILY, TeamRewards.owedAfterClaim(QUEST, owed, List.of(0)));
        } else {
            UUID team = store.teamOf(player, MODE);
            store.put(team, Map.of(DAILY, store.closeRound(QUEST, team, player, List.of(0), MODE, 0)));
        }
        return 1;
    }

    @Test
    void withoutATeamModTheyWorkAsBefore() {
        OwnTeams.replacedForTest = false;

        assertEquals(owner, store.teamOf(mate, MODE));
        assertEquals(2, store.memberCount(owner));
        assertEquals(Set.of(owner, mate), Set.copyOf(store.roundMembers(owner, MODE)));
    }

    @Test
    void besideATeamModAPlayerItKnowsAsAloneIsAlone() {
        teamMod();

        assertEquals(mate, store.teamOf(mate, MODE));
        assertEquals(owner, store.teamOf(owner, MODE));
        assertEquals(0, store.memberCount(owner));
        assertEquals(List.of(), store.roundMembers(owner, MODE), "a player alone is owed nothing");
    }

    @Test
    void theOwnerKeepsTheirRecordAsItIs() {
        teamMod();
        store.put(owner, Map.of(PLAIN, new QuestProgress(List.of(1), 100, List.of(0))));
        store.put(mate, Map.of(DAILY, new QuestProgress(List.of(1), 50, List.of())));
        Map<ResourceLocation, QuestProgress> before = Map.copyOf(store.team(owner));
        List<UUID> limits = new ArrayList<>();

        assertEquals(owner, leave(mate, limits));
        assertEquals(before, store.team(owner), "a copy takes nothing from them");
        assertEquals(owner, leave(owner, limits));

        assertEquals(before, store.team(owner));
        assertEquals(List.of(owner), limits, "only the mate had another's purchases to keep");
    }

    @Test
    void aMateGoesOnWithWhatTheTeamDid() {
        teamMod();
        store.put(owner, Map.of(PLAIN, new QuestProgress(List.of(1), 100, List.of(0)), DAILY, new QuestProgress(List.of(), 0, List.of(), 0, 3)));

        assertEquals(owner, leave(mate, new ArrayList<>()));

        assertTrue(store.get(mate, PLAIN).completed());
        assertEquals(List.of(), store.get(mate, PLAIN).claimed(), "the owner took their own, the mate's still waits as it did in the team");
        assertEquals(3, store.get(mate, DAILY).times());
    }

    @Test
    void whatWasTakenIsNotGivenAgain() {
        teamMod();
        // The owner's record of 3.0: the reward for one of the team is taken, and the mate took their own.
        store.put(owner, Map.of(PLAIN, new QuestProgress(List.of(1), 100, List.of(1))));
        store.setOwnClaims(mate, PLAIN, List.of(0));

        leave(mate, new ArrayList<>());

        assertEquals(Set.of(0, 1), Set.copyOf(store.get(mate, PLAIN).claimed()));
    }

    @Test
    void aMateKeepsWhatTheyDidThemselves() {
        teamMod();
        ResourceLocation more = ResourceLocation.parse("t:more");
        store.put(owner, Map.of(PLAIN, new QuestProgress(List.of(1), 100, List.of())));
        store.put(mate, Map.of(PLAIN, new QuestProgress(List.of(1), 40, List.of(0)), more, new QuestProgress(List.of(1), 50, List.of(0))));

        leave(mate, new ArrayList<>());

        assertEquals(List.of(0), store.get(mate, PLAIN).claimed());
        assertTrue(store.get(mate, PLAIN).completed());
        assertEquals(new QuestProgress(List.of(1), 50, List.of(0)), store.get(mate, more));
    }

    @Test
    void comingAgainChangesNothing() {
        teamMod();
        store.put(owner, Map.of(PLAIN, new QuestProgress(List.of(1), 100, List.of())));
        List<UUID> limits = new ArrayList<>();
        leave(mate, limits);
        Map<ResourceLocation, QuestProgress> once = Map.copyOf(store.team(mate));
        store.put(owner, Map.of(DAILY, new QuestProgress(List.of(1), 200, List.of())));

        assertNull(leave(mate, limits));

        assertEquals(once, store.team(mate), "what the owner did since is theirs");
        assertEquals(1, limits.size());
    }

    @Test
    void anOwedRoundOfTheOldTeamIsPaidOnce() {
        OwnTeams.replacedForTest = false;
        store.put(owner, Map.of(DAILY, new QuestProgress(List.of(1), 100, List.of())));
        assertEquals(1, claim(owner), "the owner ends the round, the mate is owed it");
        teamMod();
        leave(mate, new ArrayList<>());

        assertEquals(1, claim(mate));
        assertEquals(0, claim(mate));
        assertEquals(0, claim(owner));
    }

    @Test
    void aBookWithoutSharedProgressGivesNothingOfTheOwners() {
        teamMod();
        store.put(owner, Map.of(PLAIN, new QuestProgress(List.of(1), 100, List.of())));

        assertEquals(owner, OwnTeams.leave(store, mate, false, BOOK::get, team -> { }));

        assertFalse(store.get(mate, PLAIN).completed());
        assertNull(store.ownTeam(mate));
    }

    @Test
    void inARealTeamTheOldOneOnlyDisappears() {
        teamMod(owner, mate);
        store.put(owner, Map.of(PLAIN, new QuestProgress(List.of(1), 100, List.of())));
        store.put(real, Map.of(DAILY, new QuestProgress(List.of(1), 70, List.of())));
        store.setOwnClaims(mate, DAILY, List.of(0));
        Map<ResourceLocation, QuestProgress> own = Map.copyOf(store.team(mate));
        Map<ResourceLocation, QuestProgress> shared = Map.copyOf(store.team(real));
        List<UUID> limits = new ArrayList<>();

        assertEquals(owner, leave(mate, limits));

        assertTrue(limits.isEmpty());
        assertEquals(real, store.teamOf(mate, MODE));
        assertEquals(own, store.team(mate));
        assertEquals(shared, store.team(real));
        assertNull(store.ownTeam(mate));
    }

    @Test
    void aRepeatableRoundPaysOnceThroughTheOldTeamAndARealOneAndItsEnd() {
        OwnTeams.replacedForTest = false;
        store.put(owner, Map.of(DAILY, new QuestProgress(List.of(1), 100, List.of())));
        assertEquals(1, claim(mate), "the round done together in the old team");

        // They meet in a real team, which takes in the progress of both, and it breaks up with a copy for each.
        teamMod(owner, mate);
        leave(mate, new ArrayList<>());
        leave(owner, new ArrayList<>());
        store.mergeInto(owner, real);
        store.mergeInto(mate, real);
        assertEquals(0, claim(mate), "not again in the real team");
        store.copyTeam(real, mate);
        store.copyTeam(real, owner);
        teamMod();

        assertEquals(0, claim(mate), "nor from the copy");
        assertEquals(1, claim(owner), "the owner has not taken it yet");
        assertEquals(0, claim(owner));
    }

    @Test
    void onlyTheTeamCommandIsAnswered() {
        assertTrue(OwnTeams.asksForTeam("rysquests team"));
        assertTrue(OwnTeams.asksForTeam("/rysquests  team invite Kifa"));
        assertFalse(OwnTeams.asksForTeam("rysquests teams"));
        assertFalse(OwnTeams.asksForTeam("rysquests wallet orphans"));
        assertFalse(OwnTeams.asksForTeam("say rysquests team"));
    }
}
