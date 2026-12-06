package ru.sut.udptest.net;

public record TestConfig(String host, int port, int packetSize, int rate, int durationSec) {

    public static final int MIN_PACKET = 64;
    public static final int MAX_PACKET = 65_507;
    public static final int MAX_RATE = 1_000_000;
    public static final int MAX_DURATION = 3_600;

    public static final String HOST_ERROR = "Не указан адрес получателя";
    public static final String PORT_ERROR = "Порт должен быть целым числом от 1 до 65535";
    public static final String SIZE_ERROR =
            "Размер пакета должен быть целым числом от " + MIN_PACKET + " до " + MAX_PACKET + " байт";
    public static final String RATE_ERROR =
            "Частота должна быть целым числом от 0 до " + MAX_RATE + " пакетов/с (0 — максимум)";
    public static final String DURATION_ERROR =
            "Длительность должна быть целым числом от 1 до " + MAX_DURATION + " с";

    public TestConfig {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException(HOST_ERROR);
        }
        host = host.strip();
        checkPort(port);
        if (packetSize < MIN_PACKET || packetSize > MAX_PACKET) {
            throw new IllegalArgumentException(SIZE_ERROR);
        }
        if (rate < 0 || rate > MAX_RATE) {
            throw new IllegalArgumentException(RATE_ERROR);
        }
        if (durationSec < 1 || durationSec > MAX_DURATION) {
            throw new IllegalArgumentException(DURATION_ERROR);
        }
    }

    public static TestConfig parse(String host, String port, String size, String rate, String duration) {
        return new TestConfig(host,
                parseInt(port, PORT_ERROR),
                parseInt(size, SIZE_ERROR),
                parseInt(rate, RATE_ERROR),
                parseInt(duration, DURATION_ERROR));
    }

    public static int parsePort(String text) {
        int port = parseInt(text, PORT_ERROR);
        checkPort(port);
        return port;
    }

    private static void checkPort(int port) {
        if (port < 1 || port > 65_535) {
            throw new IllegalArgumentException(PORT_ERROR);
        }
    }

    private static int parseInt(String text, String error) {
        if (text == null) {
            throw new IllegalArgumentException(error);
        }
        try {
            return Integer.parseInt(text.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(error);
        }
    }
}