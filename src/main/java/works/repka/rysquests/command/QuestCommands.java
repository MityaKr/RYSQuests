package works.repka.rysquests.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.ryscore.team.TeamsApi;
import works.repka.rysquests.data.Achievement;
import works.repka.rysquests.data.BookHolder;
import works.repka.rysquests.data.BookReport;
import works.repka.rysquests.data.BookReport.Issue;
import works.repka.rysquests.data.BookReport.Severity;
import works.repka.rysquests.data.ProgressMode;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.QuestBook;
import works.repka.rysquests.data.ShopOffer;
import works.repka.rysquests.data.TaskDef;
import works.repka.rysquests.dev.DevReports;
import works.repka.rysquests.integration.ftbq.FtbqFiles;
import works.repka.rysquests.integration.ftbq.FtbqImportService;
import works.repka.rysquests.integration.ftbq.FtbqProgress;
import works.repka.rysquests.integration.ftbq.ImportReport;
import works.repka.rysquests.integration.ftbq.ImportedPack;
import works.repka.rysquests.network.LayoutBakeRequestPayload;
import works.repka.rysquests.integration.patchouli.PatchouliImporter;
import works.repka.rysquests.editor.EditorFiles;
import works.repka.rysquests.editor.EditorFolder;
import works.repka.rysquests.migrate.MigrationEngine;
import works.repka.rysquests.migrate.MigrationRunner;
import works.repka.rysquests.progress.AchievementService;
import works.repka.rysquests.progress.OrphanWallets;
import works.repka.rysquests.progress.OwnTeams;
import works.repka.rysquests.progress.ProgressService;
import works.repka.rysquests.progress.ProgressStore;
import works.repka.rysquests.progress.QuestProgress;
import works.repka.rysquests.reward.CurrencyReward;
import works.repka.rysquests.shop.ShopService;
import works.repka.rysquests.shop.ShopService.WalletOp;
import works.repka.rysquests.task.ItemRef;

/** The {@code /rysquests} command tree. */
public final class QuestCommands {
    private static final Logger LOGGER = LoggerFactory.getLogger(QuestCommands.class);
    private static final String REPORT_FILE = "rysquests-validate.txt";
    private static final int ISSUES_IN_CHAT = 10;
    private static final String DEFAULT_IMPORT_NAMESPACE = "ftbq";
    private static final String DEFAULT_PATCHOULI_NAMESPACE = "patchouli";
    private static final java.util.regex.Pattern PLAIN_NAME = java.util.regex.Pattern.compile("[a-z0-9_]+");
    private static final Map<UUID, UUID> INVITES = new HashMap<>();
    private static final SuggestionProvider<CommandSourceStack> OFFERS = (context, builder) -> SharedSuggestionProvider.suggestResource(BookHolder.current().book().offers().keySet(), builder);
    private static final SuggestionProvider<CommandSourceStack> ACHIEVEMENTS = (context, builder) -> SharedSuggestionProvider.suggestResource(BookHolder.current().book().achievements().keySet(), builder);
    private static final SuggestionProvider<CommandSourceStack> COUNTERS = (context, builder) -> SharedSuggestionProvider.suggestResource(counterIds(), builder);
    private static final SuggestionProvider<CommandSourceStack> QUESTS = (context, builder) -> SharedSuggestionProvider.suggestResource(BookHolder.current().book().quests().keySet(), builder);
    private static final SuggestionProvider<CommandSourceStack> CURRENCIES = (context, builder) -> SharedSuggestionProvider.suggest(currencies(), builder);

    private static final SuggestionProvider<CommandSourceStack> ORPHANS = (context, builder) -> SharedSuggestionProvider.suggest(
            OrphanWallets.teamsKnown() ? OrphanWallets.find(context.getSource().getServer()).stream().map(orphan -> orphan.owner().toString()) : Stream.empty(), builder);

    private QuestCommands() {
    }

