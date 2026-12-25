package works.repka.rysquests.progress;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import works.repka.ryscore.team.TeamsApi;
import works.repka.rysquests.data.ProgressMode;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.QuestShape;
import works.repka.rysquests.data.ShopOffer;
import works.repka.rysquests.migrate.MigrationEngine;
import works.repka.rysquests.shop.ShopLimits;

/** Quest progress of all teams, saved with the world. */
public final class ProgressStore extends SavedData {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(ProgressStore.class);
    private static final String NAME = "rysquests_progress";
    private static final String TEAMS = "teams";
    private static final String ARCHIVE = "archive";
    private static final String PINNED = "pinned";
    private static final String MEMBERS = "members";
    private static final String APPLIED = "applied_migrations";
    private static final String GUIDE_PAGES = "guide_pages";
    private static final String PINNED_WAYS = "pinned_ways";
    private static final String STORY_OFF = "story_off";
    private static final String WALLETS = "wallets";
    private static final String SHOP_USAGE = "shop_usage";
    private static final String COUNTED_USAGE = "counted_usage";
    private static final String SHOP_HISTORY = "shop_history";
    private static final String TITLES = "titles";
    private static final String ACTIVE_TITLE = "active_title";
    private static final String LAST_CHAPTER = "last_chapter";
    private static final String OWED_ROUNDS = "owed_rounds";
    private static final String SETTLED_ROUNDS = "settled_rounds";
    private static final String DELIVERIES = "deliveries";
    private static final String COUNTERS = "counters";
    private static final String SHAPES = "shapes";
    private static final String WRITTEN_BY = "mod_version";
    private static final String MOVED = "moved_players";
    private static final int HISTORY_LINES = 30;
    /** How many settled rounds of a quest are remembered for a player: a copy of an older one has long been played on. */
    static final int SETTLED_KEPT = 32;
    static final UUID SERVER_TEAM = new UUID(0, 0);

