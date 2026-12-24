package works.repka.rysquests.network;

import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import works.repka.rysquests.RYSQuests;

/** The buildings whose quests are on the player's screen now, in the book or as a pinned card. Only these are sent, live. */
public record WatchBuildsPayload(List<BuildKey> builds) implements CustomPacketPayload {
    /** A panel, the line of the next step and a board of pinned cards together never need more. */
    public static final int LIMIT = 24;

    public static final Type<WatchBuildsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RYSQuests.MODID, "watch_builds"));

    public static final StreamCodec<ByteBuf, WatchBuildsPayload> STREAM_CODEC =
            BuildKey.STREAM_CODEC.apply(ByteBufCodecs.list(LIMIT)).map(WatchBuildsPayload::new, WatchBuildsPayload::builds);

    @Override
    public Type<WatchBuildsPayload> type() {
        return TYPE;
    }
}
