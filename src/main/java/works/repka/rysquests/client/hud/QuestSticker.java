package works.repka.rysquests.client.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import works.repka.ryscore.builds.BuildProgress;
import works.repka.rysquests.client.BuildNeeds;
import works.repka.rysquests.client.ClientBook;
import works.repka.rysquests.client.ClientBuildProgress;
import works.repka.rysquests.client.ClientProgress;
import works.repka.rysquests.client.input.QuestKeys;
import works.repka.rysquests.client.screen.LevelSegments;
import works.repka.rysquests.client.screen.StatUnits;
import works.repka.rysquests.client.screen.TaskText;
import works.repka.rysquests.client.screen.Ui;
import works.repka.rysquests.data.Achievement;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.TaskDef;
import works.repka.rysquests.progress.QuestLogic;
import works.repka.rysquests.progress.QuestProgress;
import works.repka.rysquests.progress.QuestStatus;
import works.repka.rysquests.task.BuildTask;
import works.repka.ryscore.ui.Icons;
import works.repka.ryscore.ui.Numbers;

/**
 * A pinned quest (mockup {@code .hud}, picture 31): its icon and title, which wraps to a second line rather than being cut (nothing can
 * be hovered over the world), and a row per task with its count. Done, it keeps its place and says "награда ждёт" with the book's key.
 * A pinned level of an achievement is titled by the achievement: "Шахтёр · до уровня 2", and has a thin bar under its count up to that
 * level's amount, in that level's medal color, as in the book; only that level, not all of them. It draws the count the server already
 * sends, nothing more is asked for it.
 */
final class QuestSticker implements Sticker {
    private static final int PAD_X = 12;
    private static final int PAD_Y = 10;
    private static final int ICON = 24;
    private static final int GAP = 7;
    private static final int ROWS = 3;
    private static final int NEED = 18;
    private static final float BAR_H = 3;
    private static final float BAR_GAP = 5;

    private final Quest quest;

    /** The story's step (ADR-69) rather than the player's own pin: it wears another mark and stands after the pins. */
    private final boolean story;

    QuestSticker(Quest quest) {
        this(quest, false);
    }

    QuestSticker(Quest quest, boolean story) {
        this.quest = quest;
        this.story = story;
    }

    @Override
    public Quest quest() {
        return quest;
    }

    @Override
    public int priority() {
        return story ? -1 : 0;
    }

    @Override
    public String id() {
        return quest.id().toString();
    }

    private boolean waiting() {
        return QuestLogic.status(quest, ClientProgress::get) == QuestStatus.COMPLETED;
    }

    /** The token of the medal color of the level this card counts to, or null when it is not a level of an achievement. */
    @Nullable
    private String medalToken() {
        if (!Achievement.isTierQuest(quest.id())) {
            return null;
        }
        for (Achievement achievement : ClientBook.current().achievements().values()) {
            for (int i = 0; i < achievement.tiers().size(); i++) {
                if (achievement.questId(achievement.tiers().get(i)).equals(quest.id())) {
                    return LevelSegments.token(i, achievement.tiers().size());
                }
            }
        }
        return null;
    }

    /** Whether the card shows the bar of its level: a level of an achievement, unfolded and not yet reached. */
    private boolean hasBar(boolean folded) {
        return !folded && !quest.tasks().isEmpty() && !waiting() && medalToken() != null;
    }

    /** The title: the quest's own, or for a level of an achievement its name and which level comes. */
    private String title() {
        if (Achievement.isTierQuest(quest.id())) {
            for (Achievement achievement : ClientBook.current().achievements().values()) {
                for (int i = 0; i < achievement.tiers().size(); i++) {
                    if (achievement.questId(achievement.tiers().get(i)).equals(quest.id())) {
                        return Component.translatable("rysquests.hud.achievement_title", Component.translatable(achievement.titleKey()), i + 1).getString();
                    }
                }
            }
        }
        return Component.translatable(quest.title()).getString();
    }

    private ItemStack icon() {
        if (quest.icon().isPresent()) {
            return TaskText.stackOf(quest.icon().get());
        }
        if (Achievement.isTierQuest(quest.id())) {
            for (Achievement achievement : ClientBook.current().achievements().values()) {
                if (achievement.tiers().stream().anyMatch(tier -> achievement.questId(tier).equals(quest.id()))) {
                    return achievement.icon().map(TaskText::stackOf).orElse(ItemStack.EMPTY);
                }
            }
        }
        return quest.tasks().isEmpty() ? ItemStack.EMPTY : TaskText.icon(quest.tasks().getFirst());
    }

