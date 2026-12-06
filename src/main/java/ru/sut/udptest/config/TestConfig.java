package ru.sut.udptest.config;

import java.util.regex.Pattern;

public record TestConfig(String host, int port, int packetSize, int rate, int durationSec) {

    public static final int MIN_PACKET_SIZE = 64;
    public static final int MAX_PACKET_SIZE = 65_507;
    public static final int MAX_RATE = 1_000_000;
    public static final int MAX_DURATION_SEC = 3_600;
    public static final int MAX_HOST_LENGTH = 253;

    public static final String HOST_ERROR = "Укажите IP-адрес или имя узла получателя";
    public static final String PORT_ERROR = "Порт должен быть целым числом от 1 до 65535";
    public static final String SIZE_ERROR = "Размер пакета должен быть от 64 до 65507 байт";
    public static final String RATE_ERROR = "Частота должна быть от 0 до 1000000 пакетов/с (0 — максимум)";
    public static final String DURATION_ERROR = "Длительность должна быть от 1 до 3600 с";

    private static final Pattern HOST_PATTERN = Pattern.compile("[A-Za-z0-9.:\\-]+");

    public TestConfig {
        if (host == null) {
            throw new IllegalArgumentException(HOST_ERROR);
        }
        host = host.trim();
        if (host.isEmpty() || host.length() > MAX_HOST_LENGTH
                || !HOST_PATTERN.matcher(host).matches()) {
            throw new IllegalArgumentException(HOST_ERROR);
        }
        check(port, 1, 65_535, PORT_ERROR);
        check(packetSize, MIN_PACKET_SIZE, MAX_PACKET_SIZE, SIZE_ERROR);
        check(rate, 0, MAX_RATE, RATE_ERROR);
        check(durationSec, 1, MAX_DURATION_SEC, DURATION_ERROR);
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
        check(port, 1, 65_535, PORT_ERROR);
        return port;
    }

    private static int parseInt(String text, String error) {
        if (text == null) {
            throw new IllegalArgumentException(error);
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(error);
        }
    }

    private static void check(int value, int min, int max, String error) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(error);
        }
    }
}