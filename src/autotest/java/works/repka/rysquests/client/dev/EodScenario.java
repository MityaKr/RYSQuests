package works.repka.rysquests.client.dev;

import static works.repka.rysquests.client.dev.AutoTest.command;
import static works.repka.rysquests.client.dev.AutoTest.expect;
import static works.repka.rysquests.client.dev.AutoTest.mc;
import static works.repka.rysquests.client.dev.AutoTest.moveMouse;
import static works.repka.rysquests.client.dev.AutoTest.openWorld;
import static works.repka.rysquests.client.dev.AutoTest.pressKey;
import static works.repka.rysquests.client.dev.AutoTest.screenshot;
import static works.repka.rysquests.client.dev.AutoTest.step;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.ryscore.quest.QuestsApi;
import works.repka.ryscore.theme.ThemeManager;
import works.repka.ryscore.ui.Notice;
import works.repka.ryscore.ui.Notices;
import works.repka.rysquests.client.ClientBook;
import works.repka.rysquests.client.ClientStory;
import works.repka.rysquests.client.hud.QuestNotices;
import works.repka.rysquests.client.screen.BookScreen;
import works.repka.rysquests.client.screen.PanelShowcase;

/**
 * The findings of the day run of 24.12 (0.2.37) on the book of Engine of Destruction: one next step in every part of the book, the
 * panel over the map, the plate of side quests, long titles, the picture of a large machine, the way back to a machine's window and
 * notices over the open book. Needs {@code python tools/eod_pack.py} and a RYSMachines jar in {@code run-eod/mods}.
 * {@code gradlew runAutotest -Pautotest=eod --offline}.
 */
final class EodScenario {
    private static final Logger LOGGER = LoggerFactory.getLogger(EodScenario.class);
    private static final List<String> DONE = List.of("bed_ruin", "ranging", "first_iron", "dock_plating", "crushed_iron", "dock_masonry", "rolling_mill", "rivet",
            "dock_riveting", "dock_suspension", "brass", "deployer", "dock_drive", "dock_frame", "first_strike", "control_unit", "law_shape", "precision_mechanism", "bed_repaired");
    private static BlockPos core = BlockPos.ZERO;

