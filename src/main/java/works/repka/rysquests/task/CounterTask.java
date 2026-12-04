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
 * Done when a named counter of the owner of progress reaches a value (task 8.4 of the Engine of Destruction). The counter is a number
 * code keeps for the owner under an id such as {@code prolom:sections}: a mod through RYSCore's {@code quest.QuestsApi}, a script
 * through {@code RYSQuests.addCounter}, an operator with {@code /rysquests counter}. The task counts the highest value the counter
 * reached while the quest was open, so a quest that opens later sees what was gathered before.
 *
 * @param icon an item to show beside the task, or the chart glyph without one
 */
public record CounterTask(ResourceLocation counter, int count, Optional<String> title, Optional<ResourceLocation> icon) implements TaskDef {
    public static final MapCodec<CounterTask> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("counter").forGetter(CounterTask::counter),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(CounterTask::count),
            Codec.STRING.optionalFieldOf("title").forGetter(CounterTask::title),
            ResourceLocation.CODEC.optionalFieldOf("icon").forGetter(CounterTask::icon)
    ).apply(instance, CounterTask::new));

    @Override
    public TaskType<?> type() {
        return TaskTypes.COUNTER.get();
    }

    @Override
    public int target() {
        return count;
    }

    /** The task's value for a counter: the counter itself, up to the target. */
    public int valueOf(long counterValue) {
        return (int) Math.max(0, Math.min(count, counterValue));
    }
}
