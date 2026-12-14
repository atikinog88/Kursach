package ru.sut.udptest.stats;

/**
 * Снимок показателей сессии.
 * @param sessionId идентификатор сессии
 * @param finished принят пакет FIN
 * @param received принято пакетов
 * @param bytes принято байт
 * @param expected ожидалось пакетов
 * @param lost потеряно пакетов
 * @param lossPercent доля потерь, %
 * @param outOfOrder пришло вне порядка
 * @param duplicates дубликатов
 * @param late опоздавших
 * @param rejected отброшено из-за номера или сессии
 * @param lastDelayMs последняя задержка, мс
 * @param minDelayMs минимальная задержка, мс
 * @param avgDelayMs средняя задержка, мс
 * @param maxDelayMs максимальная задержка, мс
 * @param jitterMs джиттер, мс
 * @param currentBps текущая скорость, бит/с
 * @param averageBps средняя скорость, бит/с
 */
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