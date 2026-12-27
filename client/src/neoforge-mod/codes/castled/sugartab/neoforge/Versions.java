package codes.castled.sugartab.neoforge;

import net.neoforged.fml.loading.FMLLoader;

/** The build gives each version of the game its own package. */
final class Versions {
    private Versions() {
    }

    /** Like v26_1_2. */
    static String folder() {
        return "v" + FMLLoader.getCurrent().getVersionInfo().mcVersion().replace('.', '_');
    }
}
