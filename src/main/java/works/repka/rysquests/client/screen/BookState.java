package works.repka.rysquests.client.screen;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import works.repka.rysquests.client.ClientBook;
import works.repka.rysquests.client.ClientProgress;
import net.neoforged.neoforge.network.PacketDistributor;
import works.repka.rysquests.data.BookMeta;
import works.repka.rysquests.data.Chapter;
import works.repka.rysquests.data.Guide;
import works.repka.rysquests.data.GuideRef;
import works.repka.rysquests.data.Quest;
import works.repka.rysquests.data.PagesSection;
import works.repka.rysquests.data.QuestBook;
import works.repka.rysquests.data.SectionDef;
import works.repka.rysquests.data.ViewMode;
import works.repka.rysquests.network.QuestActionPayload;
import works.repka.rysquests.progress.QuestLogic;
import works.repka.rysquests.progress.QuestStatus;

/** What the book shows. Static, so that it survives closing the book and coming back from the recipe window. */
final class BookState {
    @Nullable
    static ResourceLocation chapter;
    /** The chapter {@link #ensureChapter} chose by itself: until the player opens one, it follows the current step. */
    @Nullable
    private static ResourceLocation followed;
    @Nullable
    static ResourceLocation quest;
    /** The open view of the story: {@link ViewMode#HOME} is "Now", {@link ViewMode#MAP} and {@link ViewMode#LIST} are the "Map" tab. */
    @Nullable
    static ViewMode view;
    /** Map or list: what the "Map" tab shows when it is opened again. */
    static ViewMode mapMode = ViewMode.MAP;
    static String search = "";
    /** The open section of the book, or null for the first one. */
    @Nullable
    static String section;
    /** The guide selected in the library, or open. */
    @Nullable
    static ResourceLocation guide;
    /** The open page of {@link #guide}, or -1 for the library. */
    static int guidePage = -1;
    /** The search, the filter chip and the order of the section on screen. */
    static String sectionSearch = "";
    static String sectionCategory = "";
    static boolean sectionByName;
    /** The open page of each section on the pages template. */
    static final Map<ResourceLocation, Integer> SECTION_PAGES = new HashMap<>();
    static final Map<ResourceLocation, MatrixPick> MATRIX_PICKS = new HashMap<>();
    static final Map<ResourceLocation, String> CARD_PICKS = new HashMap<>();

    /** The selected cell of a matrix and the way chosen in it. */
    record MatrixPick(String row, String column, int way) {
    }
    static boolean showDone;
    static boolean showRest;
    /** Picks of choice rewards by reward index, for the selected quest. */
    static final Map<Integer, Integer> PICKS = new HashMap<>();
    /** When the claim button last asked for a pick: the options blink for a moment after it. */
    static long pickNudge;
    static final Set<String> REVEALED = new HashSet<>();

    private BookState() {
    }

    // --- history: where the player came from, for Backspace and the back button ---

    /** Everything that makes a place in the book: what Backspace returns to. */
    record Place(String section, @Nullable ViewMode view, @Nullable ResourceLocation chapter, @Nullable ResourceLocation quest,
            @Nullable ResourceLocation guide, int guidePage, int sectionPage) {
    }

    private static final int HISTORY_LIMIT = 64;
    private static final java.util.ArrayDeque<Place> HISTORY = new java.util.ArrayDeque<>();
    @Nullable
    private static Place last;
    /** Set by {@link #back()}: the next frame settles the restored place and is not a step of its own. */
    private static boolean restoring;

    private static Place here() {
        String current = currentSection();
        ResourceLocation pages = customSection() instanceof PagesSection shown ? shown.id() : null;
        return new Place(current, view, chapter, quest, guide, guidePage, pages == null ? -1 : SECTION_PAGES.getOrDefault(pages, 0));
    }

    /**
     * Called at the end of every frame, after the views have settled what they show: a place that differs from the last one
     * means the player went somewhere, and the last one is history.
     */
    static void track() {
        Place now = here();
        if (restoring) {
            restoring = false;
        } else if (last != null && !now.equals(last)) {
            HISTORY.push(last);
            while (HISTORY.size() > HISTORY_LIMIT) {
                HISTORY.removeLast();
            }
        }
        last = now;
    }

