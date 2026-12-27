package codes.castled.sugartab.build;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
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
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputDirectory;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

/**
 * Makes the finished mod for a loader, for all versions of the game at once.
 *
 * <p>Fabric's loader gets a mod with one small mod per version inside. All of them have the same id, so it takes the one
 * that depends on the running version. Forge and NeoForge can't choose. There, each version has its own package, and
 * SugarTabForge or MixinPlugin only touch the right one.</p>
 */
@org.gradle.work.DisableCachingByDefault(because = "Fast enough")
public abstract class JoinTask extends DefaultTask {
    private static final String DESCRIPTION = "The command completion of modern Minecraft", HOMEPAGE = "https://modrinth.com/mod/sugartab",
        SOURCES = "https://github.com/castledking/SugarTab", ISSUES = SOURCES + "/issues", DISCORD = "https://discord.com/invite/pCKdCX6nYr";
    private static final String CLIENT = "codes/castled/sugartab/client/", MIXIN = "codes/castled/sugartab/mixin/";

    /** ornithe, quilt, legacy-fabric, babric, forge, fabric or neoforge. */
    @Input
    public abstract Property<String> getLoader();

    /** With the loader, like 1.0.0+forge. */
    @Input
    public abstract Property<String> getModVersion();

    /** Mojang's name of each version, and all names that loaders have for it. */
    @Input
    public abstract MapProperty<String, List<String>> getGameVersions();

    /** From {@link PackTask}, each with the name of its version. */
    @InputFiles
    public abstract ConfigurableFileCollection getParts();

    /** What is not about one version. */
    @InputFiles
    public abstract ConfigurableFileCollection getCommon();

    /** The icon and the license, with the places where they go. */
    @InputDirectory
    public abstract DirectoryProperty getResources();

    @OutputFile
    public abstract RegularFileProperty getOutput();

    @TaskAction
    public void join() throws IOException {
        Map<String, byte[]> files = new TreeMap<>(Jars.read(this.getResources().get().getAsFile().toPath(), ""));
        for (java.io.File common : this.getCommon()) {
            files.putAll(Jars.read(common.toPath(), ".class"));
        }
        Map<String, Map<String, byte[]>> parts = new TreeMap<>();
        for (java.io.File part : this.getParts()) {
            parts.put(part.getName().replaceAll("\\.jar$", ""), Jars.read(part.toPath(), ""));
        }
        if (!parts.keySet().equals(this.getGameVersions().get().keySet())) {
            throw new GradleException("Parts for " + parts.keySet() + ", but versions " + this.getGameVersions().get().keySet());
        }
        if (this.getLoader().get().equals("forge")) {
            this.forge(parts, files);
        } else if (this.getLoader().get().equals("neoforge")) {
            this.neoforge(parts, files);
        } else if (this.getLoader().get().equals("quilt")) {
            this.quilt(parts, files);
        } else {
            this.fabric(parts, files);
        }
        Jars.write(this.getOutput().get().getAsFile().toPath(), files);
    }

    /** Gives a part its own package. Mixins get another one, as nothing else may be in theirs. */
    private static void move(String version, Map<String, byte[]> part, String accessFile, TreeSet<String> access, Map<String, byte[]> files) {
        String folder = "v" + version.replace('.', '_') + "/";
        Remapper remapper = new Remapper(org.objectweb.asm.Opcodes.ASM9) {
            @Override
            public String map(String name) {
                return name.startsWith(CLIENT + "mixin/") ? MIXIN + folder + name.substring(CLIENT.length() + 6) : name.startsWith(CLIENT) ? CLIENT + folder + name.substring(CLIENT.length()) : name;
            }
        };
        byte[] lines = part.remove(accessFile);
        if (lines != null) {
            access.addAll(new String(lines, StandardCharsets.UTF_8).lines().toList());
        }
        part.forEach((name, bytes) -> {
            ClassWriter writer = new ClassWriter(0);
            new ClassReader(bytes).accept(new ClassRemapper(writer, remapper), 0);
            files.put(remapper.map(name), writer.toByteArray());
        });
    }

