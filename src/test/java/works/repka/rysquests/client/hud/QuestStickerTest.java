package works.repka.rysquests.client.hud;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class QuestStickerTest {
    @Test
    void aTaskThatSaysItsTitleIsNotSaidTwice() {
        assertTrue(QuestSticker.sameWords("Крица", "Крица"));
        assertTrue(QuestSticker.sameWords("Дробленая руда", " дроблёная  руда."), "case, ё, spaces and the stop do not matter");
    }

    @Test
    void differentWordsKeepBothLines() {
        assertFalse(QuestSticker.sameWords("Дроблёная руда", "Дроблёное рудное железо"));
        assertFalse(QuestSticker.sameWords("Крица", ""));
    }
}
