package works.repka.rysquests.client.screen;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import works.repka.ryscore.builds.BuildProgress;
import works.repka.ryscore.builds.ClientBuilds;
import works.repka.ryscore.ui.Icons;
import works.repka.ryscore.ui.Numbers;
import works.repka.rysquests.client.BuildNeeds;
import works.repka.rysquests.client.ClientBuildProgress;
import works.repka.rysquests.client.integration.Recipes;
import works.repka.rysquests.task.BuildTask;

/**
 * A machine to build in the quest panel (ADR-74): "Построить: …" with "113/144" and its bar, the machine itself to turn and to look
 * through by layers, the missing blocks as icons with their numbers, and the ways on. It stands where a {@link TaskRow} would; a
 * finished one is such a row.
 */
final class BuildTaskView {
    private static final int PAD = 10;
    private static final int VIEW_H = 176;
    /** The machine's picture gives up its height down to this when the whole card then stands in the panel without scrolling. */
    private static final int VIEW_H_MIN = 96;
    private static final int GAP = 8;
    private static final int BUTTON_H = 28;
    private static final int SLOT = 34;
    private static final int SLOT_GAP = 6;
    private static final int NEED_ROWS = 2;
    private static final int TIP_LINES = 10;
    private static final float TITLE_PX = 13;
    private static final int BAR_H = 4;

    private BuildTaskView() {
    }

    /** The controller to craft: while no controller stands in the world and none is carried, and the viewer can show how. */
    @Nullable
    static ItemStack toCraft(BuildTask task) {
        BuildProgress progress = ClientBuildProgress.watch(task);
        if (progress == null || progress.done() || progress.at() != null || !Recipes.available()) {
            return null;
        }
        List<BuildNeeds.Line> needs = ClientBuildProgress.needs(task);
        ItemStack controller = ClientBuilds.icon(task.build());
        return controller.isEmpty() || needs.isEmpty() || needs.getFirst().lacking() == 0 || !ItemStack.isSameItem(needs.getFirst().item(), controller) ? null : controller;
    }

    /**
     * @param open the quest is open: how far the machine has come and what to do next are shown; before that only the machine itself
     * @param mainAction what the panel's main button does already, so it is not said twice: the recipe, or showing it in the world
     * @param room  the height from {@code y} to the foot of the panel's body as it stands unscrolled
     * @return the height drawn
     */
    static float render(Ui ui, BuildTask task, String title, boolean open, Main mainAction, float x, float y, float w, float room) {
        BuildProgress progress = open ? ClientBuildProgress.watch(task) : null;
        StructureBlock scene = BuildScenes.of(ClientBuildProgress.key(task));
        List<BuildNeeds.Line> needs = open ? ClientBuildProgress.needs(task) : List.of();
        ItemStack craft = open && mainAction != Main.RECIPE ? toCraft(task) : null;
        boolean show = open && mainAction != Main.SHOW;
        float inner = w - PAD * 2;
        float left = x + PAD;
        float titleH = Ui.lineHeight(TITLE_PX);
        int perRow = Math.max(1, (int) ((inner + SLOT_GAP) / (SLOT + SLOT_GAP)));
        int slots = Math.min(needs.size(), perRow * NEED_ROWS);
        int rows = (slots + perRow - 1) / perRow;
        float rest = PAD + titleH + (progress == null ? 0 : 6 + BAR_H) + (scene == null ? 0 : GAP)
                + (rows == 0 ? 0 : GAP + rows * SLOT + (rows - 1) * SLOT_GAP) + (craft != null || show ? GAP + BUTTON_H : 0) + PAD;
        int viewH = room - rest >= VIEW_H_MIN ? Math.min(VIEW_H, (int) (room - rest)) : VIEW_H;
        float h = rest + (scene == null ? 0 : viewH);
        ui.card(x, y, w, h, 10, false, ui.c("panel.border"));
        float pen = y + PAD;
        float right = left + inner;
        if (progress != null) {
            right = count(ui, progress, right, pen + titleH / 2f) - 10;
        }
        ui.labelFitTip(title, left, pen + titleH / 2f, right - left, TITLE_PX, Ui.MEDIUM, ui.c("text.primary"));
        pen += titleH;
        if (progress != null) {
            ui.bar(left, pen + 6, inner, BAR_H, BAR_H / 2f, (float) progress.fraction(), ui.c("text.secondary"));
            pen += 6 + BAR_H;
        }
        if (scene != null) {
            pen += GAP;
            scene.renderView(ui, left, pen, inner, viewH, false);
            scene.renderLayersOver(ui, left + inner - 6, pen + 14);
            pen += viewH;
        }
        if (rows > 0) {
            pen += GAP;
            renderNeeds(ui, needs, slots, perRow, left, pen);
            pen += rows * SLOT + (rows - 1) * SLOT_GAP;
        }
        if (craft != null || show) {
            pen += GAP;
            float buttonW = craft != null && show ? (inner - 6) / 2f : inner;
            float bx = left;
            if (craft != null) {
                ui.button(QuestPanel.t("rysquests.qpanel.how"), bx, pen, buttonW, BUTTON_H, 7, 12, Ui.MEDIUM, 8, Ui.Style.PLAIN, () -> Recipes.showRecipes(craft));
                bx += buttonW + 6;
            }
            if (show) {
                ui.button(QuestPanel.t("rysquests.structure.show"), bx, pen, buttonW, BUTTON_H, 7, 12, Ui.MEDIUM, 8, Ui.Style.PLAIN,
                        () -> BuildScenes.show(ClientBuildProgress.key(task)));
            }
        }
        return h;
    }

