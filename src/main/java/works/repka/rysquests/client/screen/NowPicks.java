package works.repka.rysquests.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The rules of "Now" that need no game: which quests stand under "Можно делать", and saying a name on the page once. */
final class NowPicks {
    /** So many rows stand under "Можно делать" while the book has that many open quests: the column is never a bare link. */
    static final int NEAR_ROWS = 3;

    private NowPicks() {
    }

    /**
     * The rows of "Можно делать": what is open in the chapter of the next step, and when that is less than {@link #NEAR_ROWS} the
     * nearest open quests elsewhere.
     *
     * @param here open quests of the chapter, in the book's order
     * @param rest the other open quests, nearest first: each list whole before the next one
     */
    @SafeVarargs
    static <T> List<T> rows(List<T> here, int most, List<T>... rest) {
        List<T> rows = new ArrayList<>(here.subList(0, Math.min(most, here.size())));
        for (List<T> list : rest) {
            for (T quest : list) {
                if (rows.size() >= Math.min(NEAR_ROWS, most)) {
                    return rows;
                }
                if (!rows.contains(quest)) {
                    rows.add(quest);
                }
            }
        }
        return rows;
    }

    /** The chapter's name beside a quest, or "" when the quest is called the same: the chapter "Андезит" opens with the quest "Андезит". */
    static String chapterBeside(String chapter, String quest) {
        return chapter.strip().equalsIgnoreCase(quest.strip()) ? "" : chapter;
    }

    /** The parts that say something, with dots between them. */
    static String line(String... parts) {
        return Stream.of(parts).filter(part -> !part.isBlank()).collect(Collectors.joining(" · "));
    }
}
