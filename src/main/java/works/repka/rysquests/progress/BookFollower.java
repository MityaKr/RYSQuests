package works.repka.rysquests.progress;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.rysquests.RYSQuests;
import works.repka.rysquests.data.BookHolder;
import works.repka.rysquests.migrate.Migration;

/** Keeps the saved progress on its own tasks and rewards when a book comes with other lists or ids (ADR-77). */
public final class BookFollower {
    private static final Logger LOGGER = LoggerFactory.getLogger(BookFollower.class);

    private BookFollower() {
    }

    /** Before the book's migrations: copies the save when the book touches what players have done, then moves the numbers. */
    public static void follow(MinecraftServer server, BookHolder.Loaded loaded) {
        ProgressStore store = ProgressStore.get(server);
        Map<ResourceLocation, ResourceLocation> moves = ProgressShapes.moves(fresh(loaded.migrations(), store.snapshot().applied()));
        ProgressShapes.Plan plan = store.bookPlan(loaded.shapes(), moves);
        if (plan.empty()) {
            return;
        }
        LOGGER.info("The book changed quests with progress: {} with other tasks or rewards, {} renamed, {} gone", plan.moved().size(), plan.renamed().size(), plan.gone().size());
        LOGGER.debug("Moved {}, renamed {}, gone {}", plan.moved(), plan.renamed(), plan.gone());
        ProgressCopies.beforeBook(server, ModList.get().getModContainerById(RYSQuests.MODID).map(mod -> mod.getModInfo().getVersion().toString()).orElse(""));
        if (!plan.moved().isEmpty()) {
            store.followBook(plan, id -> loaded.book().quests().get(ProgressShapes.follow(id, moves)));
            ProgressService.invalidateAll();
        }
    }

    /** After the book's migrations: the numbers mean this book's lists from now on. */
    public static void settled(MinecraftServer server, BookHolder.Loaded loaded) {
        ProgressStore.get(server).adoptBook(loaded.shapes());
    }

    private static List<Migration> fresh(List<Migration> migrations, Collection<String> applied) {
        return migrations.stream().filter(migration -> !applied.contains(migration.id())).toList();
    }
}
