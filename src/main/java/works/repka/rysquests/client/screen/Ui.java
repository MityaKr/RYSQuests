package works.repka.rysquests.client.screen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import works.repka.rysquests.client.integration.Recipes;
import works.repka.rysquests.data.BookMeta;
import works.repka.ryscore.theme.Theme;
import works.repka.ryscore.theme.ThemeManager;
import works.repka.ryscore.ui.Draw;
import works.repka.ryscore.ui.Icons;
import works.repka.ryscore.ui.Kit;
import works.repka.ryscore.ui.Numbers;
import works.repka.ryscore.ui.Type;

/**
 * One frame of drawing. Every position and size here is in mockup pixels, so that numbers can be copied from the
 * mockups in {@code design/}: at GUI scale 2 one mockup pixel is one screen pixel.
 */
public final class Ui {
    public static final Type.Weight REGULAR = Type.Weight.REGULAR;
    public static final Type.Weight MEDIUM = Type.Weight.MEDIUM;
    public static final Type.Weight SEMIBOLD = Type.Weight.SEMIBOLD;
    /** Headings: Space Grotesk where it has the glyphs. */
    public static final Type.Weight DISPLAY = Type.Weight.DISPLAY;

    private static final float PER_GUI = 2f;
    private static final float SQUARE = 0.02f;
    private static final float CAPS_PX = 11f;
    private static final float CAPS_TRACKING = 0.88f;
    /** The side of the "i" that holds an explanation, as in the windows of RYSCore and RYSIndex. */
    private static final float INFO = 14;
    private static final int ITEM_PX = 32;
    private static final int ABOVE_ITEMS = 250;
    private static final float TAB_PX = 12f;
    private static final float TAB_PAD_UNITS = 8f;
    private static final float TAB_GAP_UNITS = 2f;

    record Hit(int x, int y, int w, int h, Runnable action) {
    }

    enum Style {
        ACCENT, PLAIN, FLAT
    }

    final GuiGraphics g;
    public final Theme theme = ThemeManager.get();
    final Font font = Minecraft.getInstance().font;
    final int mouseX;
    final int mouseY;
    final List<Hit> hits;
    final List<Hit> rightHits;
    final Kit.Hits kitHits;
    @Nullable
    ItemStack hoveredStack;
    @Nullable
    Component hoveredText;
    /** A line under the game's tooltip of {@link #hoveredStack}: the chance of a random reward. */
    @Nullable
    Component hoveredNote;
    /** Where items with a tooltip and the recipe keys were drawn this frame: x, y, w, h and 1 for hover only, 2 in a text (autotest). */
    final List<float[]> itemSpots = new java.util.ArrayList<>();
    /** Set while the rail of sections touches the window's left edge: the columns beside it have square corners there. */
    boolean squareLeft;
    private final ArrayDeque<int[]> clipStack = new ArrayDeque<>();
    private int clipLeft = Integer.MIN_VALUE;
    private int clipTop = Integer.MIN_VALUE;
    private int clipRight = Integer.MAX_VALUE;
    private int clipBottom = Integer.MAX_VALUE;

    /** The pose at the start of the frame, inverted: what is drawn under a later transform, as the zoomed map, is mapped back with it. */
    private final org.joml.Matrix4f frameInverse;

    public Ui(GuiGraphics g, int guiMouseX, int guiMouseY, List<Hit> hits, List<Hit> rightHits, Kit.Hits kitHits) {
        this.g = g;
        this.frameInverse = new org.joml.Matrix4f(g.pose().last().pose()).invert();
        this.mouseX = Math.round(guiMouseX * PER_GUI);
        this.mouseY = Math.round(guiMouseY * PER_GUI);
        this.hits = hits;
        this.rightHits = rightHits;
        this.kitHits = kitHits;
    }

    // --- colors ---

    public int c(String token) {
        return theme.c(token);
    }

    int mix(String from, String to, float t) {
        return Draw.mix(c(from), c(to), t);
    }

    /** #181a21: the navigation rail and the bottom bar. */
    int railBg() {
        return mix("sidebar.bg", "panel.bg", 0.3f);
    }

    /** #191c24: the chapter column. */
    int columnBg() {
        return mix("sidebar.bg", "panel.bg", 0.5f);
    }

    /** #15171e: under the map. */
    int mapBg() {
        return mix("sidebar.bg", "slot.bg", 0.25f);
    }

    /** #1e2029: the window and task rows of the flow. */
    int flowBg() {
        return mix("panel.bg", "card.bg", 0.5f);
    }

    /** #2e3340: borders of the flow. */
    int flowBorder() {
        return mix("panel.border", "card.border", 0.25f);
    }

