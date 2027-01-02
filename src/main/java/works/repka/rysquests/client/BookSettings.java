package works.repka.rysquests.client;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;
import works.repka.ryscore.settings.SettingsPage;
import works.repka.ryscore.settings.SettingsPages;
import works.repka.ryscore.settings.SettingsRow;
import works.repka.ryscore.settings.SettingsScreen;
import works.repka.ryscore.ui.Icons;
import works.repka.rysquests.RYSQuests;
import works.repka.rysquests.client.hud.StickerBoard;

/**
 * The book's page in the family's settings window (RYSCore 1.35). What is common to the family, the theme, the size, the notices
 * and the keys, lives on the core's own pages; the values stay in the book's client config.
 */
public final class BookSettings {
    public static final ResourceLocation PAGE = ResourceLocation.fromNamespaceAndPath(RYSQuests.MODID, "book");

    private BookSettings() {}

    private static Component t(String key) {
        return Component.translatable("rysquests.settings." + key);
    }

    private static SettingsRow<Boolean> toggle(String key, ModConfigSpec.BooleanValue value) {
        return SettingsRow.toggle(t(key), value, on -> set(value, on)).def(value.getDefault());
    }

    private static SettingsRow<Boolean> choice(String key, String no, String yes, ModConfigSpec.BooleanValue value) {
        return SettingsRow.choice(t(key), List.of(false, true), on -> t(on ? yes : no), value, on -> set(value, on)).def(value.getDefault());
    }

    private static void set(ModConfigSpec.BooleanValue value, boolean on) {
        value.set(on);
        value.save();
    }

    static void register() {
        Supplier<Boolean> story = () -> !ClientProgress.storyOff();
        SettingsPage.builder(PAGE).group(SettingsPage.Group.MODS).order(10).title(t("page")).subtitle(t("page_sub")).icon(Icons.Shape.BOOK)
                .section(t("window"), choice("opens", "opens_now", "opens_last", ClientConfig.OPEN_WHERE_CLOSED).note(t("opens_sub")))
                .section(t("pinned_part"),
                        toggle("pinned", ClientConfig.HUD_PINNED).note(t("pinned_sub")),
                        // Only a book with a story has something to lead through (ADR-69).
                        SettingsRow.toggle(t("story"), story, ClientStory::follow).def(true).note(t("story_sub")).visible(ClientStory::present),
                        toggle("collapsed", ClientConfig.HUD_COLLAPSED).note(t("collapsed_sub")),
                        choice("height", "height_top", "height_lower", ClientConfig.HUD_BELOW_LINES).note(t("height_sub")))
                .section(t("messages"),
                        toggle("toast", ClientConfig.COMPLETION_TOAST),
                        toggle("team_toasts", ClientConfig.TEAM_QUEST_TOASTS),
                        toggle("sound", ClientConfig.REWARD_SOUND))
                .related(t("corner"), StickerBoard::openLayout)
                .related(t("notices"), SettingsScreen.to(SettingsPages.SCREEN))
                .related(t("keys"), SettingsScreen.to(SettingsPages.KEYS))
                .register();
    }
}
