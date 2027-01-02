package works.repka.rysquests.client;

import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import works.repka.rysquests.client.integration.Ponders;
import works.repka.rysquests.client.integration.StepPointers;
import works.repka.rysquests.client.screen.BookScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.minecraft.commands.Commands;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.repka.rysquests.RYSQuests;
import works.repka.rysquests.client.hud.StickerBoard;
import works.repka.rysquests.client.input.QuestKeys;
import works.repka.rysquests.client.screen.BookScreen;
import works.repka.rysquests.network.ModNetwork;
import works.repka.ryscore.dock.DockButton;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/** Client-only entry point; never loaded on a dedicated server. */
@Mod(value = RYSQuests.MODID, dist = Dist.CLIENT)
public final class RYSQuestsClient {
    private static final Logger LOGGER = LoggerFactory.getLogger(RYSQuestsClient.class);

    public RYSQuestsClient(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        modBus.addListener(RYSQuestsClient::onClientSetup);
        modBus.addListener(QuestKeys::register);
        BookSettings.register();
        modBus.addListener(StickerBoard::register);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) -> {
            event.register(works.repka.rysquests.block.ModBlocks.RECEIVER_MENU.get(), works.repka.rysquests.client.screen.ReceiverScreen::new);
            event.register(works.repka.rysquests.block.ModBlocks.DISPENSER_MENU.get(), works.repka.rysquests.client.screen.DispenserScreen::new);
        });
        modBus.addListener((RegisterClientReloadListenersEvent event) -> event.registerReloadListener((ResourceManagerReloadListener) manager -> ClientAssets.applyLanguage()));
        ModNetwork.setClientBookHandler(ClientBook::receive);
        ModNetwork.setClientProgressHandler(ClientProgress::receive);
        ModNetwork.setClientPinnedHandler(ClientProgress::receivePinned);
        ModNetwork.setClientGuidePagesHandler(ClientProgress::receiveGuidePages);
        ModNetwork.setClientTeamInfoHandler(ClientProgress::receiveTeamInfo);
        ModNetwork.setClientStageLocksHandler(ClientProgress::receiveStageLocks);
        ModNetwork.setClientDevReportHandler(ClientDev::receive);
        ModNetwork.setClientAchievementHandler(ClientAchievements::receive);
        ModNetwork.setClientShopHandlers(ClientShop::receive, payload -> BookScreen.onShopResult(payload.ok(), payload.reason()));
        ModNetwork.setClientEditorResultHandler(payload -> BookScreen.onEditorResult(payload.ok(), payload.reason(), payload.args()));
        ModNetwork.setClientMessageHandler(ClientMessages::receive);
        ModNetwork.setClientBuildHandler(ClientBuildProgress::receive);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> ClientBuildProgress.tick());
        ModNetwork.setClientBlockNoticeHandler(works.repka.rysquests.client.screen.BlockStopNotice::show);
        ModNetwork.setClientLayoutBakeHandler(ClientLayout::onBakeRequest);
        works.repka.rysquests.client.canvas.MapLayouts.register();
        // The book in the recipe viewer's card of an item: the shop, rewards of quests and the chip of quests (RYSCore links).
        works.repka.rysquests.client.integration.BookLinks.register();
        // The goals of quests on the family's map and their labels in the world (RYSMap, step T3; RYSCore 1.13 map.MapApi).
        works.repka.rysquests.client.integration.QuestGoals.register();
        // The book for other mods of the family: open it, open it on a quest, the story's step (RYSCore 1.30 quest.QuestsApi).
        works.repka.rysquests.progress.QuestCounters.screen(new works.repka.rysquests.progress.QuestCounters.Screen() {
            @Override
            public boolean openBook() {
                BookScreen.open();
                return true;
            }

            @Override
            public boolean openQuest(ResourceLocation quest) {
                return BookScreen.openFor(quest);
            }

            @Override
            public ResourceLocation storyStep() {
                return ClientStory.step().map(works.repka.rysquests.data.Quest::id).orElse(null);
            }

            @Override
            public works.repka.ryscore.quest.QuestsApi.QuestRef questFor(ResourceLocation build) {
                return works.repka.rysquests.client.integration.BuildQuests.questFor(build);
            }

            @Override
            public works.repka.ryscore.quest.QuestsApi.StoryCard storyCard() {
                return ClientStory.step().map(quest -> new works.repka.ryscore.quest.QuestsApi.StoryCard(quest.id(),
                        net.minecraft.network.chat.Component.translatable(quest.title()), StickerBoard.onScreen(quest.id()), StepPointers.place(quest.id()))).orElse(null);
            }
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> StepPointers.tick());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.MouseButtonPressed.Pre event) -> {
            if (event.getScreen() instanceof net.minecraft.client.gui.screens.ChatScreen
                    && StickerBoard.click(works.repka.ryscore.ui.UiScale.fromGui(event.getMouseX()), works.repka.ryscore.ui.UiScale.fromGui(event.getMouseY()), event.getButton())) {
                event.setCanceled(true);
            }
        });
        ModNetwork.setClientImportHandlers(ClientImport::receiveProgress, ClientImport::receiveReport, ClientImport::receiveError);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> QuestKeys.tick());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> Ponders.tick());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> works.repka.rysquests.client.hud.QuestNotices.tick());
        NeoForge.EVENT_BUS.addListener(RYSQuestsClient::onClientCommands);
        NeoForge.EVENT_BUS.addListener(RYSQuestsClient::onSound);
        NeoForge.EVENT_BUS.addListener((ClientChatReceivedEvent.Player event) -> QuestLinks.onChat(event));
        NeoForge.EVENT_BUS.addListener((ClientChatReceivedEvent.System event) -> QuestLinks.onChat(event));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            ClientBook.clear();
            ClientProgress.clear();
            ClientBuildProgress.clear();
            works.repka.rysquests.client.hud.QuestNotices.clear();
            ClientShop.clear();
            ClientAchievements.clear();
            ClientMessages.clear();
            ClientLayout.clear();
            ClientImport.clear();
            StepPointers.clear();
            BookScreen.disconnected();
        });
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(RYSQuestsClient::registerDockButton);
        LOGGER.info("RYSQuests client setup complete");
    }

    /**
     * "Квесты" in the family's panel of buttons (RYSCore 1.9, plan section 4, pictures 01, 02, 02b). The mod sets up its button
     * itself, in the core's registry: the icon (a white texture the panel tints), the tile, and that it replaces FTB Quests' own
     * button. With the button in the registry the panel also hides our FTB sidebar button ({@code rysquests_book}), so a host such
     * as RYSIndex that replaces FTB's panel shows "Квесты" once and first. Without a host and with FTB Library our button stays in
     * FTB's own panel ({@code sidebar_buttons/book.json}); without FTB Library the panel stands left of the inventory.
     */
    private static void registerDockButton() {
        DockButton.builder("rysquests_book")
                .label(() -> Component.translatable("rysquests.dock.label"))
                .description(RYSQuestsClient::dockDescription)
                .tile(0xFFE9A83A)
                .texture(ResourceLocation.fromNamespaceAndPath(RYSQuests.MODID, "textures/gui/dock/book.png"))
                .key(QuestKeys.OPEN_BOOK)
                .order(0)
                .replacesFtb("ftbquests_quests")
                .action(BookScreen::open)
                .register();
    }

    /** The second line under "Квесты" (picture 01): only while the book is empty, and for an operator an invitation to build it. */
    private static Component dockDescription() {
        if (!ClientBook.received() || !ClientBook.current().quests().isEmpty()) {
            return Component.empty();
        }
        return Component.translatable(works.repka.rysquests.client.screen.BookRole.operator() ? "rysquests.dock.empty_operator" : "rysquests.dock.empty_player");
    }

    /** The FTB sidebar button runs this command: buttons there can only run commands or fire FTB's own events. */
    /** "Звук награды" off in the book's settings: the reward chime the server plays to the player stays silent. */
    private static void onSound(PlaySoundEvent event) {
        var sound = event.getSound();
        if (sound != null && !ClientConfig.REWARD_SOUND.get() && sound.getSource() == SoundSource.PLAYERS
                && SoundEvents.AMETHYST_BLOCK_CHIME.getLocation().equals(sound.getLocation())) {
            event.setSound(null);
        }
    }

    private static void onClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rysquests_book")
                .executes(context -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.execute(BookScreen::open);
                    return 1;
                })
                .then(Commands.literal("open").then(Commands.argument("quest", ResourceLocationArgument.id()).executes(context -> {
                    ResourceLocation quest = ResourceLocationArgument.getId(context, "quest");
                    Minecraft mc = Minecraft.getInstance();
                    mc.execute(() -> BookScreen.openAt(quest));
                    return 1;
                }))));
    }
}
