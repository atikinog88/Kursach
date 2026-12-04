package ru.sut.udptest.config;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class TestConfigTest {

    private static TestConfig parse(String host, String port, String size, String rate, String duration) {
        return TestConfig.parse(host, port, size, rate, duration);
    }

    @Test
    void validValuesParsed() {
        TestConfig c = parse(" 127.0.0.1 ", " 5005 ", "1400", "1000", "10");
        assertEquals("127.0.0.1", c.host());
        assertEquals(5005, c.port());
        assertEquals(1400, c.packetSize());
        assertEquals(1000, c.rate());
        assertEquals(10, c.durationSec());
    }

    @Test
    void zeroRateMeansMaximum() {
        assertEquals(0, parse("localhost", "5005", "1400", "0", "10").rate());
    }

    @Test
    void boundaryValuesAccepted() {
        assertDoesNotThrow(() -> new TestConfig("h", 1, 64, 0, 1));
        assertDoesNotThrow(() -> new TestConfig("h", 65_535, 65_507, 1_000_000, 3_600));
        assertDoesNotThrow(() -> new TestConfig("::1", 5005, 1400, 1000, 10));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc", "0", "65536", "-1", "5005.5", "99999999999"})
    void badPortRejected(String port) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> parse("localhost", port, "1400", "1000", "10"));
        assertEquals(TestConfig.PORT_ERROR, e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"10", "63", "65508", "70000", "abc"})
    void badSizeRejected(String size) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> parse("localhost", "5005", size, "1000", "10"));
        assertEquals(TestConfig.SIZE_ERROR, e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "1000001", "x"})
    void badRateRejected(String rate) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> parse("localhost", "5005", "1400", rate, "10"));
        assertEquals(TestConfig.RATE_ERROR, e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-5", "3601"})
    void badDurationRejected(String duration) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> parse("localhost", "5005", "1400", "1000", duration));
        assertEquals(TestConfig.DURATION_ERROR, e.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "a b", "host;rm -rf /", "хост.рф"})
    void badHostRejected(String host) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> parse(host, "5005", "1400", "1000", "10"));
        assertEquals(TestConfig.HOST_ERROR, e.getMessage());
    }

    @Test
    void tooLongHostRejected() {
        String host = "a".repeat(254);
        assertThrows(IllegalArgumentException.class, () -> new TestConfig(host, 5005, 1400, 1000, 10));
    }
}