    private EodScenario() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.parse("eod:" + path);
    }

    private static void complete(String path) {
        command("rysquests progress @s complete " + id(path));
    }

    private static void language(String code) {
        mc().options.languageCode = code;
        mc().getLanguageManager().setSelected(code);
        mc().reloadResourcePacks();
    }

    private static void window(int w, int h, int scale) {
        mc().getWindow().setWindowed(w, h);
        mc().options.guiScale().set(scale);
        mc().resizeDisplay();
        moveMouse(1, 1);
    }

    /** Every part of the book names the same quest. */
    private static void oneStep(String when, String quest) {
        ResourceLocation id = id(quest);
        step("open the map: " + when, () -> {
            BookScreen.open();
            BookScreen.showForTest(works.repka.rysquests.data.ViewMode.MAP);
        }, 20);
        expect(when + ": now, the story and the map say " + quest, () -> {
            LOGGER.info("[autotest] eod: {}: now {} story {} map {}", when, PanelShowcase.nextStep(), ClientStory.step().map(q -> q.id()).orElse(null), BookScreen.mapHereForTest());
            return id.equals(PanelShowcase.nextStep()) && ClientStory.step().filter(q -> q.id().equals(id)).isPresent() && id.equals(BookScreen.mapHereForTest());
        });
    }

    private static void quest(String name, String quest) {
        step("map on " + quest, () -> PanelShowcase.map(id(quest.substring(0, quest.indexOf('/'))), id(quest)), 60);
        screenshot(name);
    }

    static void build() {
        openWorld();
        step("Russian, the window of the mockups", () -> {
            window(1280, 800, 2);
            language("ru_ru");
        }, 40);
        expect("language applied", () -> mc().getOverlay() == null);
        expect("the book is here", () -> ClientBook.current().quests().containsKey(id("kora/wind")));
        step("the story from its start", () -> ClientBook.current().quests().keySet().stream()
                .filter(quest -> !works.repka.rysquests.client.ClientProgress.get(quest).equals(works.repka.rysquests.progress.QuestProgress.EMPTY))
                .forEach(quest -> command("rysquests progress @s reset " + quest)), 40);
        step("what the day run had done", () -> {
            DONE.forEach(name -> complete("stanina/" + name));
            List.of("bloom", "water_wheel", "press", "kora_target").forEach(name -> complete("kora/" + name));
        }, 40);

        // 1 and 2: one answer, numbers along the story
        oneStep("after the target", "kora/wind");
        screenshot("eod_map_book");
        quest("eod_wind", "kora/wind");
        quest("eod_console", "kora/console_outlet");
        step("the chapter's card", () -> {
            works.repka.rysquests.client.screen.BookScreen.selectForTest(id("kora"), null);
            BookScreen.mapFlyForTest(id("kora"), 0, null);
        }, 60);
        screenshot("eod_chapter_card");
        step("the wrecks' card", () -> BookScreen.mapFlyForTest(id("wrecks"), 0, null), 60);
        screenshot("eod_wrecks_card");
        step("the list of the whole book", () -> PanelShowcase.list(null, 0, "ALL", null, false), 20);
        screenshot("eod_list");
        step("now", () -> PanelShowcase.now(false), 20);
        screenshot("eod_now");
        step("the wind is done", () -> complete("kora/wind"), 20);
        oneStep("after the wind", "kora/stressometer");

        // 5: a done quest that gave nothing
        quest("eod_done_no_reward", "kora/press");

        // 3, 4, 6: the compact layout, as in the day run
        for (String theme : List.of("slate", "glass", "vanilla")) {
            step("compact, theme " + theme, () -> {
                window(1280, 720, 2);
                ThemeManager.select("ryscore:" + theme);
                BookScreen.open();
            }, 20);
            expect("compact layout", BookScreen::compactForTest);
            quest("eod_compact_" + theme, "kora/stressometer");
            step("close", () -> mc().setScreen(null), 5);
            // a book opened at a quest keeps the whole map beside the quest's panel, the case of the day run
            step("the whole map beside a quest", () -> BookScreen.openFor(id("kora/stressometer")), 60);
            step("the pointer on a chapter at the panel's edge", () -> {
                float[] at = BookScreen.mapChapterForTest(id("sad"));
                LOGGER.info("[autotest] eod: the garden stands at {}", java.util.Arrays.toString(at));
                hover(at[0] + at[2] / 2, at[1] + at[3] / 2);
            }, 10);
            expect("the chapter's card stays off the quest's panel", () -> {
                float[] box = BookScreen.mapPopoverForTest();
                LOGGER.info("[autotest] eod: the card of the chapter {}", java.util.Arrays.toString(box));
                // the panel's left edge: the compact window less its 360
                return box != null && box[0] + box[2] <= box[4] && box[4] < 700;
            });
            screenshot("eod_popover_" + theme);
            step("the pointer on the panel", () -> hover(900, 300), 10);
            expect("no card over the panel", () -> BookScreen.mapPopoverForTest() == null);
            screenshot("eod_over_panel_" + theme);
        }
        step("back to slate", () -> {
            ThemeManager.select("ryscore:slate");
            moveMouse(1, 1);
        }, 5);

        // 7: a long word in the head; 8 and 9: the pictures of large machines
        quest("eod_long_title", "serdce/vitrifier");
        quest("eod_flywheel", "kora/organ_core");
        step("the clean room is open", () -> {
            complete("nervy/control_board");
            complete("nervy/silicon_sand");
        }, 20);
        quest("eod_clean_room", "nervy/clean_room");
        step("the list of the crust", () -> PanelShowcase.list(id("kora"), 0, "ALL", null, false), 20);
        screenshot("eod_kora_list");
        step("in the list", () -> PanelShowcase.list(id("nervy"), 0, "ALL", id("nervy/clean_room"), false), 40);
        screenshot("eod_clean_room_list");
        step("now", () -> PanelShowcase.now(false), 20);
        screenshot("eod_compact_now");
        step("a larger interface", () -> {
            window(1280, 720, 3);
            BookScreen.open();
        }, 20);
        quest("eod_gui3_flywheel", "kora/organ_core");
        quest("eod_gui3_map", "kora/stressometer");

        // 10: over a machine's window
        step("a controller of the flywheel", () -> {
            mc().setScreen(null);
            window(1280, 720, 2);
            command("gamemode creative");
            command("tp @s 40 100 40 0 20");
        }, 40);
        step("a place for it", () -> {
            command("fill 25 99 30 55 99 55 minecraft:smooth_stone");
            command("fill 38 100 41 42 104 46 minecraft:air");
            command("tp @s 40 100 40 0 20");
            command("clear @s");
            command("give @s rysmachines:core[rysmachines:machine=\"eod:organ_flywheel\"]");
            mc().player.getInventory().selected = 0;
        }, 40);
        step("place it", () -> {
            BlockPos ground = new BlockPos(40, 99, 43);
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
        step("open its window", () -> {
            command("clear @s");
        }, 10);
        step("press it", () -> mc().gameMode.useItemOn(mc().player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(core), Direction.NORTH, core, false)), 40);
        expect("the machine's window", EodScenario::machineWindow);
        screenshot("eod_machine");
        step("its quest", EodScenario::openQuest, 40);
        expect("the book is over it", () -> mc().screen instanceof BookScreen);
        step("Esc", () -> pressKey(GLFW.GLFW_KEY_ESCAPE), 20);
        expect("the machine's window again", EodScenario::machineWindow);
        screenshot("eod_machine_back");
        step("its quest once more", EodScenario::openQuest, 20);
        step("the inventory key", () -> pressKey(GLFW.GLFW_KEY_E), 10);
        expect("everything is closed", () -> mc().screen == null);

        // 11: a milestone while the book is open waits for it to close
        step("the book, and a milestone in it", () -> {
            Notices.clearForTest();
            BookScreen.open();
        }, 10);
        step("the milestone", () -> complete("kora/kora_breach"), 20);
        expect("its card waits", () -> QuestNotices.waitingForTest() > 0 && Notices.activeForTest().stream().noneMatch(line -> line.startsWith(Notice.QUESTS + "/milestone")));
        screenshot("eod_notice_waits");
        step("close the book", () -> pressKey(GLFW.GLFW_KEY_ESCAPE), 20);
        expect("closed, and the card is shown", () -> mc().screen == null && QuestNotices.waitingForTest() == 0
                && Notices.activeForTest().stream().anyMatch(line -> line.startsWith(Notice.QUESTS + "/milestone")));
        screenshot("eod_notice_shown");

        step("English", () -> language("en_us"), 40);
        expect("language applied again", () -> mc().getOverlay() == null);
        step("the book", BookScreen::open, 20);
        quest("eod_en_flywheel", "kora/organ_core");
        quest("eod_en_long", "serdce/vitrifier");
        step("the whole map", () -> {
            BookScreen.selectForTest(id("kora"), null);
            BookScreen.mapFitForTest();
        }, 60);
        screenshot("eod_en_map");
        step("the list", () -> PanelShowcase.list(null, 0, "ALL", null, false), 20);
        screenshot("eod_en_list");
    }

    /** The pointer at a point of the book in mockup pixels, whatever the scale of its window. */
    private static void hover(double x, double y) {
        double k = (double) mc().getWindow().getGuiScaledWidth() / mc().screen.width;
        moveMouse(x / 2 * k, y / 2 * k);
    }

    private static boolean machineWindow() {
        return mc().screen != null && mc().screen.getClass().getName().contains("rysmachines");
    }

    /** What the button "Задание" of the window does. */
    private static void openQuest() {
        QuestsApi.QuestRef ref = QuestsApi.get().questFor(id("organ_flywheel"));
        LOGGER.info("[autotest] eod: the window's quest is {}", ref == null ? null : ref.quest());
        QuestsApi.get().openQuest(ref.quest());
    }
}
