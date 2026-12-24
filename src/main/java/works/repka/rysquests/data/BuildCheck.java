package works.repka.rysquests.data;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import works.repka.rysquests.data.BookReport.Issue;
import works.repka.rysquests.data.BookReport.Severity;
import works.repka.rysquests.task.BuildTask;

/**
 * The buildings a book asks for against the ones there are (ADR-74). Not part of {@link BookValidator}: the book is read before the mod
 * with the machines has its own files, so this is asked when an author asks for a check.
 */
public final class BuildCheck {
    private BuildCheck() {
    }

    /**
     * @param known the ids of all buildings; none means that no mod has any, which breaks nothing but leaves the tasks waiting
     */
    public static List<Issue> issues(QuestBook book, Collection<ResourceLocation> known) {
        Set<ResourceLocation> ids = Set.copyOf(known);
        List<Issue> issues = new ArrayList<>();
        ResourceLocation first = null;
        int tasks = 0;
        for (Quest quest : book.quests().values()) {
            for (TaskDef task : quest.tasks()) {
                if (!(task instanceof BuildTask build)) {
                    continue;
                }
                tasks++;
                first = first == null ? quest.id() : first;
                if (!ids.isEmpty() && !ids.contains(build.build())) {
                    issues.add(new Issue(Severity.ERROR, "unknown_build", quest.id().toString(), build.build().toString()));
                }
            }
        }
        if (ids.isEmpty() && tasks > 0) {
            issues.add(new Issue(Severity.WARNING, "no_build_mod", first.toString(), String.valueOf(tasks)));
        }
        return issues;
    }
}
