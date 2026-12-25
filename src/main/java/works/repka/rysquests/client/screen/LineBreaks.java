package works.repka.rysquests.client.screen;

/** Where the words of a paragraph start a new line. Words with no space between them ("Ячейка истока" and its full stop) stay together. */
final class LineBreaks {
    private LineBreaks() {
    }

    /**
     * @param widths the words
     * @param gaps the space before each word when it does not start a line
     * @param glued whether a word follows the one before it with no space: a link and the full stop after it, a bracket and a link
     * @param width the line
     * @return for each word, whether it starts a new line; the first word never does
     */
    static boolean[] starts(float[] widths, float[] gaps, boolean[] glued, float width) {
        boolean[] starts = new boolean[widths.length];
        float cursor = 0;
        for (int i = 0; i < widths.length; i++) {
            if (i > 0 && cursor + gaps[i] + widths[i] > width) {
                starts[i] = true;
            } else if (i > 0 && !glued[i]) {
                float run = widths[i];
                for (int j = i + 1; j < widths.length && glued[j]; j++) {
                    run += gaps[j] + widths[j];
                }
                // a run longer than a whole line breaks where it must
                starts[i] = cursor + gaps[i] + run > width && run <= width;
            }
            cursor = i == 0 || starts[i] ? widths[i] : cursor + gaps[i] + widths[i];
        }
        return starts;
    }
}