    private void neoforge(Map<String, Map<String, byte[]>> parts, Map<String, byte[]> files) throws IOException {
        TreeSet<String> access = new TreeSet<>();
        parts.forEach((version, part) -> {
            JsonObject mixins = com.google.gson.JsonParser.parseString(new String(part.remove(PackTask.MIXINS), StandardCharsets.UTF_8)).getAsJsonObject();
            String folder = "v" + version.replace('.', '_');
            List<String> names = new ArrayList<>();
            mixins.remove("client").getAsJsonArray().forEach(name -> names.add(folder + "." + name.getAsString()));
            files.put(MIXIN + folder + ".txt", PackTask.text(names)); // for MixinPlugin
            mixins.addProperty("package", MIXIN.substring(0, MIXIN.length() - 1).replace('/', '.'));
            mixins.addProperty("plugin", "codes.castled.sugartab.neoforge.MixinPlugin");
            files.put(PackTask.MIXINS, PackTask.json(mixins));
            move(version, part, PackTask.ACCESS_NEOFORGE, access, files);
        });
        files.put(PackTask.ACCESS_NEOFORGE, PackTask.text(access));
        String versions = String.join(",", parts.keySet().stream().map(version -> "[" + version + "]").toList());
        files.put("META-INF/neoforge.mods.toml", ("""
            modLoader="javafml"
            loaderVersion="[1,)"
            license="GPL-3.0-only"
            issueTrackerURL="%s"

            [[mods]]
            modId="sugartab"
            version="%s"
            displayName="SugarTab"
            description="%s"
            authors="castledking"
            displayURL="%s"
            logoFile="assets/sugartab/icon.png"
            iconFile="assets/sugartab/icon.png"

            [[mixins]]
            config="%s"

            [[dependencies.sugartab]]
            modId="minecraft"
            type="required"
            versionRange="%s"
            ordering="NONE"
            side="CLIENT"

            [[dependencies.sugartab]]
            modId="vianeoforgeplus"
            type="optional"
            reason="SugarTab completes commands on servers before 1.13, which only this mod lets you join"
            versionRange="[4,)"
            ordering="NONE"
            side="CLIENT"
            """).formatted(ISSUES, this.getModVersion().get(), DESCRIPTION, HOMEPAGE, PackTask.MIXINS, versions).getBytes(StandardCharsets.UTF_8));
    }

