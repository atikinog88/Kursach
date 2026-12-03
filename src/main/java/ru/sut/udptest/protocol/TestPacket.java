package ru.sut.udptest.protocol;
import java.nio.ByteBuffer;
import java.util.Arrays;

public final class TestPacket {

    public static final int MAGIC = 0x55445054; // "UDPT"
    public static final byte TYPE_DATA = 1;
    public static final byte TYPE_FIN = 2;
    public static final int HEADER_SIZE = 33;

    private final byte type;
    private final int sessionId;
    private final long seq;
    private final long sendTimeUs;
    private final long totalSent;

    private TestPacket(byte type, int sessionId, long seq, long sendTimeUs, long totalSent) {
        this.type = type;
        this.sessionId = sessionId;
        this.seq = seq;
        this.sendTimeUs = sendTimeUs;
        this.totalSent = totalSent;
    }

    public static TestPacket data(int sessionId, long seq, long sendTimeUs) {
        if (seq < 0) {
            throw new IllegalArgumentException("seq не может быть отрицательным");
        }
        return new TestPacket(TYPE_DATA, sessionId, seq, sendTimeUs, 0);
    }

    public static TestPacket fin(int sessionId, long seq, long sendTimeUs, long totalSent) {
        if (seq < 0 || totalSent < 0) {
            throw new IllegalArgumentException("seq и totalSent не могут быть отрицательными");
        }
        return new TestPacket(TYPE_FIN, sessionId, seq, sendTimeUs, totalSent);
    }

    public void encode(byte[] buf, int packetSize) {
        if (buf == null) {
            throw new IllegalArgumentException("буфер не задан");
        }
        if (packetSize < HEADER_SIZE || packetSize > buf.length) {
            throw new IllegalArgumentException(
                    "размер пакета должен быть от " + HEADER_SIZE + " до " + buf.length);
        }
        ByteBuffer bb = ByteBuffer.wrap(buf, 0, packetSize);
        bb.putInt(MAGIC);
        bb.put(type);
        bb.putInt(sessionId);
        bb.putLong(seq);
        bb.putLong(sendTimeUs);
        bb.putLong(totalSent);
        Arrays.fill(buf, HEADER_SIZE, packetSize, (byte) 0);
    }

    public static TestPacket decode(byte[] data, int offset, int length) {
        if (data == null || offset < 0 || length < 0) {
            return null;
        }
        // Вычитание вместо offset + length: сумма двух больших int переполняется
        if (offset > data.length || length > data.length - offset) {
            return null;
        }
        if (length < HEADER_SIZE) {
            return null;
        }
        ByteBuffer bb = ByteBuffer.wrap(data, offset, length);
        if (bb.getInt() != MAGIC) {
            return null;
        }
        byte type = bb.get();
        if (type != TYPE_DATA && type != TYPE_FIN) {
            return null;
        }
        int sessionId = bb.getInt();
        long seq = bb.getLong();
        long sendTimeUs = bb.getLong();
        long totalSent = bb.getLong();
        if (seq < 0 || totalSent < 0) {
            return null;
        }
        if (type == TYPE_DATA && totalSent != 0) {
            return null;
        }
        return new TestPacket(type, sessionId, seq, sendTimeUs, totalSent);
    }

    public byte getType() { return type; }
    public int getSessionId() { return sessionId; }
    public long getSeq() { return seq; }
    public long getSendTimeUs() { return sendTimeUs; }
    public long getTotalSent() { return totalSent; }
    public boolean isFin() { return type == TYPE_FIN; }

    @Override
    public String toString() {
        return "TestPacket{type=" + type + ", sessionId=" + sessionId + ", seq=" + seq
                + ", sendTimeUs=" + sendTimeUs + ", totalSent=" + totalSent + "}";
    }
}