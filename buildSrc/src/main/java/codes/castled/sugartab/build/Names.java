package codes.castled.sugartab.build;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;
import net.fabricmc.tinyremapper.IMappingProvider;
import org.objectweb.asm.commons.Remapper;
import org.tukaani.xz.LZMAInputStream;

/** What classes and their members are called in one set of names, by what they are called in another one. */
final class Names {
    private final Map<String, String> classes = new HashMap<>();
    /** Owner, name and descriptor. Fields have no descriptor, as names of fields are unique in a class, and SRG has none. */
    private final Map<Member, String> members = new HashMap<>();

    record Member(String owner, String name, String descriptor) {
        boolean isMethod() {
            return !this.descriptor.isEmpty();
        }
    }

    boolean isEmpty() {
        return this.classes.isEmpty();
    }

    String type(String name) {
        return this.classes.getOrDefault(name, name);
    }

    String member(Member member) {
        return this.members.get(member);
    }

    /** From a zip with mappings/mappings.tiny, in the second version of that format. */
    static Names tiny(Path zip, String from, String to) throws IOException {
        List<String[]> lines = lines(zip, "mappings/mappings.tiny").stream().map(line -> line.split("\t", -1)).toList();
        List<String> spaces = Arrays.asList(lines.getFirst()).subList(3, lines.getFirst().length);
        int first = spaces.indexOf(from), second = spaces.indexOf(to);
        if (first < 0 || second < 0) {
            throw new IOException(zip + " only has " + spaces);
        }
        Names base = new Names(), names = new Names(); // descriptors are in the names of the first column
        for (String[] line : lines) {
            if (line[0].equals("c") && !line[1 + first].isEmpty()) {
                base.classes.put(line[1], line[1 + first]);
                names.classes.put(line[1 + first], line[1 + second].isEmpty() ? line[1 + first] : line[1 + second]);
            }
        }
        String owner = null;
        for (String[] line : lines) {
            if (line[0].equals("c")) {
                owner = line[1 + first];
            } else if (line.length > 4 && line[0].isEmpty() && (line[1].equals("m") || line[1].equals("f")) && !owner.isEmpty() && !line[3 + first].isEmpty()) {
                String name = line[3 + second].isEmpty() ? line[3 + first] : line[3 + second];
                names.members.put(new Member(owner, line[3 + first], line[1].equals("m") ? base.asRemapper().mapMethodDesc(line[2]) : ""), name);
            }
        }
        return names;
    }

    /** From MCP's joined.srg, or from a Forge of the time when it came packed inside. */
    static Names srg(Path zip) throws IOException {
        List<String> lines;
        try (ZipFile file = new ZipFile(zip.toFile())) {
            var packed = file.stream().filter(entry -> entry.getName().startsWith("deobfuscation_data")).findAny();
            InputStream in = packed.isPresent() ? new LZMAInputStream(file.getInputStream(packed.get())) : file.getInputStream(file.getEntry("joined.srg"));
            lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().toList();
        }
        Names names = new Names();
        for (String line : lines) {
            String[] parts = line.split(" ");
            if (parts[0].equals("CL:")) {
                names.classes.put(parts[1], parts[2]);
            } else if (parts[0].equals("FD:")) {
                names.members.put(new Member(before(parts[1]), after(parts[1]), ""), after(parts[2]));
            } else if (parts[0].equals("MD:")) {
                names.members.put(new Member(before(parts[1]), after(parts[1]), parts[2]), after(parts[3]));
            }
        }
        return names;
    }

    /** From the list that Mojang has next to each version. It starts at the real names. */
    static Names mojang(Path list) throws IOException {
        List<String> lines = Files.readAllLines(list);
        Names real = new Names();
        for (String line : lines) {
            if (!line.startsWith(" ") && !line.startsWith("#")) {
                String[] parts = line.split(" -> ");
                real.classes.put(parts[0].replace('.', '/'), parts[1].replace(":", "").replace('.', '/'));
            }
        }
        String owner = null;
        for (String line : lines) {
            if (line.startsWith("#")) {
                continue;
            }
            if (!line.startsWith(" ")) {
                owner = line.substring(0, line.indexOf(" -> ")).replace('.', '/');
                continue;
            }
            String[] parts = line.trim().split(" -> ");
            String member = parts[0].replaceAll("^(\\d+:\\d+:)", ""), type = member.substring(0, member.indexOf(' ')), name = member.substring(member.indexOf(' ') + 1);
            int arguments = name.indexOf('(');
            if (arguments < 0) {
                real.members.put(new Member(owner, name, ""), parts[1]);
            } else if (!name.startsWith("<")) {
                StringBuilder descriptor = new StringBuilder("(");
                for (String argument : name.substring(arguments + 1, name.indexOf(')')).split(",")) {
                    descriptor.append(argument.isEmpty() ? "" : descriptor(argument));
                }
                real.members.put(new Member(owner, name.substring(0, arguments), descriptor + ")" + descriptor(type)), parts[1]);
            }
        }
        return real.reversed();
    }

    /** Of a type how it is written in Java. */
    private static String descriptor(String type) {
        if (type.endsWith("[]")) {
            return "[" + descriptor(type.substring(0, type.length() - 2));
        }
        return switch (type) {
            case "void" -> "V";
            case "boolean" -> "Z";
            case "byte" -> "B";
            case "char" -> "C";
            case "short" -> "S";
            case "int" -> "I";
            case "long" -> "J";
            case "float" -> "F";
            case "double" -> "D";
            default -> "L" + type.replace('.', '/') + ";";
        };
    }

    private static String before(String path) {
        return path.substring(0, path.lastIndexOf('/'));
    }

    private static String after(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    private static List<String> lines(Path zip, String entry) throws IOException {
        try (ZipFile file = new ZipFile(zip.toFile())) {
            return new BufferedReader(new InputStreamReader(file.getInputStream(file.getEntry(entry)), StandardCharsets.UTF_8)).lines().toList();
        }
    }

    Names reversed() {
        Names reversed = new Names();
        this.classes.forEach((from, to) -> reversed.classes.put(to, from));
        Remapper remapper = this.asRemapper();
        this.members.forEach((member, to) -> reversed.members.put(new Member(this.type(member.owner()), to, member.isMethod() ? remapper.mapMethodDesc(member.descriptor()) : ""), member.name()));
        return reversed;
    }

    /** First these names, and then the other ones. Members that the other ones do not know are left out. */
    Names then(Names next) {
        Names all = new Names();
        this.classes.forEach((from, to) -> all.classes.put(from, next.type(to)));
        Remapper remapper = this.asRemapper();
        this.members.forEach((member, to) -> {
            String name = next.member(new Member(this.type(member.owner()), to, member.isMethod() ? remapper.mapMethodDesc(member.descriptor()) : ""));
            if (name != null) {
                all.members.put(member, name);
            }
        });
        return all;
    }

    Remapper asRemapper() {
        return new Remapper(org.objectweb.asm.Opcodes.ASM9) {
            @Override
            public String map(String name) {
                return Names.this.type(name);
            }
        };
    }

    IMappingProvider forTinyRemapper() {
        return out -> {
            this.classes.forEach(out::acceptClass);
            this.members.forEach((member, to) -> {
                IMappingProvider.Member key = new IMappingProvider.Member(member.owner(), member.name(), member.isMethod() ? member.descriptor() : null);
                if (member.isMethod()) {
                    out.acceptMethod(key, to);
                } else {
                    out.acceptField(key, to);
                }
            });
        };
    }
}