    private void forge(Map<String, Map<String, byte[]>> parts, Map<String, byte[]> files) throws IOException {
        TreeSet<String> access = new TreeSet<>();
        parts.forEach((version, part) -> {
            move(version, part, PackTask.ACCESS_FORGE, access, files);
            if (!files.containsKey(CLIENT + "v" + version.replace('.', '_') + "/ForgeClient.class")) {
                throw new GradleException("SugarTabForge has nothing to start on " + version);
            }
        });
        for (Map.Entry<String, byte[]> file : files.entrySet()) {
            if (file.getKey().endsWith(".class")) {
                file.setValue(Jars.java7(file.getValue()));
            }
        }
        files.put("META-INF/MANIFEST.MF", ("Manifest-Version: 1.0\r\nFMLAT: sugartab_at.cfg\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        files.put(PackTask.ACCESS_FORGE, PackTask.text(access)); // members have a number that no version gives to another one
        JsonObject info = new JsonObject();
        info.addProperty("modid", "sugartab");
        info.addProperty("name", "SugarTab");
        info.addProperty("description", DESCRIPTION);
        info.addProperty("version", this.getModVersion().get());
        info.addProperty("url", HOMEPAGE);
        info.addProperty("logoFile", "/assets/sugartab/icon.png");
        info.add("authorList", PackTask.array(List.of("castledking")));
        JsonArray list = new JsonArray();
        list.add(info);
        files.put("mcmod.info", PackTask.json(list));
        JsonObject pack = new JsonObject(), resources = new JsonObject(); // 1.6 warns about mods without this file
        pack.addProperty("pack_format", 1);
        pack.addProperty("description", "SugarTab");
        resources.add("pack", pack);
        files.put("pack.mcmeta", PackTask.json(resources));
    }

    /** In Quilt's own format, so that nobody can put this into Fabric Loader, or the one for Ornithe next to it. */
    private void quilt(Map<String, Map<String, byte[]>> parts, Map<String, byte[]> files) throws IOException {
        List<String> jars = new ArrayList<>();
        for (Map.Entry<String, Map<String, byte[]>> part : parts.entrySet()) {
            JsonObject depends = new JsonObject();
            depends.addProperty("id", "minecraft");
            depends.add("versions", PackTask.array(this.getGameVersions().get().get(part.getKey()).stream().map(version -> "=" + version).toList()));
            JsonObject loader = this.quiltLoader("sugartab-client", this.getModVersion().get() + ".mc" + part.getKey().replace('_', '-'), "SugarTab for " + part.getKey(), depends);
            loader.addProperty("load_type", "if_possible");
            JsonObject mod = quiltMod(loader), menu = new JsonObject();
            mod.addProperty("mixin", PackTask.MIXINS);
            mod.addProperty("access_widener", PackTask.ACCESS_FABRIC);
            menu.addProperty("parent", "sugartab");
            mod.add("modmenu", menu);
            part.getValue().put("quilt.mod.json", PackTask.json(mod));
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            Jars.write(bytes, part.getValue());
            jars.add("META-INF/jars/sugartab-client-" + part.getKey() + ".jar");
            files.put(jars.getLast(), bytes.toByteArray());
        }
        JsonObject client = new JsonObject();
        client.addProperty("id", "sugartab-client");
        client.addProperty("versions", "*");
        client.addProperty("reason", "SugarTab has nothing for this version of Minecraft");
        JsonObject loader = this.quiltLoader("sugartab", this.getModVersion().get(), "SugarTab", client);
        loader.getAsJsonObject("metadata").addProperty("icon", "assets/sugartab/icon.png");
        loader.add("jars", PackTask.array(jars));
        loader.add("entrypoints", this.menu());
        JsonObject mod = quiltMod(loader), menu = new JsonObject();
        menu.add("links", links());
        mod.add("modmenu", menu);
        files.put("quilt.mod.json", PackTask.json(mod));
    }

    private JsonObject quiltLoader(String id, String version, String name, JsonObject depends) {
        JsonObject loader = new JsonObject(), metadata = new JsonObject(), contributors = new JsonObject(), contact = new JsonObject();
        loader.addProperty("group", "codes.castled");
        loader.addProperty("id", id);
        loader.addProperty("version", version);
        metadata.addProperty("name", name);
        metadata.addProperty("description", DESCRIPTION);
        contributors.addProperty("castledking", "Owner");
        metadata.add("contributors", contributors);
        contact.addProperty("homepage", HOMEPAGE);
        contact.addProperty("sources", SOURCES);
        contact.addProperty("issues", ISSUES);
        metadata.add("contact", contact);
        metadata.addProperty("license", "GPL-3.0-only");
        loader.add("metadata", metadata);
        loader.addProperty("intermediate_mappings", "net.fabricmc:intermediary");
        JsonArray all = new JsonArray();
        all.add(depends);
        loader.add("depends", all);
        return loader;
    }

    private static JsonObject quiltMod(JsonObject loader) {
        JsonObject mod = new JsonObject(), minecraft = new JsonObject();
        mod.addProperty("schema_version", 1);
        mod.add("quilt_loader", loader);
        minecraft.addProperty("environment", "client");
        mod.add("minecraft", minecraft);
        return mod;
    }

    /** What Mod Menu starts for the button to the settings. It is in the small mods, which all have it at the same place. */
    private JsonObject menu() {
        JsonObject entrypoints = new JsonObject();
        entrypoints.add("modmenu", PackTask.array(List.of(CLIENT.replace('/', '.') + PackTask.menu(this.getLoader().get()))));
        return entrypoints;
    }

    private static JsonObject links() {
        JsonObject links = new JsonObject();
        links.addProperty("modmenu.discord", DISCORD);
        return links;
    }

    private void fabric(Map<String, Map<String, byte[]>> parts, Map<String, byte[]> files) throws IOException {
        TreeSet<String> all = new TreeSet<>();
        JsonArray jars = new JsonArray();
        for (Map.Entry<String, Map<String, byte[]>> part : parts.entrySet()) {
            List<String> names = this.getGameVersions().get().get(part.getKey());
            all.addAll(names);
            // the number of the game is only there for logs, versions with a plus are the same for the loader
            JsonObject mod = this.mod("sugartab-client", this.getModVersion().get() + ".mc" + part.getKey().replace('_', '-'), "SugarTab for " + part.getKey(), names);
            mod.addProperty("accessWidener", PackTask.ACCESS_FABRIC);
            mod.add("mixins", PackTask.array(List.of(PackTask.MIXINS)));
            JsonObject menu = new JsonObject(), custom = new JsonObject();
            if (this.getLoader().get().equals("legacy-fabric")) { // its Mod Menu would show something without a name in place of a parent
                menu.add("badges", PackTask.array(List.of("library")));
            } else {
                menu.addProperty("parent", "sugartab");
            }
            custom.add("modmenu", menu);
            mod.add("custom", custom);
            part.getValue().put("fabric.mod.json", PackTask.json(mod));
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            Jars.write(bytes, part.getValue());
            String file = "META-INF/jars/sugartab-client-" + part.getKey() + ".jar";
            files.put(file, bytes.toByteArray());
            JsonObject jar = new JsonObject();
            jar.addProperty("file", file);
            jars.add(jar);
        }
        JsonObject mod = this.mod("sugartab", this.getModVersion().get(), "SugarTab", all);
        mod.addProperty("icon", "assets/sugartab/icon.png");
        mod.getAsJsonObject("depends").addProperty("fabricloader", ">=0.14.0");
        mod.getAsJsonObject("depends").addProperty("sugartab-client", "*");
        mod.add("jars", jars);
        mod.add("entrypoints", this.menu());
        JsonObject menu = new JsonObject(), custom = new JsonObject();
        menu.add("links", links());
        custom.add("modmenu", menu);
        mod.add("custom", custom);
        if (this.getLoader().get().equals("fabric")) {
            JsonObject recommends = new JsonObject();
            recommends.addProperty("viafabricplus", "*"); // without it there is no server on which this does something
            mod.add("recommends", recommends);
        }
        files.put("fabric.mod.json", PackTask.json(mod));
    }

    private JsonObject mod(String id, String version, String name, Iterable<String> gameVersions) {
        JsonObject mod = new JsonObject();
        mod.addProperty("schemaVersion", 1);
        mod.addProperty("id", id);
        mod.addProperty("version", version);
        mod.addProperty("name", name);
        mod.addProperty("description", DESCRIPTION);
        mod.add("authors", PackTask.array(List.of("castledking")));
        mod.addProperty("license", "GPL-3.0-only");
        mod.addProperty("environment", "client");
        JsonObject contact = new JsonObject();
        contact.addProperty("homepage", HOMEPAGE);
        contact.addProperty("sources", SOURCES);
        contact.addProperty("issues", ISSUES);
        mod.add("contact", contact);
        JsonObject depends = new JsonObject();
        depends.add("minecraft", PackTask.array(gameVersions));
        mod.add("depends", depends);
        return mod;
    }
}
