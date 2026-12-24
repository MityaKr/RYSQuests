package works.repka.rysquests.client.dev;

import static works.repka.rysquests.client.dev.AutoTest.command;
import static works.repka.rysquests.client.dev.AutoTest.expect;
import static works.repka.rysquests.client.dev.AutoTest.mc;
import static works.repka.rysquests.client.dev.AutoTest.moveMouse;
import static works.repka.rysquests.client.dev.AutoTest.openWorld;
import static works.repka.rysquests.client.dev.AutoTest.screenshot;
import static works.repka.rysquests.client.dev.AutoTest.step;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.ryscore.builds.BuildProgress;
import works.repka.ryscore.builds.ClientBuilds;
import works.repka.ryscore.quest.QuestsApi;
import works.repka.rysquests.client.ClientBook;
import works.repka.rysquests.client.ClientBuildProgress;
import works.repka.rysquests.client.ClientProgress;
import works.repka.rysquests.client.screen.BookScreen;
import works.repka.rysquests.task.BuildTask;

/**
 * The "build" task (ADR-74) against RYSMachines itself, its jar in {@code run-build/mods}, on the machines of its built-in examples:
 * the ghost of a machine that is not there, a controller placed, blocks laid by {@code /rysmachines build}, the pointer to the
 * machine, and the quest done by the mod's own word. {@code gradlew runAutotest -Pautotest=build_real --offline}.
 */
final class BuildRealScenario {
    private static final Logger LOGGER = LoggerFactory.getLogger(BuildRealScenario.class);
    private static final ResourceLocation KILN = ResourceLocation.parse("mypack:kiln");
    private static final ResourceLocation SMELTERY = ResourceLocation.parse("mypack:smeltery");
    private static final ResourceLocation QUEST = ResourceLocation.parse("breal:start/kiln");
    private static final ResourceLocation SECOND = ResourceLocation.parse("breal:start/smeltery");
    private static BlockPos core = BlockPos.ZERO;

    private BuildRealScenario() {
    }

    private static BuildProgress seen(ResourceLocation quest) {
        BuildProgress progress = ClientBuildProgress.watch((BuildTask) ClientBook.current().quests().get(quest).tasks().getFirst());
        if (progress != null) {
            LOGGER.info("[autotest] build_real: {} {}/{} wrong {} at {} missing {}", quest, progress.have(), progress.need(), progress.wrong(), progress.at(),
                    progress.missing().stream().map(line -> line.item() + "x" + line.count()).toList());
        }
        return progress;
    }

    private static String asked(String build) {
        QuestsApi.QuestRef ref = QuestsApi.get().questFor(ResourceLocation.parse(build));
        return ref == null ? "none" : ref.quest().getPath();
    }

    private static void open(ResourceLocation quest) {
        BookScreen.openAt(quest);
        moveMouse(1, 1);
    }

    private static String buildCommand() {
        return "rysmachines build " + core.getX() + " " + core.getY() + " " + core.getZ();
    }

