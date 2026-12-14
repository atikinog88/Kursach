package ru.sut.udptest.protocol;

import java.net.DatagramPacket;
import java.nio.ByteBuffer;
import java.util.Optional;

/**
 * Заголовок тестового пакета: 33 байта в сетевом порядке (big-endian).
 * @param type тип пакета: {@link #TYPE_DATA} или {@link #TYPE_FIN}
 * @param sessionId идентификатор сессии
 * @param seq номер пакета
 * @param sendTimeUs время отправки, мкс; в FIN равен totalSent
 * @param totalSent число отправленных пакетов DATA, только в FIN
 */
public record TestPacket(byte type, int sessionId, long seq, long sendTimeUs, long totalSent) {

    /**
     * Сигнатура «UDPT».
     */
    public static final int MAGIC = 0x55445054;
    /**
     * Тип пакета с данными.
     */
    public static final byte TYPE_DATA = 1;
    /**
     * Тип пакета завершения.
     */
    public static final byte TYPE_FIN = 2;
    /**
     * Размер заголовка, байт.
     */
    public static final int HEADER_SIZE = 33;

    /**
     * Создаёт пакет DATA.
     * @param sessionId идентификатор сессии
     * @param seq номер пакета
     * @param sendTimeUs время отправки, мкс
     * @return пакет
     */
    public static TestPacket data(int sessionId, long seq, long sendTimeUs) {
        return new TestPacket(TYPE_DATA, sessionId, seq, sendTimeUs, 0);
    }

    /**
     * Создаёт пакет FIN.
     * @param sessionId идентификатор сессии
     * @param seq номер пакета
     * @param sendTimeUs время отправки, мкс
     * @param totalSent число отправленных пакетов DATA
     * @return пакет
     */
    public static TestPacket fin(int sessionId, long seq, long sendTimeUs, long totalSent) {
        return new TestPacket(TYPE_FIN, sessionId, seq, sendTimeUs, totalSent);
    }

    /**
     * Проверяет, что это пакет DATA.
     * @return true для DATA
     */
    public boolean isData() {
        return type == TYPE_DATA;
    }

    /**
     * Проверяет, что это пакет FIN.
     * @return true для FIN
     */
    public boolean isFin() {
        return type == TYPE_FIN;
    }

    /**
     * Записывает заголовок в начало буфера, остальные байты не меняются.
     * @param buf буфер не короче заголовка
     * @return размер заголовка
     * @throws IllegalArgumentException если буфер короче заголовка
     */
    public int encode(byte[] buf) {
        if (buf == null || buf.length < HEADER_SIZE) {
            throw new IllegalArgumentException("Буфер меньше заголовка: нужно " + HEADER_SIZE + " байт");
        }
        ByteBuffer.wrap(buf, 0, HEADER_SIZE)
                .putInt(MAGIC)
                .put(type)
                .putInt(sessionId)
                .putLong(seq)
                .putLong(sendTimeUs)
                .putLong(totalSent);
        return HEADER_SIZE;
    }

    /**
     * Разбирает и проверяет заголовок. Исключений не бросает.
     * @param data массив с датаграммой
     * @param offset смещение начала
     * @param length длина датаграммы
     * @return пакет или пустой Optional для некорректных данных
     */
    public static Optional<TestPacket> decode(byte[] data, int offset, int length) {
        if (data == null || offset < 0 || length < HEADER_SIZE || offset > data.length || length > data.length - offset) {
            return Optional.empty();
        }
        ByteBuffer b = ByteBuffer.wrap(data, offset, length);
        if (b.getInt() != MAGIC) {
            return Optional.empty();
        }
        byte type = b.get();
        if (type != TYPE_DATA && type != TYPE_FIN) {
            return Optional.empty();
        }
        int sessionId = b.getInt();
        long seq = b.getLong();
        long sendTime = b.getLong();
        long totalSent = b.getLong();
        if (seq < 0 || totalSent < 0 || (type == TYPE_DATA && totalSent != 0)
                || (type == TYPE_FIN && seq != totalSent)) {
            return Optional.empty();
        }
        return Optional.of(new TestPacket(type, sessionId, seq, sendTime, totalSent));
    }

    /**
     * Разбирает датаграмму с начала массива.
     * @param data массив с датаграммой
     * @param length длина датаграммы
     * @return пакет или пустой Optional
     */
    public static Optional<TestPacket> decode(byte[] data, int length) {
        return decode(data, 0, length);
    }

    /**
     * Разбирает принятую датаграмму.
     * @param p принятая датаграмма
     * @return пакет или пустой Optional
     */
    public static Optional<TestPacket> decode(DatagramPacket p) {
        return decode(p.getData(), p.getOffset(), p.getLength());
    }
}