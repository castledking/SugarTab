package codes.castled.sugartab.build;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputDirectory;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Makes the finished mod for one version and one loader. Gives the compiled classes the names that the loader has while
 * the game runs, adds what the loader wants to know, and then checks that everything the mod uses is there with these
 * names. A mod that passes this has not run yet.
 */
@org.gradle.work.DisableCachingByDefault(because = "Fast enough")
public abstract class PackTask extends DefaultTask {
    /** ornithe, legacy-fabric, babric or forge. */
    @Input
    public abstract Property<String> getLoader();

    @Input
    public abstract Property<String> getModVersion();

    /** How the loader calls this version of the game. */
    @Input
    public abstract Property<String> getGameVersion();

    @Input
    public abstract Property<String> getFeather();

    /** Where the names of this loader are, when they are not in Feather. */
    @Input
    @Optional
    public abstract Property<String> getNames();

    @Input
    public abstract ListProperty<String> getMixins();

    @InputDirectory
    public abstract DirectoryProperty getGame();

    /** Forge with the names of Feather. */
    @InputFiles
    public abstract ConfigurableFileCollection getApi();

    @InputDirectory
    public abstract DirectoryProperty getCompiled();

    @InputFiles
    public abstract ConfigurableFileCollection getCore();

    /** The icon and the license, with the places where they go. */
    @InputDirectory
    public abstract DirectoryProperty getResources();

    @Internal
    public abstract DirectoryProperty getCache();

    @Internal
    public abstract RegularFileProperty getLock();

    @Internal
    public abstract Property<Boolean> getAddToLock();

    @OutputFile
    public abstract RegularFileProperty getOutput();

    /** From the names in the original game to those of a loader. */
    static Names target(Downloads downloads, String loader, String feather, String url) throws IOException {
        if (loader.equals("ornithe")) {
            Path file = downloads.get(GameTask.featherUrl(feather));
            try {
                return Names.tiny(file, "official", "intermediary");
            } catch (IOException e) {
                return Names.tiny(file, "clientOfficial", "intermediary");
            }
        }
        Path file = downloads.get(url);
        if (loader.equals("forge")) {
            return Names.srg(file);
        }
        try {
            return Names.tiny(file, "official", "intermediary");
        } catch (IOException e) {
            return Names.tiny(file, "client", "intermediary");
        }
    }

