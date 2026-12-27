package codes.castled.sugartab.build;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

/** Classes of a jar, and what is in them and above them. */
final class Types {
    private final Map<String, byte[]> bytes = new HashMap<>();
    /** Only those that somebody asked for, as modern versions have ten thousand. */
    private final Map<String, ClassNode> types = new HashMap<>();

    /** A member, and the class that really has it. */
    record Found(ClassNode owner, String name, String descriptor, int access) {
        boolean isMethod() {
            return this.descriptor.startsWith("(");
        }
    }

    static Types of(Path... jars) throws IOException {
        Types types = new Types();
        for (Path jar : jars) {
            types.add(Jars.read(jar, ".class"));
        }
        return types;
    }

    void add(Map<String, byte[]> classes) {
        classes.forEach((file, bytes) -> this.bytes.put(file.substring(0, file.length() - ".class".length()), bytes));
    }

    ClassNode get(String name) {
        byte[] bytes = this.bytes.get(name);
        return bytes == null ? null : this.types.computeIfAbsent(name, key -> {
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        });
    }

    /** Null when no class that is known has it. */
    Found find(String owner, String name, String descriptor) {
        ClassNode type = this.get(owner);
        if (type == null) {
            return null;
        }
        if (descriptor.startsWith("(")) {
            for (MethodNode method : type.methods) {
                if (method.name.equals(name) && method.desc.equals(descriptor)) {
                    return new Found(type, name, descriptor, method.access);
                }
            }
        } else {
            for (FieldNode field : type.fields) {
                if (field.name.equals(name) && field.desc.equals(descriptor)) {
                    return new Found(type, name, descriptor, field.access);
                }
            }
        }
        Found found = type.superName == null ? null : this.find(type.superName, name, descriptor);
        for (int i = 0; found == null && i < type.interfaces.size(); i++) {
            found = this.find(type.interfaces.get(i), name, descriptor);
        }
        return found;
    }

    /** Whether all classes above are known, so that something that was not found is really not there. */
    boolean isComplete(String owner) {
        for (ClassNode type = this.get(owner); ; type = this.get(type.superName)) {
            if (type == null) {
                return false;
            }
            for (String above : type.interfaces) {
                if (!above.startsWith("java/") && !this.isComplete(above)) {
                    return false;
                }
            }
            if (type.superName.equals("java/lang/Object")) {
                return true;
            }
        }
    }

    /** Everything that the code of a class uses: classes as {owner}, members as {owner, name, descriptor}, and calls to a superclass with "super". */
    static Set<List<String>> uses(ClassNode type) {
        Set<List<String>> uses = new HashSet<>();
        for (MethodNode method : type.methods) {
            for (AbstractInsnNode instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call) {
                    uses.add(call.getOpcode() == Opcodes.INVOKESPECIAL && !call.name.equals("<init>") ? List.of(call.owner, call.name, call.desc, "super") : List.of(call.owner, call.name, call.desc));
                } else if (instruction instanceof FieldInsnNode field) {
                    uses.add(List.of(field.owner, field.name, field.desc));
                } else if (instruction instanceof TypeInsnNode use) {
                    uses.add(List.of(use.desc.startsWith("[") ? Type.getType(use.desc).getElementType().getInternalName() : use.desc));
                } else if (instruction instanceof InvokeDynamicInsnNode dynamic) {
                    for (Object argument : dynamic.bsmArgs) {
                        if (argument instanceof org.objectweb.asm.Handle handle) {
                            uses.add(List.of(handle.getOwner(), handle.getName(), handle.getDesc()));
                        }
                    }
                }
            }
            for (Type argument : Type.getArgumentTypes(method.desc)) {
                if (argument.getSort() == Type.OBJECT) {
                    uses.add(List.of(argument.getInternalName()));
                }
            }
        }
        if (type.superName != null) {
            uses.add(List.of(type.superName));
        }
        return uses;
    }

    static boolean isPublic(int access) {
        return (access & Opcodes.ACC_PUBLIC) != 0;
    }
}