    /** #262a35: the current quest in the flow. */
    int currentBg() {
        return mix("card.bg", "card.border", 0.3f);
    }

    /** #3a3320 and #4a3f20: a border that hints at the accent. */
    int warmBorder(float t) {
        return mix("slot.bg", "accent", t);
    }

    /** #2f6b3f: a finished quest. */
    public int doneBorder() {
        return mix("slot.have.border", "slot.bg", 0.15f);
    }

    /** #3a3f4d: a dependency that is still closed. */
    int idleLine() {
        return mix("card.border", "text.dim", 0.1f);
    }

    /** #f2f3f7: names in lists. */
    public int nameFg() {
        return mix("text.primary", "text.body", 0.3f);
    }

    /** #d7dbe6: quest text in the reading column. */
    int readingFg() {
        return mix("text.body", "button.fg", 0.5f);
    }

    // --- clipping and input ---

    /** Clips drawing, hover and clicks alike: what is cut off, like a quest panned under the chapter column, cannot be clicked. */
    void clip(int x, int y, int w, int h) {
        Draw.scissor(g, Math.floorDiv(x, 2), Math.floorDiv(y, 2), Math.floorDiv(x + w + 1, 2), Math.floorDiv(y + h + 1, 2));
        clipStack.push(new int[] {clipLeft, clipTop, clipRight, clipBottom});
        // The game's scissor stack intersects a nested clip with the one around it; hits and hover follow the same rule.
        clipLeft = Math.max(x, clipLeft);
        clipTop = Math.max(y, clipTop);
        clipRight = Math.max(clipLeft, Math.min(x + w, clipRight));
        clipBottom = Math.max(clipTop, Math.min(y + h, clipBottom));
    }

    void unclip() {
        g.disableScissor();
        int[] previous = clipStack.pop();
        clipLeft = previous[0];
        clipTop = previous[1];
        clipRight = previous[2];
        clipBottom = previous[3];
    }

    /** Runs drawing code only to learn its result: nothing shows and nothing becomes clickable. */
    int measure(IntSupplier layout) {
        clip(0, 0, 0, 0);
        int result = layout.getAsInt();
        unclip();
        return result;
    }

    boolean over(float x, float y, float w, float h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h
                && mouseX >= clipLeft && mouseX < clipRight && mouseY >= clipTop && mouseY < clipBottom;
    }

    /** Whether a row reaches into the current clip at all: long texts skip what is scrolled away. */
    boolean rowVisible(float y, float h) {
        return y + h > clipTop && y < clipBottom;
    }

    void hit(float x, float y, float w, float h, Runnable action) {
        add(hits, x, y, w, h, action);
    }

    void rightHit(float x, float y, float w, float h, Runnable action) {
        add(rightHits, x, y, w, h, action);
    }

    private void add(List<Hit> list, float x, float y, float w, float h, Runnable action) {
        int left = Math.max(Math.round(x), clipLeft);
        int right = Math.min(Math.round(x + w), clipRight);
        int top = Math.max(Math.round(y), clipTop);
        int bottom = Math.min(Math.round(y + h), clipBottom);
        if (bottom > top && right > left) {
            list.add(new Hit(left, top, right - left, bottom - top, action));
        }
    }

    /** A tooltip for a rectangle given where it is drawn, under any transform since the frame began (the map's zoom). */
    void tooltipIfOver(float x, float y, float w, float h, Component text) {
        if (overDrawn(x, y, w, h)) {
            hoveredText = text;
        }
    }

    /** {@link #over} for a rectangle in the coordinates of the current pose rather than the frame's. */
    boolean overDrawn(float x, float y, float w, float h) {
        org.joml.Matrix4f toFrame = new org.joml.Matrix4f(frameInverse).mul(g.pose().last().pose());
        if ((toFrame.properties() & org.joml.Matrix4fc.PROPERTY_IDENTITY) != 0 || toFrame.equals(new org.joml.Matrix4f(), 1e-5f)) {
            return over(x, y, w, h);
        }
        org.joml.Vector3f a = toFrame.transformPosition(x / PER_GUI, y / PER_GUI, 0, new org.joml.Vector3f());
        org.joml.Vector3f b = toFrame.transformPosition((x + w) / PER_GUI, (y + h) / PER_GUI, 0, new org.joml.Vector3f());
        return over(Math.min(a.x, b.x) * PER_GUI, Math.min(a.y, b.y) * PER_GUI, Math.abs(b.x - a.x) * PER_GUI, Math.abs(b.y - a.y) * PER_GUI);
    }

    // --- shapes ---

    private float radius(float r) {
        return theme.beveled() ? SQUARE : Math.max(SQUARE, r / PER_GUI);
    }

