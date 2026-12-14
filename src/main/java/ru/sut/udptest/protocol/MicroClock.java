package ru.sut.udptest.protocol;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Метки времени в микросекундах от эпохи Unix с монотонным ходом.
 */
public final class MicroClock {

    private static final long BASE_US = ChronoUnit.MICROS.between(Instant.EPOCH, Instant.now());
    private static final long BASE_NANOS = System.nanoTime();

    private MicroClock() {
    }

    /**
     * Возвращает текущее время.
     * @return время, мкс
     */
    public static long nowUs() {
        return BASE_US + (System.nanoTime() - BASE_NANOS) / 1_000;
    }
}