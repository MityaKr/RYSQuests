package works.repka.rysquests.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import works.repka.rysquests.data.ProgressMode;
import works.repka.rysquests.data.Quest;

/**
 * One round of a repeatable quest pays a player once (ADR-76), however often they leave the team with a copy of its progress and come
 * back; an honest new round and an owed one still pay.
 */
class RepeatableRoundOnceTest {
    private static final ResourceLocation DAILY = ResourceLocation.parse("t:daily");
    private static final ResourceLocation PLAIN = ResourceLocation.parse("t:plain");
    private static final ProgressMode MODE = ProgressMode.TEAM;
    /** Reward 0 is for each member, reward 1 only one of the team takes. */
    private static final Quest QUEST = Quest.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
            { "id": "t:daily", "title": "Daily", "tasks": [ { "type": "rysquests:checkbox" } ], "rewards": [
              { "type": "rysquests:xp", "levels": 1 },
              { "type": "rysquests:xp", "levels": 2, "team_mode": "once" } ],
              "repeatable": { "cooldown_minutes": 0 } }
            """)).getOrThrow();

    private final ProgressStore store = new ProgressStore();
    private final UUID team = UUID.randomUUID();
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();

    RepeatableRoundOnceTest() {
        store.setTeam(alice, team);
        store.setTeam(bob, team);
    }

    private void finish(UUID owner, long at) {
        QuestProgress before = store.get(owner, DAILY);
        store.put(owner, Map.of(DAILY, new QuestProgress(List.of(1), at, before.claimed(), 0, before.times())));
    }

    private QuestProgress view(UUID player) {
        UUID owner = store.teamOf(player, MODE);
        return store.memberView(QUEST, DAILY, owner, player, store.get(owner, DAILY));
    }

    /** Takes everything the book offers the player, as the server does. @return how many rewards were paid */
    private int claim(UUID player) {
        QuestProgress view = view(player);
        int waiting = view.completed() ? QUEST.rewards().size() - view.claimed().size() : 0;
        if (waiting == 0) {
            return 0;
        }
        QuestProgress owed = store.owed(player, DAILY);
        if (owed != null) {
            store.setOwed(player, DAILY, TeamRewards.owedAfterClaim(QUEST, owed, List.of(0, 1)));
        } else {
            UUID owner = store.teamOf(player, MODE);
            store.put(owner, Map.of(DAILY, store.closeRound(QUEST, owner, player, List.of(0, 1), MODE, 0)));
        }
        return waiting;
    }

    private void leaveWithCopy(UUID player) {
        store.copyTeam(store.teamOf(player, MODE), player);
        store.leaveTeam(player);
    }

    private void join(UUID player, UUID into, boolean carry) {
        store.setTeam(player, into);
        if (carry) {
            store.mergeInto(player, into);
        }
    }

    private void leavingAndComingBackPaysOnce(boolean carry) {
        finish(team, 100);
        leaveWithCopy(alice);
        assertEquals(2, claim(alice), "the copy pays her once");

        for (int i = 0; i < 3; i++) {
            join(alice, team, carry);
            assertTrue(view(alice).completed(), "the round still waits for Bob");
            assertEquals(0, claim(alice), "not again in the team");
            leaveWithCopy(alice);
            assertFalse(store.get(alice, DAILY).completed(), "the copy brings the next round, not the paid one");
            assertTrue(store.get(alice, DAILY).everDone());
            assertEquals(0, claim(alice));
        }
        assertEquals(2, claim(bob), "Bob loses nothing");
    }

    @Test
    void comingBackFromScratchPaysNoSecondTime() {
        leavingAndComingBackPaysOnce(false);
    }

    @Test
    void comingBackWithProgressPaysNoSecondTime() {
        leavingAndComingBackPaysOnce(true);
    }

    @Test
    void anHonestNewRoundPaysEveryone() {
        finish(team, 100);
        leaveWithCopy(alice);
        claim(alice);
        join(alice, team, false);
        assertEquals(2, claim(bob));
        assertNull(store.owed(alice, DAILY), "she took this round alone, nothing of it is owed");

        finish(team, 200);
        assertEquals(2, claim(alice), "the round done together pays her");
        assertEquals(1, claim(bob), "and him, but for the reward only one of the team takes");
        assertEquals(0, claim(alice));
        assertEquals(0, claim(bob));
    }

    @Test
    void aRoundCountOfOnesOwnDoesNotHideTheTeamsRound() {
        // Ten rounds alone, then a team on its first: the counts say nothing about whose round is paid.
        store.put(alice, Map.of(DAILY, new QuestProgress(List.of(), 0, List.of(), 0, 10)));
        finish(team, 300);

        assertEquals(2, claim(alice));
    }

    @Test
    void owedRoundsSurviveLeavingAndComingBack() {
        finish(team, 100);
        assertEquals(2, claim(bob));
        finish(team, 200);
        assertEquals(2, claim(bob));
        QuestProgress owed = store.owed(alice, DAILY);
        assertNotNull(owed);
        assertEquals(1, owed.times());

        leaveWithCopy(alice);
        join(alice, team, false);

        assertEquals(1, claim(alice), "the first round");
        assertEquals(1, claim(alice), "the second round");
        assertEquals(0, claim(alice));
        assertNull(store.owed(alice, DAILY));
    }

    @Test
    void anOwedRoundIsNotPaidAgainFromAFriendsCopy() {
        UUID carol = UUID.randomUUID();
        store.setTeam(carol, team);
        finish(team, 100);
        leaveWithCopy(carol);
        assertEquals(2, claim(bob));
        // Alice is owed the round and joins Carol, whose copy still holds it.
        UUID other = UUID.randomUUID();
        store.setTeam(carol, other);
        store.mergeInto(carol, other);
        store.leaveTeam(alice);
        join(alice, other, false);

        assertEquals(1, claim(alice), "what she was owed");
        assertEquals(0, claim(alice), "the same round in Carol's team");
        assertEquals(2, claim(carol));
        assertNull(store.owed(alice, DAILY));
    }

    @Test
    void aRoundNobodyHasAnythingLeftOfIsKnown() {
        finish(team, 100);
        leaveWithCopy(alice);
        claim(alice);
        join(alice, team, false);
        assertTrue(store.roundWaits(QUEST, team, alice, MODE), "Bob has not taken it");

        claim(bob);
        // An old copy brings the round back to a team where everyone had it.
        finish(team, 100);

        assertFalse(store.roundWaits(QUEST, team, alice, MODE));
        assertEquals(0, claim(alice));
        assertEquals(0, claim(bob));
    }

    @Test
    void ordinaryQuestsKeepTheirCompletionAndClaims() {
        finish(team, 100);
        store.put(team, Map.of(PLAIN, new QuestProgress(List.of(1), 100, List.of())));
        leaveWithCopy(alice);
        claim(alice);
        store.put(alice, Map.of(PLAIN, store.get(alice, PLAIN).withClaimed(List.of(0))));
        join(alice, team, false);

        leaveWithCopy(alice);

        assertTrue(store.get(alice, PLAIN).completed());
        assertEquals(List.of(0), store.get(alice, PLAIN).claimed());
    }

    @Test
    void settledRoundsAreSavedAndTheOldestGivesWay() {
        for (int round = 1; round <= ProgressStore.SETTLED_KEPT + 1; round++) {
            finish(team, round);
            assertTrue(claim(bob) > 0);
        }

        ProgressStore loaded = ProgressStore.load(store.save(new CompoundTag(), null), null);

        assertTrue(loaded.settled(bob, DAILY, ProgressStore.SETTLED_KEPT + 1));
        assertTrue(loaded.settled(alice, DAILY, 2), "a round that is owed to her");
        assertFalse(loaded.settled(bob, DAILY, 1));
        assertFalse(loaded.settled(bob, DAILY, 0));
    }

    @Test
    void savesFromBeforeLoadWithNothingSettled() {
        CompoundTag old = new ProgressStore().save(new CompoundTag(), null);

        assertFalse(old.contains("settled_rounds"));
        assertFalse(ProgressStore.load(old, null).settled(bob, DAILY, 100));
    }
}
