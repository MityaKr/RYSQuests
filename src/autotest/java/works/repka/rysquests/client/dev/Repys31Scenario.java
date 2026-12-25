package works.repka.rysquests.client.dev;

import static works.repka.rysquests.client.dev.AutoTest.chatLines;
import static works.repka.rysquests.client.dev.AutoTest.command;
import static works.repka.rysquests.client.dev.AutoTest.expect;
import static works.repka.rysquests.client.dev.AutoTest.fail;
import static works.repka.rysquests.client.dev.AutoTest.mc;
import static works.repka.rysquests.client.dev.AutoTest.moveMouse;
import static works.repka.rysquests.client.dev.AutoTest.pressKey;
import static works.repka.rysquests.client.dev.AutoTest.screenshot;
import static works.repka.rysquests.client.dev.AutoTest.step;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.ryscore.theme.ThemeManager;
import works.repka.ryscore.ui.Icons;
import works.repka.ryscore.ui.Notice;
import works.repka.ryscore.ui.Notices;
import works.repka.rysquests.client.ClientBook;
import works.repka.rysquests.client.ClientConfig;
import works.repka.rysquests.client.ClientMessages;
import works.repka.rysquests.client.integration.Recipes;
import works.repka.rysquests.client.screen.BookRole;
import works.repka.rysquests.client.screen.BookScreen;
import works.repka.rysquests.client.screen.PanelShowcase;
import works.repka.rysquests.data.BookHolder;
import works.repka.rysquests.data.ViewMode;

/**
 * Everything of the family at once on a copy of RepYS 3.1 (the pack of the generator's beta, all seven mods): one loading, as many
 * checks as fit. The book as a new player and as {@link RepysScenario} looks at it, the map of the book baked anew, notices beside
 * the windows of the family, the allies of RYSTeams, the "Server" window, the map and the land, RYSIndex by its own autotest
 * (scenario {@code big} of the -autotest jar, called through system properties), a shader pack at the end.
 *
 * <p>A failed check is only written down ({@code SOFT FAIL}). The other mods are reached by name: they are no dependency of the book.
 */
final class Repys31Scenario {
    private static final Logger LOGGER = LoggerFactory.getLogger(Repys31Scenario.class);
    private static final String TEAMS = "works.repka.rysteams.", MAP = "works.repka.rysmap.", CLAIMS = "works.repka.rysclaims.", HELM = "works.repka.ryshelm.";
    private static final UUID MARSH = UUID.nameUUIDFromBytes("repys31:marsh".getBytes()), HILL = UUID.nameUUIDFromBytes("repys31:hill".getBytes());

    private Repys31Scenario() {
    }

    static void build() {
        RepysScenario.check(Repys31Scenario::newPlayer);
        bake();
        tooltips();
        foundry();
        family();
        notices();
        index();
        shader();
    }

    // --- the first minute of a new player ---

    private static void newPlayer() {
        step("a new player in the world", () -> {
            BookRole.forceForTest(false);
            ThemeManager.select("ryscore:slate");
            mc().setScreen(null);
        }, 60);
        screenshot("r31_new_hud");
        step("the hint about the key is read", () -> {
            ClientConfig.KEY_HINT_SHOWN.set(true);
            ClientMessages.dismiss();
        }, 30);
        screenshot("r31_new_hud_story");
        step("the book for the first time", () -> pressKey(GLFW.GLFW_KEY_K), 30);
        expect("K opened the book", () -> mc().screen instanceof BookScreen);
        screenshot("r31_new_book");
        step("the first quest on the map", () -> {
            BookScreen.openTabForTest("map");
            BookScreen.showForTest(ViewMode.MAP);
        }, 40);
        screenshot("r31_new_map");
        step("leave it", () -> mc().setScreen(null), 10);
    }

    // --- /rysquests layout bake ---

