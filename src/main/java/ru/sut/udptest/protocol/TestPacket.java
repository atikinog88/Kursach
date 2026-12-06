package ru.sut.udptest.protocol;

import java.net.DatagramPacket;
import java.nio.ByteBuffer;
import java.util.Optional;

public record TestPacket(byte type, int sessionId, long seq, long sendTimeUs, long totalSent) {

    public static final int MAGIC = 0x55445054;
    public static final byte TYPE_DATA = 1;
    public static final byte TYPE_FIN = 2;
    public static final int HEADER_SIZE = 33;

    public static TestPacket data(int sessionId, long seq, long sendTimeUs) {
        return new TestPacket(TYPE_DATA, sessionId, seq, sendTimeUs, 0);
    }

    public static TestPacket fin(int sessionId, long seq, long sendTimeUs, long totalSent) {
        return new TestPacket(TYPE_FIN, sessionId, seq, sendTimeUs, totalSent);
    }

    public boolean isData() {
        return type == TYPE_DATA;
    }

    public boolean isFin() {
        return type == TYPE_FIN;
    }

    public int encode(byte[] buf) {
        if (buf == null || buf.length < HEADER_SIZE) {
            throw new IllegalArgumentException("Буфер меньше заголовка: нужно " + HEADER_SIZE + " байт");
        }
        ByteBuffer.wrap(buf, 0, HEADER_SIZE)
                .putInt(MAGIC)
                .put(type)
                .putInt(sessionId)
                .putLong(seq)
                .putLong(sendTimeUs)
                .putLong(totalSent);
        return HEADER_SIZE;
    }

    public static Optional<TestPacket> decode(byte[] data, int offset, int length) {
        if (data == null || offset < 0 || length < HEADER_SIZE || offset + length > data.length) {
            return Optional.empty();
        }
        ByteBuffer b = ByteBuffer.wrap(data, offset, length);
        if (b.getInt() != MAGIC) {
            return Optional.empty();
        }
        byte type = b.get();
        if (type != TYPE_DATA && type != TYPE_FIN) {
            return Optional.empty();
        }
        int sessionId = b.getInt();
        long seq = b.getLong();
        long sendTime = b.getLong();
        long totalSent = b.getLong();
        if (type == TYPE_FIN && totalSent < 0) {
            return Optional.empty();
        }
        return Optional.of(new TestPacket(type, sessionId, seq, sendTime, totalSent));
    }

    public static Optional<TestPacket> decode(byte[] data, int length) {
        return decode(data, 0, length);
    }

    public static Optional<TestPacket> decode(DatagramPacket p) {
        return decode(p.getData(), p.getOffset(), p.getLength());
    }
}