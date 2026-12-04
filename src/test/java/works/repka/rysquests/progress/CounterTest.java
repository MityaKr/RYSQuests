package works.repka.rysquests.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import works.repka.rysquests.task.CounterTask;

/** Named counters and the counter task (task 8.4 of the Engine of Destruction): what the JSON says and what the save keeps. */
class CounterTest {
    private static final ResourceLocation SECTIONS = ResourceLocation.parse("prolom:sections");

    @Test
    void theTaskNamesACounterAndATarget() {
        CounterTask task = CounterTask.CODEC.codec()
                .parse(JsonOps.INSTANCE, JsonParser.parseString("{\"counter\": \"prolom:sections\", \"count\": 10, \"icon\": \"minecraft:tnt\"}")).getOrThrow();
        assertEquals(SECTIONS, task.counter());
        assertEquals(10, task.target());
        assertEquals(Optional.of(ResourceLocation.parse("minecraft:tnt")), task.icon());
        assertEquals(1, CounterTask.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("{\"counter\": \"a:b\"}")).getOrThrow().target());
        assertTrue(CounterTask.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("{\"count\": 3}")).error().isPresent(), "a task without a counter is refused");
        assertTrue(CounterTask.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("{\"counter\": \"a:b\", \"count\": 0}")).error().isPresent());
    }

    @Test
    void theTaskTakesTheCounterUpToItsTarget() {
        CounterTask task = new CounterTask(SECTIONS, 10, Optional.empty(), Optional.empty());
        assertEquals(0, task.valueOf(0));
        assertEquals(4, task.valueOf(4));
        assertEquals(10, task.valueOf(Long.MAX_VALUE), "a counter far past the target is the target, not an overflow");
    }

    @Test
    void countersNeverGoBelowZeroAndZeroLeavesNoRow() {
        UUID team = UUID.randomUUID();
        ProgressStore store = new ProgressStore();
        assertEquals(0, store.counter(team, SECTIONS));
        assertEquals(5, store.setCounter(team, SECTIONS, 5));
        assertEquals(0, store.setCounter(team, SECTIONS, -3));
        assertFalse(store.save(new CompoundTag(), null).getCompound("counters").contains(team.toString()), "a counter back at zero is not saved");
    }

    @Test
    void countersAreSavedWithTheWorld() {
        UUID team = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        ProgressStore store = new ProgressStore();
        store.setCounter(team, SECTIONS, 7);
        store.setCounter(team, ResourceLocation.parse("prolom:held"), 12_000_000_000L);
        store.setCounter(other, SECTIONS, 1);

        ProgressStore loaded = ProgressStore.load(store.save(new CompoundTag(), null), null);

        assertEquals(7, loaded.counter(team, SECTIONS));
        assertEquals(12_000_000_000L, loaded.counter(team, ResourceLocation.parse("prolom:held")), "counters are longs: totals of a production line");
        assertEquals(1, loaded.counter(other, SECTIONS));
    }

    @Test
    void aSaveFromBeforeCountersLoads() {
        ProgressStore loaded = ProgressStore.load(new CompoundTag(), null);
        assertEquals(0, loaded.counter(UUID.randomUUID(), SECTIONS));
    }
}
