package works.repka.rysquests.client.hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import works.repka.rysquests.RYSQuests;
import works.repka.rysquests.client.ClientBook;
import works.repka.rysquests.client.ClientConfig;
import works.repka.rysquests.client.ClientProgress;
import works.repka.rysquests.client.ClientStory;
import works.repka.rysquests.client.screen.BookScreen;
import works.repka.rysquests.client.screen.Ui;
import works.repka.rysquests.data.MatrixSection;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.network.ProgressPayload;
import works.repka.rysquests.progress.QuestLogic;
import works.repka.rysquests.progress.QuestStatus;
import works.repka.ryscore.ui.Anchors;
import works.repka.ryscore.ui.Kit;
import works.repka.ryscore.ui.UiScale;

/**
 * Everything the book draws over the game, in one place (plan, section 3, pictures 31, 31b): one stack of pinned cards in the corner
 * {@link Anchors} gives. Messages about finished quests are the family's notices in the game's column of toasts
 * ({@link QuestNotices}). The top middle (the boss bar) and the room over the hotbar (the
 * item's name, the action line) stay free. The scale never goes under 75 %; when the window is low (under 540 pixels) the stack holds
 * two cards instead of three. A pinned quest that is done stays and says "награда ждёт · K" instead of raising a message. On the very
 * first entry, before the book was ever opened, a hint of its key stands where the stack will be.
 *
 * <p>In a book with a story (ADR-69) its current step hangs here too, after the player's own pins and only when they leave room: they
 * are never pushed out. There the stack also stays under an open chat, where a card can be clicked: the cross takes it off, the rest
 * opens the book on the quest.
 */
public final class StickerBoard {
    static final int WIDTH = 250;
    private static final int MARGIN = 14;
    private static final int GAP = 10;
    private static final int RECENT_DAMAGE_TICKS = 100;
    private static final double MIN_PIXELS = 1.5;
    private static final int LOW_WINDOW = 540;
    private static final int CARDS = 3;
    private static final int CARDS_LOW = 2;
    /** How far below the top the stack starts by default, a share of the screen's height: under the lines of other mods (logic review 19.11). */
    private static final float BELOW_LINES = 0.2f;
    @org.jetbrains.annotations.Nullable
    private static List<Sticker> cached;
    private static Object cachedKey;

    private StickerBoard() {
    }

