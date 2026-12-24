package works.repka.rysquests.client.canvas;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** 0.2.38: a flight to a quest aims at the part of the map the panel leaves free, and arrives there whether the canvas narrows or not. */
class CanvasAimTest {
    /** Where a point framed for {@code planned} pixels stands on a canvas {@code vw} wide. */
    private static double screen(double vw, double planned, double scale) {
        return vw / 2 - MapCanvas.aside(vw, planned, scale) * scale;
    }

    @Test
    void theQuestStandsInTheMiddleOfWhatThePanelLeaves() {
        for (double scale : new double[] {0.4, 1, 1.7}) {
            assertEquals(490, screen(1300, 980, scale), 1e-9);
            // the panel is open already: the canvas is the planned width
            assertEquals(490, screen(980, 980, scale), 1e-9);
            // nothing planned: the middle of the canvas
            assertEquals(650, screen(1300, 0, scale), 1e-9);
            assertEquals(650, screen(1300, -1, scale), 1e-9);
        }
    }
}
