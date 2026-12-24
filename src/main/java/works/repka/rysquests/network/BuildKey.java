package works.repka.rysquests.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** A building up to one of its stages: what a "build" task asks for and what a client watches (ADR-74). */
public record BuildKey(ResourceLocation build, int stage) {
    public static final StreamCodec<ByteBuf, BuildKey> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, BuildKey::build,
            ByteBufCodecs.VAR_INT, BuildKey::stage,
            BuildKey::new);
}
