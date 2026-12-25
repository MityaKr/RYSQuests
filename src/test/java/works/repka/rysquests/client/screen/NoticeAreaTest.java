package works.repka.rysquests.client.screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Where a notice may stand inside the book: in GUI units, inside the page beside its panels. */
class NoticeAreaTest {
    @Test
    void itStaysInsideTheFreePartOfThePage() {
        int[] free = {61, 101, 721, 501};

        int[] area = BookView.noticeArea(free);

        assertTrue(area[0] * 2 > free[0] && area[1] * 2 > free[1]);
        assertTrue((area[0] + area[2]) * 2 < free[0] + free[2], "never on the panel at its right");
        assertTrue((area[1] + area[3]) * 2 < free[1] + free[3]);
    }
}