    public void fill(float x, float y, float w, float h, float r, int color) {
        Draw.round(g, x / PER_GUI, y / PER_GUI, w / PER_GUI, h / PER_GUI, radius(r), color);
    }

    public void rect(float x, float y, float w, float h, int color) {
        Draw.round(g, x / PER_GUI, y / PER_GUI, w / PER_GUI, h / PER_GUI, SQUARE, color);
    }

    /** A fill rounded only at the named corners: columns that touch the window's edge. */
    void fillCorners(float x, float y, float w, float h, float r, int color, boolean topLeft, boolean topRight, boolean bottomRight, boolean bottomLeft) {
        fill(x, y, w, h, r, color);
        if (squareLeft) {
            topLeft = false;
            bottomLeft = false;
        }
        if (!topLeft) {
            rect(x, y, r, r, color);
        }
        if (!topRight) {
            rect(x + w - r, y, r, r, color);
        }
        if (!bottomRight) {
            rect(x + w - r, y + h - r, r, r, color);
        }
        if (!bottomLeft) {
            rect(x, y + h - r, r, r, color);
        }
    }

    void stroke(float x, float y, float w, float h, float r, int color) {
        Draw.roundBorder(g, x / PER_GUI, y / PER_GUI, w / PER_GUI, h / PER_GUI, radius(r), color, 0.5f);
    }

    /** A border two mockup pixels thick. */
    void strokeBold(float x, float y, float w, float h, float r, int color) {
        Draw.roundBorder(g, x / PER_GUI, y / PER_GUI, w / PER_GUI, h / PER_GUI, radius(r), color, 1f);
    }

    public void box(float x, float y, float w, float h, float r, int fill, int border) {
        fill(x, y, w, h, r, fill);
        stroke(x, y, w, h, r, border);
    }

    /**
     * A card, a row of a list, a task: the theme's raised face (with a bevel in vanilla, picture 45), and when selected the theme's
     * frame of the selected (a white frame in vanilla, a light border elsewhere), never the accent.
     */
    void card(float x, float y, float w, float h, float r, boolean selected) {
        card(x, y, w, h, r, selected, c("panel.border"));
    }

    /** {@link #card} with its own border when not selected (a hovered card, a card of another weight). */
    void card(float x, float y, float w, float h, float r, boolean selected, int border) {
        if (theme.beveled()) {
            theme.raised(g, x / PER_GUI, y / PER_GUI, w / PER_GUI, h / PER_GUI, 0);
            if (selected) {
                theme.selected(g, x / PER_GUI, y / PER_GUI, w / PER_GUI, h / PER_GUI, 0);
            }
            return;
        }
        box(x, y, w, h, r, c(selected ? "tab.active.bg" : "card.bg"), selected ? c("text.secondary") : border);
    }

    /** Text typed into a field: light on vanilla's black field, the page's text elsewhere. */
    int inputText(String token) {
        return theme.beveled() ? c("input.fg") : c(token);
    }

    /** The face of a small button (map tools, crumbs): vanilla's bevel, a box elsewhere. */
    void face(float x, float y, float w, float h, float r, int fill, int border) {
        if (theme.beveled()) {
            Draw.bevel(g, x / PER_GUI, y / PER_GUI, w / PER_GUI, h / PER_GUI, fill, Draw.mix(fill, 0xFFFFFFFF, 0.55f), c("button.border"), 1, false);
            return;
        }
        box(x, y, w, h, r, fill, border);
    }

    /** The plate under an item: sunk into the card in vanilla, a dark slot with its border elsewhere. */
    void plate(float x, float y, float w, float h, float r) {
        if (theme.beveled()) {
            Draw.bevel(g, x / PER_GUI, y / PER_GUI, w / PER_GUI, h / PER_GUI, c("slot.bg"), c("slot.bevel.dark"), c("slot.bevel.light"), 1, false);
            return;
        }
        box(x, y, w, h, r, c("slot.bg"), c("slot.border"));
    }

    /** A chip or a segment that is on: pressed in vanilla, on its light plate elsewhere. @return the colour of its text */
    int pressed(float x, float y, float w, float h, float r) {
        theme.pressed(g, x / PER_GUI, y / PER_GUI, w / PER_GUI, h / PER_GUI, radius(r));
        return theme.pressedFg();
    }

    /** The round "i" beside a tip, {@code size} mockup pixels across (14 in the mockups). */
    void info(float x, float y, float size, int color) {
        Draw.info(g, x / PER_GUI, y / PER_GUI, size / PER_GUI, color);
    }

