package works.repka.rysquests.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;
import works.repka.rysquests.task.StatTask;

/** Statistics in the units players count in: a pinned achievement read "0/72K" for one hour (0.2.36). */
class StatUnitsTest {
    private static StatTask stat(String entry, int count) {
        return StatTask.CODEC.codec().parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"stat\": \"minecraft:custom\", \"target\": \"minecraft:" + entry + "\", \"count\": " + count + "}")).getOrThrow();
    }

    @Test
    void timeAndDistanceHaveTheirUnits() {
        assertEquals("rysquests.unit.h", StatUnits.of(stat("play_time", 72_000), 72_000).key());
        assertEquals("0", StatUnits.of(stat("play_time", 72_000), 72_000).amount(0, true));
        assertEquals("1", StatUnits.of(stat("play_time", 72_000), 72_000).amount(72_000, true));
        assertEquals("rysquests.unit.min", StatUnits.of(stat("play_time", 12_000), 12_000).key());
        assertEquals("10", StatUnits.of(stat("play_time", 12_000), 12_000).amount(12_000, true));
        assertEquals("5", StatUnits.of(stat("walk_one_cm", 500_000), 500_000).amount(500_000, true));
        assertEquals("rysquests.unit.km", StatUnits.of(stat("walk_one_cm", 500_000), 500_000).key());
    }

    @Test
    void everythingElseIsCountedAsItIs() {
        assertSame(StatUnits.NONE, StatUnits.of(stat("jump", 100), 100));
        assertSame(StatUnits.NONE, StatUnits.of(null, 100));
        assertEquals("2/8", StatUnits.NONE.ratio(2, 8));
    }
}
