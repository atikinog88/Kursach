package ru.sut.udptest.config;

import java.util.regex.Pattern;

/**
 * Неизменяемые параметры теста. Конструктор проверяет все поля.
 * @param host адрес или имя узла получателя
 * @param port порт получателя, 1..65535
 * @param packetSize размер полезной нагрузки UDP, байт
 * @param rate частота отправки, пакетов/с; 0 означает максимальную
 * @param packetCount количество пакетов для отправки
 */
public record TestConfig(String host, int port, int packetSize, int rate, int packetCount) {

    /**
     * Минимальный размер пакета, байт.
     */
    public static final int MIN_PACKET_SIZE = 64;
    /**
     * Максимальная полезная нагрузка UDP поверх IPv4: 65535 − 20 − 8.
     */
    public static final int MAX_PACKET_SIZE = 65_507;
    /**
     * Максимальная частота, пакетов/с.
     */
    public static final int MAX_RATE = 1_000_000;
    /**
     * Максимальное количество пакетов.
     */
    public static final int MAX_PACKET_COUNT = 10_000_000;
    /**
     * Максимальная длина имени узла.
     */
    public static final int MAX_HOST_LENGTH = 253;

    /**
     * Сообщение об ошибке в адресе.
     */
    public static final String HOST_ERROR = "Укажите IP-адрес или имя узла получателя";
    /**
     * Сообщение об ошибке в порте.
     */
    public static final String PORT_ERROR = "Порт должен быть целым числом от 1 до 65535";
    /**
     * Сообщение об ошибке в размере пакета.
     */
    public static final String SIZE_ERROR = "Размер пакета должен быть от 64 до 65507 байт";
    /**
     * Сообщение об ошибке в частоте.
     */
    public static final String RATE_ERROR = "Частота должна быть от 0 до 1000000 пакетов/с (0 — максимум)";
    /**
     * Сообщение об ошибке в количестве пакетов.
     */
    public static final String COUNT_ERROR = "Количество пакетов должно быть от 1 до 10000000";

    private static final Pattern HOST_PATTERN = Pattern.compile("[A-Za-z0-9.:\\-]+");

    /**
     * Проверяет параметры.
     * @throws IllegalArgumentException если параметр вне допустимого диапазона
     */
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
        check(packetCount, 1, MAX_PACKET_COUNT, COUNT_ERROR);
    }

    /**
     * Разбирает значения из полей ввода.
     * @param host адрес получателя
     * @param port порт
     * @param size размер пакета
     * @param rate частота
     * @param count количество пакетов
     * @return проверенные параметры
     * @throws IllegalArgumentException с сообщением, которое можно показать пользователю.
     */
    public static TestConfig parse(String host, String port, String size, String rate, String count) {
        return new TestConfig(host,
                parseInt(port, PORT_ERROR),
                parseInt(size, SIZE_ERROR),
                parseInt(rate, RATE_ERROR),
                parseInt(count, COUNT_ERROR));
    }

    /**
     * Разбирает порт для режима получателя.
     * @param text текст из поля ввода
     * @return номер порта
     * @throws IllegalArgumentException если порт некорректен
     */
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