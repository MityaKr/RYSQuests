package works.repka.rysquests.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import net.minecraft.util.StringRepresentable;

/**
 * The baked map of the book, {@code rysquests/layout.json} beside {@code book.json}. The client lays the map out; an operator's
 * client sends the result to the server, which writes this file and sends it to everyone with the book, so that players never
 * lay the map out themselves. It only fits the book whose {@link QuestBook#layoutHash()} it names.
 *
 * @param form the form it was laid out in, never {@link MapForm#AUTO}
 * @param hash the {@link QuestBook#layoutHash()} of the book it was laid out for
 * @param nodes quest id to the centre of its node on the canvas
 * @param areas the rectangles of chapters by chapter id, and of epochs as {@code epoch:<number>}
 * @param decor what the canvas draws besides nodes: the shapes of chapters, orbits, epoch marks and the trunk's turns
 */
public record BookLayout(MapForm form, String hash, Map<String, Point> nodes, Map<String, Area> areas, Decor decor) {
    public static final String EPOCH_AREA = "epoch:";

    public record Point(int x, int y) {
        public static final Codec<Point> CODEC = Codec.INT.listOf().comapFlatMap(
                list -> list.size() == 2 ? DataResult.success(new Point(list.get(0), list.get(1))) : DataResult.error(() -> "A point is [x, y]"),
                point -> List.of(point.x, point.y));
    }

    public record Area(int x, int y, int w, int h) {
        public static final Codec<Area> CODEC = Codec.INT.listOf().comapFlatMap(
                list -> list.size() == 4 ? DataResult.success(new Area(list.get(0), list.get(1), list.get(2), list.get(3))) : DataResult.error(() -> "An area is [x, y, w, h]"),
                area -> List.of(area.x, area.y, area.w, area.h));
    }

