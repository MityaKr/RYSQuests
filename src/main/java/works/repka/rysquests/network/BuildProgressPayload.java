package works.repka.rysquests.network;

import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import works.repka.ryscore.builds.BuildProgress;
import works.repka.rysquests.RYSQuests;

/** How far the team has come with a building the player looks at; empty when no mod knows it. */
public record BuildProgressPayload(BuildKey build, Optional<BuildProgress> progress) implements CustomPacketPayload {
    public static final Type<BuildProgressPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RYSQuests.MODID, "build_progress"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BuildProgressPayload> STREAM_CODEC = StreamCodec.composite(
            BuildKey.STREAM_CODEC, BuildProgressPayload::build,
            ByteBufCodecs.optional(BuildProgress.STREAM_CODEC), BuildProgressPayload::progress,
            BuildProgressPayload::new);

    @Override
    public Type<BuildProgressPayload> type() {
        return TYPE;
    }
}
