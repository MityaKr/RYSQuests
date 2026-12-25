package works.repka.rysquests.client.canvas;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 0.2.44: a chapter's number pushed off by an epoch's plate stays in its chapter ("05" of RepYS stood below the wheel). */
class NumberSpotTest {
    private static final NumberSpot.At INSIDE = (x, y) -> x >= 0 && x <= 60 && y >= 0 && y <= 40;

    @Test
    void aFreePlaceIsKept() {
        assertArrayEquals(new float[] {50, 30}, NumberSpot.near(50, 30, (x, y) -> true, INSIDE));
    }

    @Test
    void movesAsideWithinTheChapter() {
        // the plate covers the right half, the way down leaves the chapter
        float[] spot = NumberSpot.near(50, 30, (x, y) -> x < 28, INSIDE);
        assertNotNull(spot);
        assertTrue(spot[0] < 28 && INSIDE.test(spot[0], spot[1]));
    }

    @Test
    void noNumberRatherThanOneOutside() {
        assertNull(NumberSpot.near(50, 30, (x, y) -> y > 45, INSIDE));
    }
}
