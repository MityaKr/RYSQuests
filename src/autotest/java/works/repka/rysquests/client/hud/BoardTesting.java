package works.repka.rysquests.client.hud;

import works.repka.ryscore.ui.UiScale;

/** Looks into the stack of cards for the in-game autotest. */
public final class BoardTesting {
    private BoardTesting() {
    }

    /** The middle of the first card's cross under an open chat, in the game's GUI units. */
    public static float[] cross() {
        StickerBoard.Hit hit = StickerBoard.HITS.getFirst();
        return new float[] {(float) UiScale.toGui((hit.x() + StickerBoard.WIDTH - StickerBoard.CROSS / 2f) * hit.k() / 2),
                (float) UiScale.toGui((hit.y() + StickerBoard.CROSS / 2f) * hit.k() / 2)};
    }
}
