package codes.castled.sugartab.build;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import net.fabricmc.tinyremapper.TinyRemapper;
import net.fabricmc.tinyremapper.extension.mixin.MixinExtension;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Reads, changes and writes jars. The same input always gives the same bytes. */
final class Jars {
    private Jars() {
    }

    static Map<String, byte[]> read(Path path, String suffix) throws IOException {
        Map<String, byte[]> files = new TreeMap<>();
        if (Files.isDirectory(path)) {
            try (var all = Files.walk(path)) {
                for (Path file : (Iterable<Path>) all.filter(Files::isRegularFile)::iterator) {
                    String name = path.relativize(file).toString().replace('\\', '/');
                    if (name.endsWith(suffix)) {
                        files.put(name, Files.readAllBytes(file));
                    }
                }
            }
            return files;
        }
        try (ZipFile zip = new ZipFile(path.toFile())) {
            for (ZipEntry entry : java.util.Collections.list(zip.entries())) {
                if (!entry.isDirectory() && entry.getName().endsWith(suffix)) {
                    files.put(entry.getName(), zip.getInputStream(entry).readAllBytes());
                }
            }
        }
        return files;
    }

    static void write(Path jar, Map<String, byte[]> files) throws IOException {
        Files.createDirectories(jar.getParent());
        try (OutputStream out = Files.newOutputStream(jar)) {
            write(out, files);
        }
    }

    static void write(OutputStream out, Map<String, byte[]> files) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            if (files.containsKey("META-INF/MANIFEST.MF")) {
                write(zip, "META-INF/MANIFEST.MF", files.get("META-INF/MANIFEST.MF")); // Forge expects it in the front
            }
            for (Map.Entry<String, byte[]> file : new TreeMap<>(files).entrySet()) {
                if (!file.getKey().equals("META-INF/MANIFEST.MF")) {
                    write(zip, file.getKey(), file.getValue());
                }
            }
        }
    }

    private static void write(ZipOutputStream zip, String name, byte[] bytes) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setTimeLocal(java.time.LocalDateTime.of(1980, 2, 1, 0, 0));
        zip.putNextEntry(entry);
        zip.write(bytes);
        zip.closeEntry();
    }

    static Map<String, byte[]> remap(Path input, Collection<Path> classpath, Names names, boolean mixins) throws IOException {
        if (names.isEmpty()) {
            return read(input, ".class");
        }
        TinyRemapper.Builder builder = TinyRemapper.newRemapper().withMappings(names.forTinyRemapper()).ignoreFieldDesc(true).ignoreConflicts(true).threads(4);
        if (mixins) {
            builder.extension(new MixinExtension());
        }
        TinyRemapper remapper = builder.build();
        Map<String, byte[]> classes = new TreeMap<>();
        try {
            remapper.readClassPath(classpath.toArray(Path[]::new));
            remapper.readInputs(input);
            remapper.apply((name, bytes) -> {
                synchronized (classes) {
                    classes.put(name + ".class", bytes);
                }
            });
        } finally {
            remapper.finish();
        }
        return classes;
    }

    /** FML before 1.7.10 can't read classes for Java 8, but has no problem with one that uses nothing which only these have. */
    static byte[] java7(byte[] type) throws IOException {
        ClassNode node = new ClassNode();
        new ClassReader(type).accept(node, ClassReader.SKIP_DEBUG);
        for (MethodNode method : node.methods) {
            boolean wrong = (node.access & Opcodes.ACC_INTERFACE) != 0 && (method.access & Opcodes.ACC_ABSTRACT) == 0;
            for (AbstractInsnNode instruction : method.instructions) {
                wrong |= instruction instanceof InvokeDynamicInsnNode || instruction instanceof MethodInsnNode call && call.itf && call.getOpcode() != Opcodes.INVOKEINTERFACE;
            }
            if (wrong) {
                throw new IOException(node.name + "." + method.name + " needs the class format of Java 8");
            }
        }
        type[6] = 0;
        type[7] = Opcodes.V1_7;
        return type;
    }

    /** Makes everything public, so the compiler lets the adapters use it. The finished mods ask the loader for the same. */
    static byte[] open(byte[] type) {
        ClassReader reader = new ClassReader(type);
        ClassWriter writer = new ClassWriter(0);
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            private boolean isInterface;

            private int open(int access) {
                return access & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED) | Opcodes.ACC_PUBLIC;
            }

            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                this.isInterface = (access & Opcodes.ACC_INTERFACE) != 0;
                super.visit(version, this.open(access) & ~Opcodes.ACC_FINAL, name, signature, superName, interfaces);
            }

            @Override
            public void visitInnerClass(String name, String outerName, String innerName, int access) {
                super.visitInnerClass(name, outerName, innerName, this.open(access) & ~Opcodes.ACC_FINAL);
            }

            @Override
            public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                return super.visitField(this.open(access) & (this.isInterface || value != null ? -1 : ~Opcodes.ACC_FINAL), name, descriptor, signature, value);
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                return super.visitMethod(name.equals("<clinit>") ? access : this.open(access) & ~Opcodes.ACC_FINAL, name, descriptor, signature, exceptions);
            }
        }, ClassReader.SKIP_CODE);
        return writer.toByteArray();
    }
}
