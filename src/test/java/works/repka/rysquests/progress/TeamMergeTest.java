package works.repka.rysquests.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Two teams become one and, within half a minute, two again: neither coins nor quests get lost or come out twice. */
class TeamMergeTest {
    private static final String COIN = "coin";
    private static final ResourceLocation QUEST = ResourceLocation.parse("t:quest");

    private final ProgressStore store = new ProgressStore();
    private final TeamBridge bridge = new TeamBridge();
    private final UUID from = UUID.randomUUID();
    private final UUID into = UUID.randomUUID();

    private void coins(long theirs, long ours) {
        store.addBalance(from, COIN, theirs);
        store.addBalance(into, COIN, ours);
    }

    private void expect(long theirs, long ours) {
        assertEquals(theirs, store.balance(from, COIN));
        assertEquals(ours, store.balance(into, COIN));
    }

    @Test
    void theTreasuryMovesWithTheTeam() {
        coins(120, 30);

        bridge.merge(store, from, into);

        expect(0, 150);
    }

    @Test
    void anUndoGivesTheCoinsBack() {
        coins(120, 30);
        bridge.merge(store, from, into);

        bridge.undo(store, from, into);
        expect(120, 30);

        // A second undo has nothing to give.
        bridge.undo(store, from, into);
        expect(120, 30);
    }

    @Test
    void anUndoGivesBackNoMoreThanIsLeft() {
        coins(120, 30);
        bridge.merge(store, from, into);
        store.addBalance(into, COIN, -100);

        bridge.undo(store, from, into);

        expect(50, 0);
    }

    @Test
    void coinsEarnedMeanwhileStayWithTheTeamThatTookTheOtherIn() {
        coins(120, 0);
        bridge.merge(store, from, into);
        store.addBalance(into, COIN, 15);

        bridge.undo(store, from, into);

        expect(120, 15);
    }

    @Test
    void thePreviewNamesTheCoinsOnlyWhenThereAreSome() {
        assertEquals(1, TeamBridge.coinLines(Map.of(COIN, 120L)).size());
        assertTrue(TeamBridge.coinLines(Map.of(COIN, 0L)).isEmpty());
        assertTrue(TeamBridge.coinLines(Map.of()).isEmpty());
    }

    @Test
    void aSharedRewardTakenMeanwhileIsNotPaidAgain() {
        store.put(into, Map.of(QUEST, new QuestProgress(List.of(1), 50, List.of())));
        bridge.merge(store, from, into);
        store.put(into, Map.of(QUEST, new QuestProgress(List.of(1), 50, List.of(0))));

        bridge.undo(store, from, into);

        assertEquals(List.of(0), store.get(into, QUEST).claimed());
        assertFalse(store.get(from, QUEST).completed());
    }

    @Test
    void aSharedRewardOfTheMergedTeamIsNotPaidAgainEither() {
        store.put(from, Map.of(QUEST, new QuestProgress(List.of(1), 50, List.of())));
        bridge.merge(store, from, into);
        store.put(into, Map.of(QUEST, new QuestProgress(List.of(1), 50, List.of(0))));

        bridge.undo(store, from, into);

        assertEquals(List.of(0), store.get(from, QUEST).claimed());
        assertTrue(store.get(from, QUEST).completed());
        assertFalse(store.get(into, QUEST).completed());
    }

    @Test
    void aRoundPaidMeanwhileIsNotPaidAgain() {
        store.put(from, Map.of(QUEST, new QuestProgress(List.of(1), 50, List.of())));
        bridge.merge(store, from, into);
        // All the rewards were taken: the next round goes on.
        store.put(into, Map.of(QUEST, new QuestProgress(List.of(), 0, List.of(), 0, 1)));

        bridge.undo(store, from, into);

        assertFalse(store.get(from, QUEST).completed());
        assertEquals(1, store.get(from, QUEST).times());
        assertEquals(0, store.get(into, QUEST).times());
    }

    @Test
    void aQuestFinishedMeanwhileStaysWithOneTeam() {
        store.put(from, Map.of(QUEST, new QuestProgress(List.of(1), 0, List.of())));
        bridge.merge(store, from, into);
        store.put(into, Map.of(QUEST, new QuestProgress(List.of(2), 70, List.of())));

        bridge.undo(store, from, into);

        assertTrue(store.get(into, QUEST).completed());
        assertFalse(store.get(from, QUEST).completed());
        assertEquals(List.of(1), store.get(from, QUEST).tasks());
    }
}
