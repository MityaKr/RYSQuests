package works.repka.rysquests.client.screen;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import works.repka.ryscore.builds.ClientBuilds;
import works.repka.ryscore.scene.StructurePreview;
import works.repka.rysquests.network.BuildKey;
import works.repka.rysquests.network.ShowBuildPayload;

/**
 * The 3D pictures of machines in the open book, one per machine and stage: it stays turned as the player left it, on every page and
 * panel. The few last used are kept, and all go when the book closes.
 */
final class BuildScenes {
    private static final int KEPT = 12;
    private static final Map<BuildKey, StructureBlock> BLOCKS = new LinkedHashMap<>(16, 0.75f, true);

    private BuildScenes() {
    }

    /** @return null when no mod knows the machine */
    @Nullable
    static StructureBlock of(BuildKey key) {
        StructurePreview preview = ClientBuilds.preview(key.build(), key.stage());
        StructureBlock block = BLOCKS.get(key);
        if (preview == null) {
            return null;
        }
        // The mod keeps one object while its descriptions stay the same, so another object is another machine.
        if (block == null || block.source != preview) {
            if (block != null) {
                block.close();
            }
            block = new StructureBlock(preview, () -> show(key));
            BLOCKS.put(key, block);
            if (BLOCKS.size() > KEPT) {
                var eldest = BLOCKS.entrySet().iterator();
                eldest.next().getValue().close();
                eldest.remove();
            }
        }
        return block;
    }

    /** "Показать в мире": the book closes first, nothing of the world is seen under it. */
    static void show(BuildKey key) {
        Minecraft.getInstance().setScreen(null);
        PacketDistributor.sendToServer(new ShowBuildPayload(key));
    }

    static void close() {
        BLOCKS.values().forEach(StructureBlock::close);
        BLOCKS.clear();
    }
}
