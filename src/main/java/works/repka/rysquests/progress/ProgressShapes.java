package works.repka.rysquests.progress;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import works.repka.rysquests.data.QuestShape;
import works.repka.rysquests.migrate.Migration;

/**
 * Which list of tasks and rewards the numbers of the saved progress belong to, per quest (ADR-77). One table for the whole world: every
 * record of a quest is moved at once when the book changes, so all of them always speak of the same list.
 */
final class ProgressShapes {
    /** @param gone quests with progress that the book did not have at the last load: said once, not at every start */
    record Saved(Map<ResourceLocation, QuestShape> quests, List<ResourceLocation> gone) {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.unboundedMap(ResourceLocation.CODEC, QuestShape.CODEC).optionalFieldOf("quests", Map.of()).forGetter(Saved::quests),
                ResourceLocation.CODEC.listOf().optionalFieldOf("gone", List.of()).forGetter(Saved::gone)
        ).apply(instance, Saved::new));
    }

    /**
     * What a loaded book changes for the saved progress.
     *
     * @param moved how the records of a quest follow its new list, by the id they are saved under
     * @param renamed quests whose progress is about to move to another id
     * @param gone quests with progress that the book had and has no longer
     */
    record Plan(Map<ResourceLocation, ProgressRemap.Mapping> moved, Set<ResourceLocation> renamed, Set<ResourceLocation> gone) {
        /** Nothing a player has done is touched. */
        boolean empty() {
            return moved.isEmpty() && renamed.isEmpty() && gone.isEmpty();
        }
    }

    private final Map<ResourceLocation, QuestShape> known = new HashMap<>();
    private final Set<ResourceLocation> gone = new HashSet<>();

    void load(Saved saved) {
        known.putAll(saved.quests());
        gone.addAll(saved.gone());
    }

    /** @param recorded the quests with progress: the shape of any other says nothing */
    Saved save(Set<ResourceLocation> recorded) {
        Map<ResourceLocation, QuestShape> kept = new HashMap<>(known);
        kept.keySet().retainAll(recorded);
        return new Saved(kept, gone.stream().sorted().toList());
    }

    /**
     * @param book the shapes of the book just loaded
     * @param moves where renames and merges that were not applied yet take a quest's progress
     * @param recorded the quests with progress
     */
    Plan plan(Map<ResourceLocation, QuestShape> book, Map<ResourceLocation, ResourceLocation> moves, Set<ResourceLocation> recorded) {
        Map<ResourceLocation, ProgressRemap.Mapping> moved = new HashMap<>();
        Set<ResourceLocation> renamed = new HashSet<>();
        Set<ResourceLocation> lost = new HashSet<>();
        known.forEach((id, before) -> {
            if (!recorded.contains(id)) {
                return;
            }
            ResourceLocation target = follow(id, moves);
            if (!target.equals(id)) {
                renamed.add(id);
            }
            QuestShape after = book.get(target);
            if (after == null) {
                if (!gone.contains(id)) {
                    lost.add(id);
                }
                return;
            }
            ProgressRemap.Mapping mapping = ProgressRemap.between(before, after);
            if (!mapping.identity()) {
                moved.put(id, mapping);
            }
        });
        return new Plan(moved, renamed, lost);
    }

    /**
     * From now on the numbers mean the lists of this book. A quest it has no longer keeps the shape its progress was saved with, so
     * that it is matched when the quest comes back.
     *
     * @param recorded the quests with progress, renames already applied
     * @return whether anything worth saving changed
     */
    boolean adopt(Map<ResourceLocation, QuestShape> book, Set<ResourceLocation> recorded) {
        boolean changed = book.entrySet().stream().anyMatch(entry -> recorded.contains(entry.getKey()) && !entry.getValue().equals(known.get(entry.getKey())));
        known.putAll(book);
        Set<ResourceLocation> missing = new HashSet<>(recorded);
        missing.removeAll(book.keySet());
        if (!missing.equals(gone)) {
            gone.clear();
            gone.addAll(missing);
            changed = true;
        }
        return changed;
    }

    /** Where the renames and merges take a quest, by the id it has now. */
    static Map<ResourceLocation, ResourceLocation> moves(List<Migration> migrations) {
        Map<ResourceLocation, ResourceLocation> moves = new HashMap<>();
        for (Migration migration : migrations) {
            if (migration instanceof Migration.Rename rename) {
                moves.put(rename.from(), rename.to());
            } else if (migration instanceof Migration.Merge merge) {
                merge.from().forEach(from -> moves.put(from, merge.to()));
            }
        }
        return moves;
    }

    /** The end of a chain of moves; a loop stops where it began to repeat. */
    static ResourceLocation follow(ResourceLocation quest, Map<ResourceLocation, ResourceLocation> moves) {
        ResourceLocation current = quest;
        for (int steps = 0; steps < moves.size() && moves.containsKey(current); steps++) {
            current = moves.get(current);
        }
        return current;
    }
}
