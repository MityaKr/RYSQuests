package works.repka.rysquests.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;

/**
 * Where a quest sends the player (ADR-69): the field {@code pointer} of a quest. While the quest's card hangs on the screen, RYSCore's
 * pointer at the edge of the screen leads there. Either a place another mod knows by name ({@code "corebreaker:iron_rock"}, RYSCore
 * {@code world.Places}), written as a plain string when nothing else is said, or a fixed position.
 *
 * @param place     the name of a place given by a mod; wins over {@code pos} while the mod answers
 * @param pos       the block the pointer stands on
 * @param dimension of {@code pos}, the overworld by default; a named place brings its own
 * @param label     two or three words on the pointer: a lang key or a literal; without it the place's own name, then the quest's title
 * @param radius    how near the player has arrived, in blocks; 0: as the place says, else RYSCore's default
 */
public record PointerDef(Optional<ResourceLocation> place, Optional<List<Integer>> pos, Optional<ResourceLocation> dimension, Optional<String> label, float radius) {
    private static final Codec<List<Integer>> POS = Codec.INT.listOf().validate(list -> list.size() == 3 ? DataResult.success(list)
            : DataResult.error(() -> "A position needs three numbers, not " + list.size()));
    private static final Codec<PointerDef> FULL = RecordCodecBuilder.<PointerDef>create(instance -> instance.group(
            ResourceLocation.CODEC.optionalFieldOf("place").forGetter(PointerDef::place),
            POS.optionalFieldOf("pos").forGetter(PointerDef::pos),
            ResourceLocation.CODEC.optionalFieldOf("dimension").forGetter(PointerDef::dimension),
            Codec.STRING.optionalFieldOf("label").forGetter(PointerDef::label),
            ExtraCodecs.POSITIVE_FLOAT.optionalFieldOf("radius").forGetter(def -> def.radius > 0 ? Optional.of(def.radius) : Optional.empty())
    ).apply(instance, (place, pos, dimension, label, radius) -> new PointerDef(place, pos, dimension, label, radius.orElse(0f))))
            .validate(def -> def.place.isPresent() || def.pos.isPresent() ? DataResult.success(def)
                    : DataResult.error(() -> "A pointer needs 'place' or 'pos'"));

    public static final Codec<PointerDef> CODEC = Codec.either(ResourceLocation.CODEC, FULL).xmap(
            either -> either.map(PointerDef::named, def -> def),
            def -> def.equals(named(def.place.orElse(null))) ? Either.left(def.place.orElseThrow()) : Either.right(def));

    public static PointerDef named(@org.jetbrains.annotations.Nullable ResourceLocation place) {
        return new PointerDef(Optional.ofNullable(place), Optional.empty(), Optional.empty(), Optional.empty(), 0);
    }
}
