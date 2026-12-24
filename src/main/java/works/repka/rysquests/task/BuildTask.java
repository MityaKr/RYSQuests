package works.repka.rysquests.task;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import works.repka.rysquests.api.TaskType;
import works.repka.rysquests.data.TaskDef;

/**
 * Completed when the team has built something, such as a multiblock machine (RYSCore {@code builds.Builds}, ADR-74). The mod that owns
 * the machines tells when; the value is 0 or 1 and never goes back, so a machine taken apart stays counted. How far the building has
 * come is not saved: it is shown live to whoever looks at the task.
 *
 * @param build the id of the building, for a machine the machine's id
 * @param stage the stage it has to reach, from 1; a stage beyond the last one means the last one
 */
public record BuildTask(ResourceLocation build, int stage, Optional<String> title) implements TaskDef {
    public static final MapCodec<BuildTask> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("build").forGetter(BuildTask::build),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("stage", 1).forGetter(BuildTask::stage),
            Codec.STRING.optionalFieldOf("title").forGetter(BuildTask::title)
    ).apply(instance, BuildTask::new));

    /** Whether a building that has got to a stage fulfils this task: the stage may jump, and one beyond the last means the last. */
    public boolean doneAt(int reached, int stages) {
        return reached > 0 && reached >= (stages > 0 ? Math.min(stage, stages) : stage);
    }

    @Override
    public TaskType<?> type() {
        return TaskTypes.BUILD.get();
    }
}