    /**
     * The canvas besides its nodes, in canvas units with a tenth of a unit kept. Every list is flat numbers, and every field may be
     * left out of the file. A chapter is named by its index on the map, as {@code wheels} name it: the story chapters on the map
     * in book order, from 0.
     *
     * @param regions chapter id to its shape: {@code [0, x, y, w, h]} a rectangle, {@code [1, width, x0, y0, x1, y1, ...]} a band
     *                of that width along a line, {@code [2, cx, cy, r]} a disc
     * @param labels chapter id to where its number stands and how wide its label may be: {@code [x, y, maxWidth]}
     * @param wheels the orbits around main quests: {@code [cx, cy, chapterIndex, r1, r2, ...]}
     * @param marks epoch boundaries: {@code [epoch, x1, y1, x2, y2, words, side]}, words 1 when the label is spelt out, side the
     *              way it reads (1 right, -1 left, 2 below, -2 above)
     * @param arms labels of the galaxy's sections: {@code [epoch, x, y, outX, outY]}, epoch 0 for chapters without one
     * @param turns the trunk between rows of the serpentine, or any path between parts of an authored map: {@code [x0, y0, x1, y1, ...]}
     * @param mains ids of the quests an authored map draws as main tiles; empty leaves it to the wheels, as every other form does
     * @param frames frames of a chapter's workshops: {@code [chapterIndex, x, y, w, h, style]}, style 0 solid, 1 dashed
     * @param captions a chapter group's title over its frame: {@code [chapterIndex, groupIndex, x, y]}, the group by its place in
     *                 the chapter's {@code groups} from 0, {@code (x, y)} the left end of the caption at the middle of its line
     * @param lines lines under the roads: {@code [style, width, x0, y0, x1, y1, ...]}, width in canvas units; styles in {@link LineStyle}
     * @param texts words on the canvas from the book's lang: the name of a belt, a word at a wall, a note
     * @param buses rows of a chapter's trunk: {@code [chapterIndex, y]}. A road inside the chapter between a quest on such a row and
     *              one off it is drawn as an elbow, along the row and then straight across to the other quest
     * @param roads the way of single roads inside a chapter, see {@link Road}; a road named here does not bend on the rows
     */
    public record Decor(Map<String, List<Float>> regions, Map<String, List<Float>> labels, List<List<Float>> wheels, List<List<Float>> marks,
            List<List<Float>> arms, List<List<Float>> turns, List<String> mains, List<List<Float>> frames, List<List<Float>> captions,
            List<List<Float>> lines, List<Note> texts, List<List<Float>> buses, List<Road> roads) {
        public static final Decor EMPTY = new Decor(Map.of(), Map.of(), List.of(), List.of(), List.of(), List.of());
        private static final Codec<List<Float>> NUMBERS = Codec.FLOAT.listOf();
        public static final Codec<Decor> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.unboundedMap(Codec.STRING, NUMBERS).optionalFieldOf("regions", Map.of()).forGetter(Decor::regions),
                Codec.unboundedMap(Codec.STRING, NUMBERS).optionalFieldOf("labels", Map.of()).forGetter(Decor::labels),
                NUMBERS.listOf().optionalFieldOf("wheels", List.of()).forGetter(Decor::wheels),
                NUMBERS.listOf().optionalFieldOf("marks", List.of()).forGetter(Decor::marks),
                NUMBERS.listOf().optionalFieldOf("arms", List.of()).forGetter(Decor::arms),
                NUMBERS.listOf().optionalFieldOf("turns", List.of()).forGetter(Decor::turns),
                Codec.STRING.listOf().optionalFieldOf("mains", List.of()).forGetter(Decor::mains),
                NUMBERS.listOf().optionalFieldOf("frames", List.of()).forGetter(Decor::frames),
                NUMBERS.listOf().optionalFieldOf("captions", List.of()).forGetter(Decor::captions),
                NUMBERS.listOf().optionalFieldOf("lines", List.of()).forGetter(Decor::lines),
                Note.CODEC.listOf().optionalFieldOf("texts", List.of()).forGetter(Decor::texts),
                NUMBERS.listOf().optionalFieldOf("buses", List.of()).forGetter(Decor::buses),
                Road.CODEC.listOf().optionalFieldOf("roads", List.of()).forGetter(Decor::roads)
        ).apply(instance, Decor::new));

        public Decor {
            regions = Map.copyOf(regions);
            labels = Map.copyOf(labels);
            wheels = List.copyOf(wheels);
            marks = List.copyOf(marks);
            arms = List.copyOf(arms);
            turns = List.copyOf(turns);
            mains = List.copyOf(mains);
            frames = List.copyOf(frames);
            captions = List.copyOf(captions);
            lines = List.copyOf(lines);
            texts = List.copyOf(texts);
            buses = List.copyOf(buses);
            roads = List.copyOf(roads);
        }

        /** The decor the engine's own forms lay out, without the parts only an authored map has. */
        public Decor(Map<String, List<Float>> regions, Map<String, List<Float>> labels, List<List<Float>> wheels, List<List<Float>> marks,
                List<List<Float>> arms, List<List<Float>> turns) {
            this(regions, labels, wheels, marks, arms, turns, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        }

        public boolean isEmpty() {
            return regions.isEmpty() && wheels.isEmpty();
        }

        /** Whether it holds any of the parts only an authored map has. */
        public boolean authoredParts() {
            return !mains.isEmpty() || !frames.isEmpty() || !captions.isEmpty() || !lines.isEmpty() || !texts.isEmpty() || !buses.isEmpty()
                    || !roads.isEmpty();
        }
    }

    /**
     * The way of one road of an authored map.
     *
     * @param from id of the quest that is required
     * @param to id of the quest that requires it
     * @param via the points the road bends at, in order from {@code from}: {@code [x0, y0, x1, y1, ...]}; empty for a straight road
     * @param hidden the road is not drawn: the same is told by the roads through a quest between the two. The dependency stays
     */
    public record Road(String from, String to, List<Float> via, boolean hidden) {
        public static final Codec<Road> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("from").forGetter(Road::from),
                Codec.STRING.fieldOf("to").forGetter(Road::to),
                Codec.FLOAT.listOf().comapFlatMap(list -> list.size() % 2 == 0 ? DataResult.success(list) : DataResult.error(() -> "\"via\" is [x0, y0, x1, y1, ...]"), list -> list)
                        .optionalFieldOf("via", List.of()).forGetter(Road::via),
                Codec.BOOL.optionalFieldOf("hidden", false).forGetter(Road::hidden)
        ).apply(instance, Road::new));

        public Road {
            via = List.copyOf(via);
        }
    }

    /** The styles of {@link Decor#lines}, by number. */
    public enum LineStyle {
        /** A thin line. */
        THIN,
        /** The dashed wall of a breach, amber. */
        WALL,
        /** A ribbon: a wide band under the main line. */
        RIBBON,
        /** The zigzag of a fault, amber, through the points as they are given. */
        FAULT,
        /** A drive belt, grey. */
        BELT;

        /** The style of a number, or null when there is none such. */
        public static LineStyle of(int number) {
            return number >= 0 && number < values().length ? values()[number] : null;
        }

        /** Whether it shows from the epoch level; the others only from the chapter level. */
        public boolean fromEpoch() {
            return this == WALL || this == FAULT;
        }
    }

    /**
     * A word on the canvas.
     *
     * @param at where it stands: the middle of its baseline row, {@code [x, y]}
     * @param key a key of the book's lang
     * @param kind how it is drawn and from which level
     */
    public record Note(List<Float> at, String key, NoteKind kind) {
        public static final Codec<Note> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.listOf().comapFlatMap(list -> list.size() == 2 ? DataResult.success(list) : DataResult.error(() -> "\"at\" is [x, y]"), list -> list)
                        .fieldOf("at").forGetter(Note::at),
                Codec.STRING.fieldOf("key").forGetter(Note::key),
                NoteKind.CODEC.optionalFieldOf("kind", NoteKind.NOTE).forGetter(Note::kind)
        ).apply(instance, Note::new));

        public Note {
            at = List.copyOf(at);
        }

        public float x() {
            return at.get(0);
        }

        public float y() {
            return at.get(1);
        }
    }

    /** How a {@link Note} is drawn. */
    public enum NoteKind implements StringRepresentable {
        /** The name of a belt of the book: large, on the whole book and at the epoch level. */
        BELT("belt"),
        /** A word at a wall or a fault ("breach", "shift"): from the epoch level. */
        WALL("wall"),
        /** A small note: from the chapter level. */
        NOTE("note");

        public static final Codec<NoteKind> CODEC = StringRepresentable.fromValues(NoteKind::values);
        private final String name;

        NoteKind(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final Codec<BookLayout> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            MapForm.CODEC.fieldOf("form").forGetter(BookLayout::form),
            Codec.STRING.fieldOf("hash").forGetter(BookLayout::hash),
            Codec.unboundedMap(Codec.STRING, Point.CODEC).optionalFieldOf("nodes", Map.of()).forGetter(BookLayout::nodes),
            Codec.unboundedMap(Codec.STRING, Area.CODEC).optionalFieldOf("areas", Map.of()).forGetter(BookLayout::areas),
            Decor.CODEC.optionalFieldOf("decor", Decor.EMPTY).forGetter(BookLayout::decor)
    ).apply(instance, BookLayout::new));

    public BookLayout {
        nodes = Map.copyOf(nodes);
        areas = Map.copyOf(areas);
    }

    /** A layout of nodes and areas only, as layouts were before the decor. */
    public BookLayout(MapForm form, String hash, Map<String, Point> nodes, Map<String, Area> areas) {
        this(form, hash, nodes, areas, Decor.EMPTY);
    }

    /** Whether it was laid out for this very book. */
    public boolean fits(QuestBook book) {
        return hash.equals(book.layoutHash());
    }

    public static String epochArea(int epoch) {
        return EPOCH_AREA + epoch;
    }
}