    /** The tasks shown: open ones first, at most three. */
    private List<Integer> rows() {
        QuestProgress own = ClientProgress.get(quest.id());
        List<Integer> open = new ArrayList<>();
        List<Integer> done = new ArrayList<>();
        for (int i = 0; i < quest.tasks().size(); i++) {
            (own.task(i) >= quest.tasks().get(i).target() ? done : open).add(i);
        }
        open.addAll(done);
        return open.size() > ROWS ? open.subList(0, ROWS) : open;
    }

    /**
     * The quest's only task says the very words of its title ("Крица / Крица"): the card has one line, and the task's count stands in it.
     */
    private boolean merged() {
        return quest.tasks().size() == 1 && !waiting() && medalToken() == null && TaskText.sameWords(title(), TaskText.name(quest.tasks().getFirst()));
    }

    /** "2/8", "0/1 ч", "113/144" of a machine, or nothing for a task done in one go. */
    private String count(TaskDef task, int value) {
        if (task instanceof BuildTask build) {
            BuildProgress progress = value >= task.target() ? null : ClientBuildProgress.watch(build);
            return progress == null ? "" : progress.have() + "/" + progress.need();
        }
        return task.target() > 1 ? StatUnits.of(quest, task).ratio(value, task.target()) : "";
    }

    /** The count that stands in the title's line, "0/1" too since no row says what is left, or nothing. */
    private String titleCount(boolean folded) {
        if (folded || !merged()) {
            return "";
        }
        TaskDef task = quest.tasks().getFirst();
        int value = Math.min(ClientProgress.get(quest.id()).task(0), task.target());
        return task.target() == 1 && !(task instanceof BuildTask) ? Ui.ratio(value, 1) : count(task, value);
    }

    /** What the first machine still to be built lacks, at most three kinds: what is not in the inventory either comes first. */
    private List<BuildNeeds.Line> needs(boolean folded) {
        if (folded || waiting()) {
            return List.of();
        }
        QuestProgress own = ClientProgress.get(quest.id());
        for (int index : rows()) {
            if (quest.tasks().get(index) instanceof BuildTask build && own.task(index) < build.target()) {
                List<BuildNeeds.Line> lines = ClientBuildProgress.needs(build);
                return lines.size() > ROWS ? lines.subList(0, ROWS) : lines;
            }
        }
        return List.of();
    }

    /** The missing blocks as icons with their numbers; a number is quiet once the inventory has them all. */
    private static void renderNeeds(Ui ui, List<BuildNeeds.Line> lines, float x, float y) {
        float pen = x;
        for (BuildNeeds.Line line : lines) {
            boolean lacking = line.lacking() > 0;
            String number = Numbers.compact(lacking ? line.lacking() : line.need());
            ui.item(line.item(), pen, y, NEED);
            ui.label(number, pen + NEED + 4, y + NEED / 2f, HudLook.ROW_PX, Ui.MEDIUM, lacking ? HudLook.primary(ui) : HudLook.muted(ui));
            pen += NEED + 4 + ui.width(number, HudLook.ROW_PX, Ui.MEDIUM) + 12;
        }
    }

    private static float countWidth(Ui ui, String count) {
        return count.isEmpty() ? 0 : ui.width(count, HudLook.ROW_PX, Ui.MEDIUM) + 8;
    }

    private List<String> titleLines(Ui ui, int width, boolean folded) {
        float textW = width - PAD_X * 2 - ICON - 8 - 13 - 8 - countWidth(ui, titleCount(folded));
        return ui.wrap(title(), textW, HudLook.TITLE_PX, Ui.SEMIBOLD, 2);
    }

    @Override
    public int height(Ui ui, int width, boolean folded) {
        float head = Math.max(ICON, titleLines(ui, width, folded).size() * HudLook.TITLE_LINE);
        int rows = folded || merged() ? 0 : waiting() ? 1 : rows().size();
        float bar = hasBar(folded) ? BAR_GAP + BAR_H : 0;
        float needs = needs(folded).isEmpty() ? 0 : GAP + NEED;
        return Math.round(PAD_Y * 2 + head + rows * (GAP + Ui.lineHeight(HudLook.ROW_PX)) + bar + needs);
    }

