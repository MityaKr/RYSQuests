package works.repka.rysquests.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Which wallets have nobody to open them: a living team's and a player's never count. */
class OrphanWalletsTest {
    private static final String COIN = "coin";
    private final ProgressStore store = new ProgressStore();
    private final UUID gone = UUID.randomUUID();
    private final UUID team = UUID.randomUUID();

    private static QuestProgress done(long at) {
        return new QuestProgress(List.of(1), at, List.of());
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.parse("t:" + name);
    }

    private List<OrphanWallets.Orphan> find() {
        return OrphanWallets.find(store, List.of(team), player -> false);
    }

    @Test
    void theWalletOfATeamThatIsGoneIsFoundWithAHint() {
        store.addBalance(gone, COIN, 120);
        store.addBalance(team, COIN, 5);
        store.put(gone, Map.of(id("a"), done(10), id("b"), done(20), id("c"), done(30)));
        store.put(team, Map.of(id("a"), done(10), id("b"), done(20), id("c"), done(99)));

        List<OrphanWallets.Orphan> found = find();

        assertEquals(1, found.size());
        assertEquals(gone, found.getFirst().owner());
        assertEquals(Map.of(COIN, 120L), found.getFirst().coins());
        assertEquals(new OrphanWallets.Heir(team, 2, 3), found.getFirst().heir().orElseThrow());
    }

    @Test
    void withoutSharedProgressThereIsNoHint() {
        store.addBalance(gone, COIN, 1);
        store.put(team, Map.of(id("a"), done(10)));

        assertTrue(find().getFirst().heir().isEmpty());
    }

    @Test
    void emptyWalletsAndThoseOfPlayersAreLeftOut() {
        UUID seen = UUID.randomUUID();
        UUID reader = UUID.randomUUID();
        UUID mate = UUID.randomUUID();
        store.addBalance(gone, COIN, 5);
        store.addBalance(gone, COIN, -5);
        store.addBalance(seen, COIN, 7);
        store.addBalance(reader, COIN, 7);
        store.addBalance(mate, COIN, 7);
        store.addBalance(ProgressStore.SERVER_TEAM, COIN, 7);
        store.addShopHistory(reader, new ProgressStore.ShopLine(1, 1, COIN, ProgressStore.ShopLine.TRANSFER, 0, false));
        store.setTeam(UUID.randomUUID(), mate);

        assertTrue(OrphanWallets.find(store, List.of(team), seen::equals).isEmpty());
    }
}
