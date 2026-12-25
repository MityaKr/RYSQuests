package works.repka.rysquests.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import works.repka.ryscore.builds.BuildProgress;
import works.repka.ryscore.builds.BuildSource;
import works.repka.ryscore.builds.Builds;
import works.repka.rysquests.data.BookMeta;
import works.repka.rysquests.data.BookReport;
import works.repka.rysquests.data.BuildCheck;
import works.repka.rysquests.data.Chapter;
import works.repka.rysquests.data.ProgressMode;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.QuestShape;
import works.repka.rysquests.data.QuestBook;
import works.repka.rysquests.data.QuestOptions;
import works.repka.rysquests.data.RequiresMode;
import works.repka.rysquests.data.TaskDef;
import works.repka.rysquests.task.BuildTask;
import works.repka.rysquests.task.ItemRef;
import works.repka.rysquests.task.ItemTask;

/** The "build" task (ADR-74): what the JSON says, whose machines count, and that what was built once stays counted. */
class BuildTaskTest {
    private static final ResourceLocation MILL = ResourceLocation.parse("eod:rolling_mill");
    private static final ResourceLocation FURNACE = ResourceLocation.parse("eod:furnace");
    private static final ResourceLocation CHAPTER = ResourceLocation.parse("t:c");
    private static final ResourceLocation QUEST = ResourceLocation.parse("t:c/mill");
    private static final UUID ANN = new UUID(1, 1);
    private static final UUID BOB = new UUID(1, 2);
    private static final long NOW = 1_800_000_000_000L;

    /** A mod with two machines: the mill of one stage and the furnace of three. The core keeps every source, so there is one for all tests. */
    private static final class Machines implements BuildSource {
        boolean installed;
        final Map<UUID, Map<ResourceLocation, Integer>> built = new HashMap<>();
        final Map<UUID, BuildProgress> standing = new HashMap<>();

        @Override
        public List<ResourceLocation> all() {
            return installed ? List.of(MILL, FURNACE) : List.of();
        }

        @Override
        public boolean known(ResourceLocation build) {
            return all().contains(build);
        }

        @Override
        public Component name(ResourceLocation build) {
            return Component.literal(build.getPath());
        }

        @Override
        public int stages(ResourceLocation build) {
            return build.equals(FURNACE) ? 3 : 1;
        }

        @Override
        @Nullable
        public ResourceLocation of(ItemStack stack) {
            return null;
        }

        @Override
        public BuildProgress progress(@Nullable UUID owner, ResourceLocation build, int stage) {
            return standing.getOrDefault(owner, new BuildProgress(0, 144, false, 0, null, List.of(new BuildProgress.Missing(new ItemStack(Items.LEVER), 1))));
        }

        @Override
        public int builtStage(@Nullable UUID owner, ResourceLocation build) {
            return owner == null ? built.values().stream().mapToInt(own -> own.getOrDefault(build, 0)).max().orElse(0)
                    : built.getOrDefault(owner, Map.of()).getOrDefault(build, 0);
        }

        @Override
        public Builds.Shown show(ServerPlayer player, ResourceLocation build, int stage) {
            return Builds.Shown.GHOST;
        }
    }

    private static final Machines MACHINES = new Machines();

    @BeforeAll
    static void install() {
        Builds.register(MACHINES);
    }

    @BeforeEach
    void clean() {
        MACHINES.installed = true;
        MACHINES.built.clear();
        MACHINES.standing.clear();
    }

    private static BuildTask task(ResourceLocation build, int stage) {
        return new BuildTask(build, stage, Optional.empty());
    }

    private static Quest quest(TaskDef... tasks) {
        return new Quest(QUEST, Optional.of(CHAPTER), Optional.empty(), "t", Optional.empty(), Optional.empty(), Optional.empty(), List.of(), RequiresMode.ALL,
                Optional.empty(), List.of(tasks), List.of(), Optional.empty(), QuestOptions.DEFAULT);
    }

