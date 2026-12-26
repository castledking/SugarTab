package codes.castled.sugartab.protocol;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/** Writes numbers and texts in the way that Minecraft has done it since 1.7. */
public final class Out {
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();

    public Out number(int value) {
        while ((value & ~0x7F) != 0) {
            this.out.write(value & 0x7F | 0x80);
            value >>>= 7;
        }
        this.out.write(value);
        return this;
    }

    public Out fixed(long value) {
        for (int shift = 56; shift >= 0; shift -= 8) {
            this.out.write((int) (value >>> shift));
        }
        return this;
    }

    public Out text(String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        return this.number(bytes.length).raw(bytes);
    }

    public Out raw(byte[] bytes) {
        return this.raw(bytes, bytes.length);
    }

    Out raw(byte[] bytes, int length) {
        this.out.write(bytes, 0, length);
        return this;
    }

    public int size() {
        return this.out.size();
    }

    public byte[] bytes() {
        return this.out.toByteArray();
    }
}
