package works.repka.rysquests.client.canvas;

/** Where a chapter's number goes when the plate of an epoch already stands on its place. */
final class NumberSpot {
    private static final float STEP = 7;
    private static final int RINGS = 8;

    /** Something about a point of the canvas. */
    interface At {
        boolean test(float x, float y);
    }

    private NumberSpot() {
    }

    /** The place itself when it is free, else the nearest free one inside the chapter; null when there is none close by. */
    static float[] near(float x, float y, At free, At inside) {
        if (free.test(x, y)) {
            return new float[] {x, y};
        }
        for (int ring = 1; ring <= RINGS; ring++) {
            for (int i = 0; i < 16; i++) {
                double angle = Math.PI * 2 * i / 16;
                float px = x + (float) (Math.cos(angle) * STEP * ring);
                float py = y + (float) (Math.sin(angle) * STEP * ring);
                if (inside.test(px, py) && free.test(px, py)) {
                    return new float[] {px, py};
                }
            }
        }
        return null;
    }
}
