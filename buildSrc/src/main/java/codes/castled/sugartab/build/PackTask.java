package codes.castled.sugartab.build;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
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
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * Makes the part of a mod for one version of the game. Gives the compiled classes the names that the loader has while
 * the game runs, adds what they need from the loader, and then checks that everything they use is there with these
 * names. A part that passes this has not run yet. {@link JoinTask} makes a mod of all parts for the same loader.
 */
@org.gradle.work.DisableCachingByDefault(because = "Fast enough")
public abstract class PackTask extends DefaultTask {
    static final String ACCESS_FORGE = "META-INF/sugartab_at.cfg", ACCESS_NEOFORGE = "META-INF/accesstransformer.cfg", ACCESS_FABRIC = "sugartab.accesswidener", MIXINS = "sugartab.mixins.json";
    private static final String REACH = "codes/castled/sugartab/client/Reach";
    /** The class for Mod Menu, of which each of these loaders has its own with another API. All others have the one that Fabric has. */
    static final Map<String, String> MENUS = Map.of("babric", "BabricModMenu", "legacy-fabric", "LegacyModMenu");

    /** ornithe, quilt, legacy-fabric, babric or forge, and fabric or neoforge for modern versions. */
    @Input
    public abstract Property<String> getLoader();

    /** Where Mojang describes the version. */
    @Input
    public abstract Property<String> getVersion();

    /** Not there for modern versions. */
    @Input
    @Optional
    public abstract Property<String> getFeather();

    /** The version of Java that the classes are for. */
    @Input
    public abstract Property<Integer> getJava();

    /** Where the names of this loader are, when they are not in Feather. */
    @Input
    @Optional
    public abstract Property<String> getNames();

    /** The loader can't make anything public, so the code goes through its class Reach instead. */
    @Input
    public abstract Property<Boolean> getReach();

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

    @Internal
    public abstract DirectoryProperty getCache();

    @Internal
    public abstract RegularFileProperty getLock();

    @Internal
    public abstract Property<Boolean> getAddToLock();

    @OutputFile
    public abstract RegularFileProperty getOutput();

    /** From the names in the original game to those of a loader. Null when they are the same. */
    static Names target(Downloads downloads, String loader, String feather, String url) throws IOException {
        if (url == null && feather == null) {
            return null;
        }
        if (url == null && !loader.equals("forge")) { // Ornithe's names, for Quilt too
            Path file = downloads.get(GameTask.featherUrl(feather));
            try {
                return Names.tiny(file, "official", "intermediary");
            } catch (IOException e) {
                return Names.tiny(file, "clientOfficial", "intermediary");
            }
        }
        if (loader.equals("forge")) {
            return url == null ? null : Names.srg(downloads.get(url)); // it kept the original names until 1.4.7
        }
        Path file = downloads.get(url);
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
        boolean oldForge = this.getLoader().get().equals("forge"), forge = oldForge || this.getLoader().get().equals("neoforge");
        Names official = target(downloads, this.getLoader().get(), this.getFeather().getOrNull(), this.getNames().getOrNull());
        Names names = GameTask.names(downloads, this.getVersion().get(), this.getFeather().getOrNull()).reversed();
        if (official != null) {
            names = names.then(official);
        }

        List<Path> classpath = new ArrayList<>(List.of(game.resolve("named.jar")));
        try (var libraries = Files.list(game.resolve("libraries"))) {
            libraries.forEach(classpath::add);
        }
        this.getApi().forEach(file -> classpath.add(file.toPath()));
        this.getCore().forEach(file -> classpath.add(file.toPath()));

        Map<String, byte[]> files = new TreeMap<>(Jars.remap(compiled, classpath, names, !oldForge));
        String menu = menu(this.getLoader().get());
        // Compiled with it are the APIs of others, which are in their mods
        files.keySet().removeIf(file -> !file.startsWith("codes/castled/") || file.endsWith("ModMenu.class") && (forge || !file.endsWith("/" + menu + ".class")));
        Types before = Types.of(compiled), named = Types.of(game.resolve("named.jar")), after = new Types();
        after.add(files);
        Types real = new Types();
        real.add(official == null ? Jars.read(game.resolve("official.jar"), ".class") : Jars.remap(game.resolve("official.jar"), classpath.subList(1, classpath.size()), official, false));
        this.check(before, named, after, real, files.keySet());
        TreeSet<String> access = access(after, real, forge, List.copyOf(files.keySet()));

        if (this.getReach().get()) {
            reach(files, access);
        } else if (oldForge) {
            files.put(ACCESS_FORGE, text(access));
        } else {
            if (forge) {
                files.put(ACCESS_NEOFORGE, text(access));
            } else {
                access.add("accessWidener v2 " + (official == null ? "official" : "intermediary")); // sorts before "accessible"
                files.put(ACCESS_FABRIC, text(access));
            }
            JsonObject mixins = new JsonObject();
            mixins.addProperty("required", true);
            mixins.addProperty("minVersion", "0.8");
            mixins.addProperty("package", "codes.castled.sugartab.client.mixin");
            mixins.addProperty("compatibilityLevel", "JAVA_" + this.getJava().get());
            mixins.add("client", array(this.getMixins().get()));
            JsonObject injectors = new JsonObject();
            injectors.addProperty("defaultRequire", 1);
            mixins.add("injectors", injectors);
            files.put(MIXINS, json(mixins));
        }
        Jars.write(this.getOutput().get().getAsFile().toPath(), files);
    }

    static String menu(String loader) {
        return MENUS.getOrDefault(loader, "ModMenu");
    }

    /** Changes the code that reads these fields. */
    private static void reach(Map<String, byte[]> files, TreeSet<String> access) {
        TreeSet<String> left = new TreeSet<>(access);
        files.replaceAll((file, bytes) -> {
            ClassNode type = new ClassNode();
            new ClassReader(bytes).accept(type, 0);
            for (MethodNode method : type.methods) {
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (instruction.getOpcode() == Opcodes.GETFIELD && instruction instanceof FieldInsnNode field && access.contains("public " + field.owner.replace('/', '.') + " " + field.name)) {
                        left.remove("public " + field.owner.replace('/', '.') + " " + field.name);
                        boolean number = field.desc.equals("I");
                        if (!number && !field.desc.startsWith("L")) {
                            throw new GradleException("Reach has nothing for " + field.desc);
                        }
                        method.instructions.insertBefore(instruction, new LdcInsnNode(field.owner.replace('/', '.')));
                        method.instructions.insertBefore(instruction, new LdcInsnNode(field.name));
                        method.instructions.insertBefore(instruction, new MethodInsnNode(Opcodes.INVOKESTATIC, REACH, number ? "number" : "object",
                                "(Ljava/lang/Object;Ljava/lang/String;Ljava/lang/String;)" + (number ? "I" : "Ljava/lang/Object;")));
                        if (!number) {
                            method.instructions.insertBefore(instruction, new TypeInsnNode(Opcodes.CHECKCAST, org.objectweb.asm.Type.getType(field.desc).getInternalName()));
                        }
                        method.instructions.remove(instruction);
                    }
                }
            }
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            type.accept(writer);
            return writer.toByteArray();
        });
        if (!left.isEmpty()) {
            throw new GradleException("Reach only reads fields, and can't help with " + left);
        }
    }

    static byte[] json(JsonElement json) {
        return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(json).getBytes(StandardCharsets.UTF_8);
    }

    static JsonArray array(Iterable<String> texts) {
        JsonArray array = new JsonArray();
        texts.forEach(array::add);
        return array;
    }

    static byte[] text(Iterable<String> lines) {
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
