package works.repka.rysquests.client.integration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import works.repka.rysquests.client.ClientConfig;

class StepPointersTest {
    /**
     * When any mod fails to load, the game still ticks behind the screen of the error, and the configs stay unread: the tick used to
     * ask for one, and the crash report blamed this mod instead of the one that failed (0.2.48).
     */
    @Test
    void theTickBeforeAWorldDoesNotReadTheConfig() {
        assertThrows(IllegalStateException.class, ClientConfig.HUD_PINNED::get, "the config is unread here, as after a failed loading");
        for (int tick = 0; tick < 20; tick++) {
            assertDoesNotThrow(StepPointers::tick);
        }
    }
}
