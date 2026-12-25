package works.repka.rysquests.client.screen;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

/** A full stop after a link does not start a line of its own ("Сдвиг II", the pictures of 25.12). */
class LineBreaksTest {
    private static boolean[] starts(float width, float[] widths, boolean... glued) {
        float[] gaps = new float[widths.length];
        for (int i = 0; i < widths.length; i++) {
            gaps[i] = glued[i] ? 0 : 4;
        }
        return LineBreaks.starts(widths, gaps, glued, width);
    }

    @Test
    void theFullStopTakesItsWordAlong() {
        // "Ячейка" "истока" "." : the stop does not fit, so "истока." goes down whole
        assertArrayEquals(new boolean[] {false, true, false}, starts(86, new float[] {40, 40, 3}, false, false, true));
        assertArrayEquals(new boolean[] {false, false, false}, starts(87, new float[] {40, 40, 3}, false, false, true));
    }

    @Test
    void aBracketStaysWithItsLink() {
        assertArrayEquals(new boolean[] {false, true, false, false}, starts(80, new float[] {40, 4, 30, 4}, false, false, true, true));
    }

    @Test
    void plainWordsWrapAsBefore() {
        assertArrayEquals(new boolean[] {false, false, true, false}, starts(90, new float[] {40, 40, 40, 40}, false, false, false, false));
    }

    @Test
    void aRunLongerThanTheLineStillBreaks() {
        assertArrayEquals(new boolean[] {false, false, true}, starts(50, new float[] {10, 30, 40}, false, false, true));
        assertArrayEquals(new boolean[] {false, true}, starts(50, new float[] {60, 3}, false, true));
    }
}