    @TaskAction
    public void pack() throws IOException {
        Downloads downloads = new Downloads(this.getCache().get().getAsFile().toPath(), this.getLock().get().getAsFile().toPath(), this.getAddToLock().get());
        Path game = this.getGame().get().getAsFile().toPath(), compiled = this.getCompiled().get().getAsFile().toPath();
        boolean forge = this.getLoader().get().equals("forge");
        Names official = target(downloads, this.getLoader().get(), this.getFeather().get(), this.getNames().getOrNull());
        Names names = GameTask.feather(downloads.get(GameTask.featherUrl(this.getFeather().get()))).reversed().then(official);

        List<Path> classpath = new ArrayList<>(List.of(game.resolve("named.jar")));
        try (var libraries = Files.list(game.resolve("libraries"))) {
            libraries.forEach(classpath::add);
        }
        this.getApi().forEach(file -> classpath.add(file.toPath()));
        this.getCore().forEach(file -> classpath.add(file.toPath()));

        Map<String, byte[]> files = new TreeMap<>(Jars.remap(compiled, classpath, names, !forge));
        Types before = Types.of(compiled), named = Types.of(game.resolve("named.jar")), after = new Types();
        after.add(files);
        Types real = new Types();
        real.add(Jars.remap(game.resolve("official.jar"), classpath.subList(1, classpath.size()), official, false));
        this.check(before, named, after, real, files.keySet());
        TreeSet<String> access = access(after, real, forge, List.copyOf(files.keySet()));

        for (java.io.File core : this.getCore()) {
            files.putAll(Jars.read(core.toPath(), ".class"));
        }
        files.putAll(Jars.read(this.getResources().get().getAsFile().toPath(), ""));
        String description = "The command completion of modern Minecraft";
        if (forge) {
            files.put("META-INF/MANIFEST.MF", ("Manifest-Version: 1.0\r\nFMLAT: sugartab_at.cfg\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            files.put("META-INF/sugartab_at.cfg", text(access));
            JsonObject info = new JsonObject();
            info.addProperty("modid", "sugartab");
            info.addProperty("name", "SugarTab");
            info.addProperty("description", description);
            info.addProperty("version", this.getModVersion().get());
            info.addProperty("mcversion", this.getGameVersion().get());
            info.addProperty("url", "https://modrinth.com/mod/sugartab");
            info.addProperty("logoFile", "/assets/sugartab/icon.png");
            info.add("authorList", array(List.of("castledking")));
            JsonArray list = new JsonArray();
            list.add(info);
            files.put("mcmod.info", new GsonBuilder().setPrettyPrinting().create().toJson(list).getBytes(StandardCharsets.UTF_8));
        } else {
            access.add("accessWidener v2 intermediary"); // sorts before "accessible"
            files.put("sugartab.accesswidener", text(access));
            JsonObject mixins = new JsonObject();
            mixins.addProperty("required", true);
            mixins.addProperty("minVersion", "0.8");
            mixins.addProperty("package", "codes.castled.sugartab.client.mixin");
            mixins.addProperty("compatibilityLevel", "JAVA_8");
            mixins.add("client", array(this.getMixins().get()));
            JsonObject injectors = new JsonObject();
            injectors.addProperty("defaultRequire", 1);
            mixins.add("injectors", injectors);
            files.put("sugartab.mixins.json", new GsonBuilder().setPrettyPrinting().create().toJson(mixins).getBytes(StandardCharsets.UTF_8));
            JsonObject mod = new JsonObject();
            mod.addProperty("schemaVersion", 1);
            mod.addProperty("id", "sugartab");
            mod.addProperty("version", this.getModVersion().get());
            mod.addProperty("name", "SugarTab");
            mod.addProperty("description", description);
            mod.add("authors", array(List.of("castledking")));
            mod.addProperty("license", "GPL-3.0-only");
            mod.addProperty("icon", "assets/sugartab/icon.png");
            mod.addProperty("environment", "client");
            JsonObject contact = new JsonObject();
            contact.addProperty("homepage", "https://modrinth.com/mod/sugartab");
            mod.add("contact", contact);
            mod.addProperty("accessWidener", "sugartab.accesswidener");
            mod.add("mixins", array(List.of("sugartab.mixins.json")));
            JsonObject depends = new JsonObject();
            depends.addProperty("minecraft", this.getGameVersion().get());
            depends.addProperty("fabricloader", ">=0.14.0");
            mod.add("depends", depends);
            files.put("fabric.mod.json", new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(mod).getBytes(StandardCharsets.UTF_8));
        }
        Jars.write(this.getOutput().get().getAsFile().toPath(), files);
    }

    private static JsonArray array(List<String> texts) {
        JsonArray array = new JsonArray();
        texts.forEach(array::add);
        return array;
    }

    private static byte[] text(Iterable<String> lines) {
        return (String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    /** What the loader has to make public, as the mod uses it. */
    private static TreeSet<String> access(Types mod, Types real, boolean forge, Iterable<String> files) {
        TreeSet<String> lines = new TreeSet<>();
        for (String file : files) {
            ClassNode type = mod.get(file.replace(".class", ""));
            for (List<String> use : Types.uses(type)) {
                String owner = use.getFirst();
                while (mod.get(owner) != null && (use.size() == 1 || mod.find(owner, use.get(1), use.get(2)) == null)) {
                    owner = mod.get(owner).superName; // through a class of the mod that is below one of the game
                }
                if (real.get(owner) == null) {
                    continue;
                }
                if (!Types.isPublic(real.get(owner).access)) {
                    lines.add(forge ? "public " + owner.replace('/', '.') : "accessible\tclass\t" + owner);
                }
                Types.Found found = use.size() == 1 ? null : real.find(owner, use.get(1), use.get(2));
                // Subclasses may use what is protected on themselves
                if (found == null || Types.isPublic(found.access()) || (found.access() & Opcodes.ACC_PROTECTED) != 0 && (use.contains("super") || mod.get(use.getFirst()) != null)) {
                    continue;
                }
                if (forge) {
                    lines.add("public " + found.owner().name.replace('/', '.') + " " + found.name() + (found.isMethod() ? found.descriptor() : ""));
                } else {
                    lines.add("accessible\t" + (found.isMethod() ? "method" : "field") + "\t" + found.owner().name + "\t" + found.name() + "\t" + found.descriptor());
                }
            }
        }
        return lines;
    }

    private void check(Types before, Types named, Types after, Types real, Iterable<String> files) {
        List<String> wrong = new ArrayList<>();
        for (String file : files) {
            String name = file.replace(".class", "");
            ClassNode old = before.get(name), type = after.get(name);
            for (List<String> use : Types.uses(type)) {
                String owner = use.getFirst();
                while (after.get(owner) != null) {
                    owner = after.get(owner).superName;
                }
                if (owner.startsWith("net/minecraft/") && real.get(owner) == null) {
                    wrong.add(name + " uses " + owner + ", which is not there");
                } else if (use.size() > 1 && real.get(owner) != null && after.find(use.getFirst(), use.get(1), use.get(2)) == null && real.find(owner, use.get(1), use.get(2)) == null && real.isComplete(owner) && !objects(use)) {
                    wrong.add(name + " uses " + use + ", which is not there");
                }
            }
            for (int i = 0; i < old.methods.size(); i++) { // the order stays the same
                MethodNode method = old.methods.get(i), now = type.methods.get(i);
                if (!method.name.startsWith("<") && named.find(old.superName, method.name, method.desc) != null && real.find(type.superName, now.name, now.desc) == null) {
                    wrong.add(name + " does not override " + method.name + " anymore, as it is " + now.name + now.desc);
                }
                for (AnnotationNode annotation : now.visibleAnnotations == null ? List.<AnnotationNode>of() : now.visibleAnnotations) {
                    int at = annotation.values == null ? -1 : annotation.values.indexOf("method");
                    if (annotation.desc.startsWith("Lorg/spongepowered/") && at >= 0) {
                        for (Object target : (List<?>) annotation.values.get(at + 1)) {
                            if (!mixinTarget(type, real, target.toString())) {
                                wrong.add(name + "." + now.name + " goes into " + target + ", which is not there");
                            }
                        }
                    }
                }
            }
        }
        if (!wrong.isEmpty()) {
            throw new GradleException(String.join("\n", wrong));
        }
    }

    private static boolean objects(List<String> use) {
        for (var method : Object.class.getDeclaredMethods()) {
            if (method.getName().equals(use.get(1))) {
                return true;
            }
        }
        return use.get(0).startsWith("[");
    }

    private static boolean mixinTarget(ClassNode mixin, Types real, String target) {
        String name = target.contains(";") && target.startsWith("L") ? target.substring(target.indexOf(';') + 1) : target;
        for (AnnotationNode annotation : mixin.invisibleAnnotations) {
            if (annotation.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")) {
                for (Object type : (List<?>) annotation.values.get(1)) {
                    ClassNode owner = real.get(((org.objectweb.asm.Type) type).getInternalName());
                    if (owner != null && owner.methods.stream().anyMatch(method -> name.equals(method.name) || name.equals(method.name + method.desc))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
