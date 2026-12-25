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
    void takingOneApartKeepsEveryRecordWhereItIs() {
        teamMod();
        store.put(owner, Map.of(PLAIN, new QuestProgress(List.of(1), 100, List.of(0))));
        store.put(mate, Map.of(DAILY, new QuestProgress(List.of(1), 50, List.of())));
        List<UUID> limits = new ArrayList<>();

        assertEquals(owner, OwnTeams.leave(store, mate, limits::add));
        assertEquals(owner, OwnTeams.leave(store, owner, limits::add));

        assertEquals(List.of(owner), limits, "only the mate had another's purchases to keep");
        assertTrue(store.get(owner, PLAIN).completed());
        assertFalse(store.get(mate, PLAIN).completed(), "what was done together is not doubled");
        assertTrue(store.get(mate, DAILY).completed(), "the mate's own is not lost");
        assertNull(OwnTeams.leave(store, mate, limits::add), "once");
    }

    @Test
    void inARealTeamTheOldOneOnlyDisappears() {
        teamMod(owner, mate);
        List<UUID> limits = new ArrayList<>();

        assertEquals(owner, OwnTeams.leave(store, mate, limits::add));

        assertTrue(limits.isEmpty());
        assertEquals(real, store.teamOf(mate, MODE));
    }

    @Test
    void aRepeatableRoundPaysOnceThroughTheOldTeamAndARealOneAndItsEnd() {
        OwnTeams.replacedForTest = false;
        store.put(owner, Map.of(DAILY, new QuestProgress(List.of(1), 100, List.of())));
        assertEquals(1, claim(mate), "the round done together in the old team");

        // They meet in a real team, which takes in the progress of both, and it breaks up with a copy for each.
        teamMod(owner, mate);
        OwnTeams.leave(store, mate, team -> { });
        OwnTeams.leave(store, owner, team -> { });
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