    static boolean canGoBack() {
        return !HISTORY.isEmpty();
    }

    /** Returns to the place before the current one. @return false when there is nowhere to go */
    static boolean back() {
        Place previous = HISTORY.poll();
        if (previous == null) {
            return false;
        }
        if (previous.quest() != null && !previous.quest().equals(quest)) {
            PICKS.clear();
        }
        section = previous.section();
        view = previous.view();
        chapter = previous.chapter();
        quest = previous.quest();
        guide = previous.guide();
        guidePage = previous.guidePage();
        if (previous.sectionPage() >= 0 && ResourceLocation.tryParse(previous.section()) != null) {
            SECTION_PAGES.put(ResourceLocation.parse(previous.section()), previous.sectionPage());
        }
        restoring = true;
        return true;
    }

    static void select(Quest selected) {
        if (!selected.id().equals(quest)) {
            PICKS.clear();
        }
        quest = selected.id();
        section = Chapter.STORY;
        selected.chapter().ifPresent(id -> chapter = id);
        followed = null;
    }

    /** The sections with something to show, in book order: built-in ones first, then the author's own tabs. */
    static List<String> sections() {
        QuestBook book = ClientBook.current();
        List<String> all = new java.util.ArrayList<>(List.of(Chapter.STORY, BookMeta.GUIDES, BookMeta.SHOP, BookMeta.ACHIEVEMENTS));
        book.sections().keySet().forEach(id -> all.add(id.toString()));
        return all.stream().filter(id -> hasContent(book, id)).toList();
    }

    private static boolean hasContent(QuestBook book, String id) {
        if (!BookTabs.allowed(book, id)) {
            return false;
        }
        return switch (id) {
            case Chapter.STORY -> book.chapters().values().stream().anyMatch(chapter -> chapter.isStory() && !chapter.hidden());
            case BookMeta.GUIDES -> !book.guides().isEmpty();
            case BookMeta.SHOP -> !book.offers().isEmpty();
            case BookMeta.ACHIEVEMENTS -> !book.achievements().isEmpty();
            default -> ResourceLocation.tryParse(id) != null && BookTabs.authorSections(book).stream().anyMatch(section -> section.id().toString().equals(id));
        };
    }

    static String currentSection() {
        QuestBook book = ClientBook.current();
        // A section that is not listed can still be open: a card's page leads to one.
        if (section != null && (hasContent(book, section) || ResourceLocation.tryParse(section) != null && book.sections().containsKey(ResourceLocation.parse(section)))) {
            return section;
        }
        List<String> sections = sections();
        return sections.isEmpty() ? Chapter.STORY : sections.getFirst();
    }

    /** The unsaved section the editor shows through the player's eyes. */
    @Nullable
    static SectionDef previewSection;

    /** The custom section on screen, or null in the story and the guides. */
    @Nullable
    static SectionDef customSection() {
        if (previewSection != null) {
            return previewSection;
        }
        String current = currentSection();
        ResourceLocation id = current.equals(Chapter.STORY) || current.equals(BookMeta.GUIDES) || current.equals(BookMeta.SHOP) || current.equals(BookMeta.ACHIEVEMENTS) ? null : ResourceLocation.tryParse(current);
        return id == null ? null : ClientBook.current().sections().get(id);
    }

    static boolean inShop() {
        return currentSection().equals(BookMeta.SHOP);
    }

    static boolean inAchievements() {
        return currentSection().equals(BookMeta.ACHIEVEMENTS);
    }

    static boolean inStory() {
        return currentSection().equals(Chapter.STORY);
    }

    static boolean inGuides() {
        return currentSection().equals(BookMeta.GUIDES);
    }

    static void openSection(String id) {
        section = id;
        guidePage = -1;
        sectionSearch = "";
        sectionCategory = "";
    }

    static void openLibrary() {
        openSection(BookMeta.GUIDES);
    }

