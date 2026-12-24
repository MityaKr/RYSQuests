package works.repka.rysquests.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;
import works.repka.ryscore.builds.BuildProgress;

/** The missing blocks of a machine against the inventory (ADR-74): what has to be got first, what is carried already after it. */
class BuildNeedsTest {
    private static BuildProgress missing(BuildProgress.Missing... lines) {
        return new BuildProgress(0, 144, false, 0, null, List.of(lines));
    }

    private static ItemStack controller(String machine) {
        ItemStack stack = new ItemStack(Items.LEVER);
        stack.set(DataComponents.ITEM_NAME, Component.literal(machine));
        return stack;
    }

    @Test
    void whatIsNotCarriedComesFirst() {
        List<BuildNeeds.Line> lines = BuildNeeds.of(missing(new BuildProgress.Missing(new ItemStack(Items.BRICKS), 16), new BuildProgress.Missing(new ItemStack(Items.IRON_BLOCK), 11),
                new BuildProgress.Missing(new ItemStack(Items.HOPPER), 2)), List.of(new ItemStack(Items.BRICKS, 64), new ItemStack(Items.IRON_BLOCK, 4)));

        assertEquals(List.of(Items.IRON_BLOCK, Items.HOPPER, Items.BRICKS), lines.stream().map(line -> line.item().getItem()).toList());
        assertEquals(List.of(7, 2, 0), lines.stream().map(BuildNeeds.Line::lacking).toList());
    }

    @Test
    void anOptionFitsAndAStackCoversOneLineOnly() {
        BuildProgress.Missing any = new BuildProgress.Missing(List.of(new ItemStack(Items.IRON_BLOCK), new ItemStack(Items.GOLD_BLOCK)), 5);
        BuildProgress.Missing iron = new BuildProgress.Missing(new ItemStack(Items.IRON_BLOCK), 4);

        List<BuildNeeds.Line> lines = BuildNeeds.of(missing(any, iron), List.of(new ItemStack(Items.IRON_BLOCK, 4), new ItemStack(Items.GOLD_BLOCK, 3)));

        assertEquals(2, lines.getFirst().lacking(), "the iron goes where only iron fits, the gold where either does");
        assertEquals(0, lines.get(1).lacking());
    }

    @Test
    void aControllerOfAnotherMachineIsNotThisOne() {
        BuildProgress progress = missing(new BuildProgress.Missing(controller("Mill"), 1), new BuildProgress.Missing(new ItemStack(Items.BRICKS), 1));
        assertEquals(1, BuildNeeds.of(progress, List.of(controller("Furnace"))).getFirst().lacking());
        List<BuildNeeds.Line> carried = BuildNeeds.of(progress, List.of(controller("Mill")));
        assertEquals(Items.BRICKS, carried.getFirst().item().getItem());
        assertTrue(BuildNeeds.of(missing(), List.of()).isEmpty());
    }
}
