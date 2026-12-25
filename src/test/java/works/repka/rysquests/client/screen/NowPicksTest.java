package works.repka.rysquests.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** "Можно делать" shows quests while there are any, and a name stands on the page once. */
class NowPicksTest {
    @Test
    void anEmptyChapterIsFilledWithTheNearestQuests() {
        assertEquals(List.of("a", "b", "c"), NowPicks.rows(List.of(), 4, List.of("a"), List.of(), List.of("b", "c", "d"), List.of("e")));
        assertEquals(List.of("h", "a", "b"), NowPicks.rows(List.of("h"), 4, List.of("a", "b", "c")));
        assertEquals(List.of("a"), NowPicks.rows(List.of(), 4, List.of("a")));
        assertEquals(List.of(), NowPicks.rows(List.<String>of(), 4, List.of()));
    }

    @Test
    void aChapterWithEnoughOfItsOwnKeepsToItself() {
        assertEquals(List.of("1", "2", "3"), NowPicks.rows(List.of("1", "2", "3"), 4, List.of("a")));
        assertEquals(List.of("1", "2", "3", "4"), NowPicks.rows(List.of("1", "2", "3", "4", "5"), 4, List.of("a")));
    }

    @Test
    void theChapterNamedAsItsQuestIsNotSaidAgain() {
        assertEquals("", NowPicks.chapterBeside("Андезит", "Андезит"));
        assertEquals("Андезит", NowPicks.chapterBeside("Андезит", "Андезитовый шлюз"));
        assertEquals("25 опыта", NowPicks.line("", "25 опыта"));
        assertEquals("Ток · побочный", NowPicks.line("Ток", "побочный"));
    }

    @Test
    void theBookNameTakesWhatTheTabsLeave() {
        assertEquals(300, BookHeader.nameRoom(300));
        assertEquals(BookHeader.NAME_MIN, BookHeader.nameRoom(40));
    }
}
