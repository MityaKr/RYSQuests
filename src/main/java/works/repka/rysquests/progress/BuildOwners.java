package works.repka.rysquests.progress;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import works.repka.ryscore.builds.BuildProgress;
import works.repka.ryscore.builds.Builds;
import works.repka.rysquests.data.ProgressMode;
import works.repka.rysquests.task.BuildTask;

/**
 * Whose buildings count for one owner of the book's progress (ADR-74).
 *
 * @param players the players who share the progress, or null for the whole server; the mod of the buildings takes each to their team
 */
record BuildOwners(@Nullable Collection<UUID> players) {
    /**
     * @param player whoever is asking; their progress may be their own, their team's (a team mod's, or one of the book's own whose
     *     members a mod with machines cannot know, so each is asked) or everybody's
     */
    static BuildOwners of(ProgressStore store, UUID player, ProgressMode mode) {
        return switch (mode) {
            case SERVER -> new BuildOwners(null);
            case SOLO -> new BuildOwners(List.of(player));
            case TEAM -> {
                Set<UUID> players = new LinkedHashSet<>(store.teamMembers(store.teamOf(player, mode), mode));
                players.add(player);
                yield new BuildOwners(players);
            }
        };
    }

    /** The value of a "build" task: 1 once it is built, and what it was otherwise, so a machine taken apart stays counted. */
    int value(BuildTask task, int current) {
        return task.doneAt(stage(task.build()), Builds.stages(task.build())) ? task.target() : current;
    }

    /** The furthest stage any of them got to, 0 for never or an unknown building. */
    int stage(ResourceLocation build) {
        if (players == null) {
            return Builds.builtStage(null, build);
        }
        int best = 0;
        for (UUID player : players) {
            best = Math.max(best, Builds.builtStage(player, build));
        }
        return best;
    }

    /** @return null when no mod knows the building */
    @Nullable
    BuildProgress progress(ResourceLocation build, int stage) {
        return players == null ? Builds.progress(null, build, stage) : Builds.best(players, build, stage);
    }
}
