package works.repka.rysquests.client.dev;

import static works.repka.rysquests.client.dev.AutoTest.command;
import static works.repka.rysquests.client.dev.AutoTest.expect;
import static works.repka.rysquests.client.dev.AutoTest.mc;
import static works.repka.rysquests.client.dev.AutoTest.moveMouse;
import static works.repka.rysquests.client.dev.AutoTest.openWorld;
import static works.repka.rysquests.client.dev.AutoTest.screenshot;
import static works.repka.rysquests.client.dev.AutoTest.step;
import static works.repka.rysquests.client.dev.TestMachines.FURNACE;
import static works.repka.rysquests.client.dev.TestMachines.MILL;
import static works.repka.rysquests.client.dev.TestMachines.PRESS;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.ryscore.builds.BuildProgress;
import works.repka.ryscore.builds.Builds;
import works.repka.ryscore.quest.QuestsApi;
import works.repka.rysquests.client.ClientBook;
import works.repka.rysquests.client.ClientBuildProgress;
import works.repka.rysquests.client.ClientProgress;
import works.repka.rysquests.client.screen.BookScreen;
import works.repka.rysquests.client.screen.DispenserScreen;
import works.repka.rysquests.client.screen.EditorTesting;
import works.repka.rysquests.network.BuildKey;
import works.repka.rysquests.network.QuestActionPayload;
import works.repka.rysquests.network.ShowBuildPayload;
import works.repka.rysquests.progress.QuestLogic;
import works.repka.rysquests.progress.QuestStatus;
import works.repka.rysquests.task.BuildTask;

/**
 * The "build" task (ADR-74) on the small book of {@code src/autotest/build_pack}, with the machines of {@link TestMachines}: 0/144,
 * 113/144, done, the card on the screen, the machine in a guide, a machine finished before its quest and before the player came,
 * one taken apart, a jump over a stage. JEI from {@code run-int} knows how to make the controller.
 * {@code gradlew runAutotest -Pautotest=build --offline}.
 */
final class BuildScenario {
    private static final Logger LOGGER = LoggerFactory.getLogger(BuildScenario.class);
    private static final ResourceLocation QUEST = ResourceLocation.parse("build:start/mill");
    private static final ResourceLocation LATE = ResourceLocation.parse("build:start/late");
    private static final ResourceLocation HOT = ResourceLocation.parse("build:start/hot");
    private static final ResourceLocation OLD = ResourceLocation.parse("build:start/old");
    private static final ResourceLocation GONE = ResourceLocation.parse("build:start/gone");
    private static final ResourceLocation SNEAK = ResourceLocation.parse("build:_achievements/sneak/gold");
    private static BlockPos pos = BlockPos.ZERO;

    private BuildScenario() {
    }

    private static QuestStatus status(ResourceLocation id) {
        return QuestLogic.status(ClientBook.current().quests().get(id), ClientProgress::get);
    }

