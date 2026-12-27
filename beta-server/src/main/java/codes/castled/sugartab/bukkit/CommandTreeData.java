package codes.castled.sugartab.bukkit;

import codes.castled.sugartab.protocol.Out;
import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.Deflater;

/** The commands of some players, packed as docs/protocol.md says. */
final class CommandTreeData {
    private static final int LITERAL = 1, ARGUMENT = 2, RUNS = 4, DESCRIBED = 16;
    private static final int TREE = 2, WORD = 0, REST = 1;

    /** Belongs to the content, never 0. */
    final long id;
    private final byte[] packed;

    private CommandTreeData(byte[] bytes) {
        this.packed = deflate(bytes);
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(bytes);
            long id = 0;
            for (int i = 0; i < 8; i++) id = id << 8 | hash[i] & 0xFF;
            this.id = id == 0 ? 1 : id;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    List<byte[]> messages(int longest) {
        int size = longest - 32, count = (this.packed.length + size - 1) / size;
        List<byte[]> messages = new ArrayList<byte[]>();
        for (int part = 0; part < count; part++) {
            messages.add(new Out().number(TREE).fixed(this.id).number(part).number(count)
                .raw(Arrays.copyOfRange(this.packed, part * size, Math.min(this.packed.length, (part + 1) * size))).bytes());
        }
        return messages;
    }

    private static byte[] deflate(byte[] bytes) {
        Deflater deflater = new Deflater();
        deflater.setInput(bytes);
        deflater.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        while (!deflater.finished()) out.write(buffer, 0, deflater.deflate(buffer));
        deflater.end();
        return out.toByteArray();
    }

    static final class Builder {
        private final Map<String, Integer> texts = new LinkedHashMap<String, Integer>();
        private final List<Out> nodes = new ArrayList<Out>();
        private final List<Integer> commands = new ArrayList<Integer>();

        private int text(String text) {
            Integer index = this.texts.get(text);
            if (index == null) this.texts.put(text, index = this.texts.size());
            return index;
        }

        private int node(Out node) {
            this.nodes.add(node);
            return this.nodes.size(); // the root is 0
        }

        /** The last argument takes all the rest, because a usage never says for sure how many there are. */
        void add(String label, Usages.Usage usage) {
            int next = -1;
            for (int i = usage.arguments.size() - 1; i >= 0; i--) {
                Usages.Argument argument = usage.arguments.get(i);
                boolean last = next < 0;
                Out node = new Out().number(ARGUMENT | (last || usage.arguments.get(i + 1).optional ? RUNS : 0)).number(this.text(argument.name))
                    .number(this.text(last ? "brigadier:string" : "minecraft:word")).number(last ? REST : WORD);
                next = this.node(last ? node.number(0) : node.number(1).number(next));
            }
            boolean described = !usage.description.isEmpty(), runs = usage.arguments.isEmpty() || usage.arguments.get(0).optional;
            Out node = new Out().number(LITERAL | (runs ? RUNS : 0) | (described ? DESCRIBED : 0)).number(this.text(label));
            if (described) node.number(this.text(usage.description));
            this.commands.add(this.node(next < 0 ? node.number(0) : node.number(1).number(next)));
        }

        CommandTreeData build() {
            Out out = new Out().number(this.texts.size());
            for (String text : this.texts.keySet()) out.text(text);
            out.number(this.nodes.size() + 1).number(0).number(this.commands.size());
            for (int command : this.commands) out.number(command);
            for (Out node : this.nodes) out.raw(node.bytes());
            return new CommandTreeData(out.bytes());
        }
    }
}