    public void shadow(float x, float y, float w, float h, float r, float strength) {
        Draw.shadow(g, x / PER_GUI, y / PER_GUI, w / PER_GUI, h / PER_GUI, r / PER_GUI, strength);
    }

    /** A circle stays round in every theme, vanilla too: coins, medals, rings, dots (picture 45). */
    public void circle(float x, float y, float size, int color) {
        Draw.round(g, x / PER_GUI, y / PER_GUI, size / PER_GUI, size / PER_GUI, Math.max(SQUARE, size / 2f / PER_GUI), color);
    }

    /** A ring drawn as one shape, so that it stays even at any GUI scale: two stacked circles round apart. */
    void ring(float x, float y, float size, float stroke, int color) {
        Draw.roundBorder(g, x / PER_GUI, y / PER_GUI, size / PER_GUI, size / PER_GUI, Math.max(SQUARE, size / 2f / PER_GUI), color, stroke / PER_GUI);
    }

    public void bar(float x, float y, float w, float h, float r, float ratio, int color) {
        fill(x, y, w, h, r, c("slot.bg"));
        if (ratio > 0) {
            fill(x, y, w * Math.min(1f, ratio), h, r, color);
        }
    }

    /** A dashed frame. Its line is never thinner than a screen pixel, or a zoomed out map loses dashes where they fall between pixels. */
    void dashed(float x, float y, float w, float h, int color) {
        final int on = 4;
        final int step = 8;
        float t = Math.max(1f, PER_GUI / (float) Draw.scale(g));
        for (int i = 0; i < w; i += step) {
            dash(x + i, y, Math.min(on, w - i), t, color);
            dash(x + i, y + h - t, Math.min(on, w - i), t, color);
        }
        for (int i = 0; i < h; i += step) {
            dash(x, y + i, t, Math.min(on, h - i), color);
            dash(x + w - t, y + i, t, Math.min(on, h - i), color);
        }
    }

    /** A filled rectangle at exact coordinates, without the rounding to whole GUI units that {@link #rect} does. */
    private void dash(float x, float y, float w, float h, int color) {
        g.pose().pushPose();
        g.pose().translate(x / PER_GUI, y / PER_GUI, 0);
        g.pose().scale(w / PER_GUI, h / PER_GUI, 1f);
        g.fill(0, 0, 1, 1, color);
        g.pose().popPose();
    }

    void iconRotated(Icons.Shape shape, float x, float y, float size, float degrees, int color) {
        Icons.drawRotated(g, shape, x / PER_GUI, y / PER_GUI, size / PER_GUI, degrees, color);
    }

    public void icon(Icons.Shape shape, float x, float y, float size, int color) {
        Icons.draw(g, shape, x / PER_GUI, y / PER_GUI, size / PER_GUI, color);
    }

