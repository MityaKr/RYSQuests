package works.repka.rysquests.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import works.repka.ryscore.ui.Anchors.Corner;

class StickerBoardTest {
    @Test
    void theOldChoiceOfTheRightSideKeepsItsHeight() {
        assertEquals(Corner.TOP_RIGHT, StickerBoard.onRight(Corner.TOP_LEFT));
        assertEquals(Corner.BOTTOM_RIGHT, StickerBoard.onRight(Corner.BOTTOM_LEFT));
    }

    @Test
    void aRightCornerStays() {
        assertEquals(Corner.TOP_RIGHT, StickerBoard.onRight(Corner.TOP_RIGHT));
        assertEquals(Corner.BOTTOM_RIGHT, StickerBoard.onRight(Corner.BOTTOM_RIGHT));
    }
}
