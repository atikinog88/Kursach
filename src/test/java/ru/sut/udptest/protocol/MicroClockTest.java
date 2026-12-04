package ru.sut.udptest.protocol;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MicroClockTest {

    @Test
    void neverGoesBackwards() {
        long prev = MicroClock.nowUs();
        for (int i = 0; i < 100_000; i++) {
            long now = MicroClock.nowUs();
            assertTrue(now >= prev, "время уменьшилось: " + prev + " -> " + now);
            prev = now;
        }
    }

    @Test
    void closeToSystemTime() {
        long diff = Math.abs(MicroClock.nowUs() - System.currentTimeMillis() * 1_000);
        assertTrue(diff < 1_000_000, "расхождение с системными часами: " + diff + " мкс");
    }

    @Test
    void measuresSleepInterval() throws InterruptedException {
        long start = MicroClock.nowUs();
        Thread.sleep(50);
        long elapsed = MicroClock.nowUs() - start;
        assertTrue(elapsed >= 45_000, "прошло всего " + elapsed + " мкс");
    }
}