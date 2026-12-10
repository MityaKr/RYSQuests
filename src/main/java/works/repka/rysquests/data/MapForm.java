package works.repka.rysquests.data;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** The shape of the book's map. {@link #AUTO} leaves the choice to {@link MapForms#choose}. */
public enum MapForm implements StringRepresentable {
    AUTO("auto"),
    /** Epochs one after another along a winding trunk. */
    SERPENTINE("serpentine"),
    /** Everything leads in towards one finale in the middle. */
    SPIRAL("spiral"),
    /** Chapters placed by the generic graph layout. */
    GENERATOR("generator"),
    /** A main line in the middle and the sections of the book around it, for books with few links between chapters. */
    GALAXY("galaxy"),
    /**
     * Drawn only from the book's own {@code layout.json}, where a pack's generator or its author put every quest. Without a fresh
     * file the map falls back to the form {@link MapForms#auto} picks. The client never lays it out and never bakes over it.
     */
    AUTHORED("authored");

    public static final Codec<MapForm> CODEC = StringRepresentable.fromValues(MapForm::values);

    private final String name;

    MapForm(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
