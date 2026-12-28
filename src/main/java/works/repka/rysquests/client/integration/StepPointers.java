package works.repka.rysquests.client.integration;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import works.repka.rysquests.RYSQuests;
import works.repka.rysquests.client.ClientProgress;
import works.repka.rysquests.client.ClientStory;
import works.repka.rysquests.client.hud.StickerBoard;
import works.repka.rysquests.data.PointerDef;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.progress.QuestLogic;
import works.repka.rysquests.progress.QuestPlace;
import works.repka.rysquests.progress.QuestStatus;
import works.repka.ryscore.world.Places;
import works.repka.ryscore.world.Pointers;

/**
 * The way to the quests on the screen (ADR-69): a card whose quest names a place ({@code pointer}) gets RYSCore's pointer at the edge
 * of the screen, and loses it with the card. The story's step also points at the position of its visit task; the player's own pins do
 * not, their goals keep the label they always had ({@link QuestGoals}).
 *
 * <p>The player's own pins come first when there are more places than pointers. Whoever has arrived is not led there again until they
 * are far away, after a death for example.
 */
public final class StepPointers {
    /** How often the places are asked for: a named place may move, or appear once its mod has heard from the server. */
    private static final int EVERY_TICKS = 5;
    private static final float RETURNS_AT = 64;
    private static final int OWN = 1;
    private static final int STORY = 0;

    /** What the pointer of a quest was shown with; the same again is not shown again. */
    private record Shown(ResourceLocation dimension, double x, double y, double z, String name, float radius, int priority) {
    }

    private static final Map<ResourceLocation, Shown> SHOWN = new HashMap<>();
    private static int ticks;

    private StepPointers() {
    }

    public static void tick() {
        if (++ticks % EVERY_TICKS != 0) {
            return;
        }
        // Outside a world there is nothing to point at, and after a failed loading of any mod the configs are never read (0.2.48).
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return;
        }
        List<Quest> cards = StickerBoard.quests();
        if (cards.isEmpty() && SHOWN.isEmpty()) {
            return;
        }
        Set<ResourceLocation> wanted = new HashSet<>();
        for (Quest quest : cards) {
            boolean story = ClientStory.isStep(quest.id());
            Shown target = target(quest, story);
            if (target == null) {
                continue;
            }
            wanted.add(quest.id());
            if (!target.equals(SHOWN.put(quest.id(), target))) {
                Pointers.show(Pointers.Pointer.builder(pointerId(quest.id()))
                        .pos(ResourceKey.create(Registries.DIMENSION, target.dimension), target.x, target.y, target.z)
                        .name(Component.literal(target.name)).radius(target.radius).returnsAt(RETURNS_AT).priority(target.priority).build());
            }
        }
        SHOWN.keySet().removeIf(id -> {
            if (wanted.contains(id)) {
                return false;
            }
            Pointers.remove(pointerId(id));
            return true;
        });
    }

    /** The world is left: RYSCore has taken its pointers off already. */
    public static void clear() {
        SHOWN.clear();
    }

    /** Where the quest's pointer leads now, or null: it has none, the player has arrived, or there was no room for it. */
    @Nullable
    public static net.minecraft.core.GlobalPos place(ResourceLocation quest) {
        Shown target = SHOWN.get(quest);
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (target == null || level == null) {
            return null;
        }
        ResourceLocation id = pointerId(quest);
        for (Pointers.Pointer pointer : Pointers.shown(level.dimension())) {
            if (pointer.id().equals(id)) {
                return net.minecraft.core.GlobalPos.of(level.dimension(), net.minecraft.core.BlockPos.containing(target.x, target.y, target.z));
            }
        }
        return null;
    }

    public static ResourceLocation pointerId(ResourceLocation quest) {
        return ResourceLocation.fromNamespaceAndPath(RYSQuests.MODID, "step/" + quest.getNamespace() + "/" + quest.getPath());
    }

    @Nullable
    private static Shown target(Quest quest, boolean story) {
        QuestStatus status = QuestLogic.status(quest, ClientProgress::get);
        if (status != QuestStatus.AVAILABLE && status != QuestStatus.IN_PROGRESS) {
            return null;
        }
        int priority = story ? STORY : OWN;
        String title = Component.translatable(quest.title()).getString();
        Optional<PointerDef> named = quest.options().pointer();
        if (named.isPresent()) {
            PointerDef def = named.get();
            Places.Place place = def.place().map(Places::find).orElse(null);
            String label = def.label().map(key -> Component.translatable(key).getString()).orElse(null);
            if (place != null) {
                String name = label != null ? label : place.name() != null ? place.name().getString() : title;
                float radius = def.radius() > 0 ? def.radius() : place.radius() > 0 ? place.radius() : Pointers.RADIUS_DEFAULT;
                return new Shown(place.dimension().location(), place.x(), place.y(), place.z(), name, radius, priority);
            }
            if (def.pos().isPresent()) {
                List<Integer> pos = def.pos().get();
                return new Shown(def.dimension().orElse(QuestPlace.OVERWORLD), pos.get(0) + 0.5, pos.get(1) + 1, pos.get(2) + 0.5,
                        label != null ? label : title, def.radius() > 0 ? def.radius() : Pointers.RADIUS_DEFAULT, priority);
            }
            return null;
        }
        if (!story) {
            return null;
        }
        return QuestPlace.ahead(quest, ClientProgress.get(quest.id()).tasks())
                .map(place -> new Shown(place.dimension(), place.x(), place.y(), place.z(), title, Math.max(3, place.radius()), priority)).orElse(null);
    }
}
