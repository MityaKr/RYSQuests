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
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.rysquests.client.ClientBook;
import works.repka.rysquests.client.ClientProgress;
import works.repka.rysquests.client.integration.Recipes;
import works.repka.rysquests.client.screen.BookRole;
import works.repka.rysquests.client.screen.BookScreen;
import works.repka.rysquests.client.screen.DispenserScreen;
import works.repka.rysquests.client.screen.RepysHooks;
import works.repka.rysquests.network.QuestActionPayload;
import works.repka.rysquests.network.ShopDeliverPayload;

/**
 * One thing said once (ADR-73; RYSQuests 0.2.35), on the small book of {@code src/autotest/once_pack}, with JEI from run-int: the cards
 * on the screen, the panel of a quest with one task and with two, a delivery with its "i", an achievement, the window of the
 * "Закупщик". {@code gradlew runAutotest -Pautotest=once}, pictures {@code once_*} in run-int/screenshots.
 */
final class OnceScenario {
    private static final Logger LOGGER = LoggerFactory.getLogger(OnceScenario.class);
    private static final ResourceLocation CHEST = ResourceLocation.parse("once:start/chest");
    private static final ResourceLocation IRON = ResourceLocation.parse("once:start/iron");
    private static final ResourceLocation SET = ResourceLocation.parse("once:start/set");
    private static final ResourceLocation STAR = ResourceLocation.parse("once:star");
    private static final List<ResourceLocation> QUESTS = List.of(CHEST, IRON, SET);
    private static BlockPos pos = BlockPos.ZERO;

    private OnceScenario() {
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
        expect("the book reached the client", () -> ClientBook.current().quests().keySet().containsAll(QUESTS));
        step("as a player with empty hands", () -> {
            BookRole.forceForTest(false);
            command("gamemode survival @s");
            command("clear @s");
            QUESTS.forEach(quest -> command("rysquests progress @s reset " + quest));
            command("rysquests shop delivery reset @s");
            command("rysquests wallet set @s coin 20");
        }, 60);
        step("pin the three quests", () -> QUESTS.stream().filter(quest -> !ClientProgress.pinned().contains(quest))
                .forEach(quest -> PacketDistributor.sendToServer(new QuestActionPayload(QuestActionPayload.PIN, quest, 0, List.of()))), 40);
        expect("three pins", () -> ClientProgress.pinned().containsAll(QUESTS));
        screenshot("once_hud");

        expect("the recipe viewer is connected", Recipes::available);
        for (ResourceLocation quest : List.of(CHEST, IRON, SET)) {
            step("open " + quest, () -> {
                BookScreen.openAt(quest);
                moveMouse(1, 1);
            }, 30);
            screenshot("once_quest_" + quest.getPath().substring("start/".length()));
        }
        expect("one task: the button does not repeat the name; two tasks: it says which", () -> {
            LOGGER.info("[autotest] once: buttons {} / {} / {}", RepysHooks.mainAction(CHEST), RepysHooks.mainAction(IRON), RepysHooks.mainAction(SET));
            return "Как сделать".equals(RepysHooks.mainAction(CHEST)) && "Как сделать".equals(RepysHooks.mainAction(IRON))
                    && RepysHooks.mainAction(SET).startsWith("Как сделать: ");
        });

        step("get three ingots", () -> {
            mc().setScreen(null);
            command("give @s minecraft:iron_ingot 3");
        }, 20);
        step("hand in a part of the delivery", () -> PacketDistributor.sendToServer(new ShopDeliverPayload(STAR)), 30);
        step("open the delivery", () -> {
            mc().setScreen(new BookScreen());
            BookScreen.openTabForTest("shop");
            BookScreen.shopSelectForTest(STAR);
            moveMouse(1, 1);
        }, 30);
        screenshot("once_delivery");
        // The "i" stands somewhere in the panel on the right: look for it by its words rather than by numbers.
        step("look for the i", OnceScenario::startSearch, 1);
        expect("the i of the delivery opens its text", OnceScenario::searching);
        step("wait for the tooltip", () -> {
        }, 5);
        screenshot("once_delivery_i");

        step("open the achievement", () -> {
            moveMouse(1, 1);
            BookScreen.openTabForTest("achievements");
            BookScreen.achievementSelectForTest(ResourceLocation.parse("once:long_liver"));
        }, 30);
        screenshot("once_achievement");

        step("a shop buyer beside the player", () -> {
            mc().setScreen(null);
            command("item replace entity @s weapon.mainhand with minecraft:air");
            pos = mc().player.blockPosition().relative(mc().player.getDirection(), 2);
            command(String.format("setblock %d %d %d rysquests:shop_dispenser", pos.getX(), pos.getY(), pos.getZ()));
        }, 20);
        step("open it", () -> mc().gameMode.useItemOn(mc().player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)), 30);
        expect("its window is open", () -> mc().screen instanceof DispenserScreen);
        screenshot("once_buyer");
        step("clean up", () -> {
            mc().setScreen(null);
            command(String.format("setblock %d %d %d minecraft:air", pos.getX(), pos.getY(), pos.getZ()));
            command("clear @s");
            command("rysquests shop delivery reset @s");
            ClientProgress.pinned().stream().filter(QUESTS::contains)
                    .forEach(quest -> PacketDistributor.sendToServer(new QuestActionPayload(QuestActionPayload.PIN, quest, 0, List.of())));
        }, 20);
    }

    private static int spot;

    private static void startSearch() {
        spot = -1;
    }

    /** Moves the mouse over the right panel, one spot per call, until the tooltip of the delivery shows. */
    private static boolean searching() {
        String text = BookScreen.hoveredTextForTest();
        if (text != null && text.startsWith("Сдавать можно частями.")) {
            LOGGER.info("[autotest] once: the i says \"{}\"", text);
            return true;
        }
        spot++;
        int columns = 40;
        moveMouse(440 + spot % columns * 5, 60 + spot / columns * 6);
        return false;
    }
}
