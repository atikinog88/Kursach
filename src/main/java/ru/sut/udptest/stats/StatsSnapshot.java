package ru.sut.udptest.stats;

public record StatsSnapshot(
        int sessionId,
        boolean finished,
        long received,
        long bytes,
        long expected,
        long lost,
        double lossPercent,
        long outOfOrder,
        long duplicates,
        long late,
        long rejected,
        double lastDelayMs,
        double minDelayMs,
        double avgDelayMs,
        double maxDelayMs,
        double jitterMs,
        double currentBps,
        double averageBps) {
}