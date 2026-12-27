package codes.castled.sugartab.build;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.UntrackedTask;

/**
 * Gets one version of the game from Mojang and gives everything in it the names of Feather, or Mojang's own since 1.19.3. The result has named.jar,
 * open.jar without any private parts for the compiler, official.jar, and the libraries of the game.
 */
@org.gradle.work.DisableCachingByDefault(because = "Mojang's files must not end up in shared caches")
public abstract class GameTask extends DefaultTask {
    @Input
    public abstract Property<String> getVersion();

    /** Not there for modern versions. */
    @Input
    @Optional
    public abstract Property<String> getFeather();

    @Internal
    public abstract DirectoryProperty getCache();

    @Internal
    public abstract RegularFileProperty getLock();

    @Internal
    public abstract Property<Boolean> getAddToLock();

    @OutputDirectory
    public abstract DirectoryProperty getOutput();

    private Downloads downloads() {
        return new Downloads(this.getCache().get().getAsFile().toPath(), this.getLock().get().getAsFile().toPath(), this.getAddToLock().get());
    }

    static String featherUrl(String feather) {
        return "https://maven.ornithemc.net/releases/net/ornithemc/feather-gen2/" + feather + "/feather-gen2-" + feather + "-mergedv2.jar";
    }

    /** In what column of Feather the names of the original client are. */
    static Names feather(Path file) throws IOException {
        try {
            return Names.tiny(file, "official", "named");
        } catch (IOException e) {
            return Names.tiny(file, "clientOfficial", "named"); // the server had other names before 1.3
        }
    }

    /** From the names in the original game to those that the code of this mod uses. */
    static Names names(Downloads downloads, String version, String feather) throws IOException {
        if (feather != null) {
            return feather(downloads.get(featherUrl(feather)));
        }
        JsonObject files = JsonParser.parseString(Files.readString(downloads.get(version))).getAsJsonObject().getAsJsonObject("downloads");
        // Since 26.1 the game comes with its real names
        return files.has("client_mappings") ? Names.mojang(downloads.get(files.getAsJsonObject("client_mappings").get("url").getAsString())) : new Names();
    }

    @TaskAction
    public void prepare() throws IOException {
        Path out = this.getOutput().get().getAsFile().toPath();
        Downloads downloads = this.downloads();
        JsonObject json = JsonParser.parseString(Files.readString(downloads.get(this.getVersion().get()))).getAsJsonObject();
        Path libraries = Files.createDirectories(out.resolve("libraries"));
        try (var old = Files.list(libraries)) {
            for (Path file : (Iterable<Path>) old::iterator) {
                Files.delete(file);
            }
        }
        List<Path> classpath = new ArrayList<>();
        for (JsonElement element : json.getAsJsonArray("libraries")) {
            JsonObject library = element.getAsJsonObject();
            if (allowed(library) && library.getAsJsonObject("downloads").has("artifact")) {
                Path file = downloads.get(library.getAsJsonObject("downloads").getAsJsonObject("artifact").get("url").getAsString());
                classpath.add(Files.copy(file, libraries.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING));
            }
        }
        Path official = out.resolve("official.jar");
        Map<String, byte[]> game = new TreeMap<>(Jars.read(downloads.get(json.getAsJsonObject("downloads").getAsJsonObject("client").get("url").getAsString()), ".class"));
        game.keySet().removeIf(name -> name.contains("/") && !name.startsWith("net/minecraft/") && !name.startsWith("com/mojang/"));
        Jars.write(official, game);
        Map<String, byte[]> named = Jars.remap(official, classpath, names(downloads, this.getVersion().get(), this.getFeather().getOrNull()), false);
        Jars.write(out.resolve("named.jar"), named);
        named.replaceAll((name, bytes) -> Jars.open(bytes));
        Jars.write(out.resolve("open.jar"), named);
    }

    private static boolean allowed(JsonObject library) {
        if (!library.has("rules")) {
            return true;
        }
        boolean allowed = false;
        for (JsonElement element : library.getAsJsonArray("rules")) {
            JsonObject rule = element.getAsJsonObject();
            if (!rule.has("os") || rule.getAsJsonObject("os").get("name").getAsString().equals("linux")) {
                allowed = rule.get("action").getAsString().equals("allow");
            }
        }
        return allowed;
    }
}
