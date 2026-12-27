package codes.castled.sugartab.forge;

/** The build gives each version of the game its own package. */
final class ForgeVersions {
    private ForgeVersions() {}

    /** @param game like Minecraft 1.12.2 */
    static void start(String game) throws ReflectiveOperationException {
        type(game, "ForgeClient").getConstructor().newInstance();
    }

    static Class<?> settings(String game) throws ReflectiveOperationException {
        return type(game, "SettingsScreen");
    }

    private static Class<?> type(String game, String name) throws ReflectiveOperationException {
        String version = game.substring(game.lastIndexOf(' ') + 1).replace('.', '_');
        return Class.forName("codes.castled.sugartab.client.v" + version + "." + name);
    }
}
