package ru.sut.udptest.protocol;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

public final class MicroClock {

    private static final long BASE_US = ChronoUnit.MICROS.between(Instant.EPOCH, Instant.now());
    private static final long BASE_NANOS = System.nanoTime();

    private MicroClock() {
    }

    /** Текущее время в микросекундах. Значения никогда не уменьшаются. */
    public static long nowUs() {
        return BASE_US + (System.nanoTime() - BASE_NANOS) / 1_000;
    }
}