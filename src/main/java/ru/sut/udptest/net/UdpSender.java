package ru.sut.udptest.net;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sut.udptest.protocol.TestPacket;
import ru.sut.udptest.config.TestConfig;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.security.SecureRandom;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Отправляет заданное число тестовых пакетов с заданной частотой,
 * затем трижды пакет FIN с общим числом отправленных пакетов.
 */
public final class UdpSender implements Runnable {

    private static final Logger log = LogManager.getLogger(UdpSender.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private static final long NANOS_PER_SECOND = 1_000_000_000L;
    private static final long PARK_THRESHOLD_NS = 1_000_000L;
    private static final long PARK_MARGIN_NS = 500_000L;
    private static final int FIN_REPEATS = 3;

    private final TestConfig config;
    private final LongSupplier clockUs;
    private final Consumer<Throwable> onError;
    private final int sessionId = RANDOM.nextInt();
    private final AtomicLong sent = new AtomicLong();

    private volatile boolean running = true;
    private volatile boolean finished;
    private volatile Thread worker;

    /**
     * Создаёт отправитель.
     * @param config параметры теста
     * @param clockUs источник времени, мкс
     * @param onError обработчик ошибок сокета
     */
    public UdpSender(TestConfig config, LongSupplier clockUs, Consumer<Throwable> onError) {
        this.config = Objects.requireNonNull(config, "config");
        this.clockUs = Objects.requireNonNull(clockUs, "clockUs");
        this.onError = Objects.requireNonNull(onError, "onError");
    }

    @Override
    public void run() {
        worker = Thread.currentThread();
        try (DatagramSocket socket = new DatagramSocket()) {
            InetAddress address = InetAddress.getByName(config.host());
            byte[] buf = new byte[config.packetSize()];
            DatagramPacket dp = new DatagramPacket(buf, buf.length, address, config.port());
            log.info("Начало отправки: {}:{}, {} байт, {} пакетов/с, {} пакетов, сессия {}",
                    config.host(), config.port(), config.packetSize(),
                    config.rate(), config.packetCount(), sessionId);

            long count = sendData(socket, dp, buf);

            TestPacket.fin(sessionId, count, clockUs.getAsLong(), count).encode(buf);
            dp.setLength(TestPacket.HEADER_SIZE);
            for (int i = 0; i < FIN_REPEATS; i++) {
                socket.send(dp);
            }
            log.info("Отправка завершена, отправлено пакетов: {}", count);
        } catch (IOException | RuntimeException e) {
            log.error("Ошибка в потоке отправки", e);
            onError.accept(e);
        } finally {
            running = false;
            finished = true;
        }
    }

    private long sendData(DatagramSocket socket, DatagramPacket dp, byte[] buf) throws IOException {
        long intervalNs = config.rate() > 0 ? NANOS_PER_SECOND / config.rate() : 0;
        long total = config.packetCount();
        long nextSend = System.nanoTime();
        long seq = 0;

        while (running && seq < total) {
            if (intervalNs > 0) {
                long wait = nextSend - System.nanoTime();
                if (wait > 0) {
                    pause(wait);
                    continue;
                }
                nextSend += intervalNs;
            }
            TestPacket.data(sessionId, seq, clockUs.getAsLong()).encode(buf);
            socket.send(dp);
            seq++;
            sent.set(seq);
        }
        return seq;
    }

    private static void pause(long nanos) {
        if (nanos > PARK_THRESHOLD_NS) {
            LockSupport.parkNanos(nanos - PARK_MARGIN_NS);
        } else {
            Thread.onSpinWait();
        }
    }

    /**
     * Останавливает отправку досрочно. Пакет FIN всё равно отправляется.
     */
    public void stop() {
        running = false;
        Thread t = worker;
        if (t != null) {
            LockSupport.unpark(t);
        }
    }

    /**
     * Проверяет, работает ли поток отправки.
     * @return true до завершения потока
     */
    public boolean isRunning()  { return !finished; }
    /**
     * Возвращает число отправленных пакетов DATA.
     * @return число пакетов
     */
    public long getSentCount()  { return sent.get(); }
    /**
     * Возвращает идентификатор сессии.
     * @return случайный идентификатор
     */
    public int getSessionId()   { return sessionId; }
}