    public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(RYSQuests.MODID, "stickers"), StickerBoard::render);
    }

    /**
     * Quests got finished by one update of progress. A pinned one of the player's own raises no card: its card changes its line by
     * itself. The messages are the family's notices ({@link QuestNotices}).
     */
    public static void celebrate(List<Quest> quests, java.util.Map<ResourceLocation, ProgressPayload.Done> done) {
        if (!quests.isEmpty()) {
            QuestNotices.completed(quests, done);
        }
    }

    /** Folds the cards to their titles or unfolds them: the setting of the book, kept across games, and the key if one is bound. */
    public static void toggleCollapsed() {
        ClientConfig.HUD_COLLAPSED.set(!ClientConfig.HUD_COLLAPSED.get());
        ClientConfig.HUD_COLLAPSED.save();
    }

    /** How many cards the stack holds: two when the window is low. */
    static int capacity() {
        int most = Minecraft.getInstance().getWindow().getHeight() < LOW_WINDOW ? CARDS_LOW : CARDS;
        int book = ClientBook.current().meta().hud().maxPinned();
        return book > 0 ? Math.min(most, book) : most;
    }

    /**
     * The cards of the stack, in their order, at most {@link #capacity}: made again only when the progress, the pins, the book, the
     * window's height or the setting changed, not every frame (logic review 19.11).
     */
    static List<Sticker> cards() {
        Object key = List.of(ClientProgress.version(), System.identityHashCode(ClientBook.current()), capacity(), ClientConfig.HUD_PINNED.get());
        if (cached == null || !key.equals(cachedKey)) {
            cached = build();
            cachedKey = key;
        }
        return cached;
    }

    private static List<Sticker> build() {
        List<Sticker> stickers = new ArrayList<>();
        if (ClientConfig.HUD_PINNED.get()) {
            for (ResourceLocation id : ClientProgress.pinned()) {
                Quest quest = ClientBook.current().quests().get(id);
                if (quest != null && QuestLogic.status(quest, ClientProgress::get) != QuestStatus.CLAIMED) {
                    stickers.add(new QuestSticker(quest));
                }
            }
            ClientStory.pinned().ifPresent(quest -> stickers.add(new QuestSticker(quest, true)));
            for (String key : ClientProgress.pinnedWays()) {
                MatrixSection.findPinned(ClientBook.current(), key).ifPresent(pinned -> stickers.add(new WaySticker(key, pinned)));
            }
        }
        stickers.sort(Comparator.comparingInt(Sticker::priority).reversed());
        return stickers.size() > capacity() ? List.copyOf(stickers.subList(0, capacity())) : stickers;
    }

    /** Whether the cards make way for a fight. */
    private static boolean fighting(Minecraft mc) {
        return !ClientConfig.HUD_IN_COMBAT.get() && mc.player.tickCount - mc.player.getLastHurtByMobTimestamp() < RECENT_DAMAGE_TICKS
                && mc.player.getLastHurtByMob() != null;
    }

    /**
     * Whether the quest's card hangs on the player's screen now, for other mods ({@code QuestsApi.storyCard}). A window over the game does
     * not count: the card is still there under it.
     */
    public static boolean onScreen(ResourceLocation quest) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || fighting(mc)) {
            return false;
        }
        for (Sticker sticker : cards()) {
            if (sticker.quest() != null && sticker.quest().id().equals(quest)) {
                return true;
            }
        }
        return false;
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof BookScreen && !ClientConfig.KEY_HINT_SHOWN.get()) {
            ClientConfig.KEY_HINT_SHOWN.set(true);
            ClientConfig.KEY_HINT_SHOWN.save();
        }
        HITS.clear();
        if (mc.screen != null && !clickable() || mc.options.hideGui || mc.player == null) {
            return;
        }
        if (fighting(mc)) {
            return;
        }
        List<Sticker> stack = new ArrayList<>();
        if (!ClientConfig.KEY_HINT_SHOWN.get() && !ClientBook.current().quests().isEmpty()) {
            stack.add(new KeyHint());
        }
        stack.addAll(cards());
        if (stack.isEmpty()) {
            return;
        }
        UiScale.render(g, scaled -> draw(scaled, stack));
    }

    private static void draw(GuiGraphics g, List<Sticker> stack) {
        // The family's scale, but never under 75 %: the cards stay readable on a small window.
        double pixels = UiScale.pixels();
        float k = pixels < MIN_PIXELS ? (float) (MIN_PIXELS / pixels) : 1f;
        g.pose().pushPose();
        g.pose().scale(k, k, 1f);
        Ui ui = new Ui(g, 0, 0, List.of(), List.of(), new Kit.Hits());
        int height = 0;
        int widest = WIDTH;
        boolean collapsed = ClientConfig.HUD_COLLAPSED.get();
        for (Sticker sticker : stack) {
            height += sticker.height(ui, WIDTH, collapsed) + GAP;
        }
        adoptOldSide();
        // Below the lines other mods write in the top left (Create, AE2 and others), as long as the stack still fits the screen. The
        // shift is part of the stack's height for Anchors, so whatever stands under it in the corner moves down with it.
        float screenH = g.guiHeight() * 2 / k;
        boolean top = Anchors.corner(Anchors.Element.PINNED_QUESTS).name().startsWith("TOP");
        int shift = top && ClientConfig.HUD_BELOW_LINES.get() ? Math.max(0, Math.min(Math.round(screenH * BELOW_LINES), Math.round(screenH - height - MARGIN * 2))) : 0;
        int[] place = Anchors.place(Anchors.Element.PINNED_QUESTS, Math.round(widest * k / 2f), Math.round((height + shift) * k / 2f), MARGIN / 2, MARGIN / 2);
        int x = Math.round(place[0] * 2 / k);
        int y = Math.round(place[1] * 2 / k) + shift;
        for (Sticker sticker : stack) {
            int h = sticker.height(ui, WIDTH, collapsed);
            if (clickable()) {
                mouseX = UiScale.mouseX() * 2 / k;
                mouseY = UiScale.mouseY() * 2 / k;
                if (sticker.quest() != null) {
                    HITS.add(new Hit(sticker.quest().id(), x, y, h, k));
                }
            }
            sticker.render(ui, x, y, WIDTH, collapsed);
            y += h + GAP;
        }
        g.pose().popPose();
    }

    // --- where the stack stands ---

    /** The same height on the right side of the screen. */
    static Anchors.Corner onRight(Anchors.Corner corner) {
        return switch (corner) {
            case TOP_LEFT, TOP_RIGHT -> Anchors.Corner.TOP_RIGHT;
            case BOTTOM_LEFT, BOTTOM_RIGHT -> Anchors.Corner.BOTTOM_RIGHT;
        };
    }

    /**
     * Before 0.2.39 the book had its own "on the right", and it won over the family's corner. Now the corner is the only choice: the
     * old one moves there once and is cleared.
     */
    private static void adoptOldSide() {
        if (!ClientConfig.HUD_RIGHT.get()) {
            return;
        }
        Anchors.Corner now = Anchors.corner(Anchors.Element.PINNED_QUESTS);
        if (onRight(now) != now) {
            Anchors.setCorner(Anchors.Element.PINNED_QUESTS, onRight(now));
        }
        ClientConfig.HUD_RIGHT.set(false);
        ClientConfig.HUD_RIGHT.save();
    }

    /** The family's window of corners, from the book's settings. It lists what was on screen in this game: an empty place puts the cards there too. */
    public static void openLayout(net.minecraft.client.gui.screens.Screen parent) {
        adoptOldSide();
        Anchors.place(Anchors.Element.PINNED_QUESTS, 0, 0, 0, 0);
        Anchors.openLayout(parent);
    }

    // --- the cards under an open chat ---

    /** A card drawn under the chat, in the stack's own pixels; {@code k} is the stack's scale. */
    record Hit(ResourceLocation quest, int x, int y, int h, float k) {
    }

    static final List<Hit> HITS = new ArrayList<>();
    /** The cross with some room around it: the corner of the card this large takes the click. */
    static final int CROSS = 34;
    private static double mouseX;
    private static double mouseY;

    /** Whether the cards take clicks now: under an open chat, in a book with a story. Elsewhere the stack hides under any window. */
    static boolean clickable() {
        return Minecraft.getInstance().screen instanceof net.minecraft.client.gui.screens.ChatScreen && ClientStory.present();
    }

    static boolean overCross(int x, int y, int width) {
        return mouseX >= x + width - CROSS && mouseX < x + width && mouseY >= y && mouseY < y + CROSS;
    }

    /** A click under the open chat, in the family's units. @return whether a card took it */
    public static boolean click(double x, double y, int button) {
        if (button != 0 || !clickable()) {
            return false;
        }
        for (Hit hit : HITS) {
            double px = x * 2 / hit.k;
            double py = y * 2 / hit.k;
            if (px >= hit.x && px < hit.x + WIDTH && py >= hit.y && py < hit.y + hit.h) {
                if (px >= hit.x + WIDTH - CROSS && py < hit.y + CROSS) {
                    ClientStory.togglePin(hit.quest);
                } else {
                    BookScreen.openAt(hit.quest);
                }
                return true;
            }
        }
        return false;
    }

    /** The quests whose cards the stack holds now, in its order: what leads the player to a place ({@code StepPointers}). */
    public static List<Quest> quests() {
        List<Quest> out = new ArrayList<>();
        for (Sticker sticker : cards()) {
            if (sticker.quest() != null) {
                out.add(sticker.quest());
            }
        }
        return out;
    }

    /** For the in-game autotest: a finished quest's message without finishing it, as if {@code done} said so. */
    public static void celebrateForTest(Quest quest, ProgressPayload.Done done) {
        QuestNotices.completed(List.of(quest), java.util.Map.of(quest.id(), done));
    }

    /** For the in-game autotest: a finished quest's message without finishing it (picture 31), the reward waiting. */
    public static void celebrateForTest(Quest quest) {
        celebrateForTest(quest, new ProgressPayload.Done(java.util.Optional.empty(), "",
                quest.rewards().isEmpty() ? ProgressPayload.Done.NONE : ProgressPayload.Done.WAITING));
    }

    /** For the in-game autotest: how many cards the stack shows now. */
    public static int cardsForTest() {
        return cards().size();
    }

    public static void clearForTest() {
        works.repka.ryscore.ui.Notices.clearForTest();
    }
}
