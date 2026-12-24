package works.repka.rysquests.client.screen;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import works.repka.ryscore.builds.ClientBuilds;
import works.repka.rysquests.task.BuildTask;

/** What a building is called and what stands in its place when no mod knows it (ADR-74). */
final class BuildText {
    private BuildText() {
    }

    /** "Прокатный стан", "Домна, ступень II"; the id when no mod knows the building. */
    static String name(ResourceLocation build, int stage) {
        return component(build, stage).getString();
    }

    static Component component(ResourceLocation build, int stage) {
        Component name = ClientBuilds.name(build);
        if (name == null) {
            return Component.literal(build.toString());
        }
        int last = Math.min(stage, ClientBuilds.stages(build));
        return last > 1 ? Component.translatable("rysquests.task.build_stage", name, Ui.roman(last)) : name;
    }

    /**
     * Whether a mod with buildings is here at all. The core has no such question: a mod that has told of a change or lists anything is
     * one, so until its descriptions arrive at login the answer is no.
     */
    static boolean present() {
        return ClientBuilds.version() > 0 || !ClientBuilds.all().isEmpty();
    }

    /** Why the task cannot be shown: no mod with machines, or no such machine. */
    static String missing() {
        return Component.translatable(present() ? "rysquests.build.unknown" : "rysquests.build.no_mod").getString();
    }

    static boolean known(BuildTask task) {
        return ClientBuilds.known(task.build());
    }
}
