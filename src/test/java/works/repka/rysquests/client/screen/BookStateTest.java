package works.repka.rysquests.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** 0.2.38: the list opens on the chapter of the current step until the player opens one. */
class BookStateTest {
    private static final ResourceLocation BED = ResourceLocation.parse("t:bed"), WIND = ResourceLocation.parse("t:wind");

    @Test
    void theBookStartsWhereTheStepIs() {
        assertEquals(WIND, BookState.startChapter(WIND, List.of(BED, WIND)));
        assertEquals(BED, BookState.startChapter(ResourceLocation.parse("t:gone"), List.of(BED, WIND)));
        assertEquals(BED, BookState.startChapter(null, List.of(BED, WIND)));
        assertNull(BookState.startChapter(WIND, List.of()));
    }

    @Test
    void onlyTheBooksOwnChoiceMovesOn() {
        assertTrue(BookState.keeps(true, BED, null, false), "opened by the player");
        assertFalse(BookState.keeps(true, BED, BED, false), "chosen by the book: asked again");
        assertTrue(BookState.keeps(true, BED, BED, true), "the list on screen is not turned");
        assertFalse(BookState.keeps(false, null, null, true), "nothing open");
        assertFalse(BookState.keeps(false, BED, null, true), "the chapter is gone");
    }
}