    @Override
    public void render(Ui ui, int x, int y, int width, boolean folded) {
        int h = height(ui, width, folded);
        HudLook.plate(ui, x, y, width, h, 0.92f, false);
        float left = x + PAD_X;
        float right = x + width - PAD_X;
        List<String> lines = titleLines(ui, width, folded);
        float head = Math.max(ICON, lines.size() * HudLook.TITLE_LINE);
        float headTop = y + PAD_Y;
        ui.item(icon(), left, headTop + (head - ICON) / 2f, ICON);
        float textX = left + ICON + 8;
        float textTop = headTop + (head - lines.size() * HudLook.TITLE_LINE) / 2f;
        for (int i = 0; i < lines.size(); i++) {
            ui.label(lines.get(i), textX, textTop + i * HudLook.TITLE_LINE + HudLook.TITLE_LINE / 2f, HudLook.TITLE_PX, Ui.SEMIBOLD, HudLook.primary(ui));
        }
        // Under an open chat the mark is a cross: the card can be taken off right there.
        boolean cross = StickerBoard.clickable();
        boolean hot = cross && StickerBoard.overCross(x, y, width);
        ui.icon(cross ? Icons.Shape.CROSS : story ? Icons.Shape.TARGET : Icons.Shape.PIN, right - 13, headTop + HudLook.TITLE_LINE / 2f - 6.5f, 13,
                hot ? HudLook.primary(ui) : HudLook.muted(ui));
        String inTitle = titleCount(folded);
        if (!inTitle.isEmpty()) {
            ui.labelRight(inTitle, right - 13 - 8, headTop + head / 2f, HudLook.ROW_PX, Ui.MEDIUM, HudLook.muted(ui));
        }
        List<BuildNeeds.Line> needs = needs(folded);
        if (!needs.isEmpty()) {
            renderNeeds(ui, needs, left, y + h - PAD_Y - NEED);
        }
        if (folded || merged()) {
            return;
        }
        float rowH = Ui.lineHeight(HudLook.ROW_PX);
        float pen = headTop + head + GAP;
        if (waiting()) {
            float cy = pen + rowH / 2f;
            int ok = ui.c("state.ok");
            ui.icon(Icons.Shape.CHECK, left, cy - 6, 12, ok);
            ui.label(Component.translatable("rysquests.hud.reward_waiting").getString(), left + 12 + 8, cy, HudLook.ROW_PX, Ui.REGULAR, ok);
            HudLook.key(ui, QuestKeys.OPEN_BOOK, right, cy);
            return;
        }
        QuestProgress own = ClientProgress.get(quest.id());
        for (int index : rows()) {
            TaskDef task = quest.tasks().get(index);
            int value = Math.min(own.task(index), task.target());
            boolean done = value >= task.target();
            float cy = pen + rowH / 2f;
            int color = done ? ui.c("state.ok") : HudLook.secondary(ui);
            if (done) {
                ui.icon(Icons.Shape.CHECK, left, cy - 6, 12, color);
            } else {
                ui.circle(left + 5, cy - 1, 2, HudLook.muted(ui));
            }
            String count = count(task, value);
            float countW = countWidth(ui, count);
            ui.labelFit(TaskText.name(task), left + 12 + 8, cy, right - countW - left - 20, HudLook.ROW_PX, Ui.REGULAR, color);
            if (!count.isEmpty()) {
                ui.labelRight(count, right, cy, HudLook.ROW_PX, Ui.MEDIUM, done ? color : HudLook.muted(ui));
            }
            pen += rowH + GAP;
        }
        String medal = medalToken();
        if (medal != null && !quest.tasks().isEmpty()) {
            // A level of an achievement has one task, its counter: the bar runs from zero to this level's amount.
            TaskDef task = quest.tasks().getFirst();
            float ratio = task.target() <= 0 ? 0 : Math.min(1f, (float) own.task(0) / task.target());
            ui.bar(left, pen - GAP + BAR_GAP, right - left, BAR_H, BAR_H / 2f, ratio, ui.c(medal));
        }
    }
}
