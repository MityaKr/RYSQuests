package works.repka.rysquests.progress;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiPredicate;
import works.repka.rysquests.data.QuestShape;

/**
 * Progress is kept by the position of a task or a reward. When the book comes back with another list, saved in the editor or put
 * there by an update of the pack, the saved values follow their own task and reward instead of sliding onto a neighbour, which could
 * even pay a reward twice (review C1, ADR-77). Pure, so that it can be tested.
 */
public final class ProgressRemap {
    private ProgressRemap() {
    }

    /**
     * Where each task and reward of the new quest comes from in the old one.
     *
     * @param tasks old task index for each new task, -1 for a new task
     * @param rewards old reward index for each new reward, -1 for a new reward
     */
    public record Mapping(int[] tasks, int[] rewards, int oldTasks, int oldRewards) {
        /** Nothing moved and nothing was added or removed. */
        public boolean identity() {
            return identity(tasks, oldTasks) && identity(rewards, oldRewards);
        }

        private static boolean identity(int[] from, int oldSize) {
            if (from.length != oldSize) {
                return false;
            }
            for (int i = 0; i < from.length; i++) {
                if (from[i] != i) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public String toString() {
            return "Mapping" + Arrays.toString(tasks) + Arrays.toString(rewards);
        }
    }

    public static Mapping between(QuestShape before, QuestShape after) {
        return new Mapping(match(before.tasks(), after.tasks()), match(before.rewards(), after.rewards()), before.tasks().size(), before.rewards().size());
    }

    /**
     * Each new entry takes one unused old entry: the very same one, else the same thing in another amount, and last whatever of the
     * same type stood in its own place, because the author changed it there. Its own place is always asked first.
     */
    static int[] match(List<String> before, List<String> after) {
        int[] from = new int[after.size()];
        Arrays.fill(from, -1);
        boolean[] used = new boolean[before.size()];
        BiPredicate<String, String> sameThing = (a, b) -> cut(a, 2).equals(cut(b, 2));
        for (BiPredicate<String, String> same : List.<BiPredicate<String, String>>of(String::equals, sameThing)) {
            inPlace(before, after, from, used, same);
            anywhere(before, after, from, used, same);
        }
        inPlace(before, after, from, used, (a, b) -> cut(a, 1).equals(cut(b, 1)));
        return from;
    }

    private static void inPlace(List<String> before, List<String> after, int[] from, boolean[] used, BiPredicate<String, String> same) {
        for (int i = 0; i < Math.min(before.size(), after.size()); i++) {
            if (from[i] < 0 && !used[i] && same.test(before.get(i), after.get(i))) {
                from[i] = i;
                used[i] = true;
            }
        }
    }

    private static void anywhere(List<String> before, List<String> after, int[] from, boolean[] used, BiPredicate<String, String> same) {
        for (int i = 0; i < after.size(); i++) {
            for (int j = 0; j < before.size() && from[i] < 0; j++) {
                if (!used[j] && same.test(before.get(j), after.get(i))) {
                    from[i] = j;
                    used[j] = true;
                }
            }
        }
    }

    /** The first words of a print: one is the type, two are the thing without its numbers. */
    private static String cut(String print, int words) {
        int end = -1;
        for (int i = 0; i < words; i++) {
            end = print.indexOf(' ', end + 1);
            if (end < 0) {
                return print;
            }
        }
        return print.substring(0, end);
    }

    /**
     * The same progress, with values and claims moved to where their tasks and rewards are now. Completion stays as it was.
     *
     * <p>A reward that matches nothing old counts as taken when the player had taken everything the quest gave, or when a reward they
     * took is gone: it may well be the old one in a new form, and a reward is never paid twice.
     */
    public static QuestProgress apply(QuestProgress progress, Mapping mapping) {
        if (progress.tasks().isEmpty() && progress.claimed().isEmpty()) {
            return progress;
        }
        List<Integer> tasks = new ArrayList<>();
        if (!progress.tasks().isEmpty()) {
            for (int from : mapping.tasks()) {
                tasks.add(from < 0 ? 0 : progress.task(from));
            }
        }
        List<Integer> taken = progress.claimed().stream().filter(i -> i >= 0 && i < mapping.oldRewards()).distinct().toList();
        boolean all = !taken.isEmpty() && taken.size() == mapping.oldRewards();
        boolean lost = taken.stream().anyMatch(i -> Arrays.stream(mapping.rewards()).noneMatch(from -> from == i));
        List<Integer> claimed = new ArrayList<>();
        for (int i = 0; i < mapping.rewards().length; i++) {
            int from = mapping.rewards()[i];
            if (from < 0 ? all || lost : taken.contains(from)) {
                claimed.add(i);
            }
        }
        return new QuestProgress(List.copyOf(tasks), progress.completedAt(), List.copyOf(claimed), progress.nextAt(), progress.times());
    }
}