    private static void bake() {
        step("bake the map of the book", () -> {
            BookRole.forceForTest(null);
            mc().setScreen(null);
            LOGGER.info("[autotest] bake: hash of the book {}, layout that came {} ({}), nodes {}", BookHolder.current().book().layoutHash(),
                    BookHolder.current().book().layout().map(l -> l.hash()).orElse("none"),
                    BookHolder.current().book().freshLayout().isPresent() ? "fresh" : "stale",
                    BookHolder.current().book().layout().map(l -> l.nodes().size()).orElse(0));
            command("rysquests layout bake");
        }, 40);
        expect("the baked layout.json is written", 20 * 180, () -> bakedFile() != null);
        step("where it is", () -> {
            Path file = bakedFile();
            LOGGER.info("[autotest] baked layout: {}", file);
            chatLines().stream().skip(Math.max(0, chatLines().size() - 8)).forEach(line -> LOGGER.info("[autotest] chat: {}", line));
        }, 100);
        expect("the book is fresh after the bake", 20 * 120, () -> mc().getOverlay() == null && ClientBook.current().freshLayout().isPresent());
        step("the baked map", () -> {
            BookRole.forceForTest(false);
            mc().setScreen(new BookScreen());
            BookScreen.openTabForTest("map");
            BookScreen.showForTest(ViewMode.MAP);
            BookScreen.selectForTest(null, null);
            BookScreen.mapFlyForTest(null, 0, null);
        }, 60);
        screenshot("r31_map_baked");
        step("close it", () -> mc().setScreen(null), 5);
    }

