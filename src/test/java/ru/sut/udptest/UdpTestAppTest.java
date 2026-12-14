package ru.sut.udptest;

import org.junit.jupiter.api.Test;
import ru.sut.udptest.config.TestConfig;
import ru.sut.udptest.protocol.TestPacket;
import ru.sut.udptest.stats.StatsCollector;
import ru.sut.udptest.stats.StatsSnapshot;

import static org.junit.jupiter.api.Assertions.*;

class UdpTestAppTest {

    private static final int SESSION = 42;

    private static TestPacket data(long seq, long sendUs) {
        return new TestPacket(TestPacket.TYPE_DATA, SESSION, seq, sendUs, 0L);
    }

    @Test
    void packetSurvivesEncodeDecode() {
        byte[] buf = new byte[1400];
        int len = data(7, 123_456L).encode(buf);

        TestPacket got = TestPacket.decode(buf, len).orElseThrow();

        assertNotNull(got);
        assertEquals(7, got.seq());
        assertEquals(123_456L, got.sendTimeUs());
    }

    @Test
    void foreignDatagramIgnored() {
        byte[] junk = "hello, not a test packet".getBytes();
        assertTrue(TestPacket.decode(junk, junk.length).isEmpty());
    }

    @Test
    void lossAndJitterCounted() {
        StatsCollector c = new StatsCollector();
        c.onPacket(data(0, 0), 1400, 1_000);
        c.onPacket(data(1, 1_000), 1400, 2_000);
        c.onPacket(data(3, 3_000), 1400, 4_000);

        StatsSnapshot s = c.snapshot(4_000);
        assertEquals(3, s.received());
        assertEquals(1, s.lost());
        assertEquals(0.0, s.jitterMs(), 1e-9);
    }

    @Test
    void badSequenceNumbersRejected() {
        StatsCollector c = new StatsCollector();
        c.onPacket(data(-1, 0), 1400, 1_000);
        c.onPacket(data(StatsCollector.MAX_SEQ + 1, 0), 1400, 1_000);

        StatsSnapshot s = c.snapshot(4_000);
        assertEquals(2, s.rejected());
        assertEquals(0, s.received());
    }
    @Test
    void packetCountValidated() {
        TestConfig cfg = TestConfig.parse("127.0.0.1", "5000", "1400", "1000", "10000");
        assertEquals(10000, cfg.packetCount());
        assertThrows(IllegalArgumentException.class,
                () -> TestConfig.parse("127.0.0.1", "5000", "1400", "1000", "0"));
        assertThrows(IllegalArgumentException.class,
                () -> TestConfig.parse("127.0.0.1", "5000", "1400", "1000", "abc"));
    }

    private static TestPacket fin(long total) {
        return TestPacket.fin(SESSION, total, 0, total);
    }

    @Test
    void finOfUnknownSessionIgnored() {
        StatsCollector c = new StatsCollector();
        c.onPacket(data(0, 0), 1400, 1_000);
        c.onPacket(TestPacket.fin(99, 5, 0, 5), 33, 2_000);
        StatsSnapshot s = c.snapshot(2_000);
        assertEquals(SESSION, s.sessionId());
        assertEquals(1, s.received());
        assertFalse(s.finished());
    }

    @Test
    void finWithoutDataDoesNotStartSession() {
        StatsCollector c = new StatsCollector();
        c.onPacket(fin(10), 33, 1_000);
        assertNull(c.snapshot(1_000));
    }

    @Test
    void staleSessionDoesNotResetNewOne() {
        StatsCollector c = new StatsCollector();
        c.onPacket(data(0, 0), 1400, 1_000);
        c.onPacket(TestPacket.data(43, 0, 0), 1400, 2_000);
        c.onPacket(data(1, 0), 1400, 3_000);
        StatsSnapshot s = c.snapshot(3_000);
        assertEquals(43, s.sessionId());
        assertEquals(1, s.received());
        assertEquals(1, s.rejected());
    }

    @Test
    void finSmallerThanReceivedRejected() {
        StatsCollector c = new StatsCollector();
        for (int i = 0; i < 5; i++) {
            c.onPacket(data(i, i * 1_000L), 1400, i * 1_000L + 500);
        }
        c.onPacket(fin(3), 33, 6_000);
        StatsSnapshot s = c.snapshot(6_000);
        assertFalse(s.finished());
        assertEquals(1, s.rejected());
        assertEquals(5, s.expected());
    }

    @Test
    void repeatedFinAndDataAfterFinHandled() {
        StatsCollector c = new StatsCollector();
        c.onPacket(data(0, 0), 1400, 1_000);
        c.onPacket(fin(2), 33, 2_000);
        c.onPacket(fin(2), 33, 2_001);
        c.onPacket(fin(7), 33, 2_002);
        c.onPacket(data(5, 0), 1400, 2_003);
        StatsSnapshot s = c.snapshot(3_000);
        assertTrue(s.finished());
        assertEquals(2, s.expected());
        assertEquals(1, s.lost());
        assertEquals(2, s.rejected());
    }

    @Test
    void decodeRejectsBadHeaders() {
        byte[] buf = new byte[64];
        int len = new TestPacket(TestPacket.TYPE_FIN, SESSION, 3, 0, 5).encode(buf);
        assertTrue(TestPacket.decode(buf, len).isEmpty());
        len = new TestPacket(TestPacket.TYPE_DATA, SESSION, -1, 0, 0).encode(buf);
        assertTrue(TestPacket.decode(buf, len).isEmpty());
        assertTrue(TestPacket.decode(buf, Integer.MAX_VALUE, 33).isEmpty());
    }
}
