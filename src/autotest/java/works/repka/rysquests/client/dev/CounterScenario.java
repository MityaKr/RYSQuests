package works.repka.rysquests.client.dev;

import static works.repka.rysquests.client.dev.AutoTest.command;
import static works.repka.rysquests.client.dev.AutoTest.expect;
import static works.repka.rysquests.client.dev.AutoTest.mc;
import static works.repka.rysquests.client.dev.AutoTest.moveMouse;
import static works.repka.rysquests.client.dev.AutoTest.openWorld;
import static works.repka.rysquests.client.dev.AutoTest.screenshot;
import static works.repka.rysquests.client.dev.AutoTest.step;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.ryscore.quest.QuestsApi;
import works.repka.rysquests.client.ClientBook;
import works.repka.rysquests.client.ClientProgress;
import works.repka.rysquests.client.screen.BookScreen;
import works.repka.rysquests.progress.QuestLogic;
import works.repka.rysquests.progress.QuestStatus;

/**
 * Counter tasks and task progress from code (task 8.4 of the Engine of Destruction; RYSQuests 0.2.25), on the small book of
 * {@code src/autotest/counter_pack}: "Котельная" waits for the counter {@code counter:boilers} to reach 5, "Секции" behind it for
 * {@code counter:sections} to reach 3, and "Из кода" has a kill task the scenario fills from code.
 *
 * <ol>
 *     <li>{@code /rysquests counter add} raises the boilers to 2: the task shows 2 of 5 with its bar (screenshot {@code counter_progress});</li>
 *     <li>the sections reach 3 through the KubeJS face of the API ({@code works.repka.rysquests.api.QuestsApi}) while their quest is
 *     still locked;</li>
 *     <li>RYSCore's {@code quest.QuestsApi}, as RYSMachines calls it, adds 3 boilers: "Котельная" completes, "Секции" opens and
 *     completes at once with what was gathered before;</li>
 *     <li>{@code /rysquests task add} and the core's {@code setTaskProgress} fill the kill task, which completes "Из кода"
 *     (screenshot {@code counter_done}); an unknown quest reads -1.</li>
 * </ol>
 * {@code gradlew runAutotest -Pautotest=counter}: the dev run, no copy of RepYS needed.
 */
final class CounterScenario {
    private static final Logger LOGGER = LoggerFactory.getLogger(CounterScenario.class);
    private static final ResourceLocation BOILERS = ResourceLocation.parse("counter:start/boilers");
    private static final ResourceLocation SECTIONS = ResourceLocation.parse("counter:start/sections");
    private static final ResourceLocation MANUAL = ResourceLocation.parse("counter:start/manual");
    private static final ResourceLocation BOILERS_COUNTER = ResourceLocation.parse("counter:boilers");
    private static final ResourceLocation SECTIONS_COUNTER = ResourceLocation.parse("counter:sections");
    private static final AtomicLong READ = new AtomicLong(-100);
    private static final AtomicLong UNKNOWN = new AtomicLong(-100);

    private CounterScenario() {
    }

    private static QuestStatus status(ResourceLocation id) {
        return QuestLogic.status(ClientBook.current().quests().get(id), ClientProgress::get);
    }

    /** Runs on the integrated server's thread with the server's own player, as a mod or a script would. */
    private static void onServer(java.util.function.BiConsumer<MinecraftServer, ServerPlayer> action) {
        MinecraftServer server = mc().getSingleplayerServer();
        java.util.UUID id = mc().player.getUUID();
        server.execute(() -> action.accept(server, server.getPlayerList().getPlayer(id)));
    }

    private static void reset() {
        for (ResourceLocation quest : List.of(BOILERS, SECTIONS, MANUAL)) {
            command("rysquests progress @s reset " + quest);
        }
        command("rysquests counter set @s " + BOILERS_COUNTER + " 0");
        command("rysquests counter set @s " + SECTIONS_COUNTER + " 0");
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
        expect("the counter book reached the client", () -> ClientBook.current().quests().containsKey(BOILERS));
        step("nothing counted", CounterScenario::reset, 40);
        expect("the boilers are open at zero, the sections locked", () -> status(BOILERS) == QuestStatus.AVAILABLE && ClientProgress.get(BOILERS).task(0) == 0
                && status(SECTIONS) == QuestStatus.LOCKED);

        step("the command adds two boilers", () -> command("rysquests counter add @s " + BOILERS_COUNTER + " 2"), 40);
        expect("the task reads the counter", () -> {
            LOGGER.info("[autotest] counter: boilers {} {}", status(BOILERS), ClientProgress.get(BOILERS).task(0));
            return ClientProgress.get(BOILERS).task(0) == 2 && status(BOILERS) == QuestStatus.IN_PROGRESS;
        });
        step("open the book on the counter", () -> {
            BookScreen.openAt(BOILERS);
            moveMouse(1, 1);
        }, 30);
        expect("the counter quest is selected", () -> BOILERS.equals(BookScreen.selectedQuestForTest()));
        screenshot("counter_progress");
        step("back to the world", () -> mc().setScreen(null), 10);

        step("a script sets the sections while their quest is locked", () -> onServer((server, player) ->
                works.repka.rysquests.api.QuestsApi.setCounter(player, SECTIONS_COUNTER, 3)), 30);
        expect("the locked quest waits", () -> status(SECTIONS) == QuestStatus.LOCKED && !ClientProgress.get(SECTIONS).completed());

        step("a mod adds three boilers through the core", () -> onServer((server, player) ->
                QuestsApi.get().addCounter(QuestsApi.get().ownerOf(player), BOILERS_COUNTER, 3)), 60);
        expect("the boilers are done", () -> ClientProgress.get(BOILERS).completed());
        expect("the sections opened and took what was gathered", () -> {
            LOGGER.info("[autotest] counter: sections {} {}", status(SECTIONS), ClientProgress.get(SECTIONS).task(0));
            return ClientProgress.get(SECTIONS).completed();
        });
        step("read the counter through the core", () -> onServer((server, player) -> {
            READ.set(QuestsApi.get().counter(player.getUUID(), BOILERS_COUNTER));
            UNKNOWN.set(QuestsApi.get().taskProgress(player.getUUID(), ResourceLocation.parse("counter:start/none"), 0));
        }), 10);
        expect("the core reads 5, and -1 for a quest that is not there", () -> {
            LOGGER.info("[autotest] counter: read {}, unknown {}", READ.get(), UNKNOWN.get());
            return READ.get() == 5 && UNKNOWN.get() == -1 && QuestsApi.get().present();
        });

        step("the command adds two kills", () -> command("rysquests task add @s " + MANUAL + " 0 2"), 30);
        expect("the task holds two", () -> ClientProgress.get(MANUAL).task(0) == 2 && !ClientProgress.get(MANUAL).completed());
        step("a mod sets the last one through the core", () -> onServer((server, player) ->
                QuestsApi.get().setTaskProgress(player.getUUID(), MANUAL, 0, 3)), 30);
        expect("the quest from code is done", () -> ClientProgress.get(MANUAL).completed());
        step("open the book on the counter again", () -> {
            BookScreen.openAt(SECTIONS);
            moveMouse(1, 1);
        }, 30);
        screenshot("counter_done");
        step("back to the world, reset", () -> {
            mc().setScreen(null);
            reset();
        }, 20);
    }
}
