package works.repka.rysquests.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import org.junit.jupiter.api.Test;

/**
 * The book names a task's item by the stack the task asks for, components included: a RYSMachines controller carries its
 * machine in a component and takes its name from it, so a bare stack read "Machine controller" (RYSQuests 0.2.30).
 */
class ItemTaskShownTest {
    private static ItemTask parse(String json) {
        return ItemTask.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void aTaskWithComponentsShowsThemAndIsNamedByThem() {
        ItemTask task = parse("""
                {"item":"minecraft:paper","mode":"observe",
                 "nbt":{"components":{"minecraft:item_name":"{\\"text\\":\\"Trophy forge\\"}"}}}""");
        ItemStack picture = new ItemStack(Items.PAPER);

        ItemStack shown = task.shown(picture);

        assertEquals("Trophy forge", shown.getHoverName().getString());
        assertTrue(task.matches(shown), "what the book shows is what the task counts");
        assertEquals(new ItemStack(Items.PAPER).getHoverName().getString(), picture.getHoverName().getString(), "the picture itself is left as it was");
    }

    @Test
    void aTaskWithoutComponentsShowsThePictureAsItIs() {
        ItemTask task = parse("{\"item\":\"minecraft:paper\"}");
        ItemStack picture = new ItemStack(Items.PAPER);

        assertSame(picture, task.shown(picture));
        assertEquals(new ItemStack(Items.PAPER).getHoverName().getString(), task.shown(picture).getHoverName().getString());
        assertTrue(task.shown(ItemStack.EMPTY).isEmpty());
    }

    @Test
    void aSetComponentIsShownAndARemovalIsNot() {
        ItemTask task = parse("{\"item\":\"minecraft:paper\",\"nbt\":{\"components\":{\"minecraft:rarity\":\"epic\"}}}");
        ItemTask removal = parse("{\"item\":\"minecraft:paper\",\"nbt\":{\"components\":{\"!minecraft:rarity\":{}}}}");
        ItemStack picture = new ItemStack(Items.PAPER);

        assertEquals(Rarity.EPIC, task.shown(picture).get(DataComponents.RARITY));
        assertEquals(picture.get(DataComponents.RARITY), removal.shown(picture).get(DataComponents.RARITY));
    }
}
