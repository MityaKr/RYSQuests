package works.repka.rysquests.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import works.repka.ryscore.builds.BuildProgress;

/**
 * What a machine still lacks, against what the player carries (ADR-74): first what is not in the inventory either, then what only has
 * to be put in its place.
 */
public final class BuildNeeds {
    /**
     * One kind of block.
     *
     * @param options any of these fits, the first one is shown
     * @param need how many places are empty
     * @param held how many of them the inventory covers
     */
    public record Line(List<ItemStack> options, int need, int held) {
        public ItemStack item() {
            return options.getFirst();
        }

        /** How many are still to be got; 0 when the inventory has them all. */
        public int lacking() {
            return need - held;
        }
    }

    private BuildNeeds() {
    }

    /**
     * @param inventory the player's stacks, not changed. A stack covers one line only, lines with fewer choices first
     * @return the lines of {@code progress.missing()}, the lacking ones first, each part in the given order, so the controller leads
     */
    public static List<Line> of(BuildProgress progress, List<ItemStack> inventory) {
        List<BuildProgress.Missing> missing = progress.missing();
        int[] left = new int[inventory.size()];
        for (int i = 0; i < left.length; i++) {
            left[i] = inventory.get(i).getCount();
        }
        int[] held = new int[missing.size()];
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < missing.size(); i++) {
            order.add(i);
        }
        order.sort(Comparator.comparingInt(i -> missing.get(i).options().size()));
        for (int index : order) {
            BuildProgress.Missing line = missing.get(index);
            for (int slot = 0; slot < left.length && held[index] < line.count(); slot++) {
                if (left[slot] > 0 && fits(line.options(), inventory.get(slot))) {
                    int taken = Math.min(left[slot], line.count() - held[index]);
                    left[slot] -= taken;
                    held[index] += taken;
                }
            }
        }
        List<Line> lines = new ArrayList<>();
        for (int i = 0; i < missing.size(); i++) {
            lines.add(new Line(missing.get(i).options(), missing.get(i).count(), held[i]));
        }
        lines.sort(Comparator.comparing(line -> line.lacking() == 0));
        return lines;
    }

    /** A controller of one machine is told from another's by its components; a plain block is not. */
    private static boolean fits(List<ItemStack> options, ItemStack stack) {
        for (ItemStack option : options) {
            if (option.getComponentsPatch().isEmpty() ? ItemStack.isSameItem(option, stack) : ItemStack.isSameItemSameComponents(option, stack)) {
                return true;
            }
        }
        return false;
    }
}
