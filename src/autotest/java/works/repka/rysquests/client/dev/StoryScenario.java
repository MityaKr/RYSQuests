package works.repka.rysquests.client.dev;

import static works.repka.rysquests.client.dev.AutoTest.command;
import static works.repka.rysquests.client.dev.AutoTest.expect;
import static works.repka.rysquests.client.dev.AutoTest.mc;
import static works.repka.rysquests.client.dev.AutoTest.moveMouse;
import static works.repka.rysquests.client.dev.AutoTest.openWorld;
import static works.repka.rysquests.client.dev.AutoTest.screenshot;
import static works.repka.rysquests.client.dev.AutoTest.step;

import java.util.List;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.rysquests.client.ClientBook;
import works.repka.rysquests.client.ClientProgress;
import works.repka.rysquests.client.ClientStory;
import works.repka.rysquests.client.hud.StickerBoard;
import works.repka.rysquests.client.integration.StepPointers;
import works.repka.rysquests.client.screen.BookScreen;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.network.QuestActionPayload;
import works.repka.ryscore.quest.QuestsApi;
import works.repka.ryscore.ui.Anchors;
import works.repka.ryscore.world.Places;
import works.repka.ryscore.world.PointerHud;
import works.repka.ryscore.world.Pointers;

/**
 * The story's step on the screen and the pointer to its place (ADR-72, RYSCore 1.30), on the small book of
 * {@code src/autotest/story_pack}: the step takes its place by itself, the next one follows it, the player's own pins stand first,
 * a death and a reset change nothing the player chose, the cross under the open chat takes the story off, the settings bring it back.
 * {@code gradlew runAutotest -Pautotest=story}.
 */
final class StoryScenario {
    private static final Logger LOGGER = LoggerFactory.getLogger(StoryScenario.class);
    private static final ResourceLocation ROCK = ResourceLocation.parse("story:first_day/rock");
    private static final ResourceLocation SMELT = ResourceLocation.parse("story:first_day/smelt");
    private static final ResourceLocation CAMP = ResourceLocation.parse("story:first_day/camp");
    private static final ResourceLocation SECRET = ResourceLocation.parse("story:first_day/secret");
    private static final ResourceLocation BOAT = ResourceLocation.parse("story:side/boat");
    private static final ResourceLocation PORTAL = ResourceLocation.parse("story:side/portal");
    private static final ResourceLocation PLACE = ResourceLocation.parse("autotest:rock");

    private static boolean placeKnown = true;

    private StoryScenario() {
    }

    private static List<ResourceLocation> cards() {
        return StickerBoard.quests().stream().map(Quest::id).toList();
    }

    private static List<ResourceLocation> pointers() {
        return Pointers.shown(mc().level.dimension()).stream().map(Pointers.Pointer::id).toList();
    }

    private static boolean inView(ResourceLocation quest, boolean want) {
        float[] box = PointerHud.boxOf(StepPointers.pointerId(quest));
        return box != null && box[4] > 0 == want;
    }

    private static void pin(ResourceLocation quest) {
        PacketDistributor.sendToServer(new QuestActionPayload(QuestActionPayload.PIN, quest, 0, List.of()));
    }

    private static void look(String name, String at, String facing) {
        step(name, () -> command("execute in minecraft:overworld run tp @s " + at + " facing " + facing), 25);
    }

    private static void screen(String lang, int gui) {
        step("show " + lang + " at GUI scale " + gui, () -> {
            mc().options.guiScale().set(gui);
            mc().resizeDisplay();
            if (!lang.equals(mc().options.languageCode)) {
                mc().options.languageCode = lang;
                mc().getLanguageManager().setSelected(lang);
                mc().reloadResourcePacks();
            }
        }, 30);
        expect("the language is there", () -> mc().getOverlay() == null);
    }

    private static void startOver() {
        ClientProgress.pinned().forEach(StoryScenario::pin);
        ClientStory.follow(true);
        for (ResourceLocation quest : List.of(ROCK, SMELT, CAMP, SECRET, BOAT, PORTAL)) {
            command("rysquests progress @s reset " + quest);
        }
        command("clear @s");
    }

    private static void done(ResourceLocation quest) {
        step("finish " + quest.getPath(), () -> command("rysquests progress @s complete " + quest), 20);
    }

