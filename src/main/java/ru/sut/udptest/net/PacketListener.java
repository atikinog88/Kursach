package ru.sut.udptest.net;

import ru.sut.udptest.protocol.TestPacket;

/**
 * Получает корректные пакеты из потока приёма.
 */
@FunctionalInterface
public interface PacketListener {
    /**
     * Вызывается для каждого пакета, прошедшего проверку формата.
     * @param packet разобранный пакет
     * @param sizeBytes размер датаграммы, байт
     * @param recvTimeUs время приёма, мкс
     */
    void onPacket(TestPacket packet, int sizeBytes, long recvTimeUs);
}