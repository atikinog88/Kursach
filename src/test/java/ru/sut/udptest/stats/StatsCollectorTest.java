package ru.sut.udptest.stats;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.sut.udptest.protocol.TestPacket;
import static org.junit.jupiter.api.Assertions.*;

class StatsCollectorTest {

    private static final int SESSION = 777;
    private static final long T0 = 1_700_000_000_000_000L;
    private static final int SIZE = 1400;

    private StatsCollector stats;

    @BeforeEach
    void setUp() {
        stats = new StatsCollector();
    }

    private void recv(long seq) {
        long send = T0 + seq * 1_000;
        stats.onPacket(TestPacket.data(SESSION, seq, send), SIZE, send + 1_000);
    }

    private void fin(long total) {
        stats.onPacket(TestPacket.fin(SESSION, total, T0, total), TestPacket.HEADER_SIZE, T0);
    }

    private StatsSnapshot snap() {
        return stats.snapshot(T0 + 10_000_000);
    }

    @Test
    void noPacketsGivesNull() {
        assertNull(stats.snapshot(T0));
    }

    @Test
    void nullAndShortPacketsIgnored() {
        stats.onPacket(null, SIZE, T0);
        stats.onPacket(TestPacket.data(SESSION, 0, T0), 10, T0);
        assertNull(stats.snapshot(T0));
    }

    @Test
    void allReceivedNoLoss() {
        for (int i = 0; i < 100; i++) recv(i);
        fin(100);
        StatsSnapshot s = snap();
        assertTrue(s.finished());
        assertEquals(100, s.received());
        assertEquals(100, s.expected());
        assertEquals(0, s.lost());
        assertEquals(0.0, s.lossPercent());
        assertEquals(100L * SIZE, s.bytes());
    }

    @Test
    void lossCountedBeforeFin() {
        for (int i = 0; i < 10; i++) {
            if (i != 3 && i != 5) recv(i);
        }
        StatsSnapshot s = snap();
        assertFalse(s.finished());
        assertEquals(10, s.expected());
        assertEquals(2, s.lost());
        assertEquals(20.0, s.lossPercent(), 1e-9);
    }

    @Test
    void finRevealsTailLoss() {
        for (int i = 0; i < 8; i++) recv(i);
        assertEquals(0, snap().lost());
        fin(10);
        assertEquals(2, snap().lost());
        assertEquals(20.0, snap().lossPercent(), 1e-9);
    }

    @Test
    void finWithTooSmallTotalGivesNoNegativeLoss() {
        for (int i = 0; i < 10; i++) recv(i);
        fin(5);
        assertEquals(0, snap().lost());
        assertEquals(0.0, snap().lossPercent());
    }

    @Test
    void duplicatesIgnored() {
        recv(0);
        recv(1);
        recv(1);
        recv(2);
        StatsSnapshot s = snap();
        assertEquals(3, s.received());
        assertEquals(1, s.duplicates());
        assertEquals(0, s.lost());
    }

    @Test
    void outOfOrderCounted() {
        recv(0);
        recv(2);
        recv(1);
        StatsSnapshot s = snap();
        assertEquals(3, s.received());
        assertEquals(1, s.outOfOrder());
        assertEquals(0, s.lost());
    }

    @Test
    void veryLatePacketDropped() {
        recv(0);
        recv(2000);
        recv(500);
        StatsSnapshot s = snap();
        assertEquals(2, s.received());
        assertEquals(1, s.late());
    }

    @Test
    void hugeSeqRejected() {
        recv(0);
        stats.onPacket(TestPacket.data(SESSION, StatsCollector.MAX_SEQ + 1, T0), SIZE, T0);
        StatsSnapshot s = snap();
        assertEquals(1, s.expected());
        assertEquals(1, s.rejected());
    }

    @Test
    void delayMeasured() {
        stats.onPacket(TestPacket.data(SESSION, 0, T0), SIZE, T0 + 2_000);
        stats.onPacket(TestPacket.data(SESSION, 1, T0), SIZE, T0 + 4_000);
        StatsSnapshot s = snap();
        assertEquals(4.0, s.lastDelayMs(), 1e-9);
        assertEquals(2.0, s.minDelayMs(), 1e-9);
        assertEquals(3.0, s.avgDelayMs(), 1e-9);
        assertEquals(4.0, s.maxDelayMs(), 1e-9);
    }

    @Test
    void constantDelayGivesZeroJitter() {
        for (int i = 0; i < 100; i++) recv(i);
        assertEquals(0.0, snap().jitterMs(), 1e-9);
    }

    @Test
    void jitterByRfc3550() {
        stats.onPacket(TestPacket.data(SESSION, 0, T0), SIZE, T0 + 1_000);
        stats.onPacket(TestPacket.data(SESSION, 1, T0 + 1_000), SIZE, T0 + 4_000);
        assertEquals(0.125, snap().jitterMs(), 1e-9);
    }

    @Test
    void clockOffsetDoesNotAffectJitter() {
        long offset = 5_000_000;
        stats.onPacket(TestPacket.data(SESSION, 0, T0), SIZE, T0 + 1_000 + offset);
        stats.onPacket(TestPacket.data(SESSION, 1, T0 + 1_000), SIZE, T0 + 4_000 + offset);
        StatsSnapshot s = snap();
        assertEquals(0.125, s.jitterMs(), 1e-9);
        assertEquals(5001.0, s.minDelayMs(), 1e-9);
    }

    @Test
    void currentAndAverageRate() {
        for (int k = 0; k < 1000; k++) {
            long t = T0 + k * 1_000L;
            stats.onPacket(TestPacket.data(SESSION, k, t), SIZE, t);
        }
        StatsSnapshot s = stats.snapshot(T0 + 1_000_000);
        assertEquals(11_200_000.0, s.currentBps(), 1e-6);
        assertEquals(8.0 * 1_400_000 / 0.999, s.averageBps(), 1.0);
    }

    @Test
    void currentRateFallsToZeroWhenTrafficStops() {
        for (int i = 0; i < 100; i++) recv(i);
        assertEquals(0.0, stats.snapshot(T0 + 60_000_000).currentBps());
    }

    @Test
    void newSessionResetsStats() {
        for (int i = 0; i < 5; i++) recv(i);
        stats.onPacket(TestPacket.data(SESSION + 1, 0, T0), SIZE, T0 + 1_000);
        StatsSnapshot s = snap();
        assertEquals(SESSION + 1, s.sessionId());
        assertEquals(1, s.received());
    }

    @Test
    void resetClearsEverything() {
        recv(0);
        stats.reset();
        assertNull(snap());
    }

    @Test
    void extremeTimestampsDoNotBreakAnything() {
        assertDoesNotThrow(() -> {
            stats.onPacket(TestPacket.data(SESSION, 0, Long.MIN_VALUE), SIZE, Long.MAX_VALUE);
            stats.onPacket(TestPacket.data(SESSION, 1, Long.MAX_VALUE), SIZE, Long.MIN_VALUE);
            stats.snapshot(Long.MAX_VALUE);
        });
    }

    @Test
    void concurrentAccessIsSafe() throws InterruptedException {
        Thread writer = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) recv(i);
        });
        writer.start();
        while (writer.isAlive()) {
            stats.snapshot(T0);
        }
        writer.join();
        assertEquals(100_000, snap().received());
        assertEquals(0, snap().lost());
    }
}