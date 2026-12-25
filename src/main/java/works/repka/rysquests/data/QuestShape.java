package works.repka.rysquests.data;

import com.google.common.hash.Hashing;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * What the numbers in a quest's progress stand for (ADR-77): a print of each task and each reward, in the order of the book. Progress
 * is kept by position, so the save keeps this beside it: a book that comes back with another list is matched print by print, and a
 * reward taken before the change stays taken wherever it stands now.
 *
 * <p>A print is {@code type key full}: the type's id, a hash of the entry without its numbers (the same item in another amount has the
 * same key) and a hash of the whole entry.
 */
public record QuestShape(List<String> tasks, List<String> rewards) {
    public static final Codec<QuestShape> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.listOf().optionalFieldOf("tasks", List.of()).forGetter(QuestShape::tasks),
            Codec.STRING.listOf().optionalFieldOf("rewards", List.of()).forGetter(QuestShape::rewards)
    ).apply(instance, QuestShape::new));

    public static QuestShape of(Quest quest, DynamicOps<JsonElement> ops) {
        return new QuestShape(quest.tasks().stream().map(task -> print(TaskDef.CODEC, task, ops)).toList(),
                quest.rewards().stream().map(reward -> print(RewardDef.CODEC, reward, ops)).toList());
    }

    /** The shapes of every quest of a book, the hidden ones of achievements included. Heavy enough to stay off the main thread. */
    public static Map<ResourceLocation, QuestShape> all(QuestBook book, DynamicOps<JsonElement> ops) {
        Map<ResourceLocation, QuestShape> shapes = new HashMap<>();
        book.quests().forEach((id, quest) -> shapes.put(id, of(quest, ops)));
        return Map.copyOf(shapes);
    }

    private static <A> String print(Codec<A> codec, A entry, DynamicOps<JsonElement> ops) {
        JsonElement json = BookHash.canonical(codec, entry, ops);
        return json.getAsJsonObject().get("type").getAsString() + ' ' + hash(withoutNumbers(json)) + ' ' + hash(json);
    }

    private static String hash(JsonElement json) {
        return Hashing.murmur3_32_fixed().hashString(json.toString(), StandardCharsets.UTF_8).toString();
    }

    private static JsonElement withoutNumbers(JsonElement element) {
        if (element.isJsonObject()) {
            JsonObject kept = new JsonObject();
            element.getAsJsonObject().asMap().forEach((key, value) -> {
                if (!number(value)) {
                    kept.add(key, withoutNumbers(value));
                }
            });
            return kept;
        }
        if (element.isJsonArray()) {
            JsonArray kept = new JsonArray();
            element.getAsJsonArray().forEach(value -> {
                if (!number(value)) {
                    kept.add(withoutNumbers(value));
                }
            });
            return kept;
        }
        return element;
    }

    private static boolean number(JsonElement element) {
        return element instanceof JsonPrimitive primitive && primitive.isNumber();
    }
}