    /** The currencies the book mentions, for suggestions: a currency has no list of its own. */
    private static Set<String> currencies() {
        QuestBook book = BookHolder.current().book();
        Set<String> names = new TreeSet<>();
        for (ShopOffer offer : book.offers().values()) {
            Stream.concat(offer.cost().stream(), offer.gives().stream()).filter(ShopOffer.Entry::isCurrency).forEach(entry -> names.add(entry.id()));
        }
        for (Quest quest : book.quests().values()) {
            quest.rewards().forEach(reward -> {
                if (reward instanceof CurrencyReward currency) {
                    names.add(currency.id());
                }
            });
        }
        return names;
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (!OwnTeams.replaced()) {
            // With a team mod teams are made in its window (ADR-78); OwnTeams answers whoever types this anyway.
            dispatcher.register(Commands.literal("rysquests").then(Commands.literal("team")
                    .then(Commands.literal("create").executes(QuestCommands::teamCreate))
                    .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player()).executes(QuestCommands::teamInvite)))
                    .then(Commands.literal("join").executes(QuestCommands::teamJoin))
                    .then(Commands.literal("leave").executes(QuestCommands::teamLeave))));
        }
        dispatcher.register(Commands.literal("rysquests")
                .then(admin("migrate")
                        .then(Commands.literal("--dry-run").executes(context -> migrate(context, false)))
                        .then(Commands.literal("--apply").executes(context -> migrate(context, true))))
                .then(admin("dev")
                        .then(Commands.literal("report").executes(QuestCommands::devReport))
                        .then(Commands.literal("registry").executes(QuestCommands::devRegistry)))
                .then(admin("reload").executes(QuestCommands::reload))
                .then(admin("layout").then(Commands.literal("bake").executes(QuestCommands::layoutBake)))
                .then(admin("validate").executes(QuestCommands::validate))
                .then(walletBranch(admin("wallet"), false).then(walletBranch(Commands.literal("treasury"), true))
                        .then(Commands.literal("orphans").executes(QuestCommands::walletOrphans)
                                .then(Commands.literal("give").then(Commands.argument("wallet", UuidArgument.uuid()).suggests(ORPHANS)
                                        .then(Commands.argument("player", EntityArgument.player()).executes(QuestCommands::walletGive))))))
                .then(admin("shop").then(Commands.literal("reset").then(Commands.argument("players", EntityArgument.players())
                        .executes(context -> shopReset(context, null))
                        .then(Commands.argument("offer", ResourceLocationArgument.id()).suggests(OFFERS)
                                .executes(context -> shopReset(context, ResourceLocationArgument.getId(context, "offer"))))))
                        .then(Commands.literal("delivery").then(Commands.literal("reset").then(Commands.argument("players", EntityArgument.players())
                                .executes(context -> deliveryReset(context, null))
                                .then(Commands.argument("offer", ResourceLocationArgument.id()).suggests(OFFERS)
                                        .executes(context -> deliveryReset(context, ResourceLocationArgument.getId(context, "offer"))))))))
                .then(admin("title").then(titleAction("give", true)).then(titleAction("take", false)))
                .then(admin("achievement").then(achievementAction("complete", true)).then(achievementAction("reset", false)))
                .then(admin("import").then(Commands.literal("patchouli").then(Commands.argument("book", StringArgumentType.word())
                                .executes(context -> importPatchouli(context, DEFAULT_PATCHOULI_NAMESPACE))
                                .then(Commands.argument("namespace", StringArgumentType.word())
                                        .executes(context -> importPatchouli(context, StringArgumentType.getString(context, "namespace"))))))
                        .then(Commands.literal("ftbq")
                        .executes(context -> importFtbq(context, DEFAULT_IMPORT_NAMESPACE, false))
                        .then(Commands.literal("progress").executes(QuestCommands::importFtbqProgress))
                        .then(Commands.literal("confirm").executes(context -> importFtbq(context, DEFAULT_IMPORT_NAMESPACE, true))
                                .then(Commands.argument("namespace", StringArgumentType.word())
                                        .executes(context -> importFtbq(context, StringArgumentType.getString(context, "namespace"), true))))
                        .then(Commands.argument("namespace", StringArgumentType.word())
                                .executes(context -> importFtbq(context, StringArgumentType.getString(context, "namespace"), false)))))
                .then(admin("progress").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.literal("reset").then(Commands.argument("quest", ResourceLocationArgument.id())
                                .executes(context -> setProgress(context, false))))
                        .then(Commands.literal("complete").then(Commands.argument("quest", ResourceLocationArgument.id())
                                .executes(context -> setProgress(context, true))))))
                .then(admin("counter")
                        .then(Commands.literal("get").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("counter", ResourceLocationArgument.id()).suggests(COUNTERS).executes(QuestCommands::counterGet))))
                        .then(counterAction("set", false))
                        .then(counterAction("add", true)))
                .then(admin("task")
                        .then(Commands.literal("get").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("quest", ResourceLocationArgument.id()).suggests(QUESTS)
                                        .then(Commands.argument("index", IntegerArgumentType.integer(0)).executes(QuestCommands::taskGet)))))
                        .then(taskAction("set", false))
                        .then(taskAction("add", true))));
    }

    /** The ids of the book's counter tasks, for suggestions: a counter has no list of its own. */
    private static Set<ResourceLocation> counterIds() {
        Set<ResourceLocation> ids = new TreeSet<>();
        for (Quest quest : BookHolder.current().book().quests().values()) {
            quest.tasks().forEach(task -> {
                if (task instanceof works.repka.rysquests.task.CounterTask counter) {
                    ids.add(counter.counter());
                }
            });
        }
        return ids;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> counterAction(String name, boolean add) {
        return Commands.literal(name).then(Commands.argument("players", EntityArgument.players())
                .then(Commands.argument("counter", ResourceLocationArgument.id()).suggests(COUNTERS)
                        .then(Commands.argument("value", add ? LongArgumentType.longArg() : LongArgumentType.longArg(0)).executes(context -> counterChange(context, add)))));
    }

    /** @return the value, so that {@code /execute store} and {@code /execute if} can use it */
    private static int counterGet(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        ResourceLocation counter = ResourceLocationArgument.getId(context, "counter");
        long value = ProgressService.counter(context.getSource().getServer(), player.getUUID(), counter);
        context.getSource().sendSuccess(() -> Component.translatable("rysquests.counter.value", player.getDisplayName(), counter.toString(), value), false);
        return (int) Math.min(value, Integer.MAX_VALUE);
    }

    /** Changes the counter once per owner of progress: two players of one team add once. @return how many owners it changed */
    private static int counterChange(CommandContext<CommandSourceStack> context, boolean add) throws CommandSyntaxException {
        MinecraftServer server = context.getSource().getServer();
        ResourceLocation counter = ResourceLocationArgument.getId(context, "counter");
        long value = LongArgumentType.getLong(context, "value");
        Set<UUID> owners = new java.util.LinkedHashSet<>();
        for (ServerPlayer player : EntityArgument.getPlayers(context, "players")) {
            if (owners.add(ProgressService.ownerOf(server, player.getUUID()))) {
                long now = add ? ProgressService.addCounter(server, player.getUUID(), counter, value) : ProgressService.setCounter(server, player.getUUID(), counter, value);
                context.getSource().sendSuccess(() -> Component.translatable("rysquests.counter.value", player.getDisplayName(), counter.toString(), now), true);
            }
        }
        return owners.size();
    }

    private static LiteralArgumentBuilder<CommandSourceStack> taskAction(String name, boolean add) {
        return Commands.literal(name).then(Commands.argument("players", EntityArgument.players())
                .then(Commands.argument("quest", ResourceLocationArgument.id()).suggests(QUESTS)
                        .then(Commands.argument("index", IntegerArgumentType.integer(0))
                                .then(Commands.argument("value", add ? IntegerArgumentType.integer() : IntegerArgumentType.integer(0)).executes(context -> taskChange(context, add))))));
    }

    /** @return the task's value, so that {@code /execute store} can use it */
    private static int taskGet(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        ResourceLocation quest = ResourceLocationArgument.getId(context, "quest");
        int index = IntegerArgumentType.getInteger(context, "index");
        int value = ProgressService.taskProgress(context.getSource().getServer(), player.getUUID(), quest, index);
        if (value < 0) {
            context.getSource().sendFailure(Component.translatable("rysquests.task_progress.unknown", quest.toString(), index));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.translatable("rysquests.task_progress.value", player.getDisplayName(), quest.toString(), index, value), false);
        return value;
    }

    /** Changes the task once per owner of progress. @return how many owners it changed */
    private static int taskChange(CommandContext<CommandSourceStack> context, boolean add) throws CommandSyntaxException {
        MinecraftServer server = context.getSource().getServer();
        ResourceLocation quest = ResourceLocationArgument.getId(context, "quest");
        int index = IntegerArgumentType.getInteger(context, "index");
        int value = IntegerArgumentType.getInteger(context, "value");
        Quest target = BookHolder.current().book().quests().get(quest);
        if (target == null || index >= target.tasks().size()) {
            context.getSource().sendFailure(Component.translatable("rysquests.task_progress.unknown", quest.toString(), index));
            return 0;
        }
        Set<UUID> owners = new java.util.LinkedHashSet<>();
        int changed = 0;
        for (ServerPlayer player : EntityArgument.getPlayers(context, "players")) {
            if (!owners.add(ProgressService.ownerOf(server, player.getUUID()))) {
                continue;
            }
            boolean done = add ? ProgressService.addTaskProgress(server, player.getUUID(), quest, index, value) : ProgressService.setTaskProgress(server, player.getUUID(), quest, index, value);
            if (done) {
                int now = ProgressService.taskProgress(server, player.getUUID(), quest, index);
                context.getSource().sendSuccess(() -> Component.translatable("rysquests.task_progress.value", player.getDisplayName(), quest.toString(), index, now), true);
                changed++;
            } else {
                context.getSource().sendFailure(Component.translatable("rysquests.task_progress.done", player.getDisplayName(), quest.toString()));
            }
        }
        return changed;
    }

    /**
     * Asks the operator's own client to lay the map out and send it back, so that the server writes layout.json beside the book:
     * the server cannot lay the map out itself. For building a pack without opening the book.
     */
    private static int layoutBake(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.translatable("rysquests.layout.bake_needs_player"));
            return 0;
        }
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new LayoutBakeRequestPayload(BookHolder.current().book().layoutHash()));
        source.sendSuccess(() -> Component.translatable("rysquests.layout.bake_asked"), false);
        return 1;
    }

    /** Writes logs/rysquests-report.json and .csv, for tools as much as for people. */
    private static int devReport(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        DevReports.Standing standing = DevReports.standing(server);
        Util.backgroundExecutor().execute(() -> {
            DevReports.Report report = DevReports.build(server, standing);
            DevReports.write(server, report);
            server.execute(() -> source.sendSuccess(() -> Component.translatable("rysquests.dev.report_done", DevReports.REPORT_JSON), false));
        });
        return 1;
    }

    /** Writes every id a book may use, so that a book can be checked offline. */
    private static int devRegistry(CommandContext<CommandSourceStack> context) {
        DevReports.writeRegistry(context.getSource().getServer());
        context.getSource().sendSuccess(() -> Component.translatable("rysquests.dev.registry_done", DevReports.REGISTRY_JSON), false);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> walletBranch(LiteralArgumentBuilder<CommandSourceStack> root, boolean treasury) {
        return root
                .then(Commands.literal("get").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("currency", StringArgumentType.word()).suggests(CURRENCIES).executes(context -> walletGet(context, treasury)))))
                .then(walletAction("add", WalletOp.ADD, 1, treasury))
                .then(walletAction("take", WalletOp.TAKE, 1, treasury))
                .then(walletAction("set", WalletOp.SET, 0, treasury));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> walletAction(String name, WalletOp op, long minimum, boolean treasury) {
        return Commands.literal(name).then(Commands.argument("players", EntityArgument.players())
                .then(Commands.argument("currency", StringArgumentType.word()).suggests(CURRENCIES)
                        .then(Commands.argument("amount", LongArgumentType.longArg(minimum)).executes(context -> walletChange(context, op, treasury)))));
    }

    /** @return the balance, so that {@code /execute store} and {@code /execute if} can use it */
    private static int walletGet(CommandContext<CommandSourceStack> context, boolean treasury) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        String currency = StringArgumentType.getString(context, "currency");
        if (treasury && !ShopService.hasTreasury(player)) {
            context.getSource().sendFailure(Component.translatable("rysquests.wallet.no_team", player.getDisplayName()));
            return 0;
        }
        long balance = ShopService.balance(player, treasury, currency);
        context.getSource().sendSuccess(() -> Component.translatable(treasury ? "rysquests.wallet.treasury" : "rysquests.wallet.balance", player.getDisplayName(), balance, currency), false);
        return (int) Math.min(balance, Integer.MAX_VALUE);
    }

    /** @return how many players it worked for */
    private static int walletChange(CommandContext<CommandSourceStack> context, WalletOp op, boolean treasury) throws CommandSyntaxException {
        String currency = StringArgumentType.getString(context, "currency");
        long amount = LongArgumentType.getLong(context, "amount");
        int done = 0;
        for (ServerPlayer player : EntityArgument.getPlayers(context, "players")) {
            if (treasury && !ShopService.hasTreasury(player)) {
                context.getSource().sendFailure(Component.translatable("rysquests.wallet.no_team", player.getDisplayName()));
            } else if (ShopService.change(player, treasury, currency, op, amount)) {
                long balance = ShopService.balance(player, treasury, currency);
                context.getSource().sendSuccess(() -> Component.translatable(treasury ? "rysquests.wallet.treasury" : "rysquests.wallet.balance", player.getDisplayName(), balance, currency), true);
                done++;
            } else {
                context.getSource().sendFailure(Component.translatable("rysquests.wallet.not_enough", player.getDisplayName(), ShopService.balance(player, treasury, currency), currency));
            }
        }
        return done;
    }

    /** The wallets of teams that are gone (ADR-79). @return how many there are */
    private static int walletOrphans(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!OrphanWallets.teamsKnown()) {
            source.sendFailure(Component.translatable("rysquests.wallet.orphans.no_teams"));
            return 0;
        }
        List<OrphanWallets.Orphan> orphans = OrphanWallets.find(source.getServer());
        if (orphans.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("rysquests.wallet.orphans.none"), false);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("rysquests.wallet.orphans.head", orphans.size()), false);
        for (OrphanWallets.Orphan orphan : orphans) {
            String give = "/rysquests wallet orphans give " + orphan.owner() + " ";
            Component id = Component.literal(orphan.owner().toString()).withStyle(style -> style.withUnderlined(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, give))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(give))));
            source.sendSuccess(() -> Component.translatable("rysquests.wallet.orphans.line", id, coins(orphan.coins())), false);
            orphan.heir().ifPresent(heir -> source.sendSuccess(() -> Component.translatable("rysquests.wallet.orphans.heir",
                    TeamsApi.get().name(heir.team()), heir.same(), heir.of()).withStyle(ChatFormatting.GRAY), false));
        }
        source.sendSuccess(() -> Component.translatable("rysquests.wallet.orphans.how"), false);
        return orphans.size();
    }

    /** Hands a wallet nobody owns to the player's team, or to the player alone. Any other wallet is refused. */
    private static int walletGive(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        UUID owner = UuidArgument.getUuid(context, "wallet");
        if (!OrphanWallets.teamsKnown()) {
            source.sendFailure(Component.translatable("rysquests.wallet.orphans.no_teams"));
            return 0;
        }
        if (OrphanWallets.find(source.getServer()).stream().noneMatch(orphan -> orphan.owner().equals(owner))) {
            source.sendFailure(Component.translatable("rysquests.wallet.orphans.owned", owner.toString()));
            return 0;
        }
        Map<String, Long> moved = ShopService.handOver(player, owner);
        LOGGER.info("{} handed the wallet of {} to {}: {}", source.getTextName(), owner, player.getGameProfile().getName(), moved);
        source.sendSuccess(() -> Component.translatable(ShopService.hasTreasury(player) ? "rysquests.wallet.orphans.given_team" : "rysquests.wallet.orphans.given",
                player.getDisplayName(), coins(moved)), true);
        return 1;
    }

    private static Component coins(Map<String, Long> coins) {
        MutableComponent line = Component.empty();
        coins.forEach((currency, amount) -> line.append(line.getSiblings().isEmpty() ? "" : ", ")
                .append(Component.translatableWithFallback("rysquests.currency." + currency, currency)).append(": " + amount));
        return line;
    }

    private static int shopReset(CommandContext<CommandSourceStack> context, @Nullable ResourceLocation offer) throws CommandSyntaxException {
        if (offer != null && !BookHolder.current().book().offers().containsKey(offer)) {
            context.getSource().sendFailure(Component.translatable("rysquests.shop.unknown_offer", offer.toString()));
            return 0;
        }
        var players = EntityArgument.getPlayers(context, "players");
        players.forEach(player -> ShopService.resetLimits(player, offer));
        context.getSource().sendSuccess(() -> Component.translatable("rysquests.shop.limits_reset", players.size()), true);
        return players.size();
    }

    /** Forgets what the players' teams, and the players alone, delivered towards delivery trades. */
    private static int deliveryReset(CommandContext<CommandSourceStack> context, @Nullable ResourceLocation offer) throws CommandSyntaxException {
        if (offer != null && !BookHolder.current().book().offers().containsKey(offer)) {
            context.getSource().sendFailure(Component.translatable("rysquests.shop.unknown_offer", offer.toString()));
            return 0;
        }
        var players = EntityArgument.getPlayers(context, "players");
        players.forEach(player -> ShopService.resetDeliveries(player, offer));
        context.getSource().sendSuccess(() -> Component.translatable("rysquests.shop.deliveries_reset", players.size()), true);
        return players.size();
    }

    private static LiteralArgumentBuilder<CommandSourceStack> titleAction(String name, boolean give) {
        return Commands.literal(name).then(Commands.argument("players", EntityArgument.players())
                .then(Commands.argument("title", StringArgumentType.string()).executes(context -> {
                    String title = StringArgumentType.getString(context, "title");
                    var players = EntityArgument.getPlayers(context, "players");
                    players.forEach(player -> {
                        if (give) {
                            AchievementService.grantTitle(player, title);
                        } else {
                            AchievementService.takeTitle(player, title);
                        }
                    });
                    context.getSource().sendSuccess(() -> Component.translatable(give ? "rysquests.title.given" : "rysquests.title.taken", Component.translatable(title), players.size()), true);
                    return players.size();
                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> achievementAction(String name, boolean completed) {
        return Commands.literal(name).then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("achievement", ResourceLocationArgument.id()).suggests(ACHIEVEMENTS)
                        .executes(context -> achievement(context, completed, null))
                        .then(Commands.argument("tier", StringArgumentType.word()).executes(context -> achievement(context, completed, StringArgumentType.getString(context, "tier"))))));
    }

    /** Completing a tier takes the ones below it along; resetting one takes the ones above. Rewards follow as usual. */
    private static int achievement(CommandContext<CommandSourceStack> context, boolean completed, @Nullable String tierName) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        ResourceLocation id = ResourceLocationArgument.getId(context, "achievement");
        QuestBook book = BookHolder.current().book();
        Achievement achievement = book.achievements().get(id);
        if (achievement == null) {
            context.getSource().sendFailure(Component.translatable("rysquests.achievement.unknown", id.toString()));
            return 0;
        }
        List<Achievement.Tier> tiers = achievement.tiers();
        int index = completed ? tiers.size() - 1 : 0;
        if (tierName != null) {
            index = tiers.stream().map(Achievement.Tier::tier).toList().indexOf(tierName);
            if (index < 0) {
                context.getSource().sendFailure(Component.translatable("rysquests.achievement.unknown_tier", tierName));
                return 0;
            }
        }
        int changed = 0;
        for (int i = completed ? 0 : index; i <= (completed ? index : tiers.size() - 1); i++) {
            Quest quest = book.quests().get(achievement.questId(tiers.get(i)));
            if (quest != null) {
                ProgressService.setCompleted(player, quest, completed);
                changed++;
            }
        }
        int tiersChanged = changed;
        context.getSource().sendSuccess(() -> Component.translatable(completed ? "rysquests.achievement.completed" : "rysquests.achievement.reset", id.toString(), tiersChanged), true);
        return changed;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin(String name) {
        return Commands.literal(name).requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }

    private static int teamCreate(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ProgressStore.get(player.server).setTeam(player.getUUID(), player.getUUID());
        refreshTeam(player);
        context.getSource().sendSuccess(() -> Component.translatable("rysquests.team.created"), false);
        return 1;
    }

    private static int teamInvite(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        INVITES.put(target.getUUID(), player.getUUID());
        target.sendSystemMessage(Component.translatable("rysquests.team.invite_received", player.getDisplayName()));
        context.getSource().sendSuccess(() -> Component.translatable("rysquests.team.invited", target.getDisplayName()), false);
        return 1;
    }

    private static int teamJoin(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        UUID team = INVITES.remove(player.getUUID());
        if (team == null) {
            context.getSource().sendFailure(Component.translatable("rysquests.team.no_invite"));
            return 0;
        }
        ProgressStore.get(player.server).setTeam(player.getUUID(), team);
        ShopService.joinedTeam(player.server, team, player.getUUID());
        refreshTeam(player);
        context.getSource().sendSuccess(() -> Component.translatable("rysquests.team.joined"), false);
        return 1;
    }

    private static int teamLeave(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        UUID team = ProgressStore.get(player.server).teamOf(player.getUUID(), ProgressMode.TEAM);
        ProgressStore.get(player.server).leaveTeam(player.getUUID());
        ShopService.leftTeam(player.server, team, player.getUUID());
        refreshTeam(player);
        context.getSource().sendSuccess(() -> Component.translatable("rysquests.team.left"), false);
        return 1;
    }

    private static void refreshTeam(ServerPlayer player) {
        ProgressService.invalidateAll();
        player.server.getPlayerList().getPlayers().forEach(ProgressService::sendAll);
    }

    private static int migrate(CommandContext<CommandSourceStack> context, boolean apply) {
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        MigrationEngine.State snapshot = MigrationRunner.snapshot(server);
        Util.backgroundExecutor().execute(() -> {
            MigrationEngine.Result result = MigrationRunner.run(snapshot);
            server.execute(() -> {
                if (!result.changed()) {
                    source.sendSuccess(() -> Component.translatable("rysquests.migrate.none"), false);
                    return;
                }
                result.report().forEach(line -> source.sendSuccess(() -> Component.translatable("rysquests.migrate.line", line), false));
                if (apply) {
                    MigrationRunner.commit(server, result);
                    server.getPlayerList().getPlayers().forEach(ProgressService::sendAll);
                } else {
                    MigrationRunner.writeReport(server, result, "dry run");
                }
                source.sendSuccess(() -> Component.translatable(apply ? "rysquests.migrate.applied" : "rysquests.migrate.dry_run"), false);
            });
        });
        return 1;
    }

    private static int setProgress(CommandContext<CommandSourceStack> context, boolean completed) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        ResourceLocation id = ResourceLocationArgument.getId(context, "quest");
        Quest quest = BookHolder.current().book().quests().get(id);
        if (quest == null) {
            context.getSource().sendFailure(Component.translatable("rysquests.progress.unknown_quest", id.toString()));
            return 0;
        }
        ProgressService.setCompleted(player, quest, completed);
        return 1;
    }

    /** Parses in the background; the store is only touched on the server thread. */
    private static int importFtbqProgress(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        QuestBook book = BookHolder.current().book();
        Path dir = server.getWorldPath(LevelResource.ROOT).resolve("ftbquests");
        Path root = ImportedPack.root();
        Util.backgroundExecutor().execute(() -> {
            try {
                Map<UUID, Map<ResourceLocation, QuestProgress>> teams = FtbqProgress.read(dir, FtbqFiles.readIds(root), book);
                server.execute(() -> {
                    // ADR-65: only quests without a record here come over, so running it again loses nothing
                    ProgressStore store = ProgressStore.get(server);
                    works.repka.rysquests.integration.ftbq.FtbqMerge.Plan plan = works.repka.rysquests.integration.ftbq.FtbqMerge.plan(teams, store.allProgress());
                    if (!plan.empty()) {
                        works.repka.rysquests.progress.ProgressCopies.beforeMigration(server);
                        plan.additions().forEach(store::put);
                    }
                    ProgressService.invalidateAll();
                    server.getPlayerList().getPlayers().forEach(ProgressService::sendAll);
                    source.sendSuccess(() -> Component.translatable("rysquests.import.progress", plan.additions().size(), plan.added()), false);
                });
            } catch (IOException | RuntimeException e) {
                LOGGER.warn("FTB Quests progress import failed", e);
                server.execute(() -> source.sendFailure(Component.translatable("rysquests.import.failed", String.valueOf(e.getMessage()))));
            }
        });
        return 1;
    }

    /**
     * Converts in the background, then reloads so that the new pack is picked up.
     *
     * @param confirmed the author said to import beside a book that is there already
     */
    private static int importFtbq(CommandContext<CommandSourceStack> context, String namespace, boolean confirmed) {
        CommandSourceStack source = context.getSource();
        try {
            if (!confirmed && FtbqFiles.ownBook(ImportedPack.root(), BookHolder.current().book().quests().keySet())) {
                String command = "/rysquests import ftbq confirm" + (namespace.equals(DEFAULT_IMPORT_NAMESPACE) ? "" : " " + namespace);
                source.sendFailure(Component.translatable("rysquests.import.book_exists", command));
                return 0;
            }
        } catch (IOException e) {
            source.sendFailure(Component.translatable("rysquests.import.failed", String.valueOf(e.getMessage())));
            return 0;
        }
        FtbqImportService.run(source.getServer(), namespace, Set.of(), false, new FtbqImportService.Listener() {
            @Override
            public void progress(String phase, int done, int total) {
            }

            @Override
            public void failed(FtbqFiles.Failure failure, int chaptersRead, int chaptersTotal) {
                String where = failure.file().isEmpty() ? failure.reason()
                        : FtbqImportService.folderName() + "/" + failure.file() + ":" + failure.line() + ": " + failure.reason();
                source.sendFailure(Component.translatable("rysquests.import.failed", where));
            }

            @Override
            public void done(ImportReport report) {
                source.sendSuccess(() -> Component.translatable("rysquests.import.done", report.chapters(), report.quests(), report.hiddenQuests()), false);
            }
        });
        return 1;
    }

    /** Reads a book from {@code patchouli_books/} into the editor's folder, then reloads so that the guides appear. */
    private static int importPatchouli(CommandContext<CommandSourceStack> context, String namespace) {
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        String book = StringArgumentType.getString(context, "book");
        if (!PLAIN_NAME.matcher(book).matches() || !PLAIN_NAME.matcher(namespace).matches()) {
            source.sendFailure(Component.translatable("rysquests.import.failed", book));
            return 0;
        }
        Path folder = server.getServerDirectory().resolve("patchouli_books").resolve(book);
        Path root = EditorFolder.root();
        boolean createPack = !EditorFolder.servedByKubeJs();
        Util.backgroundExecutor().execute(() -> {
            try {
                PatchouliImporter.Result result = PatchouliImporter.convert(folder, book, namespace);
                EditorFiles.writeImported(root, namespace, result.files(), result.lang(), createPack);
                result.notes().forEach(note -> LOGGER.debug("Patchouli import: {}", note));
                server.execute(() -> {
                    source.sendSuccess(() -> Component.translatable("rysquests.import.patchouli", result.guides(), result.pages(), result.structures(), result.notes().size()), false);
                    server.getCommands().performPrefixedCommand(source, "reload");
                });
            } catch (IOException | RuntimeException e) {
                LOGGER.warn("Patchouli import failed", e);
                server.execute(() -> source.sendFailure(Component.translatable("rysquests.import.failed", String.valueOf(e.getMessage()))));
            }
        });
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        source.getServer().getCommands().performPrefixedCommand(source, "reload");
        return 1;
    }

    /** Tags are bound only after a reload ends, so they are checked here rather than by the loader. */
    private static int validate(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        BookHolder.Loaded loaded = BookHolder.current();
        Path file = server.getServerDirectory().resolve("logs").resolve(REPORT_FILE);
        // the mods with machines answer on the server's thread only
        List<Issue> builds = works.repka.rysquests.data.BuildCheck.issues(loaded.book(), works.repka.ryscore.builds.Builds.all());
        Util.backgroundExecutor().execute(() -> {
            List<Issue> issues = new ArrayList<>(loaded.report().issues());
            issues.addAll(builds);
            loaded.book().quests().values().forEach(quest -> checkTags(quest, issues));
            BookReport report = new BookReport(List.copyOf(issues));
            write(file, report);
            server.execute(() -> send(source, report, file));
        });
        return 1;
    }

    private static void checkTags(Quest quest, List<Issue> issues) {
        for (TaskDef task : quest.tasks()) {
            for (ItemRef ref : task.itemRefs()) {
                if (ref.tag() && isEmptyTag(ref)) {
                    issues.add(new Issue(Severity.WARNING, "empty_tag", quest.id().toString(), ref.toString()));
                }
            }
        }
    }

    private static boolean isEmptyTag(ItemRef ref) {
        return BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ref.id()))
                .map(tag -> tag.size() == 0)
                .orElse(true);
    }

    private static void write(Path file, BookReport report) {
        List<String> lines = new ArrayList<>();
        lines.add("errors: " + report.errors() + ", warnings: " + report.warnings());
        report.issues().forEach(issue -> lines.add(issue.toString()));
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Could not write {}", file, e);
        }
    }

    private static void send(CommandSourceStack source, BookReport report, Path file) {
        ChatFormatting color = report.errors() > 0 ? ChatFormatting.RED : ChatFormatting.GREEN;
        source.sendSuccess(() -> Component.translatable("rysquests.validate.summary", report.errors(), report.warnings()).withStyle(color), false);
        report.issues().stream().limit(ISSUES_IN_CHAT).forEach(issue -> source.sendSuccess(() -> Component.translatable(
                "rysquests.validate.issue." + issue.code(), issue.subject(), issue.detail())
                .withStyle(issue.severity() == Severity.ERROR ? ChatFormatting.RED : ChatFormatting.YELLOW), false));
        if (report.issues().size() > ISSUES_IN_CHAT) {
            source.sendSuccess(() -> Component.translatable("rysquests.validate.more", report.issues().size() - ISSUES_IN_CHAT, file.getFileName().toString()), false);
        }
    }
}
