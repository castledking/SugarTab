package codes.castled.sugartab.protocol;

import codes.castled.sugartab.command.CommandTree;
import codes.castled.sugartab.command.CommandTree.Node;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.Deflater;

/** What a server sends, written down once more so that the client does not only agree with itself. */
public final class ServerSide {
    private ServerSide() {
    }

    public static byte[] welcome(int version, int perSecond, int longest) {
        return new Out().number(1).number(version).number(perSecond).number(longest).bytes();
    }

    /** @param pairs a suggestion, its tooltip, the next suggestion, and so on */
    public static byte[] answer(int id, int start, int end, int[] spans, int errorAt, String error, String... pairs) {
        Out out = new Out().number(3).number(id).number(start).number(end).number(pairs.length / 2);
        for (String text : pairs) {
            out.text(text);
        }
        out.number(spans.length / 3);
        for (int number : spans) {
            out.number(number);
        }
        return out.number(errorAt + 1).text(error).bytes();
    }

    public static byte[] pack(CommandTree tree) {
        List<Node> nodes = new ArrayList<Node>();
        Map<Node, Integer> seen = new IdentityHashMap<Node, Integer>();
        nodes.add(tree.root);
        seen.put(tree.root, 0);
        for (int i = 0; i < nodes.size(); i++) {
            for (Node child : nodes.get(i).children()) {
                if (!seen.containsKey(child)) {
                    seen.put(child, nodes.size());
                    nodes.add(child);
                }
            }
        }
        List<String> texts = new ArrayList<String>();
        Out body = new Out().number(nodes.size());
        for (Node node : nodes) {
            boolean range = node.least != Double.NEGATIVE_INFINITY || node.most != Double.POSITIVE_INFINITY;
            int kind = node.literal != null ? 1 : node.argument != null ? 2 : 0;
            body.number(kind | (node.executable ? 4 : 0) | (node.description.isEmpty() ? 0 : 16) | (range ? 32 : 0));
            if (kind == 1) {
                body.number(index(texts, node.literal));
            } else if (kind == 2) {
                body.number(index(texts, node.argument)).number(index(texts, node.type)).number(node.shape);
            }
            if (range) {
                body.fixed(Double.doubleToLongBits(node.least)).fixed(Double.doubleToLongBits(node.most));
            }
            if (!node.description.isEmpty()) {
                body.number(index(texts, node.description));
            }
            body.number(node.children().size());
            for (Node child : node.children()) {
                body.number(seen.get(child));
            }
        }
        Out out = new Out().number(texts.size());
        for (String text : texts) {
            out.text(text);
        }
        return deflate(out.raw(body.bytes()).bytes());
    }

    private static int index(List<String> texts, String text) {
        if (!texts.contains(text)) {
            texts.add(text);
        }
        return texts.indexOf(text);
    }

    static byte[] deflate(byte[] bytes) {
        Deflater deflater = new Deflater();
        deflater.setInput(bytes);
        deflater.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        while (!deflater.finished()) {
            out.write(buffer, 0, deflater.deflate(buffer));
        }
        deflater.end();
        return out.toByteArray();
    }

    public static List<byte[]> parts(long id, byte[] packed, int size) {
        List<byte[]> parts = new ArrayList<byte[]>();
        int count = Math.max(1, (packed.length + size - 1) / size);
        for (int part = 0; part < count; part++) {
            parts.add(new Out().number(2).fixed(id).number(part).number(count).raw(Arrays.copyOfRange(packed, part * size, Math.min(packed.length, (part + 1) * size))).bytes());
        }
        return parts;
    }
}