    private static Path bakedFile() {
        Path root = mc().gameDirectory.toPath().resolve("config/rysquests/pack");
        if (!Files.isDirectory(root)) {
            return null;
        }
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(file -> file.endsWith("layout.json")).findFirst().orElse(null);
        } catch (java.io.IOException e) {
            return null;
        }
    }

    // --- what the pack writes under its items (progression_tooltips.js) and the quest of the foundry ---

    private static void tooltips() {
        List<String> items = List.of("mekanism:basic_smelting_factory", "mekmm:ultimate_washing_factory", "kubejs:creator_note_01");
        step("items with hints of the pack", () -> {
            mc().setScreen(null);
            command("clear @s");
            items.forEach(id -> command("give @s " + id));
        }, 40);
        step("their hints", () -> {
            for (var stack : mc().player.getInventory().items) {
                if (stack.isEmpty()) {
                    continue;
                }
                var lines = stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc().level), mc().player, net.minecraft.world.item.TooltipFlag.NORMAL);
                LOGGER.info("[autotest] hint of {}: {}", stack.getItem(), lines.stream().map(net.minecraft.network.chat.Component::getString).toList());
            }
            for (int i = 1; i <= 20; i++) {
                String id = String.format(java.util.Locale.ROOT, "creator_note_%02d", i);
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("kubejs:" + id));
                var lines = new ItemStack(item).getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc().level), mc().player,
                        net.minecraft.world.item.TooltipFlag.NORMAL).stream().map(net.minecraft.network.chat.Component::getString).toList();
                if (lines.size() < 3 || lines.stream().anyMatch(line -> line.contains("tooltip.repys"))) {
                    fail("the hint of " + id + ": " + lines);
                }
            }
        }, 1);
        for (int i = 0; i < items.size(); i++) {
            String id = items.get(i);
            step("point at " + id, () -> {
                var screen = new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc().player);
                mc().setScreen(screen);
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id));
                var slot = screen.getMenu().slots.stream().filter(s -> s.getItem().is(item)).findFirst().orElse(null);
                if (slot == null) {
                    fail("not in the inventory: " + id);
                    return;
                }
                moveMouse(screen.getGuiLeft() + slot.x + 8, screen.getGuiTop() + slot.y + 8);
            }, 20);
            screenshot("r31_hint_" + id.substring(id.indexOf(':') + 1));
        }
        step("hints seen", () -> {
            mc().setScreen(null);
            command("clear @s");
        }, 10);
    }

    private static void foundry() {
        var chapter = net.minecraft.resources.ResourceLocation.parse("repys:b01_e1_brass");
        var quest = net.minecraft.resources.ResourceLocation.parse("repys:b01_e1_brass/kinetic_foundry");
        step("the quest of the foundry", () -> {
            BookRole.forceForTest(false);
            mc().setScreen(new BookScreen());
            BookScreen.openTabForTest("map");
            BookScreen.showForTest(ViewMode.MAP);
            BookScreen.selectForTest(chapter, quest);
            BookScreen.mapFlyForTest(null, 0, quest);
            moveMouse(1, 1);
        }, 40);
        screenshot("r31_foundry_quest");
        step("what is next, on the screen", () -> mc().setScreen(null), 30);
        screenshot("r31_next_hud");
    }

    // --- the windows of the family ---

    private static void family() {
        step("a team", () -> {
            CompoundTag a = new CompoundTag();
            a.putString("name", "Repka");
            a.putInt("color", 0x2E8B57);
            a.putString("icon", "minecraft:emerald");
            call(TEAMS + "network.ModNetwork", null, "action", "create", a);
        }, 30);
        expect("the team is made", () -> get(TEAMS + "client.TeamClient", null, "team") != null);
        step("an ally and a neighbour", () -> mc().getSingleplayerServer().execute(Repys31Scenario::seedTeams), 20);
        step("land of the team", () -> command("claims claim 1"), 40);
        for (int tab = 0; tab < 5; tab++) {
            int index = tab;
            step("team window, tab " + tab, () -> {
                setEnum(TEAMS + "client.TeamScreen", null, "tab", index);
                mc().setScreen((Screen) make(TEAMS + "client.TeamScreen"));
                moveMouse(1, 1);
            }, 20);
            screenshot("r31_team_" + List.of("team", "board", "marks", "allies", "settings").get(tab));
        }
        step("what the allies open", () -> {
            Collection<?> teams = (Collection<?>) get(TEAMS + "client.TeamClient", null, "teams");
            teams.forEach(info -> LOGGER.info("[autotest] team in the list: {}", info));
            LOGGER.info("[autotest] what we open to the allies: {}", call(TEAMS + "client.TeamClient", null, "ourOpens"));
        }, 1);
        closesOnInventoryKey("team window");
        for (String tab : List.of("players", "rules", "reports", "journal", "roles", "settings")) {
            step("server window, " + tab, () -> call(HELM + "client.ServerScreen", null, "open", tab), 40);
            step("the mouse away", () -> moveMouse(1, 1), 4);
            screenshot("r31_server_" + tab);
        }
        closesOnInventoryKey("server window");
        step("the map", () -> call(MAP + "screen.MapScreen", null, "open"), 80);
        screenshot("r31_map");
        closesOnInventoryKey("map");
        step("the land tab", () -> call(CLAIMS + "client.LandScreen", null, "open"), 40);
        screenshot("r31_land_overview");
        step("claiming", () -> call(CLAIMS + "client.LandScreen", null, "open", mc().level.dimension(), mc().player.chunkPosition().x + 3,
                mc().player.chunkPosition().z, true), 40);
        screenshot("r31_land_claim");
        closesOnInventoryKey("land");
        step("land in a window of its own", () -> mc().setScreen((Screen) call(CLAIMS + "client.LandScreen", null, "window", mc().level.dimension(),
                mc().player.getX(), mc().player.getZ())), 40);
        screenshot("r31_land_window");
        closesOnInventoryKey("land window");
        step("the book on the map", () -> mc().setScreen(new BookScreen()), 20);
        closesOnInventoryKey("book");
    }

    /** On the server: the player's team has an ally "Болотники" and there is a team "Холмы" that is none. */
    private static void seedTeams() {
        try {
            String service = TEAMS + "server.TeamService", type = TEAMS + "data.Team";
            Object store = call(service, null, "store");
            Object mine = call(store.getClass().getName(), store, "teamOf", mc().player.getUUID());
            long now = System.currentTimeMillis();
            Object marsh = make(type, MARSH, "Болотники", 0x3A7BD5, "minecraft:lily_pad", now);
            Object hill = make(type, HILL, "Холмы", 0xE4B23C, "minecraft:oak_sapling", now);
            for (Object team : List.of(marsh, hill)) {
                UUID boss = UUID.nameUUIDFromBytes(("boss" + (team == marsh)).getBytes());
                Class<?> member = Class.forName(type + "$Member");
                Object leader = role(member, "LEADER");
                putAll(get(type, team, "members"), boss, make(member.getName(), boss, team == marsh ? "Kikimora" : "Lena_K", leader, now, now));
                putAll(get(store.getClass().getName(), store, "teams"), get(type, team, "id"), team);
                putAll(get(store.getClass().getName(), store, "byPlayer"), boss, get(type, team, "id"));
            }
            add(get(type, mine, "allies"), MARSH);
            add(get(type, marsh, "allies"), get(type, mine, "id"));
            call(store.getClass().getName(), store, "setDirty");
            call(service, null, "imported");
        } catch (ClassNotFoundException | RuntimeException e) {
            LOGGER.error("[autotest] the teams were not made", e);
        }
    }

    /** The role enum is the third argument of a member's constructor, wherever it lives. */
    private static Object role(Class<?> member, String name) {
        for (Constructor<?> constructor : member.getConstructors()) {
            for (Class<?> parameter : constructor.getParameterTypes()) {
                if (parameter.isEnum()) {
                    return Arrays.stream(parameter.getEnumConstants()).filter(value -> ((Enum<?>) value).name().equals(name)).findFirst().orElseThrow();
                }
            }
        }
        throw new IllegalStateException("no role in " + member);
    }

    @SuppressWarnings("unchecked")
    private static void putAll(Object map, Object key, Object value) {
        ((Map<Object, Object>) map).put(key, value);
    }

    @SuppressWarnings("unchecked")
    private static void add(Object collection, Object value) {
        ((Collection<Object>) collection).add(value);
    }

    private static void closesOnInventoryKey(String what) {
        Screen[] was = new Screen[1];
        step("E closes: " + what, () -> {
            was[0] = mc().screen;
            pressKey(GLFW.GLFW_KEY_E);
        }, 8);
        step("E closed: " + what, () -> {
            if (was[0] == null || mc().screen == was[0]) {
                fail("E did not close " + what + ": " + mc().screen);
            }
            mc().setScreen(null);
        }, 4);
    }

    // --- notices beside the open windows (core 1.33) ---

    private static void notices() {
        step("notices begin", () -> {
            Notices.clearForTest();
            Notices.setPlace(Notices.Place.RIGHT);
        }, 5);
        over("book_now", () -> {
            mc().setScreen(new BookScreen());
            PanelShowcase.now(false);
        });
        over("book_quest", () -> {
            mc().setScreen(new BookScreen());
            BookScreen.openTabForTest("map");
            BookScreen.showForTest(ViewMode.MAP);
            var chapter = net.minecraft.resources.ResourceLocation.parse("repys:b03_e2_current");
            var quest = net.minecraft.resources.ResourceLocation.parse("repys:b03_e2_current/electric_mechanism");
            BookScreen.selectForTest(chapter, quest);
            BookScreen.mapFlyForTest(null, 0, quest);
        });
        over("map", () -> call(MAP + "screen.MapScreen", null, "open"));
        over("land", () -> call(CLAIMS + "client.LandScreen", null, "open", mc().level.dimension(), mc().player.chunkPosition().x + 3,
                mc().player.chunkPosition().z, true));
        over("team", () -> {
            setEnum(TEAMS + "client.TeamScreen", null, "tab", 0);
            mc().setScreen((Screen) make(TEAMS + "client.TeamScreen"));
        });
        over("server", () -> call(HELM + "client.ServerScreen", null, "open", "players"));
        over("recipes", () -> Recipes.showRecipes(new ItemStack(Items.IRON_INGOT)));
        // the size of the author's screen
        step("1920x1080", () -> {
            mc().setScreen(null);
            mc().getWindow().setWindowed(1920, 1080);
            mc().resizeDisplay();
        }, 30);
        over("map_1080", () -> call(MAP + "screen.MapScreen", null, "open"));
        over("book_1080", () -> {
            mc().setScreen(new BookScreen());
            BookScreen.openTabForTest("map");
            BookScreen.showForTest(ViewMode.MAP);
        });
        step("1280x800 again", () -> {
            mc().setScreen(null);
            mc().getWindow().setWindowed(1280, 800);
            mc().resizeDisplay();
            Notices.clearForTest();
        }, 30);
    }

    /** Over an open window: an invitation (must be seen at once, beside the panels) and a plain card of another mod (waits). */
    private static void over(String name, Runnable open) {
        step("notices over " + name, () -> {
            Notices.clearForTest();
            open.run();
            moveMouse(1, 1);
        }, 40);
        step("notices shown over " + name, () -> {
            Notice.buttons(Notice.CORE, "r31:invite").icon(Icons.Shape.USERS).title("Болотники зовут в команду").lines("Приглашает Kikimora")
                    .accept("Вступить", () -> { }).decline("Нет", () -> { }).millis(60_000).show();
            Notice.card(Notice.PULSE, "r31:plain").item(new ItemStack(Items.FURNACE)).title("Плавильня встала").lines("Выход полон").millis(8000).show();
        }, 30);
        step("where they stand over " + name, () -> {
            int[] b = Notices.boundsForTest(Notice.CORE, "r31:invite");
            LOGGER.info("[autotest] notice over {}: screen {}x{}, window {}, invite {} {}, plain on screen {}, held {}", name, mc().getWindow().getGuiScaledWidth(),
                    mc().getWindow().getGuiScaledHeight(), Arrays.toString(Notices.windowForTest()), Notices.spotForTest(Notice.CORE, "r31:invite"),
                    Arrays.toString(b), Notices.boundsForTest(Notice.PULSE, "r31:plain") != null, Arrays.toString(Notices.heldForTest()));
            if (b == null) {
                fail("the invitation does not show over " + name);
            }
        }, 1);
        screenshot("r31_notice_" + name);
        step("close under the notices: " + name, () -> mc().setScreen(null), 40);
        step("after closing " + name, () -> {
            boolean plain = Notices.boundsForTest(Notice.PULSE, "r31:plain") != null;
            LOGGER.info("[autotest] after closing {}: {}", name, Notices.activeForTest());
            if (!plain) {
                fail("the card that waited did not come after closing " + name);
            }
            Notices.clearForTest();
        }, 5);
    }

    // --- RYSIndex, by its own autotest ---

    private static void index() {
        step("RYSIndex goes", () -> {
            mc().setScreen(null);
            System.setProperty("rysindex.autotest.go", "true");
        }, 20);
        expect("RYSIndex is done", 20 * 1500, () -> System.getProperty("rysindex.autotest.done") != null);
        step("after RYSIndex", () -> {
            mc().setScreen(null);
            mc().getWindow().setWindowed(1280, 800);
            mc().options.guiScale().set(2);
            mc().resizeDisplay();
            ThemeManager.select("ryscore:slate");
        }, 20);
    }

    // --- a shader pack ---

    private static void shader() {
        step("a small scene", () -> {
            command("gamemode creative");
            command("tp @s 0.5 -59 -6.5 0 10");
            command("time set 1000");
            command("fill -4 -61 0 4 -61 8 minecraft:polished_andesite");
            command("setblock -2 -60 3 create:brass_casing");
            command("setblock 0 -60 4 create:basin");
            command("setblock 2 -60 3 minecraft:sea_lantern");
        }, 20);
        step("the shader on", () -> irisShaders(true), 200);
        screenshot("r31_shader_world");
        step("the book over it", () -> {
            mc().setScreen(new BookScreen());
            PanelShowcase.now(false);
        }, 40);
        screenshot("r31_shader_book");
        step("the map over it", () -> call(MAP + "screen.MapScreen", null, "open"), 60);
        screenshot("r31_shader_map");
        step("the shader off", () -> {
            mc().setScreen(null);
            irisShaders(false);
        }, 40);
    }

    private static void irisShaders(boolean on) {
        Object api = call("net.irisshaders.iris.api.v0.IrisApi", null, "getInstance");
        Object config = call("net.irisshaders.iris.api.v0.IrisApi", api, "getConfig");
        call("net.irisshaders.iris.api.v0.IrisApiConfig", config, "setShadersEnabledAndApply", on);
        LOGGER.info("[autotest] shaders in use: {}", call("net.irisshaders.iris.api.v0.IrisApi", api, "isShaderPackInUse"));
    }

    // --- the other mods by name ---

    private static Object call(String type, Object target, String name, Object... args) {
        try {
            for (Class<?> c = Class.forName(type); c != null; c = c.getSuperclass()) {
                for (Method method : c.getDeclaredMethods()) {
                    if (method.getName().equals(name) && fits(method.getParameterTypes(), args)) {
                        method.setAccessible(true);
                        return method.invoke(target, args);
                    }
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(type + "." + name, e);
        }
        throw new IllegalStateException("no method " + type + "." + name);
    }

    private static Object make(String type, Object... args) {
        try {
            for (Constructor<?> constructor : Class.forName(type).getDeclaredConstructors()) {
                if (fits(constructor.getParameterTypes(), args)) {
                    constructor.setAccessible(true);
                    return constructor.newInstance(args);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(type, e);
        }
        throw new IllegalStateException("no constructor of " + type);
    }

    private static boolean fits(Class<?>[] types, Object[] args) {
        if (types.length != args.length) {
            return false;
        }
        for (int i = 0; i < args.length; i++) {
            if (args[i] != null && !java.lang.invoke.MethodType.methodType(types[i]).wrap().returnType().isInstance(args[i])) {
                return false;
            }
        }
        return true;
    }

    private static Field field(String type, String name) {
        try {
            for (Class<?> c = Class.forName(type); c != null; c = c.getSuperclass()) {
                for (Field field : c.getDeclaredFields()) {
                    if (field.getName().equals(name)) {
                        field.setAccessible(true);
                        return field;
                    }
                }
            }
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(type, e);
        }
        throw new IllegalStateException("no field " + type + "." + name);
    }

    private static Object get(String type, Object target, String name) {
        try {
            return field(type, name).get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void setEnum(String type, Object target, String name, int ordinal) {
        Field field = field(type, name);
        try {
            field.set(target, field.getType().getEnumConstants()[ordinal]);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