    private static final Codec<Map<UUID, Map<ResourceLocation, QuestProgress>>> CODEC = Codec.unboundedMap(
            UUIDUtil.STRING_CODEC, Codec.unboundedMap(ResourceLocation.CODEC, QuestProgress.CODEC));
    private static final Codec<Map<UUID, List<ResourceLocation>>> PINNED_CODEC = Codec.unboundedMap(
            UUIDUtil.STRING_CODEC, ResourceLocation.CODEC.listOf());
    private static final Codec<Map<UUID, UUID>> MEMBERS_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.STRING_CODEC);
    private static final Codec<Map<UUID, List<String>>> GUIDE_PAGES_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING.listOf());
    private static final Codec<Map<UUID, Map<String, Long>>> WALLETS_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(Codec.STRING, Codec.LONG));
    private static final Codec<Map<UUID, Map<String, ShopLimits.Usage>>> USAGE_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(Codec.STRING, ShopLimits.Usage.CODEC));
    private static final Codec<Map<UUID, List<ShopLine>>> HISTORY_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, ShopLine.CODEC.listOf());
    private static final Codec<Map<UUID, Map<ResourceLocation, Long>>> COUNTERS_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG));
    private static final Codec<Map<UUID, Map<ResourceLocation, List<Long>>>> SETTLED_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG.listOf()));
    private static final Codec<Map<UUID, ResourceLocation>> LAST_CHAPTER_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, ResourceLocation.CODEC);
    private static final Factory<ProgressStore> FACTORY = new Factory<>(ProgressStore::new, ProgressStore::load);

    private final Map<UUID, Map<ResourceLocation, QuestProgress>> teams = new HashMap<>();
    private final Map<UUID, Map<ResourceLocation, QuestProgress>> archive = new HashMap<>();
    private final Map<UUID, List<ResourceLocation>> pinned = new HashMap<>();
    private final Map<UUID, UUID> members = new HashMap<>();
    private final List<String> applied = new ArrayList<>();
    private final Map<UUID, Set<String>> guidePages = new HashMap<>();
    private final Map<UUID, List<String>> pinnedWays = new HashMap<>();
    /** Players who took the story's step off the screen (ADR-69): it stays off until they put it back. */
    private final Set<UUID> storyOff = new HashSet<>();
    private final Map<UUID, Map<String, Long>> wallets = new HashMap<>();
    private final Map<UUID, Map<String, ShopLimits.Usage>> shopUsage = new HashMap<>();
    /**
     * Per player: how much of their own use of team limits a team already counts. What they used beyond it, alone between two teams,
     * is added to the team they join; see {@link #foldTeamLimits}.
     */
    private final Map<UUID, Map<String, ShopLimits.Usage>> countedUsage = new HashMap<>();
    private final Map<UUID, List<ShopLine>> shopHistory = new HashMap<>();
    /**
     * Per player, not saved: the lines of the history that still sum up what their shop blocks do, by what they sum up (shop plan,
     * section 4.6). Any other operation closes them; a restart starts new ones.
     */
    private final Map<UUID, Map<String, ShopLine>> openSummaries = new HashMap<>();
    private final Map<UUID, Set<String>> titles = new HashMap<>();
    private final Map<UUID, String> activeTitles = new HashMap<>();
    /** Per player, not per team: the chapter of the quest this player last completed by their own doing. */
    private final Map<UUID, ResourceLocation> lastChapters = new HashMap<>();
    /**
     * Per player: the finished rounds of repeatable quests whose rewards still wait for them, because a teammate started the next
     * round first. See {@link TeamRewards#owedAtNewRound}.
     */
    private final Map<UUID, Map<ResourceLocation, QuestProgress>> owedRounds = new HashMap<>();
    /**
     * Per player: the rounds of repeatable quests they are done with, by when each was completed. The rewards of such a round were
     * taken or wait in {@link #owedRounds}, so another copy of it, met by leaving a team and coming back, gives nothing (ADR-76).
     */
    private final Map<UUID, Map<ResourceLocation, List<Long>>> settledRounds = new HashMap<>();
    /** What teams, and players alone, have delivered towards trades paid in parts (shop plan, step M4). */
    private final DeliveryLedger deliveries = new DeliveryLedger(this::setDirty);
    /** Named counters of owners of progress (task 8.4 of the Engine of Destruction): what counter tasks read, set by code. */
    private final Map<UUID, Map<ResourceLocation, Long>> counters = new HashMap<>();
    /** The lists of tasks and rewards the numbers of all these records belong to (ADR-77). */
    private final ProgressShapes shapes = new ProgressShapes();
    /** Players whose UUID changed, by the old one: blocks in unloaded chunks still name it (ADR-80). */
    private final Map<UUID, Moved> moved = new HashMap<>();
    /** The version of the mod that last had this world; empty before 0.2.42, which did not say. */
    private String writtenBy = "";

    /**
     * One operation with money.
     *
     * @param ref the offer or the quest behind it
     * @param times how many trades, 0 for a reward
     * @param treasury the money came from or went to the team's treasury rather than the player's own wallet
     */
    public record ShopLine(long time, long delta, String currency, String ref, int times, boolean treasury) {
        public static final String TRANSFER = "rysquests:transfer";
        public static final String EXCHANGE = "rysquests:exchange";

        public static final Codec<ShopLine> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("time").forGetter(ShopLine::time),
                Codec.LONG.fieldOf("delta").forGetter(ShopLine::delta),
                Codec.STRING.fieldOf("currency").forGetter(ShopLine::currency),
                Codec.STRING.fieldOf("ref").forGetter(ShopLine::ref),
                Codec.INT.fieldOf("times").forGetter(ShopLine::times),
                // Lines saved before the field are the player's own wallet.
                Codec.BOOL.optionalFieldOf("treasury", false).forGetter(ShopLine::treasury)
        ).apply(instance, ShopLine::new));

        /** A line of the player's own wallet. */
        public ShopLine(long time, long delta, String currency, String ref, int times) {
            this(time, delta, currency, ref, times, false);
        }
    }

    /** @param at when, in milliseconds: a block claimed later is not meant */
    private record Moved(UUID to, long at) {
        static final Codec<Map<UUID, Moved>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("to").forGetter(Moved::to),
                Codec.LONG.fieldOf("at").forGetter(Moved::at)
        ).apply(instance, Moved::new)));
    }

    public static ProgressStore get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static ProgressStore load(CompoundTag tag, HolderLookup.Provider registries) {
        ProgressStore store = new ProgressStore();
        CODEC.parse(NbtOps.INSTANCE, tag.get(TEAMS)).resultOrPartial(LOGGER::error).ifPresent(saved ->
                saved.forEach((team, quests) -> store.teams.put(team, new HashMap<>(quests))));
        if (tag.contains(ARCHIVE)) {
            CODEC.parse(NbtOps.INSTANCE, tag.get(ARCHIVE)).resultOrPartial(LOGGER::error).ifPresent(saved ->
                    saved.forEach((team, quests) -> store.archive.put(team, new HashMap<>(quests))));
        }
        if (tag.contains(PINNED)) {
            PINNED_CODEC.parse(NbtOps.INSTANCE, tag.get(PINNED)).resultOrPartial(LOGGER::error).ifPresent(store.pinned::putAll);
        }
        if (tag.contains(MEMBERS)) {
            MEMBERS_CODEC.parse(NbtOps.INSTANCE, tag.get(MEMBERS)).resultOrPartial(LOGGER::error).ifPresent(store.members::putAll);
        }
        if (tag.contains(APPLIED)) {
            Codec.STRING.listOf().parse(NbtOps.INSTANCE, tag.get(APPLIED)).resultOrPartial(LOGGER::error).ifPresent(store.applied::addAll);
        }
        if (tag.contains(GUIDE_PAGES)) {
            GUIDE_PAGES_CODEC.parse(NbtOps.INSTANCE, tag.get(GUIDE_PAGES)).resultOrPartial(LOGGER::error).ifPresent(saved ->
                    saved.forEach((player, pages) -> store.guidePages.put(player, new HashSet<>(pages))));
        }
        if (tag.contains(PINNED_WAYS)) {
            GUIDE_PAGES_CODEC.parse(NbtOps.INSTANCE, tag.get(PINNED_WAYS)).resultOrPartial(LOGGER::error).ifPresent(store.pinnedWays::putAll);
        }
        if (tag.contains(STORY_OFF)) {
            UUIDUtil.STRING_CODEC.listOf().parse(NbtOps.INSTANCE, tag.get(STORY_OFF)).resultOrPartial(LOGGER::error).ifPresent(store.storyOff::addAll);
        }
        if (tag.contains(TITLES)) {
            GUIDE_PAGES_CODEC.parse(NbtOps.INSTANCE, tag.get(TITLES)).resultOrPartial(LOGGER::error).ifPresent(saved -> saved.forEach((player, owned) -> store.titles.put(player, new HashSet<>(owned))));
        }
        if (tag.contains(ACTIVE_TITLE)) {
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING).parse(NbtOps.INSTANCE, tag.get(ACTIVE_TITLE)).resultOrPartial(LOGGER::error).ifPresent(store.activeTitles::putAll);
        }
        if (tag.contains(WALLETS)) {
            WALLETS_CODEC.parse(NbtOps.INSTANCE, tag.get(WALLETS)).resultOrPartial(LOGGER::error).ifPresent(saved -> saved.forEach((owner, money) -> store.wallets.put(owner, new HashMap<>(money))));
        }
        if (tag.contains(SHOP_USAGE)) {
            USAGE_CODEC.parse(NbtOps.INSTANCE, tag.get(SHOP_USAGE)).resultOrPartial(LOGGER::error).ifPresent(saved -> saved.forEach((owner, usage) -> store.shopUsage.put(owner, new HashMap<>(usage))));
        }
        if (tag.contains(COUNTED_USAGE)) {
            USAGE_CODEC.parse(NbtOps.INSTANCE, tag.get(COUNTED_USAGE)).resultOrPartial(LOGGER::error).ifPresent(saved -> saved.forEach((owner, usage) -> store.countedUsage.put(owner, new HashMap<>(usage))));
        }
        if (tag.contains(SHOP_HISTORY)) {
            HISTORY_CODEC.parse(NbtOps.INSTANCE, tag.get(SHOP_HISTORY)).resultOrPartial(LOGGER::error).ifPresent(saved -> saved.forEach((owner, lines) -> store.shopHistory.put(owner, new ArrayList<>(lines))));
        }
        if (tag.contains(LAST_CHAPTER)) {
            LAST_CHAPTER_CODEC.parse(NbtOps.INSTANCE, tag.get(LAST_CHAPTER)).resultOrPartial(LOGGER::error).ifPresent(store.lastChapters::putAll);
        }
        if (tag.contains(OWED_ROUNDS)) {
            CODEC.parse(NbtOps.INSTANCE, tag.get(OWED_ROUNDS)).resultOrPartial(LOGGER::error).ifPresent(saved ->
                    saved.forEach((player, quests) -> store.owedRounds.put(player, new HashMap<>(quests))));
        }
        if (tag.contains(SETTLED_ROUNDS)) {
            SETTLED_CODEC.parse(NbtOps.INSTANCE, tag.get(SETTLED_ROUNDS)).resultOrPartial(LOGGER::error).ifPresent(saved ->
                    saved.forEach((player, quests) -> store.settledRounds.put(player, new HashMap<>(quests))));
        }
        if (tag.contains(DELIVERIES)) {
            DeliveryLedger.CODEC.parse(NbtOps.INSTANCE, tag.get(DELIVERIES)).resultOrPartial(LOGGER::error).ifPresent(store.deliveries::load);
        }
        if (tag.contains(COUNTERS)) {
            COUNTERS_CODEC.parse(NbtOps.INSTANCE, tag.get(COUNTERS)).resultOrPartial(LOGGER::error).ifPresent(saved -> saved.forEach((owner, values) -> store.counters.put(owner, new HashMap<>(values))));
        }
        if (tag.contains(SHAPES)) {
            ProgressShapes.Saved.CODEC.parse(NbtOps.INSTANCE, tag.get(SHAPES)).resultOrPartial(LOGGER::error).ifPresent(store.shapes::load);
        }
        store.writtenBy = tag.getString(WRITTEN_BY);
        if (tag.contains(MOVED)) {
            Moved.CODEC.parse(NbtOps.INSTANCE, tag.get(MOVED)).resultOrPartial(LOGGER::error).ifPresent(store.moved::putAll);
        }
        return store;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(TEAMS, CODEC.encodeStart(NbtOps.INSTANCE, teams).getOrThrow());
        tag.put(ARCHIVE, CODEC.encodeStart(NbtOps.INSTANCE, archive).getOrThrow());
        tag.put(PINNED, PINNED_CODEC.encodeStart(NbtOps.INSTANCE, pinned).getOrThrow());
        tag.put(MEMBERS, MEMBERS_CODEC.encodeStart(NbtOps.INSTANCE, members).getOrThrow());
        tag.put(APPLIED, Codec.STRING.listOf().encodeStart(NbtOps.INSTANCE, applied).getOrThrow());
        Map<UUID, List<String>> pages = new HashMap<>();
        guidePages.forEach((player, read) -> pages.put(player, read.stream().sorted().toList()));
        tag.put(GUIDE_PAGES, GUIDE_PAGES_CODEC.encodeStart(NbtOps.INSTANCE, pages).getOrThrow());
        tag.put(PINNED_WAYS, GUIDE_PAGES_CODEC.encodeStart(NbtOps.INSTANCE, pinnedWays).getOrThrow());
        if (!storyOff.isEmpty()) {
            tag.put(STORY_OFF, UUIDUtil.STRING_CODEC.listOf().encodeStart(NbtOps.INSTANCE, storyOff.stream().sorted().toList()).getOrThrow());
        }
        Map<UUID, List<String>> owned = new HashMap<>();
        titles.forEach((player, names) -> owned.put(player, names.stream().sorted().toList()));
        tag.put(TITLES, GUIDE_PAGES_CODEC.encodeStart(NbtOps.INSTANCE, owned).getOrThrow());
        tag.put(ACTIVE_TITLE, Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING).encodeStart(NbtOps.INSTANCE, activeTitles).getOrThrow());
        tag.put(WALLETS, WALLETS_CODEC.encodeStart(NbtOps.INSTANCE, wallets).getOrThrow());
        tag.put(SHOP_USAGE, USAGE_CODEC.encodeStart(NbtOps.INSTANCE, shopUsage).getOrThrow());
        tag.put(COUNTED_USAGE, USAGE_CODEC.encodeStart(NbtOps.INSTANCE, countedUsage).getOrThrow());
        tag.put(SHOP_HISTORY, HISTORY_CODEC.encodeStart(NbtOps.INSTANCE, shopHistory).getOrThrow());
        tag.put(LAST_CHAPTER, LAST_CHAPTER_CODEC.encodeStart(NbtOps.INSTANCE, lastChapters).getOrThrow());
        tag.put(OWED_ROUNDS, CODEC.encodeStart(NbtOps.INSTANCE, owedRounds).getOrThrow());
        if (!settledRounds.isEmpty()) {
            tag.put(SETTLED_ROUNDS, SETTLED_CODEC.encodeStart(NbtOps.INSTANCE, settledRounds).getOrThrow());
        }
        tag.put(DELIVERIES, DeliveryLedger.CODEC.encodeStart(NbtOps.INSTANCE, deliveries.saved()).getOrThrow());
        tag.put(COUNTERS, COUNTERS_CODEC.encodeStart(NbtOps.INSTANCE, counters).getOrThrow());
        tag.put(SHAPES, ProgressShapes.Saved.CODEC.encodeStart(NbtOps.INSTANCE, shapes.save(recordedQuests())).getOrThrow());
        tag.putString(WRITTEN_BY, writtenBy);
        if (!moved.isEmpty()) {
            tag.put(MOVED, Moved.CODEC.encodeStart(NbtOps.INSTANCE, moved).getOrThrow());
        }
        return tag;
    }

    /**
     * Writes the store to {@code data/rysquests_progress.dat} now, on this thread, and fails loudly: {@link SavedData#save(java.io.File,
     * HolderLookup.Provider)} hands the write to a worker and only logs a failure. The FTB step needs to know the data is on disk before
     * the family's migration marks it done. The store stays dirty, so the world's own save writes it again.
     */
    public void writeNow(MinecraftServer server) throws java.io.IOException {
        java.nio.file.Path file = file(server);
        CompoundTag root = fileTag(server.registryAccess());
        java.nio.file.Files.createDirectories(file.getParent());
        java.nio.file.Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        net.minecraft.nbt.NbtIo.writeCompressed(root, tmp);
        java.nio.file.Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        setDirty();
    }

    /** Where the world keeps the store. */
    static java.nio.file.Path file(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data").resolve(NAME + ".dat");
    }

    /** The store as its file holds it, a copy of its own that another thread may write. */
    public CompoundTag fileTag(HolderLookup.Provider registries) {
        CompoundTag root = new CompoundTag();
        root.put("data", save(new CompoundTag(), registries));
        net.minecraft.nbt.NbtUtils.addCurrentDataVersion(root);
        return root;
    }

    String writtenBy() {
        return writtenBy;
    }

    void setWrittenBy(String version) {
        writtenBy = version;
        setDirty();
    }

    /** The quests anyone has progress in, owed rounds included. */
    private Set<ResourceLocation> recordedQuests() {
        Set<ResourceLocation> recorded = new HashSet<>();
        for (var rows : List.of(teams, owedRounds)) {
            rows.values().forEach(row -> row.forEach((quest, progress) -> {
                if (!progress.equals(QuestProgress.EMPTY)) {
                    recorded.add(quest);
                }
            }));
        }
        return recorded;
    }

    /** What the book just loaded changes for this progress; nothing is touched yet. @param moves see {@link ProgressShapes#moves} */
    ProgressShapes.Plan bookPlan(Map<ResourceLocation, QuestShape> book, Map<ResourceLocation, ResourceLocation> moves) {
        return shapes.plan(book, moves, recordedQuests());
    }

    /**
     * Moves every record to the new lists of its quest. Runs before the book's own migrations, which move records between ids.
     *
     * @param quests the quests of the book by the id a record is saved under, or null
     */
    void followBook(ProgressShapes.Plan plan, java.util.function.Function<ResourceLocation, Quest> quests) {
        plan.moved().forEach((id, mapping) -> remapQuest(id, quests.apply(id), progress -> ProgressRemap.apply(progress, mapping)));
    }

    /** The numbers mean the lists of this book from now on. */
    void adoptBook(Map<ResourceLocation, QuestShape> book) {
        if (shapes.adopt(book, recordedQuests())) {
            setDirty();
        }
    }

    public java.util.Optional<ResourceLocation> lastChapter(UUID player) {
        return java.util.Optional.ofNullable(lastChapters.get(player));
    }

    /** @return whether it changed */
    public boolean setLastChapter(UUID player, ResourceLocation chapter) {
        if (chapter.equals(lastChapters.put(player, chapter))) {
            return false;
        }
        setDirty();
        return true;
    }

    /**
     * Rewrites one quest's progress in every record that has it: teams, and the players' own records of claims.
     *
     * @param definition the quest as the book has it now
     */
    private void remapQuest(ResourceLocation quest, Quest definition, java.util.function.UnaryOperator<QuestProgress> change) {
        boolean changed = false;
        for (Map<ResourceLocation, QuestProgress> row : teams.values()) {
            QuestProgress before = row.get(quest);
            if (before != null) {
                row.put(quest, change.apply(before));
                changed = true;
            }
        }
        // An owed round is the same kind of record, kept apart only until its rewards are taken.
        for (UUID player : List.copyOf(owedRounds.keySet())) {
            QuestProgress before = owed(player, quest);
            if (before != null) {
                QuestProgress after = change.apply(before);
                // A round with nothing left to take must not stand in front of the next one.
                while (after != null && after.claimed().size() >= definition.rewards().size()) {
                    after = TeamRewards.owedAfterClaim(definition, after, after.claimed());
                }
                setOwed(player, quest, after);
            }
        }
        if (changed) {
            setDirty();
        }
    }

    /** The finished round of a repeatable quest whose rewards still wait for this player, or null. */
    @Nullable
    public QuestProgress owed(UUID player, ResourceLocation quest) {
        Map<ResourceLocation, QuestProgress> rounds = owedRounds.get(player);
        return rounds == null ? null : rounds.get(quest);
    }

    /** @param round what the player is owed now, or null when nothing is left */
    public void setOwed(UUID player, ResourceLocation quest, @Nullable QuestProgress round) {
        if (round == null) {
            Map<ResourceLocation, QuestProgress> rounds = owedRounds.get(player);
            if (rounds != null && rounds.remove(quest) != null) {
                if (rounds.isEmpty()) {
                    owedRounds.remove(player);
                }
                setDirty();
            }
        } else {
            owedRounds.computeIfAbsent(player, key -> new HashMap<>()).put(quest, round);
            setDirty();
        }
    }

    /** Whether the player is done with the round of a repeatable quest completed at this time, wherever its record lies. */
    public boolean settled(UUID player, ResourceLocation quest, long completedAt) {
        return completedAt > 0 && settledRounds.getOrDefault(player, Map.of()).getOrDefault(quest, List.of()).contains(completedAt);
    }

    private void settle(UUID player, ResourceLocation quest, long completedAt) {
        if (completedAt <= 0 || settled(player, quest, completedAt)) {
            return;
        }
        Map<ResourceLocation, List<Long>> quests = settledRounds.computeIfAbsent(player, key -> new HashMap<>());
        List<Long> rounds = new ArrayList<>(quests.getOrDefault(quest, List.of()));
        rounds.add(completedAt);
        if (rounds.size() > SETTLED_KEPT) {
            rounds.remove(java.util.Collections.min(rounds));
        }
        quests.put(quest, List.copyOf(rounds));
        setDirty();
    }

    /**
     * What the book shows one member of a quest: {@link TeamRewards#memberView}, and a round the player is done with already counts
     * as taken, whoever's record brought it back.
     *
     * @param definition the quest, or null when the book no longer has it
     * @param progress the record of {@code team}
     */
    QuestProgress memberView(@Nullable Quest definition, ResourceLocation quest, UUID team, UUID player, QuestProgress progress) {
        boolean alone = team.equals(player);
        List<Integer> own = alone ? List.of() : get(player, quest).claimed();
        QuestProgress owed = owed(player, quest);
        QuestProgress view = TeamRewards.memberView(definition, progress, own, owed, alone);
        return definition != null && owed == null && settled(player, quest, progress.completedAt()) ? TeamRewards.allTaken(definition, view) : view;
    }

    /** Whether someone of the team besides this player still has rewards of its finished round to take. */
    boolean roundWaits(Quest quest, UUID team, UUID player, ProgressMode mode) {
        QuestProgress round = get(team, quest.id());
        return round.completed() && roundMembers(team, mode).stream().anyMatch(member -> !member.equals(player)
                && !settled(member, quest.id(), round.completedAt())
                && TeamRewards.leavesSome(quest, round, member.equals(team) ? round.claimed() : get(member, quest.id()).claimed()));
    }

    /**
     * Ends the team's finished round of a repeatable quest, whose rewards this player has all taken. What the others have not taken of
     * it becomes owed to them, once per round, and everyone's own row starts clean.
     *
     * @param claimed the rewards the player has of the round
     * @param nextAt when the next round opens, or 0
     * @return the team's record of the next round, for the caller to store
     */
    QuestProgress closeRound(Quest quest, UUID team, UUID player, List<Integer> claimed, ProgressMode mode, long nextAt) {
        QuestProgress before = get(team, quest.id());
        // A reward for one of the team that went to this player is not owed to the others as well.
        QuestProgress round = before.withClaimed(TeamRewards.sharedAfterClaim(quest, before.claimed(), claimed));
        for (UUID member : roundMembers(team, mode)) {
            // A member done with this round already, through another copy of it, is owed nothing more.
            if (!member.equals(player) && !settled(member, quest.id(), round.completedAt())) {
                List<Integer> own = member.equals(team) ? before.claimed() : get(member, quest.id()).claimed();
                QuestProgress waiting = owed(member, quest.id());
                QuestProgress owed = TeamRewards.owedAtNewRound(quest, round, own, waiting);
                setOwed(member, quest.id(), waiting == null && owed != null ? owed.withGoneOf(get(member, quest.id())) : owed);
                settle(member, quest.id(), round.completedAt());
            }
        }
        settle(player, quest.id(), round.completedAt());
        // A new round starts clean for everyone in the team: what was owed of this one is kept above, apart from the rounds.
        // The rows are the store's own, so this holds for a team mod, our own teams (whose id is the owner's) and
        // server-wide progress alike, whoever of them claims.
        for (UUID member : TeamRewards.rowsToReset(allProgress().keySet(), team, row -> teamOf(row, mode))) {
            put(member, Map.of(quest.id(), QuestProgress.EMPTY));
        }
        if (!team.equals(player)) {
            put(player, Map.of(quest.id(), QuestProgress.EMPTY));
        }
        return new QuestProgress(List.of(), 0, List.of(), nextAt, round.times() + 1);
    }

    /** The players of a team who can be owed a round of a repeatable quest. */
    public List<UUID> roundMembers(UUID team, ProgressMode mode) {
        List<UUID> candidates = new ArrayList<>(teams.keySet());
        candidates.addAll(TeamsApi.get().members(team));
        candidates.addAll(members.keySet());
        candidates.remove(SERVER_TEAM);
        return TeamRewards.roundMembers(candidates, team, player -> teamOf(player, mode), team.equals(ownTeam(team)) && !OwnTeams.replaced());
    }

    /**
     * The players who share a team's progress, offline ones too: a team mod's members and those of a team made with our own commands
     * (its id is its owner's), each only while they still work on this team's progress.
     */
    public List<UUID> teamMembers(UUID team, ProgressMode mode) {
        Set<UUID> candidates = new java.util.LinkedHashSet<>(TeamsApi.get().members(team));
        members.forEach((player, own) -> {
            if (own.equals(team)) {
                candidates.add(player);
            }
        });
        candidates.remove(SERVER_TEAM);
        candidates.removeIf(player -> !teamOf(player, mode).equals(team));
        return List.copyOf(candidates);
    }

    /** A quest's record, without making an empty row for an owner that has none (logic review 19.11). */
    public QuestProgress get(UUID team, ResourceLocation quest) {
        return teams.getOrDefault(team, Map.of()).getOrDefault(quest, QuestProgress.EMPTY);
    }

    public Map<ResourceLocation, QuestProgress> team(UUID team) {
        return teams.computeIfAbsent(team, key -> new HashMap<>());
    }

    public void put(UUID team, Map<ResourceLocation, QuestProgress> changes) {
        team(team).putAll(changes);
        setDirty();
    }

    public void replaceTeam(UUID team, Map<ResourceLocation, QuestProgress> quests) {
        teams.put(team, new HashMap<>(quests));
        setDirty();
    }

    public List<ResourceLocation> pinned(UUID player) {
        return pinned.getOrDefault(player, List.of());
    }

    public void setPinned(UUID player, List<ResourceLocation> quests) {
        pinned.put(player, List.copyOf(quests));
        setDirty();
    }

    public Set<String> titles(UUID player) {
        return titles.getOrDefault(player, Set.of());
    }

    public void addTitle(UUID player, String title) {
        titles.computeIfAbsent(player, id -> new HashSet<>()).add(title);
        setDirty();
    }

    /** A title taken away stops being worn. */
    public void removeTitle(UUID player, String title) {
        Set<String> owned = titles.get(player);
        if (owned != null && owned.remove(title)) {
            if (title.equals(activeTitles.get(player))) {
                activeTitles.remove(player);
            }
            setDirty();
        }
    }

    public String activeTitle(UUID player) {
        return activeTitles.getOrDefault(player, "");
    }

    public void setActiveTitle(UUID player, String title) {
        if (title.isEmpty()) {
            activeTitles.remove(player);
        } else {
            activeTitles.put(player, title);
        }
        setDirty();
    }

    /** Every saved record of progress, for counting how rare something is. */
    public Map<UUID, Map<ResourceLocation, QuestProgress>> allProgress() {
        return teams;
    }

    /** A named counter of an owner of progress, 0 while it was never set. Reading makes no row. */
    public long counter(UUID owner, ResourceLocation counter) {
        return counters.getOrDefault(owner, Map.of()).getOrDefault(counter, 0L);
    }

    /** Sets a named counter; it never goes below zero, and zero leaves no row. @return the value now */
    public long setCounter(UUID owner, ResourceLocation counter, long value) {
        long now = Math.max(0, value);
        if (now == counter(owner, counter)) {
            return now;
        }
        if (now == 0) {
            Map<ResourceLocation, Long> own = counters.get(owner);
            own.remove(counter);
            if (own.isEmpty()) {
                counters.remove(owner);
            }
        } else {
            counters.computeIfAbsent(owner, id -> new HashMap<>()).put(counter, now);
        }
        setDirty();
        return now;
    }

    public Map<String, Long> balances(UUID owner) {
        return wallets.getOrDefault(owner, Map.of());
    }

    /** Everyone whose wallet holds something, players and teams. */
    Map<UUID, Map<String, Long>> filledWallets() {
        Map<UUID, Map<String, Long>> filled = new HashMap<>();
        wallets.forEach((owner, money) -> {
            Map<String, Long> coins = new java.util.TreeMap<>(money);
            coins.values().removeIf(amount -> amount <= 0);
            if (!coins.isEmpty()) {
                filled.put(owner, coins);
            }
        });
        return filled;
    }

    /** Whether the save holds anything under this id that only a player has, never a team. */
    boolean knowsPlayer(UUID id) {
        return id.equals(SERVER_TEAM) || pinned.containsKey(id) || pinnedWays.containsKey(id) || guidePages.containsKey(id) || shopHistory.containsKey(id)
                || lastChapters.containsKey(id) || titles.containsKey(id) || activeTitles.containsKey(id) || storyOff.contains(id)
                || countedUsage.containsKey(id) || owedRounds.containsKey(id) || settledRounds.containsKey(id)
                || members.containsKey(id) || members.containsValue(id)
                || moved.containsKey(id) || moved.values().stream().anyMatch(move -> move.to().equals(id));
    }

    /**
     * What lies under one player's id.
     *
     * @param quests done in their own record
     * @param claims quests with rewards they took for themselves, alone or in a team
     * @param other anything else of theirs
     */
    record Held(int quests, int claims, Map<String, Long> coins, int titles, int pins, boolean other) {
    }

    /** Whether any quest is done or begun in this one's own record. */
    boolean hasProgress(UUID owner) {
        return teams.getOrDefault(owner, Map.of()).values().stream().anyMatch(progress -> !progress.equals(QuestProgress.EMPTY));
    }

    Held held(UUID player) {
        java.util.Collection<QuestProgress> row = teams.getOrDefault(player, Map.of()).values();
        boolean other = java.util.stream.Stream.<Map<UUID, ? extends Map<?, ?>>>of(archive, counters, owedRounds, settledRounds, shopUsage, countedUsage)
                .anyMatch(table -> table.get(player) != null && !table.get(player).isEmpty())
                || row.stream().anyMatch(progress -> !progress.equals(QuestProgress.EMPTY))
                || !deliveries.all(player).isEmpty() || !shopHistory(player).isEmpty() || !guidePages(player).isEmpty()
                || lastChapters.containsKey(player) || storyOff.contains(player) || members.containsKey(player) || members.containsValue(player);
        return new Held((int) row.stream().filter(QuestProgress::completed).count(), (int) row.stream().filter(progress -> !progress.claimed().isEmpty()).count(),
                filledWallets().getOrDefault(player, Map.of()), titles(player).size(), pinned(player).size() + pinnedWays(player).size(), other);
    }

    /**
     * A player goes on under another UUID (ADR-80). What both have adds up as it does when a player joins a team with their progress:
     * the better record of each quest, every reward either took, both wallets. Nothing stays under the old id.
     *
     * @param replace a choice only one of which can stand (the title worn, the last chapter) is the old id's even when the new has one
     * @param progress whether progress, claims and shop limits move too; not while the old id is still in somebody's team, where they
     *                 guard against taking a reward or buying a trade again
     */
    void movePlayer(UUID from, UUID to, boolean replace, boolean progress, long now) {
        if (from.equals(to)) {
            return;
        }
        if (progress) {
            Map<ResourceLocation, QuestProgress> owed = new HashMap<>(owedRounds.getOrDefault(to, Map.of()));
            owedRounds.getOrDefault(from, Map.of()).forEach((quest, round) -> owed.merge(quest, round, (mine, theirs) -> sameRounds(from, to, quest)
                    ? TeamRewards.fewerOwed(mine, theirs) : TeamRewards.bothOwed(mine, theirs)));
            owedRounds.remove(from);
            if (!owed.isEmpty()) {
                owedRounds.put(to, owed);
            }
            settledRounds.getOrDefault(from, Map.of()).forEach((quest, rounds) -> rounds.forEach(round -> settle(to, quest, round)));
            settledRounds.remove(from);
            moveRow(teams, from, to, MigrationEngine::best);
            moveRow(archive, from, to, MigrationEngine::best);
            moveRow(counters, from, to, Long::sum);
            moveRow(shopUsage, from, to, ShopLimits.Usage::plus);
            moveRow(countedUsage, from, to, ShopLimits.Usage::plus);
            deliveries.move(from, to);
        }
        moveBalances(from, to);
        List<ShopLine> lines = new ArrayList<>(shopHistory(from));
        lines.addAll(shopHistory(to));
        lines.sort(java.util.Comparator.comparingLong(ShopLine::time).reversed());
        shopHistory.remove(from);
        if (!lines.isEmpty()) {
            shopHistory.put(to, new ArrayList<>(lines.subList(0, Math.min(HISTORY_LINES, lines.size()))));
        }
        openSummaries.remove(from);
        openSummaries.remove(to);
        moveSet(titles, from, to);
        moveSet(guidePages, from, to);
        moveList(pinned, from, to);
        moveList(pinnedWays, from, to);
        moveChoice(activeTitles, from, to, replace);
        moveChoice(lastChapters, from, to, replace);
        if (storyOff.remove(from)) {
            storyOff.add(to);
        }
        // Teams of our own commands: the owner's id is the team's, and the others follow it.
        members.replaceAll((player, team) -> team.equals(from) ? to : team);
        moveChoice(members, from, to, replace);
        moved.put(from, new Moved(to, now));
        setDirty();
    }

    /** Whether two ids of one player were in one team at a time: a round one is done with, or owed, is then the other's too. */
    private boolean sameRounds(UUID from, UUID to, ResourceLocation quest) {
        List<Long> theirs = settledRounds.getOrDefault(from, Map.of()).getOrDefault(quest, List.of());
        return settledRounds.getOrDefault(to, Map.of()).getOrDefault(quest, List.of()).stream().anyMatch(theirs::contains);
    }

    private static <K, V> void moveRow(Map<UUID, Map<K, V>> table, UUID from, UUID to, java.util.function.BinaryOperator<V> both) {
        Map<K, V> row = table.remove(from);
        if (row != null && !row.isEmpty()) {
            Map<K, V> own = new HashMap<>(table.getOrDefault(to, Map.of()));
            row.forEach((key, value) -> own.merge(key, value, both));
            table.put(to, own);
        }
    }

    private static <V> void moveSet(Map<UUID, Set<V>> table, UUID from, UUID to) {
        Set<V> theirs = table.remove(from);
        if (theirs != null) {
            Set<V> all = new HashSet<>(table.getOrDefault(to, Set.of()));
            all.addAll(theirs);
            table.put(to, all);
        }
    }

    private static <V> void moveList(Map<UUID, List<V>> table, UUID from, UUID to) {
        List<V> theirs = table.remove(from);
        if (theirs != null) {
            Set<V> all = new java.util.LinkedHashSet<>(table.getOrDefault(to, List.of()));
            all.addAll(theirs);
            table.put(to, List.copyOf(all));
        }
    }

    private static <V> void moveChoice(Map<UUID, V> table, UUID from, UUID to, boolean replace) {
        V theirs = table.remove(from);
        if (theirs != null && (replace || !table.containsKey(to))) {
            table.put(to, theirs);
        }
    }

    /**
     * Who a block's owner is now. @param since when the block was claimed, 0 when it does not say
     *
     * @return the same id for whoever did not move after that
     */
    public UUID movedTo(UUID owner, long since) {
        UUID now = owner;
        long at = since;
        // Later moves only, so moving there and back ends where it should and never goes round.
        for (Moved move = moved.get(now); move != null && move.at() > at; move = moved.get(now)) {
            now = move.to();
            at = move.at();
        }
        return now;
    }

    public long balance(UUID owner, String currency) {
        return balances(owner).getOrDefault(currency, 0L);
    }

    /** A balance never goes below zero. */
    public void addBalance(UUID owner, String currency, long delta) {
        wallets.computeIfAbsent(owner, id -> new HashMap<>()).merge(currency, delta, (old, change) -> Math.max(0, old + change));
        setDirty();
    }

    /** Moves all the coins of one owner to another: the treasury of a team merged into another. @return what was moved, by currency */
    public Map<String, Long> moveBalances(UUID from, UUID into) {
        Map<String, Long> moved = new HashMap<>();
        Map<String, Long> gone = from.equals(into) ? null : wallets.remove(from);
        if (gone != null) {
            gone.forEach((currency, amount) -> {
                if (amount > 0) {
                    addBalance(into, currency, amount);
                    moved.put(currency, amount);
                }
            });
            setDirty();
        }
        return moved;
    }

    /**
     * A merge is undone: the team that was merged gets back the coins it brought, but never more than the other still holds. What was
     * spent meanwhile is gone, so no coin comes out twice.
     */
    public void giveBackBalances(UUID into, UUID from, Map<String, Long> moved) {
        moved.forEach((currency, amount) -> {
            long back = Math.min(amount, balance(into, currency));
            if (back > 0) {
                addBalance(into, currency, -back);
                addBalance(from, currency, back);
            }
        });
    }

    public Map<String, ShopLimits.Usage> shopUsage(UUID owner) {
        return shopUsage.getOrDefault(owner, Map.of());
    }

    /** @param offer one trade, or null for all of them */
    public void clearShopUsage(UUID owner, @Nullable String offer) {
        Map<String, ShopLimits.Usage> used = shopUsage.get(owner);
        if (used != null) {
            if (offer == null) {
                used.clear();
            } else {
                used.remove(offer);
            }
            setDirty();
        }
    }

    public void setShopUsage(UUID owner, String offer, ShopLimits.Usage usage) {
        shopUsage.computeIfAbsent(owner, id -> new HashMap<>()).put(offer, usage);
        setDirty();
    }

    /** A copy of what an owner used of the limits, to put back with {@link #replaceShopUsage}. */
    public Map<String, ShopLimits.Usage> copyShopUsage(UUID owner) {
        return new HashMap<>(shopUsage(owner));
    }

    public void replaceShopUsage(UUID owner, Map<String, ShopLimits.Usage> usage) {
        shopUsage.put(owner, new HashMap<>(usage));
        setDirty();
    }

    public Map<String, ShopLimits.Usage> countedUsage(UUID player) {
        return countedUsage.getOrDefault(player, Map.of());
    }

    /** Forgets what a team counted of a player's own purchases, when their limits are reset. @param offer one trade, or null for all */
    public void clearCountedUsage(UUID player, @Nullable String offer) {
        Map<String, ShopLimits.Usage> counted = countedUsage.get(player);
        if (counted != null) {
            if (offer == null) {
                counted.clear();
            } else {
                counted.remove(offer);
            }
            setDirty();
        }
    }

    /**
     * A player leaves a team: what the team used of its team limits goes with them, as if they had bought it themselves. Otherwise
     * leaving, buying alone and coming back would buy a trade "once per team" twice. All of it is counted already, so coming back
     * adds nothing.
     *
     * @param limits the trades limited per team, by id
     */
    public void carryTeamLimits(UUID team, UUID player, Map<String, ShopOffer.Limit> limits) {
        Map<String, ShopLimits.Usage> shared = copyShopUsage(team);
        Map<String, ShopLimits.Usage> own = shopUsage.computeIfAbsent(player, id -> new HashMap<>());
        Map<String, ShopLimits.Usage> counted = countedUsage.computeIfAbsent(player, id -> new HashMap<>());
        for (String offer : limits.keySet()) {
            ShopLimits.Usage usage = shared.get(offer);
            if (usage == null) {
                own.remove(offer);
                counted.remove(offer);
            } else {
                own.put(offer, usage);
                counted.put(offer, usage);
            }
        }
        setDirty();
    }

    /**
     * A player joins a team: what they used of team limits on their own, beyond what a team already counts, is added to the team's.
     * Joining twice in a row adds it once.
     */
    public void foldTeamLimits(UUID player, UUID team, Map<String, ShopOffer.Limit> limits, LocalDate today) {
        Map<String, ShopLimits.Usage> own = shopUsage(player);
        Map<String, ShopLimits.Usage> counted = countedUsage.computeIfAbsent(player, id -> new HashMap<>());
        for (Map.Entry<String, ShopOffer.Limit> entry : limits.entrySet()) {
            String offer = entry.getKey();
            ShopLimits.Usage mine = own.get(offer);
            int extra = team.equals(player) ? 0 : ShopLimits.unCounted(entry.getValue(), mine, counted.get(offer), today);
            if (extra > 0) {
                setShopUsage(team, offer, ShopLimits.after(entry.getValue(), shopUsage(team).get(offer), extra, today));
            }
            if (mine == null) {
                counted.remove(offer);
            } else {
                counted.put(offer, mine);
            }
        }
        setDirty();
    }

    /** Two teams become one: each bought on its own, so what both used of a team limit adds up. */
    public void addTeamLimits(UUID from, UUID into, Map<String, ShopOffer.Limit> limits, LocalDate today) {
        if (from.equals(into)) {
            return;
        }
        Map<String, ShopLimits.Usage> gone = shopUsage(from);
        for (Map.Entry<String, ShopOffer.Limit> entry : limits.entrySet()) {
            int used = ShopLimits.used(entry.getValue(), gone.get(entry.getKey()), today);
            if (used > 0) {
                setShopUsage(into, entry.getKey(), ShopLimits.after(entry.getValue(), shopUsage(into).get(entry.getKey()), used, today));
            }
        }
    }

    /** What has been delivered towards trades paid in parts, by owner, goal and item. */
    public DeliveryLedger deliveries() {
        return deliveries;
    }

    /**
     * A player joins a team: what they delivered alone moves into the team's count and leaves theirs, so joining twice adds it once.
     * Leaving takes nothing along, whatever the team's rule on progress: the count stays with the team.
     */
    public void foldDeliveries(UUID player, UUID team) {
        deliveries.move(player, team);
    }

    /** The latest first. */
    public List<ShopLine> shopHistory(UUID player) {
        return shopHistory.getOrDefault(player, List.of());
    }

    public void addShopHistory(UUID player, ShopLine line) {
        openSummaries.remove(player);
        pushShopLine(player, line);
    }

    /**
     * A trade a shop block made on its owner's behalf (shop plan, section 4.6). The history keeps 30 lines, which a block trading every
     * second would fill in half a minute, so its trades add up in one line per trade, currency, wallet and direction: the line is
     * updated and moved to the top for as long as no other operation comes in between.
     */
    public void addShopSummary(UUID player, ShopLine line) {
        Map<String, ShopLine> open = openSummaries.computeIfAbsent(player, id -> new HashMap<>());
        String key = line.ref() + '|' + line.currency() + '|' + line.treasury() + '|' + Long.signum(line.delta());
        List<ShopLine> lines = shopHistory.computeIfAbsent(player, id -> new ArrayList<>());
        ShopLine before = open.get(key);
        // By identity: an equal line written by hand is not the block's.
        int at = -1;
        for (int i = 0; before != null && i < lines.size(); i++) {
            if (lines.get(i) == before) {
                at = i;
                break;
            }
        }
        ShopLine written = line;
        if (at >= 0) {
            lines.remove(at);
            written = new ShopLine(line.time(), before.delta() + line.delta(), line.currency(), line.ref(),
                    (int) Math.min(Integer.MAX_VALUE, (long) before.times() + line.times()), line.treasury());
        }
        pushShopLine(player, written);
        open.put(key, written);
    }

    private void pushShopLine(UUID player, ShopLine line) {
        List<ShopLine> lines = shopHistory.computeIfAbsent(player, id -> new ArrayList<>());
        lines.addFirst(line);
        if (lines.size() > HISTORY_LINES) {
            lines.removeLast();
        }
        setDirty();
    }

    /** The ways of matrix sections a player keeps on the screen. */
    /** Whether the player took the story's step off the screen (ADR-69). */
    public boolean storyOff(UUID player) {
        return storyOff.contains(player);
    }

    public void setStoryOff(UUID player, boolean off) {
        if (off ? storyOff.add(player) : storyOff.remove(player)) {
            setDirty();
        }
    }

    public List<String> pinnedWays(UUID player) {
        return pinnedWays.getOrDefault(player, List.of());
    }

    public void setPinnedWays(UUID player, List<String> ways) {
        pinnedWays.put(player, List.copyOf(ways));
        setDirty();
    }

    /** The guide pages a player has read. Reading is personal, also in a team. */
    public Set<String> guidePages(UUID player) {
        return guidePages.getOrDefault(player, Set.of());
    }

    /** @return whether the page was not read before */
    public boolean markGuidePage(UUID player, String key) {
        boolean added = guidePages.computeIfAbsent(player, id -> new HashSet<>()).add(key);
        if (added) {
            setDirty();
        }
        return added;
    }

    /** Whose progress a player works on, under the book's progress mode. */
    public UUID teamOf(UUID player, ProgressMode mode) {
        return switch (mode) {
            case SOLO -> player;
            case SERVER -> SERVER_TEAM;
            case TEAM -> {
                // A team mod, when installed, decides, also when it says "alone". Our own commands only apply without one (ADR-78).
                UUID shared = TeamsApi.get().teamOf(player);
                yield shared.equals(player) && !OwnTeams.replaced() ? members.getOrDefault(player, player) : shared;
            }
        };
    }

    /** Folds one set of progress into another, keeping the better record of each quest. */
    public void mergeInto(UUID from, UUID into) {
        Map<ResourceLocation, QuestProgress> target = team(into);
        team(from).forEach((quest, progress) -> target.merge(quest, progress, MigrationEngine::best));
        setDirty();
    }

    /**
     * A copy of a team's progress for a player who leaves it, added to what the player did before joining: whoever joined without
     * bringing their progress still has it in their own record. The rewards the player took for themselves stay taken: in a team they
     * live in that record too, and copying the team's over it alone would let leaving and joining again pay them twice. A finished
     * round of a repeatable quest the player is done with comes as the next one, open: they go on from their own (ADR-76).
     */
    public void copyTeam(UUID from, UUID to) {
        copyOver(new HashMap<>(team(from)), to);
    }

    /**
     * The same for a player of a team made with our own commands. Its record is its owner's own, so the rewards the owner took for
     * themselves lie there too: those are still the player's to take, as they were in the team. What one took for the whole team is taken.
     *
     * @param quests the book's quests by id, null for one it no longer has: then everything taken there counts as taken
     */
    void copyOwnTeam(UUID owner, UUID player, java.util.function.Function<ResourceLocation, Quest> quests) {
        Map<ResourceLocation, QuestProgress> copy = new HashMap<>(team(owner));
        copy.replaceAll((id, progress) -> {
            Quest quest = quests.apply(id);
            return quest == null ? progress : progress.withClaimed(TeamRewards.claimedBy(quest, progress.claimed(), List.of()));
        });
        copyOver(copy, player);
    }

    private void copyOver(Map<ResourceLocation, QuestProgress> copy, UUID to) {
        copy.replaceAll((quest, progress) -> settled(to, quest, progress.completedAt())
                ? new QuestProgress(List.of(), 0, List.of(), progress.nextAt(), Math.max(1, progress.times())) : progress);
        Map<ResourceLocation, QuestProgress> own = teams.get(to);
        if (own != null) {
            own.forEach((quest, mine) -> copy.merge(quest, mine, MigrationEngine::best));
        }
        teams.put(to, copy);
        setDirty();
    }

    /**
     * Notes the rewards a member of a team took for themselves in their own record. What they had done of the quest before joining
     * stays there: a player who leaves without a copy of the team's progress goes on from it.
     */
    public void setOwnClaims(UUID player, ResourceLocation quest, List<Integer> claimed) {
        put(player, Map.of(quest, get(player, quest).withClaimed(List.copyOf(claimed))));
    }

    /**
     * Undoes a merge: each side gets the progress it had before. A quest finished meanwhile stays with the team that took the other
     * in, and a reward claimed meanwhile stays claimed for the side that had earned it: the coins are paid, so they are not paid again.
     */
    public void splitTeams(UUID from, Map<ResourceLocation, QuestProgress> fromBefore, UUID into, Map<ResourceLocation, QuestProgress> intoBefore) {
        Map<ResourceLocation, QuestProgress> theirs = new HashMap<>(fromBefore);
        Map<ResourceLocation, QuestProgress> ours = new HashMap<>(intoBefore);
        team(into).forEach((quest, now) -> {
            QuestProgress a = fromBefore.getOrDefault(quest, QuestProgress.EMPTY);
            QuestProgress b = intoBefore.getOrDefault(quest, QuestProgress.EMPTY);
            boolean earnedHere = b.completed() || !a.completed();
            Map<ResourceLocation, QuestProgress> side = earnedHere ? ours : theirs;
            if (now.completed() && !a.completed() && !b.completed() || now.times() > Math.max(a.times(), b.times())) {
                side.put(quest, now);
                return;
            }
            Set<Integer> fresh = new java.util.TreeSet<>(now.claimed());
            fresh.removeAll(a.claimed());
            fresh.removeAll(b.claimed());
            if (!fresh.isEmpty()) {
                QuestProgress before = earnedHere ? b : a;
                fresh.addAll(before.claimed());
                side.put(quest, before.withClaimed(List.copyOf(fresh)));
            }
        });
        replaceTeam(from, theirs);
        replaceTeam(into, ours);
    }

    /** Players in a team made with our own commands. */
    public int memberCount(UUID team) {
        return OwnTeams.replaced() ? 0 : (int) members.values().stream().filter(team::equals).count();
    }

    /** The team of our own commands a player is written into, by its owner's id, whether or not it counts now. */
    @Nullable
    UUID ownTeam(UUID player) {
        return members.get(player);
    }

    public void setTeam(UUID player, UUID team) {
        members.put(player, team);
        setDirty();
    }

    public void leaveTeam(UUID player) {
        members.remove(player);
        setDirty();
    }

    public MigrationSnapshot snapshot() {
        return new MigrationSnapshot(teams, archive, List.copyOf(applied));
    }

    /** The parts of the store that migrations read and replace. */
    public record MigrationSnapshot(Map<UUID, Map<ResourceLocation, QuestProgress>> teams,
            Map<UUID, Map<ResourceLocation, QuestProgress>> archive, List<String> applied) {
    }

    public void restore(Map<UUID, Map<ResourceLocation, QuestProgress>> newTeams,
            Map<UUID, Map<ResourceLocation, QuestProgress>> newArchive, java.util.Collection<String> newApplied) {
        teams.clear();
        teams.putAll(newTeams);
        archive.clear();
        archive.putAll(newArchive);
        applied.clear();
        applied.addAll(newApplied);
        setDirty();
    }
}
