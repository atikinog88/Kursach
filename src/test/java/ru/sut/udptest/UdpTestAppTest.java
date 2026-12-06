package ru.sut.udptest;

import org.junit.jupiter.api.Test;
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
        c.onPacket(data(3, 3_000), 1400, 4_000);   // пакет 2 потерян

        StatsSnapshot s = c.snapshot(4_000);
        assertEquals(3, s.received());
        assertEquals(1, s.lost());
        assertEquals(0.0, s.jitterMs(), 1e-9);      // задержка постоянна, джиттер 0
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
}