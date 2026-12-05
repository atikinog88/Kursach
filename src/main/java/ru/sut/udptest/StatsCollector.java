package ru.sut.udptest.stats;
import ru.sut.udptest.protocol.TestPacket;
import java.util.Arrays;
import java.util.BitSet;

public final class StatsCollector {

    public static final int DUP_WINDOW = 1024;
    public static final long MAX_SEQ = 1_000_000_000_000L;
    public static final long RATE_WINDOW_US = 500_000;

    private static final long BUCKET_US = 50_000;
    private static final int BUCKETS = (int) (RATE_WINDOW_US / BUCKET_US);
    private static final int SLOTS = BUCKETS + 1;

    private final BitSet seen = new BitSet(DUP_WINDOW);
    private final long[] bucketId = new long[SLOTS];
    private final long[] bucketBytes = new long[SLOTS];

    private boolean hasSession;
    private int sessionId;
    private long maxSeq;
    private long finTotal;
    private long received, bytes, duplicates, outOfOrder, late, rejected;
    private double lastDelayUs, minDelayUs, maxDelayUs, delaySumUs, jitterUs;
    private long firstRecvUs, lastRecvUs;

    public StatsCollector() {
        reset();
    }

    public synchronized void reset() {
        hasSession = false;
        clearCounters();
    }

    private void clearCounters() {
        seen.clear();
        Arrays.fill(bucketId, Long.MIN_VALUE);
        Arrays.fill(bucketBytes, 0);
        maxSeq = -1;
        finTotal = -1;
        received = bytes = duplicates = outOfOrder = late = rejected = 0;
        lastDelayUs = delaySumUs = jitterUs = 0;
        minDelayUs = Double.MAX_VALUE;
        maxDelayUs = -Double.MAX_VALUE;
        firstRecvUs = lastRecvUs = 0;
    }

    public synchronized void onPacket(TestPacket p, int length, long recvUs) {
        if (p == null || length < TestPacket.HEADER_SIZE) {
            return;
        }
        if (!hasSession || p.getSessionId() != sessionId) {
            clearCounters();
            hasSession = true;
            sessionId = p.getSessionId();
        }
        if (p.isFin()) {
            if (p.getTotalSent() < 0 || p.getTotalSent() > MAX_SEQ + 1) {
                rejected++;
                return;
            }
            finTotal = p.getTotalSent();
            return;
        }
        long seq = p.getSeq();
        if (seq < 0 || seq > MAX_SEQ) {
            rejected++;
            return;
        }
        if (!acceptSeq(seq)) {
            return;
        }

        double delay = (double) recvUs - (double) p.getSendTimeUs();
        if (received > 0) {
            double d = Math.abs(delay - lastDelayUs);
            jitterUs += (d - jitterUs) / 16.0;
        }
        lastDelayUs = delay;
        minDelayUs = Math.min(minDelayUs, delay);
        maxDelayUs = Math.max(maxDelayUs, delay);
        delaySumUs += delay;

        if (received == 0) {
            firstRecvUs = recvUs;
        }
        lastRecvUs = recvUs;
        received++;
        bytes += length;
        addToBucket(recvUs, length);
    }

    private boolean acceptSeq(long seq) {
        if (maxSeq < 0 || seq > maxSeq) {
            if (maxSeq < 0 || seq - maxSeq >= DUP_WINDOW) {
                seen.clear();
            } else {
                for (long s = maxSeq + 1; s < seq; s++) {
                    seen.clear(index(s));
                }
            }
            seen.set(index(seq));
            maxSeq = seq;
            return true;
        }
        if (maxSeq - seq >= DUP_WINDOW) {
            late++;
            return false;
        }
        int i = index(seq);
        if (seen.get(i)) {
            duplicates++;
            return false;
        }
        seen.set(i);
        outOfOrder++;
        return true;
    }

    private static int index(long seq) {
        return (int) (seq % DUP_WINDOW);
    }

    private void addToBucket(long recvUs, int length) {
        long id = Math.floorDiv(recvUs, BUCKET_US);
        int i = (int) Math.floorMod(id, SLOTS);
        if (bucketId[i] != id) {
            bucketId[i] = id;
            bucketBytes[i] = 0;
        }
        bucketBytes[i] += length;
    }

    private long bytesInRateWindow(long nowUs) {
        long current = Math.floorDiv(nowUs, BUCKET_US);
        long sum = 0;
        for (int i = 0; i < SLOTS; i++) {
            if (bucketId[i] >= current - BUCKETS && bucketId[i] < current) {
                sum += bucketBytes[i];
            }
        }
        return sum;
    }

    public synchronized StatsSnapshot snapshot(long nowUs) {
        if (!hasSession) {
            return null;
        }
        boolean finished = finTotal >= 0;
        long expected = finished ? finTotal : maxSeq + 1;
        long lost = Math.max(0, expected - received);
        double lossPercent = expected > 0 ? 100.0 * lost / expected : 0;

        double spanSec = (lastRecvUs - firstRecvUs) / 1e6;
        double averageBps = spanSec > 0 ? 8.0 * bytes / spanSec : 0;
        double currentBps = 8.0 * bytesInRateWindow(nowUs) / (RATE_WINDOW_US / 1e6);

        boolean any = received > 0;
        return new StatsSnapshot(sessionId, finished, received, bytes, expected, lost, lossPercent,
                outOfOrder, duplicates, late, rejected,
                any ? lastDelayUs / 1000 : 0,
                any ? minDelayUs / 1000 : 0,
                any ? delaySumUs / received / 1000 : 0,
                any ? maxDelayUs / 1000 : 0,
                jitterUs / 1000,
                currentBps, averageBps);
    }
}