    /** Opens a page. Opening it is what counts as reading it. */
    static void openGuide(Guide target, int page) {
        section = BookMeta.GUIDES;
        guide = target.id();
        guidePage = page;
        if (page >= 0 && page < target.pages().size() && !ClientProgress.isRead(target, target.pages().get(page))) {
            PacketDistributor.sendToServer(new QuestActionPayload(QuestActionPayload.READ_GUIDE_PAGE, target.id(), page, List.of()));
        }
    }

    /** Follows a link to a guide. A closed guide only gets selected in the library, which says why it is closed. */
    static void openRef(GuideRef ref) {
        Guide target = ClientBook.current().guides().get(ref.guide());
        if (target == null) {
            if (ClientBook.current().sections().get(ref.guide()) instanceof PagesSection pages) {
                openSection(pages.id().toString());
                SECTION_PAGES.put(pages.id(), Math.max(0, ref.page().map(pages.asGuide()::pageIndex).orElse(0)));
            }
            return;
        }
        if (ClientProgress.isGuideLocked(target.id())) {
            guide = target.id();
            openLibrary();
            return;
        }
        openGuide(target, ref.page().map(target::pageIndex).filter(index -> index >= 0).orElse(firstUnread(target)));
    }

    static int firstUnread(Guide target) {
        for (int i = 0; i < target.pages().size(); i++) {
            if (!ClientProgress.isRead(target, target.pages().get(i))) {
                return i;
            }
        }
        return 0;
    }

    /**
     * Keeps the open chapter one the book shows. When it is gone or was never set, it is the chapter of the current step, where the
     * map says "you are here", and it moves on with the step until the player opens a chapter; a list on screen is not turned.
     */
    static void ensureChapter() {
        var open = chapter == null ? null : ClientBook.current().chapters().get(chapter);
        if (!keeps(open != null && open.isStory(), chapter, followed, view == ViewMode.LIST)) {
            ResourceLocation before = chapter;
            Quest step = CurrentStep.quest();
            chapter = startChapter(step == null ? null : step.chapter().orElse(null), BookData.chapters().stream().map(Chapter::id).toList());
            followed = chapter;
            if (last != null && !java.util.Objects.equals(before, chapter)) {
                // the book moved by itself: not a step for Backspace
                last = null;
            }
        }
    }

    /** Whether the open chapter stays: the player's own, or the book's while its list is on screen. */
    static boolean keeps(boolean shown, @Nullable ResourceLocation open, @Nullable ResourceLocation followed, boolean listOpen) {
        return shown && (listOpen || !open.equals(followed));
    }

    /** The chapter to start with: the current step's when the book shows it, else the first one. */
    @Nullable
    static ResourceLocation startChapter(@Nullable ResourceLocation step, List<ResourceLocation> chapters) {
        return step != null && chapters.contains(step) ? step : chapters.isEmpty() ? null : chapters.getFirst();
    }

    static void openChapter(ResourceLocation id) {
        chapter = id;
        followed = null;
        showDone = false;
        showRest = false;
    }

    /**
     * The open view of the story. The flow, the timeline and the dev view are gone (plan, section 8): a book or chapter that still
     * names one as its default opens on "Now".
     */
    static ViewMode currentView() {
        ViewMode chosen = view;
        if (chosen == null) {
            var open = chapter == null ? null : ClientBook.current().chapters().get(chapter);
            chosen = open == null ? ClientBook.current().meta().defaultView() : open.defaultView().orElse(ClientBook.current().meta().defaultView());
        }
        ViewMode shown = switch (chosen) {
            case MAP, LIST -> chosen;
            default -> ViewMode.HOME;
        };
        if (shown == ViewMode.MAP || shown == ViewMode.LIST) {
            mapMode = shown;
        }
        return shown;
    }

    static QuestStatus status(Quest target) {
        QuestStatus status = QuestLogic.status(target, ClientProgress::get);
        boolean open = status == QuestStatus.AVAILABLE || status == QuestStatus.IN_PROGRESS;
        return open && ClientProgress.isStageLocked(target.id()) ? QuestStatus.LOCKED : status;
    }
}