    private static QuestBook book(Quest quest) {
        Chapter chapter = new Chapter(CHAPTER, "c", Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), List.of(), List.of(), false, Chapter.STORY);
        return QuestBook.create(BookMeta.DEFAULT, List.of(chapter), List.of(quest), List.of(), List.of(), "");
    }

    @Test
    void theJsonNamesABuildingAndMaybeAStage() {
        BuildTask plain = (BuildTask) parse("{\"build\": \"eod:rolling_mill\"}");
        assertEquals(MILL, plain.build());
        assertEquals(1, plain.stage());
        assertEquals(1, plain.target());
        assertEquals(3, ((BuildTask) parse("{\"build\": \"eod:furnace\", \"stage\": 3}")).stage());
        assertTrue(BuildTask.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).error().isPresent(), "a task without a building is refused");
        assertTrue(BuildTask.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("{\"build\": \"a:b\", \"stage\": 0}")).error().isPresent());
        assertEquals(plain, BuildTask.CODEC.codec().parse(JsonOps.INSTANCE, BuildTask.CODEC.codec().encodeStart(JsonOps.INSTANCE, plain).getOrThrow()).getOrThrow());
    }

    private static TaskDef parse(String json) {
        return BuildTask.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void aMachineBuiltBeforeTheQuestCompletesItAtOnce() {
        MACHINES.built.put(ANN, Map.of(MILL, 1));
        BuildTask task = task(MILL, 1);
        int value = BuildOwners.of(new ProgressStore(), ANN, ProgressMode.TEAM).value(task, 0);

        QuestProgress after = QuestLogic.afterPoll(quest(task), QuestProgress.EMPTY, List.of(value), true, NOW).orElseThrow();

        assertTrue(after.completed());
    }

    @Test
    void theWholeTeamCountsWithoutATeamMod() {
        ProgressStore store = new ProgressStore();
        store.setTeam(BOB, ANN);
        store.setTeam(ANN, ANN);
        MACHINES.built.put(BOB, Map.of(MILL, 1));
        MACHINES.standing.put(BOB, new BuildProgress(113, 144, false, 2, null, List.of()));

        assertEquals(1, BuildOwners.of(store, ANN, ProgressMode.TEAM).value(task(MILL, 1), 0), "a machine of a member is the team's");
        assertEquals(113, BuildOwners.of(store, ANN, ProgressMode.TEAM).progress(MILL, 1).have(), "the best of the members is shown");
        assertEquals(0, BuildOwners.of(store, ANN, ProgressMode.SOLO).value(task(MILL, 1), 0), "alone, only one's own");
        assertEquals(1, BuildOwners.of(new ProgressStore(), ANN, ProgressMode.SERVER).value(task(MILL, 1), 0), "the whole server, whoever built it");
    }

    @Test
    void aMachineTakenApartStaysCounted() {
        BuildOwners owners = BuildOwners.of(new ProgressStore(), ANN, ProgressMode.TEAM);
        MACHINES.built.put(ANN, Map.of(MILL, 1));
        int value = owners.value(task(MILL, 1), 0);
        MACHINES.built.clear();
        assertEquals(1, owners.value(task(MILL, 1), value));
    }

    @Test
    void aStageIsReachedOrPassed() {
        BuildOwners owners = BuildOwners.of(new ProgressStore(), ANN, ProgressMode.TEAM);
        MACHINES.built.put(ANN, Map.of(FURNACE, 1));
        assertEquals(1, owners.value(task(FURNACE, 1), 0));
        assertEquals(0, owners.value(task(FURNACE, 2), 0));
        MACHINES.built.put(ANN, Map.of(FURNACE, 3));
        assertEquals(1, owners.value(task(FURNACE, 2), 0), "a jump over the stage counts it");
        assertEquals(1, owners.value(task(FURNACE, 9), 0), "a stage beyond the last one means the last one");
    }

    @Test
    void withoutAModWithMachinesTheTaskWaits() {
        MACHINES.built.put(ANN, Map.of(MILL, 1));
        MACHINES.installed = false;
        BuildOwners owners = BuildOwners.of(new ProgressStore(), ANN, ProgressMode.TEAM);
        assertEquals(0, owners.value(task(MILL, 1), 0));
        assertEquals(1, owners.value(task(MILL, 1), 1), "what was counted stays when the mod goes");
        assertNull(owners.progress(MILL, 1));
    }

    /** How the book of the Engine of Destruction moves from item tasks to build tasks without losing what players have done. */
    @Test
    void aQuestDoneWithAnItemTaskStaysDoneWithABuildTaskInItsPlace() {
        ItemTask item = new ItemTask(Optional.of(new ItemRef(ResourceLocation.parse("minecraft:lever"), false)), List.of(), 1, ItemTask.Mode.OBSERVE, Optional.empty(), Optional.empty());
        Quest before = quest(item);
        Quest after = quest(task(MILL, 1));
        ProgressStore store = new ProgressStore();
        store.put(ANN, Map.of(QUEST, new QuestProgress(List.of(1), NOW, List.of())));
        ProgressStore loaded = ProgressStore.load(store.save(new CompoundTag(), null), null);

        // The files changed (a new version of the pack): progress is by the quest's id and the task's place, and nothing touches it.
        QuestProgress own = loaded.get(ANN, QUEST);
        assertTrue(own.completed());
        assertEquals(QuestStatus.CLAIMED, QuestLogic.status(after, id -> own), "a quest without rewards, done");

        // The same change made in the editor on a live server.
        QuestProgress remapped = ProgressRemap.apply(own, ProgressRemap.between(QuestShape.of(before, JsonOps.INSTANCE), QuestShape.of(after, JsonOps.INSTANCE)));
        assertTrue(remapped.completed(), "the value of the replaced task goes, the completion does not");
    }

    @Test
    void theCheckNamesUnknownMachines() {
        QuestBook book = book(quest(task(MILL, 1), task(ResourceLocation.parse("eod:gone"), 1)));

        List<BookReport.Issue> issues = BuildCheck.issues(book, Builds.all());
        assertEquals(1, issues.size());
        assertEquals("unknown_build", issues.getFirst().code());
        assertEquals(BookReport.Severity.ERROR, issues.getFirst().severity());
        assertEquals("eod:gone", issues.getFirst().detail());

        MACHINES.installed = false;
        List<BookReport.Issue> without = BuildCheck.issues(book, Builds.all());
        assertEquals(1, without.size(), "one remark for the whole book");
        assertEquals("no_build_mod", without.getFirst().code());
        assertEquals(BookReport.Severity.WARNING, without.getFirst().severity());
        assertFalse(BuildCheck.issues(book(quest()), List.of()).iterator().hasNext(), "a book without such tasks has nothing to say");
    }
}
