package works.repka.rysquests.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import works.repka.rysquests.RYSQuests;

/** "Показать в мире": the mod that owns the building points at it, or shows its ghost where the player looks. */
public record ShowBuildPayload(BuildKey build) implements CustomPacketPayload {
    public static final Type<ShowBuildPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RYSQuests.MODID, "show_build"));

    public static final StreamCodec<ByteBuf, ShowBuildPayload> STREAM_CODEC = BuildKey.STREAM_CODEC.map(ShowBuildPayload::new, ShowBuildPayload::build);

    @Override
    public Type<ShowBuildPayload> type() {
        return TYPE;
    }
}
