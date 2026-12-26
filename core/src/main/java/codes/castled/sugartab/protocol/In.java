package codes.castled.sugartab.protocol;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Reads what {@link Out} writes. Whatever is wrong with the bytes, it ends in an IllegalArgumentException. */
public final class In {
    private final byte[] bytes;
    private int at;

    public In(byte[] bytes) {
        this.bytes = bytes;
    }

    private int next() {
        if (this.at >= this.bytes.length) {
            throw new IllegalArgumentException("Too short");
        }
        return this.bytes[this.at++];
    }

    public int number() {
        int value = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            int next = this.next();
            value |= (next & 0x7F) << shift;
            if (next >= 0) {
                return value;
            }
        }
        throw new IllegalArgumentException("Number too long");
    }

    /** How many things come next, when each of them has at least so many bytes. */
    public int count(int least) {
        int count = this.number();
        if (count < 0 || count > (this.bytes.length - this.at) / least) {
            throw new IllegalArgumentException("Too short for " + count);
        }
        return count;
    }

    public long fixed() {
        long value = 0;
        for (int i = 0; i < 8; i++) {
            value = value << 8 | this.next() & 0xFF;
        }
        return value;
    }

    public String text() {
        int length = this.count(1);
        String text = new String(this.bytes, this.at, length, StandardCharsets.UTF_8);
        this.at += length;
        return text;
    }

    public byte[] rest() {
        byte[] rest = Arrays.copyOfRange(this.bytes, this.at, this.bytes.length);
        this.at = this.bytes.length;
        return rest;
    }
}