    private void segment(float x1, float y1, float x2, float y2, float thick, int color) {
        int steps = Math.max(1, Math.round(Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1))));
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            rect(x1 + (x2 - x1) * t - thick / 2, y1 + (y2 - y1) * t - thick / 2, thick, thick, color);
        }
    }

    /** A check mark filling the given square. */
    public void check(float x, float y, float size, int color) {
        float thick = Math.max(1f, size / 7f);
        float midX = x + size * 0.4f;
        float midY = y + size * 0.78f;
        segment(x + size * 0.12f, y + size * 0.5f, midX, midY, thick, color);
        segment(midX, midY, x + size * 0.88f, y + size * 0.2f, thick, color);
    }

    /** A padlock of the given height, its width three quarters of that. */
    void lock(float x, float y, float size, int color) {
        float w = size * 0.75f;
        float bodyY = y + size * 0.42f;
        stroke(x + w * 0.18f, y, w * 0.64f, size * 0.7f, w * 0.32f, color);
        fill(x, bodyY, w, size - size * 0.42f, 1.5f, color);
    }

    /** The line icon of a section of the book, the mockup's 24 unit drawing at any size. */
    void sectionIcon(String section, float x, float y, float size, int color) {
        float k = size / 24f;
        float thick = Math.max(1f, 2 * k);
        if (BookMeta.ACHIEVEMENTS.equals(section)) {
            icon(Icons.Shape.STAR, x + 2 * k, y + 2 * k, 20 * k, color);
        } else if (BookMeta.SHOP.equals(section)) {
            segment(x + 6 * k, y + 8 * k, x + 18 * k, y + 8 * k, thick, color);
            segment(x + 18 * k, y + 8 * k, x + 19 * k, y + 20 * k, thick, color);
            segment(x + 19 * k, y + 20 * k, x + 5 * k, y + 20 * k, thick, color);
            segment(x + 5 * k, y + 20 * k, x + 6 * k, y + 8 * k, thick, color);
            arc(x + 12 * k, y + 6 * k, 3 * k, 180, 360, thick, color);
            segment(x + 9 * k, y + 8 * k, x + 9 * k, y + 6 * k, thick, color);
            segment(x + 15 * k, y + 8 * k, x + 15 * k, y + 6 * k, thick, color);
        } else if (BookMeta.GUIDES.equals(section)) {
            segment(x + 5 * k, y + 4 * k, x + 16 * k, y + 4 * k, thick, color);
            arc(x + 16 * k, y + 7 * k, 3 * k, -90, 0, thick, color);
            segment(x + 19 * k, y + 7 * k, x + 19 * k, y + 20 * k, thick, color);
            segment(x + 19 * k, y + 20 * k, x + 8 * k, y + 20 * k, thick, color);
            arc(x + 8 * k, y + 17 * k, 3 * k, 90, 270, thick, color);
            segment(x + 5 * k, y + 17 * k, x + 5 * k, y + 4 * k, thick, color);
            segment(x + 8 * k, y + 14 * k, x + 19 * k, y + 14 * k, thick, color);
        } else {
            float cx = x + 12 * k;
            float cy = y + 12 * k;
            float r = 9 * k;
            segment(cx, cy - r, cx + r, cy, thick, color);
            segment(cx + r, cy, cx, cy + r, thick, color);
            segment(cx, cy + r, cx - r, cy, thick, color);
            segment(cx - r, cy, cx, cy - r, thick, color);
        }
    }

    private void arc(float cx, float cy, float r, float from, float to, float thick, int color) {
        int steps = 8;
        for (int i = 0; i < steps; i++) {
            double a = Math.toRadians(from + (to - from) * i / steps);
            double b = Math.toRadians(from + (to - from) * (i + 1) / steps);
            segment(cx + r * (float) Math.cos(a), cy + r * (float) Math.sin(a), cx + r * (float) Math.cos(b), cy + r * (float) Math.sin(b), thick, color);
        }
    }

    /** A picture from the resources, stretched to the given size. */
    void image(ResourceLocation texture, float x, float y, float w, float h, int textureW, int textureH) {
        g.pose().pushPose();
        g.pose().translate(x / PER_GUI, y / PER_GUI, 0);
        g.pose().scale(w / PER_GUI / textureW, h / PER_GUI / textureH, 1);
        g.blit(texture, 0, 0, 0f, 0f, textureW, textureH, textureW, textureH);
        g.pose().popPose();
    }

    /** The mod's mark: the mockup's 56 unit drawing at any size. */
    void logo(float x, float y, float size) {
        float k = size / 56f;
        fill(x + 6 * k, y + 6 * k, 44 * k, 44 * k, 8 * k, c("slot.bg"));
        stroke(x + 6 * k, y + 6 * k, 44 * k, 44 * k, 8 * k, c("card.border"));
        int diamond = c("text.dim");
        float cx = x + 24 * k;
        float cy = y + 30 * k;
        float half = 10 * k;
        for (float dy = -half; dy < half; dy += 1f) {
            float span = half - Math.abs(dy + 0.5f);
            rect(cx - span, cy + dy, span * 2, 1, diamond);
        }
        int accent = c("accent");
        float r = 10 * k;
        float lensX = x + 36 * k - r;
        float lensY = y + 34 * k - r;
        fill(lensX, lensY, r * 2, r * 2, r, Draw.alpha(accent, 0.18f));
        Draw.roundBorder(g, lensX / PER_GUI, lensY / PER_GUI, r, r, r / PER_GUI, accent, Math.max(0.5f, 1.5f * k));
        segment(x + 43 * k, y + 41 * k, x + 50 * k, y + 48 * k, Math.max(1f, 4 * k), accent);
    }

    // --- text ---

    /** The height of a line in the mockups' font, which browsers round per ascent and per descent. */
    public static float lineHeight(float px) {
        return Math.round(px * 0.96875f) + Math.round(px * 0.2412f);
    }

    /** The height of a heading: those use a display font with taller metrics in the mockups. */
    static float headingHeight(float px) {
        return Math.round(px * 0.984f) + Math.round(px * 0.292f);
    }

    /** @param cy the vertical middle of the line */
    public void label(String text, float x, float cy, float px, Type.Weight weight, int color) {
        Draw.label(g, plain(text), x / PER_GUI, cy / PER_GUI, px, weight, color);
    }

    /**
     * A label's text without the game's formatting codes: imported FTB titles carry {@code §a} and the like, which the book's font would
     * draw as letters. Texts without a section sign come back as they are.
     */
    static String plain(String text) {
        if (text.indexOf('§') < 0) {
            return text;
        }
        String stripped = net.minecraft.ChatFormatting.stripFormatting(text);
        return stripped == null ? text : stripped;
    }

    public void labelRight(String text, float right, float cy, float px, Type.Weight weight, int color) {
        label(text, right - width(text, px, weight), cy, px, weight, color);
    }

    void labelCentered(String text, float centerX, float cy, float px, Type.Weight weight, int color) {
        label(text, centerX - width(text, px, weight) / 2f, cy, px, weight, color);
    }

    /** A line of text clipped with an ellipsis to the given width. */
    /**
     * A label cut to fit. A cut label shows its whole text in a tooltip under the cursor: the family's rule, so that no
     * name is ever lost to an ellipsis. A tooltip from an item under the cursor still wins over it.
     */
    public void labelFit(String text, float x, float cy, float maxWidth, float px, Type.Weight weight, int color) {
        String shown = fit(text, maxWidth, px, weight);
        label(shown, x, cy, px, weight, color);
        if (!shown.equals(plain(text))) {
            tooltipIfOver(x, cy - px * 0.7f, Math.min(maxWidth, width(shown, px, weight)), px * 1.4f, Component.literal(plain(text)));
        }
    }

    /** A label cut to fit with no tooltip of its own: for text on something that already explains itself on hover. */
    void labelFitPlain(String text, float x, float cy, float maxWidth, float px, Type.Weight weight, int color) {
        label(fit(text, maxWidth, px, weight), x, cy, px, weight, color);
    }

    public float width(String text, float px, Type.Weight weight) {
        return Draw.labelWidth(plain(text), px, weight) * PER_GUI;
    }

    /** The same as {@link #labelFit}, which now always shows a cut text in full; kept for the places that asked for it by name. */
    void labelFitTip(String text, float x, float cy, float maxWidth, float px, Type.Weight weight, int color) {
        labelFit(text, x, cy, maxWidth, px, weight, color);
    }

    String fit(String text, float maxWidth, float px, Type.Weight weight) {
        return Draw.ellipsize(plain(text), maxWidth / PER_GUI, px, weight);
    }

    public List<String> wrap(String text, float maxWidth, float px, Type.Weight weight, int maxLines) {
        return Draw.wrapLabel(plain(text), Math.max(1f, maxWidth) / PER_GUI, px, weight, maxLines);
    }

    /** The narrowest a text can get when it wraps: its longest word. */
    float minWidth(String text, float px, Type.Weight weight) {
        float widest = 0;
        for (String word : text.split(" ")) {
            widest = Math.max(widest, width(word, px, weight));
        }
        return widest;
    }

    /** Several lines centered as a block on {@code cy}. */
    void lines(List<String> lines, float x, float cy, float lineHeight, float px, Type.Weight weight, int color) {
        float first = cy - (lines.size() - 1) * lineHeight / 2f;
        for (int i = 0; i < lines.size(); i++) {
            label(lines.get(i), x, first + i * lineHeight, px, weight, color);
        }
    }

    /** A section heading in capitals with letter spacing, drawn as one string (RYSCore 1.7.5 tracking) rather than letter by letter. */
    void caps(String text, float x, float cy, int color) {
        Draw.label(g, plain(text).toUpperCase(java.util.Locale.ROOT), x / PER_GUI, cy / PER_GUI, CAPS_PX, MEDIUM, color, CAPS_TRACKING / PER_GUI);
    }

    float capsWidth(String text) {
        return Draw.labelWidth(plain(text).toUpperCase(java.util.Locale.ROOT), CAPS_PX, MEDIUM, CAPS_TRACKING / PER_GUI) * PER_GUI;
    }

    void capsRight(String text, float right, float cy, int color) {
        caps(text, right - capsWidth(text), cy, color);
    }

    /** Underlined text, the look of a link. */
    void link(String text, float x, float cy, float px, int color) {
        label(text, x, cy, px, REGULAR, color);
        rect(x, cy + px * 0.5f, width(text, px, REGULAR), 1, color);
    }

    /** Runs drawing that has to land above item icons, which are drawn closer to the screen than anything else. */
    void aboveItems(Runnable drawing) {
        g.pose().pushPose();
        g.pose().translate(0, 0, ABOVE_ITEMS);
        drawing.run();
        g.pose().popPose();
    }

    // --- items ---

    public void item(ItemStack stack, float x, float y, float size) {
        if (stack.isEmpty()) {
            return;
        }
        float k = size / ITEM_PX;
        g.pose().pushPose();
        g.pose().translate(x / PER_GUI, y / PER_GUI, 0);
        g.pose().scale(k, k, 1f);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    /** An item centered in a box, with the tooltip and the recipe click every item in the book has. */
    void cell(ItemStack stack, float x, float y, float w, float h, float r, float icon, int fill, int border) {
        box(x, y, w, h, r, fill, border);
        item(stack, x + (w - icon) / 2f, y + (h - icon) / 2f, icon);
        interactive(stack, x, y, w, h);
    }

    void interactive(ItemStack stack, float x, float y, float w, float h) {
        if (stack.isEmpty()) {
            return;
        }
        if (over(x, y, w, h)) {
            hoveredStack = stack;
            hoveredNote = null;
        }
        if (centerShown(x, y, w, h)) {
            itemSpots.add(new float[] {x, y, w, h, 0});
        }
        hit(x, y, w, h, () -> Recipes.showRecipes(stack));
    }

    /**
     * An item on something clicked for another reason (a shop card selects its offer, a reward card is picked): the game's
     * tooltip, the usages on the right button and the recipe keys of RYSIndex, but the left click stays the card's.
     */
    void hoverItem(ItemStack stack, float x, float y, float w, float h) {
        if (!stack.isEmpty() && over(x, y, w, h)) {
            hoveredStack = stack;
            hoveredNote = null;
        }
        if (!stack.isEmpty() && centerShown(x, y, w, h)) {
            itemSpots.add(new float[] {x, y, w, h, 1});
        }
    }

    private boolean centerShown(float x, float y, float w, float h) {
        float cx = x + w / 2f;
        float cy = y + h / 2f;
        return cx >= clipLeft && cx < clipRight && cy >= clipTop && cy < clipBottom;
    }

    /** Fades what is under it towards a color, which is how the mockups' opacity looks on an item. */
    void veil(float x, float y, float w, float h, float r, int color, float amount) {
        aboveItems(() -> fill(x, y, w, h, r, Draw.alpha(color, amount)));
    }

    /** A stack size in the corner of a slot. */
    void count(int count, float right, float bottom) {
        if (count > 1) {
            aboveItems(() -> labelRight(Numbers.compact(count), right, bottom - 7, 11, REGULAR, 0xFFFFFFFF));
        }
    }

    // --- controls ---

    float buttonWidth(String label, float px, Type.Weight weight, float pad) {
        return width(label, px, weight) + pad * 2;
    }

    float buttonMinWidth(String label, float px, Type.Weight weight, float pad) {
        return minWidth(label, px, weight) + pad * 2;
    }

    /** A button of a given size. A label wider than the button wraps, as text in the mockups' buttons does. */
    void button(String label, float x, float y, float w, float h, float r, float px, Type.Weight weight, float pad, Style style, Runnable action) {
        boolean over = over(x, y, w, h);
        int color;
        switch (style) {
            case ACCENT -> {
                int fill = over ? Draw.mix(c("accent"), 0xFFFFFFFF, 0.1f) : c("accent");
                if (theme.beveled()) {
                    // vanilla's button: a bevel lighter and darker than its face
                    Draw.bevel(g, x / PER_GUI, y / PER_GUI, w / PER_GUI, h / PER_GUI, fill, Draw.mix(fill, 0xFFFFFFFF, 0.35f), Draw.mix(fill, 0xFF000000, 0.45f), 1, false);
                } else {
                    fill(x, y, w, h, r, fill);
                }
                color = c("accent.text");
            }
            case PLAIN -> {
                if (theme.beveled()) {
                    int fill = over ? Draw.mix(c("button.bg"), 0xFFFFFFFF, 0.18f) : c("button.bg");
                    Draw.bevel(g, x / PER_GUI, y / PER_GUI, w / PER_GUI, h / PER_GUI, fill, Draw.mix(fill, 0xFFFFFFFF, 0.55f), c("button.border"), 1, false);
                    color = c("tab.inactive.fg");
                } else {
                    box(x, y, w, h, r, over ? c("slot.hover") : c("button.bg"), c("button.border"));
                    color = c("text.primary");
                }
            }
            default -> {
                if (over) {
                    fill(x, y, w, h, r, c("button.bg"));
                }
                color = c("text.primary");
            }
        }
        float lineHeight = Math.round(px * 1.16f);
        List<String> lines = wrap(label, w - pad * 2, px, weight, 3);
        float first = y + h / 2f - (lines.size() - 1) * lineHeight / 2f;
        for (int i = 0; i < lines.size(); i++) {
            labelCentered(lines.get(i), x + w / 2f, first + i * lineHeight, px, weight, color);
        }
        hit(x, y, w, h, action);
    }

    /** The width of a group of view tabs at full spacing. */
    float tabsWidth(List<Kit.Tab> tabs) {
        float units = TAB_GAP_UNITS * Math.max(0, tabs.size() - 1);
        for (Kit.Tab tab : tabs) {
            units += Draw.labelWidth(tab.label(), TAB_PX, SEMIBOLD) + TAB_PAD_UNITS * 2;
        }
        return (float) Math.ceil(units) * PER_GUI;
    }

    /** View tabs: text with a line under the active one, in one row within {@code room}. */
    void tabs(List<Kit.Tab> tabs, float x, float y, float height, float room) {
        Kit.tabs(g, theme, kitHits, Math.round(x / PER_GUI), Math.round(y / PER_GUI), Math.round(height / PER_GUI), Math.round(room / PER_GUI),
                tabs, Math.round(mouseX / PER_GUI), Math.round(mouseY / PER_GUI));
    }

    void chevron(boolean open, float x, float cy, float size, int color) {
        icon(open ? Icons.Shape.CHEVRON_DOWN : Icons.Shape.CHEVRON_RIGHT, x, cy - size / 2f, size, color);
    }

    /** A count for a tight place (a card on the screen, a row's right edge), "2/3", large numbers in short form. In a line of words it is "2 из 3". */
    public static String ratio(int value, int target) {
        return Numbers.compact(value) + "/" + Numbers.compact(target);
    }

    /** The family's "i" (RYSCore {@link Draw#info}): the text that would take a box of its own opens on hover. {@code cy} is its middle. */
    void info(float x, float cy, Component text) {
        float top = cy - INFO / 2f;
        boolean over = over(x - 3, top - 3, INFO + 6, INFO + 6);
        Draw.info(g, x / PER_GUI, top / PER_GUI, INFO / PER_GUI, c(over ? "text.primary" : "text.muted"));
        tooltipIfOver(x - 3, top - 3, INFO + 6, INFO + 6, text);
    }

    /** A rounded label such as "почти готово". @return its width */
    float pill(String text, float x, float cy, float px, Type.Weight weight, float padX, float height, float r, int fill, int color) {
        float w = width(text, px, weight) + padX * 2;
        fill(x, cy - height / 2f, w, height, r, fill);
        label(text, x + padX, cy, px, weight, color);
        return w;
    }

    // --- layout ---

    /**
     * Shrinks the items of a row as CSS flexbox does when they do not fit: each gives up space in proportion to its
     * size, and none goes below its minimum.
     */
    static float[] shrink(float room, float gap, float[] base, float[] min) {
        int n = base.length;
        float[] out = base.clone();
        float total = gap * Math.max(0, n - 1);
        for (float b : base) {
            total += b;
        }
        if (total <= room) {
            return out;
        }
        boolean[] frozen = new boolean[n];
        for (int round = 0; round < n + 1; round++) {
            float free = room - gap * Math.max(0, n - 1);
            float share = 0;
            for (int i = 0; i < n; i++) {
                free -= frozen[i] ? out[i] : base[i];
                share += frozen[i] ? 0 : base[i];
            }
            if (share <= 0) {
                break;
            }
            boolean violated = false;
            for (int i = 0; i < n; i++) {
                if (!frozen[i]) {
                    out[i] = base[i] + free * base[i] / share;
                    if (out[i] < min[i]) {
                        out[i] = min[i];
                        frozen[i] = true;
                        violated = true;
                    }
                }
            }
            if (!violated) {
                break;
            }
        }
        return out;
    }

    /** Roman numeral of a chapter or an epoch. */
    static String roman(int number) {
        final int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        final String[] digits = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder out = new StringBuilder();
        int rest = number;
        for (int i = 0; i < values.length; i++) {
            while (rest >= values[i]) {
                out.append(digits[i]);
                rest -= values[i];
            }
        }
        return out.toString();
    }

    /** Word forms for numbers: "1 квест", "2 квеста", "5 квестов" and the English pair. */
    static String counted(String key, int count) {
        boolean russian = Minecraft.getInstance().getLanguageManager().getSelected().startsWith("ru");
        int tens = count % 100;
        int units = count % 10;
        String form;
        if (!russian) {
            form = count == 1 ? "one" : "many";
        } else if (tens >= 11 && tens <= 14) {
            form = "many";
        } else if (units == 1) {
            form = "one";
        } else if (units >= 2 && units <= 4) {
            form = "few";
        } else {
            form = "many";
        }
        return Component.translatable(key + "." + form, count).getString();
    }

    static List<ItemStack> firstStacks(List<ItemStack> stacks, int limit) {
        return new ArrayList<>(stacks.subList(0, Math.min(limit, stacks.size())));
    }
}
