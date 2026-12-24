package works.repka.rysquests.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import works.repka.rysquests.client.screen.Ui;

class QuestStickerTest {
    @Test
    void aTaskThatSaysItsTitleIsNotSaidTwice() {
        assertTrue(works.repka.rysquests.client.screen.TaskText.sameWords("Крица", "Крица"));
        assertTrue(works.repka.rysquests.client.screen.TaskText.sameWords("Дробленая руда", " дроблёная  руда."), "case, ё, spaces and the stop do not matter");
    }

    @Test
    void differentWordsKeepBothLines() {
        assertFalse(works.repka.rysquests.client.screen.TaskText.sameWords("Дроблёная руда", "Дроблёное рудное железо"));
        assertFalse(works.repka.rysquests.client.screen.TaskText.sameWords("Крица", ""));
    }

    @Test
    void aCountInATightPlaceHasNoSpaces() {
        assertEquals("0/1", Ui.ratio(0, 1));
        assertEquals("2/3", Ui.ratio(2, 3));
    }
}
