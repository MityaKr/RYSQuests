package works.repka.rysquests.client.dev;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import works.repka.ryscore.builds.BuildProgress;
import works.repka.ryscore.builds.BuildSource;
import works.repka.ryscore.builds.BuildView;
import works.repka.ryscore.builds.Builds;
import works.repka.ryscore.builds.ClientBuilds;
import works.repka.ryscore.scene.StructurePreview;

/**
 * A mod with machines for the scenario {@code build}: a rolling mill of 144 blocks, a furnace of two stages and a press whose
 * controller an old book still asks for with an item task. Nothing stands in the world, the scenario says how far each one is.
 * Both halves read the same numbers: the game is a single player one.
 */
final class TestMachines implements BuildSource, BuildView {
    static final ResourceLocation MILL = ResourceLocation.parse("build:mill");
    static final ResourceLocation FURNACE = ResourceLocation.parse("build:furnace");
    static final ResourceLocation PRESS = ResourceLocation.parse("build:press");
    static final TestMachines INSTANCE = new TestMachines();

    private static final Map<ResourceLocation, String> NAMES = new LinkedHashMap<>(Map.of(MILL, "Прокатный стан", FURNACE, "Плавильня", PRESS, "Пресс"));

    private final Map<String, Preview> previews = new HashMap<>();
    /** Blocks placed and stages finished, by machine. */
    private final Map<ResourceLocation, Integer> placed = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<ResourceLocation, Integer> stage = new java.util.concurrent.ConcurrentHashMap<>();
    volatile String shown = "";

    private TestMachines() {
    }

    static void install() {
        Builds.register(INSTANCE);
        ClientBuilds.register(INSTANCE);
        ClientBuilds.changed();
    }

    void set(ResourceLocation build, int blocks, int built) {
        placed.put(build, blocks);
        stage.put(build, built);
    }

    @Override
    public List<ResourceLocation> all() {
        return List.of(MILL, FURNACE, PRESS);
    }

    @Override
    public boolean known(ResourceLocation build) {
        return NAMES.containsKey(build);
    }

    @Override
    public Component name(ResourceLocation build) {
        return Component.literal(NAMES.get(build));
    }

    @Override
    public int stages(ResourceLocation build) {
        return build.equals(FURNACE) ? 2 : 1;
    }

    @Override
    @Nullable
    public ResourceLocation of(ItemStack stack) {
        return stack.is(Items.LODESTONE) ? all().stream().filter(id -> stack.getHoverName().getString().equals(NAMES.get(id))).findFirst().orElse(null) : null;
    }

    @Override
    public ItemStack icon(ResourceLocation build) {
        ItemStack controller = new ItemStack(Items.LODESTONE);
        controller.set(DataComponents.ITEM_NAME, name(build));
        return controller;
    }

    @Override
    public BuildProgress progress(@Nullable UUID owner, ResourceLocation build, int wanted) {
        Preview preview = preview(build, wanted);
        int need = preview.blocks.size();
        int have = Math.min(need, placed.getOrDefault(build, 0));
        if (stage.getOrDefault(build, 0) >= wanted) {
            return new BuildProgress(need, need, true, 0, at(), List.of());
        }
        Map<Block, Integer> left = new LinkedHashMap<>();
        preview.blocks.values().stream().skip(have).forEach(options -> left.merge(options.getFirst().getBlock(), 1, Integer::sum));
        List<BuildProgress.Missing> missing = new ArrayList<>();
        left.forEach((block, count) -> missing.add(new BuildProgress.Missing(block == Blocks.LODESTONE ? icon(build) : new ItemStack(block), count)));
        return new BuildProgress(have, need, false, have > 100 ? 2 : 0, have == 0 ? null : at(), missing);
    }

    private static GlobalPos at() {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(8, 64, 8));
    }

    @Override
    public int builtStage(@Nullable UUID owner, ResourceLocation build) {
        return stage.getOrDefault(build, 0);
    }

    @Override
    public int builtStage(ResourceLocation build) {
        return stage.getOrDefault(build, 0);
    }

    @Override
    public Builds.Shown show(ServerPlayer player, ResourceLocation build, int wanted) {
        shown = build + "#" + wanted;
        return placed.getOrDefault(build, 0) > 0 ? Builds.Shown.PLACE : Builds.Shown.GHOST;
    }

    @Override
    public Preview preview(ResourceLocation build, int wanted) {
        return previews.computeIfAbsent(build + "#" + wanted, key -> new Preview(ResourceLocation.parse("build:" + build.getPath() + "_" + wanted), icon(build),
                build.equals(FURNACE) ? furnace(wanted) : mill()));
    }

    /** 49 of the floor, 48 of the walls with the controller among them, 12 of the corners, 25 of the roof, 10 of the chimney: 144. */
    private static Map<BlockPos, List<BlockState>> mill() {
        Map<BlockPos, List<BlockState>> out = new LinkedHashMap<>();
        put(out, 3, 1, 0, Blocks.LODESTONE);
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                put(out, x, 0, z, Blocks.POLISHED_DEEPSLATE);
            }
        }
        for (int y = 1; y <= 2; y++) {
            for (int i = 0; i < 49; i++) {
                int x = i % 7;
                int z = i / 7;
                if (x == 0 || x == 6 || z == 0 || z == 6) {
                    put(out, x, y, z, Blocks.BRICKS);
                }
            }
        }
        for (int y = 3; y <= 5; y++) {
            for (int[] corner : new int[][] {{0, 0}, {6, 0}, {0, 6}, {6, 6}}) {
                put(out, corner[0], y, corner[1], Blocks.CUT_COPPER);
            }
        }
        for (int x = 1; x <= 5; x++) {
            for (int z = 1; z <= 5; z++) {
                put(out, x, 3, z, Blocks.IRON_BLOCK);
            }
        }
        for (int y = 4; y <= 13; y++) {
            put(out, 3, y, 3, y < 12 ? Blocks.COPPER_BLOCK : Blocks.CHAIN);
        }
        return out;
    }

    private static Map<BlockPos, List<BlockState>> furnace(int stage) {
        Map<BlockPos, List<BlockState>> out = new LinkedHashMap<>();
        put(out, 1, 1, 0, Blocks.LODESTONE);
        for (int y = 0; y < 1 + stage * 2; y++) {
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) {
                    put(out, x, y, z, stage == 2 && y > 2 ? Blocks.NETHER_BRICKS : Blocks.BRICKS);
                }
            }
        }
        return out;
    }

    private static void put(Map<BlockPos, List<BlockState>> out, int x, int y, int z, Block block) {
        out.putIfAbsent(new BlockPos(x, y, z), List.of(block.defaultBlockState()));
    }

    record Preview(ResourceLocation previewId, ItemStack controller, Map<BlockPos, List<BlockState>> blocks) implements StructurePreview {
        @Override
        public Map<BlockPos, List<BlockState>> previewBlocks() {
            return blocks;
        }

        @Override
        public List<List<ItemStack>> previewMaterials() {
            Map<Block, Integer> counts = new LinkedHashMap<>();
            blocks.values().forEach(options -> counts.merge(options.getFirst().getBlock(), 1, Integer::sum));
            return counts.entrySet().stream().map(entry -> List.of(entry.getKey() == Blocks.LODESTONE ? controller : new ItemStack(entry.getKey(), entry.getValue()))).toList();
        }

        @Override
        public ItemStack previewResult() {
            return controller;
        }
    }
}
