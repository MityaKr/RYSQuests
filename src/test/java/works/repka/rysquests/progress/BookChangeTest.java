package works.repka.rysquests.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.QuestShape;
import works.repka.rysquests.migrate.Migration;

/** A new version of a book over a saved world (ADR-77): what was taken stays taken, whatever happened to the lists. */
class BookChangeTest {
    private static final ResourceLocation QUEST = ResourceLocation.parse("t:q");
    private static final ResourceLocation RENAMED = ResourceLocation.parse("t:new");
    private static final String XP = "{\"type\":\"rysquests:xp\",\"levels\":1}";
    private static final String APPLES = "{\"type\":\"rysquests:item\",\"item\":\"minecraft:apple\",\"count\":4}";
    private static final String MORE_APPLES = "{\"type\":\"rysquests:item\",\"item\":\"minecraft:apple\",\"count\":32}";
    private static final String BREAD = "{\"type\":\"rysquests:item\",\"item\":\"minecraft:bread\",\"count\":4}";

    private final UUID alice = UUID.randomUUID();

    private static Quest quest(ResourceLocation id, String... rewards) {
        return Quest.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"id\":\"" + id + "\",\"title\":\"q\",\"tasks\":[{\"type\":\"rysquests:checkbox\"}],\"rewards\":["
                + String.join(",", rewards) + "],\"repeatable\":{\"cooldown_minutes\":0}}")).getOrThrow();
    }

    private static Map<ResourceLocation, QuestShape> shapes(Quest... quests) {
        return Arrays.stream(quests).collect(Collectors.toMap(Quest::id, quest -> QuestShape.of(quest, JsonOps.INSTANCE)));
    }

    private static List<Integer> after(List<Integer> claimed, Quest before, Quest now) {
        ProgressRemap.Mapping mapping = ProgressRemap.between(QuestShape.of(before, JsonOps.INSTANCE), QuestShape.of(now, JsonOps.INSTANCE));
        return ProgressRemap.apply(new QuestProgress(List.of(1), 5, claimed), mapping).claimed();
    }

    private static ProgressStore reopened(ProgressStore store) {
        return ProgressStore.load(store.save(new CompoundTag(), null), null);
    }

    private static ProgressShapes.Plan load(ProgressStore store, Quest... book) {
        ProgressShapes.Plan plan = store.bookPlan(shapes(book), Map.of());
        store.followBook(plan, id -> Arrays.stream(book).filter(quest -> quest.id().equals(id)).findFirst().orElseThrow());
        store.adoptBook(shapes(book));
        return plan;
    }

    @Test
    void aRewardInAnotherAmountAndPlaceIsStillTheSame() {
        assertEquals(List.of(1), after(List.of(0), quest(QUEST, APPLES, XP), quest(QUEST, XP, MORE_APPLES)));
        assertEquals(List.of(0), after(List.of(1), quest(QUEST, APPLES, XP), quest(QUEST, XP, MORE_APPLES)));
    }

    @Test
    void theVerySameRewardGoesBeforeASimilarOne() {
        assertEquals(List.of(2), after(List.of(1), quest(QUEST, XP, APPLES), quest(QUEST, XP, MORE_APPLES, APPLES)));
    }

    @Test
    void aTakenRewardThatIsGoneLeavesNothingNewToTake() {
        // Apples were taken, bread came in their place: it may be the same reward in a new form.
        assertEquals(List.of(1), after(List.of(0), quest(QUEST, APPLES, XP), quest(QUEST, XP, BREAD)));
    }

    @Test
    void aTakenRewardThatWentAndCameBackIsStillTaken() {
        ProgressStore store = new ProgressStore();
        Quest both = quest(QUEST, APPLES, XP);
        load(store, both);
        store.put(alice, Map.of(QUEST, new QuestProgress(List.of(1), 5, List.of(1))));
        load(store, both);

        load(store, quest(QUEST, APPLES));
        assertEquals(List.of(), store.get(alice, QUEST).claimed());
        store = reopened(store);
        load(store, both);

        assertEquals(List.of(1), store.get(alice, QUEST).claimed());
        assertEquals(List.of(), store.get(alice, QUEST).gone(), "in the list again, so there is nothing to remember");
    }

    @Test
    void aTakenRewardComesBackBesideItsReplacement() {
        ProgressStore store = new ProgressStore();
        load(store, quest(QUEST, APPLES, XP));
        store.put(alice, Map.of(QUEST, new QuestProgress(List.of(1), 5, List.of(0))));
        load(store, quest(QUEST, APPLES, XP));

        load(store, quest(QUEST, BREAD, XP));
        load(store, quest(QUEST, BREAD, XP, MORE_APPLES));

        assertEquals(List.of(0, 2), store.get(alice, QUEST).claimed(), "xp is still there to take");
    }

    @Test
    void aRewardNobodyTookComesBackToTake() {
        ProgressStore store = new ProgressStore();
        load(store, quest(QUEST, APPLES, XP));
        store.put(alice, Map.of(QUEST, new QuestProgress(List.of(1), 5, List.of(0))));
        load(store, quest(QUEST, APPLES, XP));

        load(store, quest(QUEST, APPLES, BREAD, XP));
        load(store, quest(QUEST, APPLES, BREAD));
        load(store, quest(QUEST, APPLES, XP, BREAD));

        assertEquals(List.of(0), store.get(alice, QUEST).claimed());
    }

    @Test
    void aRewardAddedToAFinishedQuestIsNotPaidLater() {
        assertEquals(List.of(0, 1), after(List.of(0), quest(QUEST, APPLES), quest(QUEST, APPLES, XP)));
    }

    @Test
    void whatWasNotTakenStaysToTake() {
        assertEquals(List.of(), after(List.of(), quest(QUEST, APPLES), quest(QUEST, XP, APPLES)));
        assertEquals(List.of(1), after(List.of(0), quest(QUEST, APPLES, BREAD), quest(QUEST, BREAD, APPLES, XP)));
    }

    @Test
    void theSaveRemembersWhichListItsNumbersMean() {
        ProgressStore store = new ProgressStore();
        load(store, quest(QUEST, APPLES, XP));
        store.put(alice, Map.of(QUEST, new QuestProgress(List.of(1), 5, List.of(0))));

        ProgressStore next = reopened(store);
        assertFalse(load(next, quest(QUEST, XP, APPLES)).empty());
        assertEquals(List.of(1), next.get(alice, QUEST).claimed());

        // Not a second time, neither now nor after another restart.
        assertTrue(load(next, quest(QUEST, XP, APPLES)).empty());
        next = reopened(next);
        assertTrue(load(next, quest(QUEST, XP, APPLES)).empty());
        assertEquals(List.of(1), next.get(alice, QUEST).claimed());
    }

    @Test
    void aSaveFromBeforeTakesTheBookAsItIs() {
        ProgressStore store = new ProgressStore();
        store.put(alice, Map.of(QUEST, new QuestProgress(List.of(1), 5, List.of(0))));
        CompoundTag old = store.save(new CompoundTag(), null);
        old.remove("shapes");
        old.remove("mod_version");

        ProgressStore loaded = ProgressStore.load(old, null);

        assertEquals("", loaded.writtenBy());
        assertTrue(load(loaded, quest(QUEST, XP, APPLES)).empty());
        assertEquals(List.of(0), loaded.get(alice, QUEST).claimed());
        assertFalse(load(loaded, quest(QUEST, APPLES, XP)).empty(), "from here on the lists are known");
    }

    @Test
    void onlyQuestsWithProgressAreSavedAndCounted() {
        ProgressStore store = new ProgressStore();
        load(store, quest(QUEST, APPLES));

        assertTrue(store.save(new CompoundTag(), null).getCompound("shapes").getCompound("quests").isEmpty());
        assertTrue(load(store, quest(QUEST, XP)).empty());
    }

    @Test
    void aRenamedQuestIsComparedWithItsNewSelf() {
        ProgressStore store = new ProgressStore();
        load(store, quest(QUEST, APPLES, XP));
        store.put(alice, Map.of(QUEST, new QuestProgress(List.of(1), 5, List.of(0))));
        Quest now = quest(RENAMED, XP, APPLES);
        Map<ResourceLocation, ResourceLocation> moves = ProgressShapes.moves(List.of(new Migration.Rename("1", QUEST, RENAMED)));

        ProgressShapes.Plan plan = store.bookPlan(shapes(now), moves);
        store.followBook(plan, id -> now);

        assertEquals(Set.of(QUEST), plan.renamed());
        assertEquals(List.of(1), store.get(alice, QUEST).claimed(), "in the new order, before the migration moves it");
    }

    @Test
    void renamesThatLeadInACircleEnd() {
        ResourceLocation other = ResourceLocation.parse("t:other");
        Map<ResourceLocation, ResourceLocation> moves = new HashMap<>(Map.of(QUEST, other, other, QUEST));

        assertTrue(Set.of(QUEST, other).contains(ProgressShapes.follow(QUEST, moves)));
    }

    @Test
    void aQuestThatIsGoneIsNamedOnceAndMatchedWhenItComesBack() {
        ProgressStore store = new ProgressStore();
        load(store, quest(QUEST, APPLES, XP), quest(RENAMED));
        store.put(alice, Map.of(QUEST, new QuestProgress(List.of(1), 5, List.of(0))));

        assertEquals(Set.of(QUEST), load(store, quest(RENAMED)).gone());
        store = reopened(store);
        assertTrue(load(store, quest(RENAMED)).empty());

        load(store, quest(QUEST, XP, APPLES), quest(RENAMED));
        assertEquals(List.of(1), store.get(alice, QUEST).claimed());
    }

    @Test
    void anOwedRoundWithNothingLeftGoesAway() {
        ProgressStore store = new ProgressStore();
        load(store, quest(QUEST, APPLES, XP));
        store.setOwed(alice, QUEST, new QuestProgress(List.of(), 5, List.of(0), 0, 1));

        load(store, quest(QUEST, APPLES));
        assertEquals(new QuestProgress(List.of(), 5, List.of(), 0, 0), store.owed(alice, QUEST), "the reward still owed is gone, the next round is whole");

        load(store, quest(QUEST));
        assertNull(store.owed(alice, QUEST));
    }

    @Test
    void anOwedRoundFollowsItsRewards() {
        ProgressStore store = new ProgressStore();
        load(store, quest(QUEST, APPLES, XP));
        store.setOwed(alice, QUEST, new QuestProgress(List.of(), 5, List.of(0), 0, 1));

        load(store, quest(QUEST, XP, APPLES));

        assertEquals(List.of(1), store.owed(alice, QUEST).claimed());
    }
}
