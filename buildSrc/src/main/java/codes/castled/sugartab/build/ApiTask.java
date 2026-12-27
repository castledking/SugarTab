package codes.castled.sugartab.build;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputDirectory;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;

/** Gives Forge the names of Feather, so that the part for it is written in the same names as everything else. */
@org.gradle.work.DisableCachingByDefault(because = "Forge's files must not end up in shared caches")
public abstract class ApiTask extends DefaultTask {
    @Input
    public abstract Property<String> getForge();

    @Input
    public abstract Property<String> getFeather();

    @InputDirectory
    public abstract DirectoryProperty getGame();

    @Internal
    public abstract DirectoryProperty getCache();

    @Internal
    public abstract RegularFileProperty getLock();

    @Internal
    public abstract Property<Boolean> getAddToLock();

    @OutputFile
    public abstract RegularFileProperty getOutput();

    @TaskAction
    public void prepare() throws IOException {
        Downloads downloads = new Downloads(this.getCache().get().getAsFile().toPath(), this.getLock().get().getAsFile().toPath(), this.getAddToLock().get());
        Path game = this.getGame().get().getAsFile().toPath();
        Names names = GameTask.feather(downloads.get(GameTask.featherUrl(this.getFeather().get()))); // Forge comes with the names of the original game, and renames itself
        List<Path> classpath = new ArrayList<>();
        try (var libraries = Files.list(game.resolve("libraries"))) {
            libraries.forEach(classpath::add);
        }
        Map<String, byte[]> forge = Jars.remap(downloads.get(this.getForge().get()), classpath, names, false);
        forge.keySet().removeIf(name -> !name.startsWith("net/minecraftforge/") && !name.startsWith("cpw/") && !name.equals("BaseMod.class") && !name.equals("ModLoader.class"));
        Jars.write(this.getOutput().get().getAsFile().toPath(), forge);
    }
}