    /** What the panel's main button does for this task. */
    enum Main {
        NONE, RECIPE, SHOW
    }

    /** "113/144" at the right edge, and before it, in red, how many blocks stand where others belong. @return where it begins */
    private static float count(Ui ui, BuildProgress progress, float right, float cy) {
        String count = progress.have() + "/" + progress.need();
        ui.labelRight(count, right, cy, 12.5f, Ui.SEMIBOLD, ui.c("text.primary"));
        float pen = right - ui.width(count, 12.5f, Ui.SEMIBOLD);
        if (progress.wrong() > 0) {
            String wrong = Numbers.compact(progress.wrong());
            float w = 12 + 4 + ui.width(wrong, 12.5f, Ui.MEDIUM);
            pen -= 10 + w;
            int bad = ui.c("state.bad");
            ui.icon(Icons.Shape.CROSS, pen, cy - 6, 12, bad);
            ui.label(wrong, pen + 16, cy, 12.5f, Ui.MEDIUM, bad);
            ui.tooltipIfOver(pen - 2, cy - 9, w + 4, 18, Component.translatable("rysquests.build.wrong"));
        }
        return pen;
    }

    /** What stands behind "+4": the blocks that have no slot of their own. */
    private static Component others(List<BuildNeeds.Line> lines) {
        MutableComponent text = Component.empty();
        for (int i = 0; i < Math.min(lines.size(), TIP_LINES); i++) {
            BuildNeeds.Line line = lines.get(i);
            text.append(i == 0 ? "" : "\n").append(line.item().getHoverName()).append(" ×" + Numbers.compact(line.lacking() > 0 ? line.lacking() : line.need()));
        }
        return lines.size() > TIP_LINES ? text.append("\n+" + (lines.size() - TIP_LINES)) : text;
    }

    /** The missing blocks: what has to be got first, then, dimmed, what lies in the inventory already. */
    private static void renderNeeds(Ui ui, List<BuildNeeds.Line> needs, int slots, int perRow, float x, float y) {
        for (int i = 0; i < slots; i++) {
            float sx = x + i % perRow * (SLOT + SLOT_GAP);
            float sy = y + i / perRow * (SLOT + SLOT_GAP);
            if (i == slots - 1 && needs.size() > slots) {
                ui.labelCentered("+" + (needs.size() - i), sx + SLOT / 2f, sy + SLOT / 2f, 12, Ui.MEDIUM, ui.c("text.muted"));
                ui.tooltipIfOver(sx, sy, SLOT, SLOT, others(needs.subList(i, needs.size())));
                continue;
            }
            BuildNeeds.Line line = needs.get(i);
            boolean lacking = line.lacking() > 0;
            ui.plate(sx, sy, SLOT, SLOT, 6);
            ui.stroke(sx, sy, SLOT, SLOT, 6, ui.c(lacking ? "slot.miss.border" : "slot.border"));
            ui.item(line.item(), sx + 5, sy + 5, 24);
            if (!lacking) {
                ui.veil(sx + 1, sy + 1, SLOT - 2, SLOT - 2, 5, ui.c("slot.bg"), 0.6f);
            }
            ui.count(lacking ? line.lacking() : line.need(), sx + SLOT - 4, sy + SLOT);
            ui.interactive(line.item(), sx, sy, SLOT, SLOT);
            if (ui.over(sx, sy, SLOT, SLOT)) {
                ui.hoveredNote = Component.translatable("rysquests.build.slot", line.need(), line.held()).withStyle(ChatFormatting.GRAY);
            }
        }
    }
}
