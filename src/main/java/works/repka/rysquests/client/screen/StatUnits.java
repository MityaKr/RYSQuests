package works.repka.rysquests.client.screen;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import works.repka.ryscore.ui.Numbers;
import works.repka.rysquests.client.ClientBook;
import works.repka.rysquests.data.Achievement;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.TaskDef;
import works.repka.rysquests.task.StatTask;

/**
 * How a vanilla statistic is counted for players: ticks as hours or minutes, centimetres as kilometres or metres, damage in tenths as
 * points. Everything else is counted as it is.
 *
 * @param key the words around the number ("%s ч"), or null when it stands alone
 */
public record StatUnits(double scale, @Nullable String key) {
    public static final StatUnits NONE = new StatUnits(1, null);
    private static final int CM_PER_KM = 100_000;
    private static final int TICKS_PER_HOUR = 72_000;
    private static final int TICKS_PER_MINUTE = 1_200;

    /** @param top the largest amount shown next to the others, which decides between the large unit and the small one */
    public static StatUnits of(@Nullable TaskDef task, int top) {
        if (!(task instanceof StatTask stat) || !stat.stat().equals(ResourceLocation.withDefaultNamespace("custom"))) {
            return NONE;
        }
        String path = stat.entry().getPath();
        if (path.endsWith("_one_cm")) {
            return top >= CM_PER_KM ? new StatUnits(1.0 / CM_PER_KM, "rysquests.unit.km") : new StatUnits(0.01, "rysquests.unit.m");
        }
        if (path.contains("time")) {
            return top >= TICKS_PER_HOUR ? new StatUnits(1.0 / TICKS_PER_HOUR, "rysquests.unit.h") : new StatUnits(1.0 / TICKS_PER_MINUTE, "rysquests.unit.min");
        }
        if (path.startsWith("damage_")) {
            return new StatUnits(0.1, null);
        }
        return NONE;
    }

    /** The units of all levels of an achievement: its last level decides, so that they read alike. */
    static StatUnits of(Achievement achievement) {
        if (achievement.tiers().isEmpty()) {
            return NONE;
        }
        Quest quest = ClientBook.current().quests().get(achievement.questId(achievement.tiers().getFirst()));
        return quest == null || quest.tasks().isEmpty() ? NONE : of(quest.tasks().getFirst(), achievement.tiers().getLast().amount());
    }

    /** The units of a task of a quest; a level of an achievement reads as in the achievement's own card. */
    public static StatUnits of(Quest quest, TaskDef task) {
        if (task instanceof StatTask && Achievement.isTierQuest(quest.id())) {
            for (Achievement achievement : ClientBook.current().achievements().values()) {
                if (achievement.tiers().stream().anyMatch(tier -> achievement.questId(tier).equals(quest.id()))) {
                    return of(achievement);
                }
            }
        }
        return of(task, task.target());
    }

    /** An amount without its unit: "18.4", "4.4k" in a tight place, "4 400" elsewhere. */
    public String amount(long value, boolean compact) {
        if (scale == 1) {
            return compact ? Numbers.compact(value) : Sidebar.full(value);
        }
        double scaled = value * scale;
        return scaled >= 1000 ? (compact ? Numbers.compact(scaled) : Sidebar.full(Math.round(scaled))) : Numbers.trim(scaled);
    }

    /** The same with its unit: "50 км", "24 ч". */
    public String withUnit(long value, boolean compact) {
        String number = amount(value, compact);
        return key == null ? number : Component.translatable(key, number).getString();
    }

    /** A count for a tight place: "0/1 ч", "2/8". */
    public String ratio(int value, int target) {
        return amount(value, true) + "/" + withUnit(target, true);
    }
}