    static void build() {
        openWorld();
        screen("ru_ru", 2);
        expect("the story's book reached the client", () -> ClientBook.current().quests().containsKey(ROCK) && ClientStory.present());
        step("a mod names the place of the rock", () -> Places.provide(PLACE, () -> !placeKnown ? null
                : Places.Place.builder(Level.OVERWORLD, 40.5, -56, 0.5).name(Component.literal("ru_ru".equals(mc().options.languageCode) ? "Скала с железом" : "Iron rock"))
                        .radius(5).build()), 1);
        step("a clean start: day, a rock, the player in the air", () -> {
            startOver();
            works.repka.rysquests.client.ClientConfig.KEY_HINT_SHOWN.set(true);
            command("time set 6000");
            command("gamerule doDaylightCycle false");
            command("gamerule doImmediateRespawn true");
            command("gamerule sendCommandFeedback false");
            command("gamemode creative @s");
            command("execute in minecraft:overworld run spawnpoint @s 0 -60 0");
            command("execute in minecraft:overworld run fill 38 -60 -2 42 -58 2 minecraft:stone");
            command("execute in minecraft:overworld run fill 39 -57 -1 41 -57 1 minecraft:iron_ore");
        }, 40);

        look("stand with the rock on the side", "0 -60 0", "0 -60 60");
        expect("the first step is on the screen by itself, and no pin was spent on it", () -> cards().equals(List.of(ROCK)) && ClientProgress.pinned().isEmpty());
        expect("the pointer stands at the edge", () -> pointers().equals(List.of(StepPointers.pointerId(ROCK))) && inView(ROCK, false));
        expect("the core's contract names the step", () -> ROCK.equals(QuestsApi.get().storyStep()));
        screenshot("story_edge_ru_gui2");
        look("look at the rock", "0 -60 0", "40 -54 14");
        expect("the pointer stands over the rock", () -> inView(ROCK, true));
        screenshot("story_view_ru_gui2");
        step("the mod does not know the place for a while", () -> placeKnown = false, 15);
        expect("no place, no pointer, the card stays", () -> pointers().isEmpty() && cards().equals(List.of(ROCK)));
        step("the place is known again", () -> placeKnown = true, 15);
        expect("the pointer is back", () -> pointers().size() == 1);

        step("pin a quest of my own", () -> pin(BOAT), 20);
        look("stand between the two places", "0 -60 0", "0 -60 -60");
        expect("my pin stands first, the story after it, two pointers", () -> cards().equals(List.of(BOAT, ROCK))
                && pointers().equals(List.of(StepPointers.pointerId(BOAT), StepPointers.pointerId(ROCK))));
        screenshot("story_two_ru_gui2");
        step("pin the portal", () -> pin(PORTAL), 20);
        expect("a place in the Nether takes no pointer here", () -> cards().equals(List.of(BOAT, PORTAL, ROCK)) && pointers().size() == 2);
        step("pin the step itself", () -> pin(ROCK), 20);
        expect("its card is mine now, once", () -> cards().equals(List.of(BOAT, PORTAL, ROCK)) && ClientStory.pinned().isEmpty());
        step("unpin everything of mine", () -> List.of(BOAT, PORTAL, ROCK).forEach(StoryScenario::pin), 20);
        expect("the story's card is left", () -> cards().equals(List.of(ROCK)));

        look("walk to the rock", "40 -56 0", "0 -60 0");
        expect("the player has arrived: no pointer, the card stays", () -> pointers().isEmpty() && cards().equals(List.of(ROCK)));
        step("die there", () -> command("kill @s"), 40);
        expect("back at the start the pointer leads there again only when it is far", () -> mc().player != null && mc().player.isAlive() && cards().equals(List.of(ROCK)));
        look("far from the rock", "-60 -60 0", "0 -60 0");
        expect("the pointer leads there again", () -> pointers().size() == 1);

        done(ROCK);
        expect("the next step took its place", () -> cards().equals(List.of(SMELT)) && pointers().isEmpty());
        done(SMELT);
        expect("the visit task leads by its own position", () -> cards().equals(List.of(CAMP)) && pointers().equals(List.of(StepPointers.pointerId(CAMP))));
        step("lose the progress of the first step", () -> command("rysquests progress @s reset " + ROCK), 20);
        expect("the reset step is the current one again", () -> cards().equals(List.of(ROCK)));
        done(ROCK);
        done(CAMP);
        expect("the secret step shows once its turn came", () -> cards().equals(List.of(SECRET)));
        done(SECRET);
        expect("the story is over: nothing on the screen", () -> cards().isEmpty() && QuestsApi.get().storyStep() == null);

        step("start over", StoryScenario::startOver, 30);
        look("stand with the rock on the side again", "0 -60 0", "0 -60 60");
        step("open the chat", () -> mc().setScreen(new ChatScreen("")), 5);
        step("the mouse on the card's cross", () -> cross(false), 5);
        screenshot("story_chat_ru_gui2");
        step("click the cross", () -> cross(true), 20);
        expect("the story is off, the chat is still open", () -> cards().isEmpty() && ClientProgress.storyOff() && mc().screen instanceof ChatScreen);
        step("close the chat", () -> mc().setScreen(null), 5);
        done(ROCK);
        expect("the next step does not come by itself", () -> cards().isEmpty() && pointers().isEmpty());
        expect("other mods still hear the step", () -> SMELT.equals(QuestsApi.get().storyStep()));
        step("die again", () -> command("kill @s"), 40);
        expect("still off", () -> cards().isEmpty());

        step("a mod opens the book on the camp", () -> QuestsApi.get().openQuest(CAMP), 30);
        expect("the camp is selected", () -> mc().screen instanceof BookScreen && CAMP.equals(BookScreen.selectedQuestForTest()));
        step("the settings of the book", BookScreen::toggleSettingsForTest, 10);
        screenshot("story_settings_ru_gui2");
        step("bring the story back", () -> {
            mc().setScreen(null);
            ClientStory.follow(true);
        }, 20);
        expect("the current step is on the screen again", () -> cards().equals(List.of(SMELT)));
        expect("a secret and an unknown quest do not open", () -> !QuestsApi.get().openQuest(SECRET) && !QuestsApi.get().openQuest(PLACE) && mc().screen == null);
        step("start over once more", StoryScenario::startOver, 30);
        step("the book on the step", () -> QuestsApi.get().openQuest(ROCK), 30);
        step("the mouse on its pin", () -> {
            float[] spot = pinSpot();
            moveMouse(spot[0], spot[1]);
        }, 5);
        screenshot("story_book_ru_gui2");
        step("press the pin's key", () -> works.repka.rysquests.client.ClientStory.togglePin(ROCK), 15);
        expect("one press took it off", () -> cards().isEmpty() && ClientProgress.pinned().isEmpty());
        step("the HUD layout window", () -> {
            ClientStory.follow(true);
            Anchors.openLayout(null);
        }, 20);
        screenshot("story_layout_ru_gui2");
        step("back to the world", () -> mc().setScreen(null), 5);

        for (String[] view : new String[][] {{"ru_ru", "3"}, {"en_us", "3"}, {"en_us", "2"}}) {
            String tag = view[0].substring(0, 2) + "_gui" + view[1];
            screen(view[0], Integer.parseInt(view[1]));
            step("pin the boat", () -> pin(BOAT), 15);
            look("the places on the sides " + tag, "0 -60 0", "0 -60 60");
            screenshot("story_edge_" + tag);
            look("behind the player " + tag, "0 -60 0", "-60 -60 -20");
            screenshot("story_behind_" + tag);
            look("the rock in view " + tag, "0 -60 0", "40 -54 14");
            screenshot("story_view_" + tag);
            step("the layout window " + tag, () -> Anchors.openLayout(null), 15);
            screenshot("story_layout_" + tag);
            step("the settings " + tag, () -> {
                mc().setScreen(null);
                QuestsApi.get().openBook();
                BookScreen.toggleSettingsForTest();
            }, 25);
            screenshot("story_settings_" + tag);
            step("unpin the boat", () -> {
                mc().setScreen(null);
                pin(BOAT);
            }, 15);
        }
        step("leave a clean game", () -> {
            startOver();
            Places.unregister(PLACE);
            LOGGER.info("[autotest] story: done");
        }, 10);
    }

    /** The cross of the first card under the open chat: the mouse goes there, and {@code click} presses it as the player would. */
    private static void cross(boolean click) {
        float[] spot = works.repka.rysquests.client.hud.BoardTesting.cross();
        moveMouse(spot[0], spot[1]);
        if (click) {
            AutoTest.clickMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        }
    }

    private static float[] pinSpot() {
        return new float[] {mc().getWindow().getGuiScaledWidth() * 0.887f, mc().getWindow().getGuiScaledHeight() * 0.164f};
    }
}