    static void build() {
        openWorld();
        step("match the window of the mockups, Russian", () -> {
            mc().options.guiScale().set(2);
            mc().options.languageCode = "ru_ru";
            mc().getLanguageManager().setSelected("ru_ru");
            mc().resizeDisplay();
            mc().reloadResourcePacks();
        }, 40);
        expect("language applied", () -> mc().getOverlay() == null);
        step("the examples of RYSMachines", () -> command("rysmachines examples"), 100);
        expect("the client knows the machines", () -> ClientBuilds.known(KILN) && ClientBuilds.known(SMELTERY));
        step("an empty place to build on", () -> {
            command("gamemode creative");
            command("tp @s 40 100 40 0 20");
        }, 40);
        step("clear it", () -> {
            command("fill 25 99 30 55 110 55 minecraft:air");
            command("fill 25 99 30 55 99 55 minecraft:smooth_stone");
            // the player has fallen meanwhile; the controller goes on a block of its own, the kiln has a floor under it
            command("setblock 40 100 43 minecraft:glass");
            command("tp @s 40 100 40 0 20");
            command("clear @s");
            command("rysquests progress @s reset " + QUEST);
        }, 40);
        step("open the quest of the kiln", () -> open(QUEST), 60);
        expect("no controller yet: nothing placed, the controller first", () -> {
            BuildProgress p = seen(QUEST);
            return p != null && !p.done() && p.have() == 0 && p.at() == null && p.missing().getFirst().item().getItem().toString().equals("rysmachines:core");
        });
        expect("the machine's window finds its quest, by a build task and by an old item task", () -> {
            LOGGER.info("[autotest] build_real: kiln {} hammer {}", asked("mypack:kiln"), asked("mypack:hammer"));
            return asked("mypack:kiln").equals("start/kiln") && asked("mypack:hammer").equals("start/old");
        });
        screenshot("real_zero");
        step("the machine of two stages", () -> open(SECOND), 60);
        expect("its second stage is told", () -> seen(SECOND) != null);
        screenshot("real_stage");
        step("in a guide", () -> BookScreen.openGuideForTest(ResourceLocation.parse("breal:kiln"), 0), 60);
        screenshot("real_guide");

        step("show in the world without a controller", () -> {
            open(QUEST);
            BookScreen.showBuildForTest(KILN, 1);
        }, 0);
        expect("the book is closed", () -> mc().screen == null);
        step("wait for the ghost", () -> {
        }, 40);
        screenshot("real_ghost");

        step("take a controller, ten bricks", () -> {
            command("gamemode survival");
            command("give @s rysmachines:core[rysmachines:machine=\"mypack:kiln\"]");
            command("give @s minecraft:bricks 10");
            mc().player.getInventory().selected = 0;
        }, 40);
        step("place the controller", () -> {
            BlockPos ground = new BlockPos(40, 100, 43);
            mc().gameMode.useItemOn(mc().player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false));
        }, 40);
        expect("it stands", () -> {
            for (BlockPos at : BlockPos.betweenClosed(38, 99, 41, 42, 103, 46)) {
                if (mc().level.getBlockState(at).getBlock().getDescriptionId().contains("rysmachines")) {
                    core = at.immutable();
                    return true;
                }
            }
            return false;
        });
        step("take the block under it away", () -> command("setblock 40 100 43 minecraft:air"), 20);
        step("lay what there is", () -> command(buildCommand()), 100);
        step("open the quest again", () -> open(QUEST), 60);
        expect("part of the kiln stands and the mod says where", () -> {
            BuildProgress p = seen(QUEST);
            return p != null && !p.done() && p.have() > 0 && p.at() != null;
        });
        screenshot("real_half");
        step("walk away and show it in the world", () -> {
            command("tp @s 40 100 32 0 10");
            BookScreen.showBuildForTest(KILN, 1);
        }, 0);
        expect("the book is closed again", () -> mc().screen == null);
        step("wait for the pointer", () -> {
        }, 40);
        screenshot("real_place");

        step("the rest of the blocks", () -> {
            command("tp @s 40 100 40 0 20");
            command("give @s minecraft:bricks 64");
            command("give @s rysmachines:item_port 4");
        }, 20);
        step("lay them", () -> command(buildCommand()), 200);
        expect("the quest is done by the mod's word", () -> ClientProgress.get(QUEST).completed());
        step("look at it", () -> open(QUEST), 40);
        screenshot("real_done");
        step("break a wall", () -> {
            mc().setScreen(null);
            command("setblock " + core.getX() + " " + (core.getY() + 1) + " " + core.getZ() + " minecraft:air");
        }, 60);
        expect("it stays done", () -> ClientProgress.get(QUEST).completed());
        step("clean up", () -> {
            command("gamemode creative");
            command("fill 25 99 30 55 110 55 minecraft:air");
            command("clear @s");
        }, 20);
    }
}