    private static void onServer(Consumer<ServerPlayer> action) {
        var server = mc().getSingleplayerServer();
        var id = mc().player.getUUID();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    /** The mod's word: blocks placed or taken, and "built" when a stage is finished. */
    private static void machine(ResourceLocation build, int blocks, int stage) {
        TestMachines.INSTANCE.set(build, blocks, stage);
        onServer(player -> {
            Builds.changed(player.getUUID(), build);
            if (stage > 0) {
                Builds.built(player.getUUID(), build, stage);
            }
        });
    }

    private static BuildProgress seen() {
        return ClientBuildProgress.watch((BuildTask) ClientBook.current().quests().get(QUEST).tasks().getFirst());
    }

    private static void pin(ResourceLocation quest) {
        PacketDistributor.sendToServer(new QuestActionPayload(QuestActionPayload.PIN, quest, 0, List.of()));
    }

    private static void open(ResourceLocation quest) {
        BookScreen.openAt(quest);
        moveMouse(1, 1);
    }

    private static String asked(ResourceLocation build) {
        QuestsApi.QuestRef ref = QuestsApi.get().questFor(build);
        return ref == null ? "none" : ref.quest().getPath();
    }

    static void build() {
        step("a mod with machines", TestMachines::install, 0);
        openWorld();
        step("match the window of the mockups, Russian", () -> {
            mc().options.guiScale().set(2);
            mc().options.languageCode = "ru_ru";
            mc().getLanguageManager().setSelected("ru_ru");
            mc().resizeDisplay();
            mc().reloadResourcePacks();
        }, 40);
        expect("language applied", () -> mc().getOverlay() == null);
        expect("the book of machines reached the client", () -> ClientBook.current().quests().containsKey(QUEST));
        step("nothing is built", () -> {
            machine(MILL, 0, 0);
            machine(FURNACE, 0, 0);
            command("clear @s");
            for (ResourceLocation quest : List.of(QUEST, LATE, HOT, OLD, GONE)) {
                command("rysquests progress @s reset " + quest);
            }
            ClientProgress.pinned().forEach(BuildScenario::pin);
        }, 60);
        expect("the mill is open and not built, the sheet waits behind it", () -> status(QUEST) == QuestStatus.AVAILABLE && status(LATE) == QuestStatus.LOCKED);

        step("open the quest", () -> open(QUEST), 60);
        expect("the first opening of the book leads to the quest asked for", () -> QUEST.equals(BookScreen.selectedQuestForTest()));
        expect("the server told how far it is: 0 of 144, the controller first", () -> seen() != null && seen().have() == 0 && seen().need() == 144
                && TestMachines.INSTANCE.icon(MILL).getHoverName().getString().equals(seen().missing().getFirst().item().getHoverName().getString()));
        screenshot("build_zero");
        step("a machine whose stage is asked, with another task", () -> open(HOT), 60);
        screenshot("build_stage");
        step("a machine nobody knows", () -> open(GONE), 40);
        screenshot("build_gone");

        step("113 blocks, some of the rest in the inventory", () -> {
            command("give @s minecraft:copper_block 64");
            command("give @s minecraft:iron_block 5");
            machine(MILL, 113, 0);
            open(QUEST);
        }, 160);
        expect("113 of 144 came by itself", () -> seen() != null && seen().have() == 113 && !ClientProgress.get(QUEST).completed());
        screenshot("build_half");

        step("pin the machine and an achievement counted in time", () -> {
            pin(QUEST);
            pin(SNEAK);
            mc().setScreen(null);
        }, 60);
        expect("both are pinned", () -> ClientProgress.pinned().containsAll(List.of(QUEST, SNEAK)));
        screenshot("build_hud");
        step("three more blocks, the book is closed", () -> machine(MILL, 116, 0), 20);
        expect("the pinned machine is told of", () -> seen() != null && seen().have() == 116);

        expect("the machine's window finds its quest, in a new book and in an old one", () -> {
            LOGGER.info("[autotest] build: mill {} furnace {} press {}", asked(MILL), asked(FURNACE), asked(PRESS));
            return asked(MILL).equals("start/mill") && asked(FURNACE).equals("start/hot") && asked(PRESS).equals("start/old");
        });
        step("show it in the world", () -> PacketDistributor.sendToServer(new ShowBuildPayload(new BuildKey(MILL, 1))), 20);
        expect("the mod was asked to", () -> TestMachines.INSTANCE.shown.equals("build:mill#1"));

        step("the mill is finished", () -> machine(MILL, 144, 1), 60);
        expect("the quest is done, and so is the one behind it, whose machine was built before it opened", () -> ClientProgress.get(QUEST).completed()
                && ClientProgress.get(LATE).completed());
        expect("no quest asks for it now", () -> asked(MILL).equals("none"));
        step("look at the finished quest", () -> open(QUEST), 40);
        screenshot("build_done");
        step("take the mill apart", () -> {
            mc().setScreen(null);
            machine(MILL, 20, 0);
        }, 60);
        expect("it stays done", () -> ClientProgress.get(QUEST).completed() && ClientProgress.get(LATE).completed());

        step("the furnace jumps to stage 2", () -> machine(FURNACE, 45, 2), 40);
        expect("its task is done, the quest waits for the ingots", () -> ClientProgress.get(HOT).task(0) == 1 && !ClientProgress.get(HOT).completed());

        // Built while the player was away, and nobody told the book.
        step("start the mill over", () -> {
            command("rysquests progress @s reset " + LATE);
            command("rysquests progress @s reset " + QUEST);
        }, 40);
        expect("the mill is open again", () -> !ClientProgress.get(QUEST).completed());
        step("leave the world", () -> {
            mc().level.disconnect();
            mc().disconnect(new TitleScreen());
        }, 40);
        step("the mill is built in silence", () -> TestMachines.INSTANCE.set(MILL, 144, 1), 0);
        openWorld();
        expect("it counts at login", () -> ClientBook.received() && ClientProgress.get(QUEST).completed());

        step("the machine in a guide", () -> {
            mc().setScreen(new BookScreen());
            BookScreen.openGuideForTest(MILL, 0);
            moveMouse(1, 1);
        }, 60);
        screenshot("build_guide");
        step("a guide with a machine nobody knows", () -> BookScreen.openGuideForTest(MILL, 1), 30);
        screenshot("build_guide_gone");
        step("the achievement", () -> {
            BookScreen.openTabForTest("achievements");
            BookScreen.achievementSelectForTest(ResourceLocation.parse("build:sneak"));
        }, 30);
        screenshot("build_achievement");

        step("a shop buyer beside the player", () -> {
            mc().setScreen(null);
            command("item replace entity @s weapon.mainhand with minecraft:air");
            pos = mc().player.blockPosition().relative(mc().player.getDirection(), 2);
            command(String.format("setblock %d %d %d rysquests:shop_dispenser", pos.getX(), pos.getY(), pos.getZ()));
        }, 20);
        step("open it", () -> mc().gameMode.useItemOn(mc().player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)), 30);
        expect("its window is open", () -> mc().screen instanceof DispenserScreen);
        screenshot("build_buyer");

        step("the editor", () -> {
            mc().player.closeContainer();
            command(String.format("setblock %d %d %d minecraft:air", pos.getX(), pos.getY(), pos.getZ()));
        }, 20);
        step("open it", () -> EditorTesting.open("map"), 40);
        step("add a task: build a machine", () -> EditorTesting.pickTask(GONE, "build", FURNACE, 2, ""), 20);
        screenshot("build_picker");
        step("add it", EditorTesting::confirmPicker, 20);
        expect("the task is in the draft", () -> EditorTesting.quest(GONE).tasks().size() == 2
                && EditorTesting.quest(GONE).tasks().get(1) instanceof BuildTask task && task.build().equals(FURNACE) && task.stage() == 2);
        step("the check of the book", () -> EditorTesting.open("check"), 40);
        screenshot("build_check");
        step("clean up", () -> {
            EditorTesting.forgetDraft();
            EditorTesting.leave();
            mc().setScreen(null);
            machine(MILL, 0, 0);
            machine(FURNACE, 0, 0);
            command("clear @s");
            ClientProgress.pinned().forEach(BuildScenario::pin);
        }, 20);
    }
}
