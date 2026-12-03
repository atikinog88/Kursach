package ru.sut.udptest.protocol;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class TestPacketTest {

    @Test
    void dataPacketRoundTrip() {
        byte[] buf = new byte[1400];
        TestPacket.data(12345, 7, 1_000_000L).encode(buf, 1400);

        TestPacket p = TestPacket.decode(buf, 0, 1400);

        assertNotNull(p);
        assertEquals(TestPacket.TYPE_DATA, p.getType());
        assertEquals(12345, p.getSessionId());
        assertEquals(7, p.getSeq());
        assertEquals(1_000_000L, p.getSendTimeUs());
        assertEquals(0, p.getTotalSent());
        assertFalse(p.isFin());
    }

    @Test
    void finPacketRoundTrip() {
        byte[] buf = new byte[64];
        TestPacket.fin(-1, 999, 5L, 1000).encode(buf, 64);

        TestPacket p = TestPacket.decode(buf, 0, 64);

        assertNotNull(p);
        assertTrue(p.isFin());
        assertEquals(-1, p.getSessionId());
        assertEquals(1000, p.getTotalSent());
    }

    @Test
    void headerStartsWithUdptInBigEndian() {
        byte[] buf = new byte[64];
        TestPacket.data(1, 0, 0).encode(buf, 64);
        assertEquals('U', buf[0]);
        assertEquals('D', buf[1]);
        assertEquals('P', buf[2]);
        assertEquals('T', buf[3]);
    }

    @Test
    void decodeWithOffset() {
        byte[] packet = new byte[64];
        TestPacket.data(42, 3, 100).encode(packet, 64);
        byte[] big = new byte[100];
        System.arraycopy(packet, 0, big, 10, 64);

        TestPacket p = TestPacket.decode(big, 10, 64);

        assertNotNull(p);
        assertEquals(42, p.getSessionId());
        assertEquals(3, p.getSeq());
    }

    @Test
    void tooShortPacketRejected() {
        byte[] buf = new byte[64];
        TestPacket.data(1, 0, 0).encode(buf, 64);
        assertNull(TestPacket.decode(buf, 0, TestPacket.HEADER_SIZE - 1));
    }

    @Test
    void wrongMagicRejected() {
        byte[] buf = new byte[64];
        TestPacket.data(1, 0, 0).encode(buf, 64);
        buf[0] = 'X';
        assertNull(TestPacket.decode(buf, 0, 64));
    }

    @Test
    void unknownTypeRejected() {
        byte[] buf = new byte[64];
        TestPacket.data(1, 0, 0).encode(buf, 64);
        buf[4] = 99;
        assertNull(TestPacket.decode(buf, 0, 64));
    }

    @Test
    void negativeSeqRejected() {
        byte[] buf = new byte[64];
        TestPacket.data(1, 0, 0).encode(buf, 64);
        buf[9] = (byte) 0x80; // старший бит seq — число становится отрицательным
        assertNull(TestPacket.decode(buf, 0, 64));
    }

    @Test
    void badBoundsRejected() {
        byte[] buf = new byte[100];
        assertNull(TestPacket.decode(null, 0, 10));
        assertNull(TestPacket.decode(buf, -1, 50));
        assertNull(TestPacket.decode(buf, 0, -1));
        assertNull(TestPacket.decode(buf, 90, 50));
        assertNull(TestPacket.decode(buf, 200, 0));
    }

    @Test
    void integerOverflowInBoundsCheckRejected() {
        assertNull(TestPacket.decode(new byte[100], 10, Integer.MAX_VALUE));
    }

    @Test
    void encodeRejectsBadSize() {
        byte[] buf = new byte[64];
        TestPacket p = TestPacket.data(1, 0, 0);
        assertThrows(IllegalArgumentException.class, () -> p.encode(buf, 10));
        assertThrows(IllegalArgumentException.class, () -> p.encode(buf, 65));
        assertThrows(IllegalArgumentException.class, () -> p.encode(null, 64));
    }

    @Test
    void factoryRejectsNegativeValues() {
        assertThrows(IllegalArgumentException.class, () -> TestPacket.data(1, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> TestPacket.fin(1, 0, 0, -5));
    }

    @Test
    void randomGarbageNeverThrows() {
        Random rnd = new Random(42); // фиксированный seed: одинаковые данные при каждом запуске
        for (int i = 0; i < 10_000; i++) {
            byte[] junk = new byte[rnd.nextInt(200)];
            rnd.nextBytes(junk);
            if (junk.length >= 4 && rnd.nextBoolean()) {
                junk[0] = 'U'; junk[1] = 'D'; junk[2] = 'P'; junk[3] = 'T';
            }
            assertDoesNotThrow(() -> TestPacket.decode(junk, 0, junk.length));
        }
    }
}