package ru.sut.udptest.net;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sut.udptest.config.TestConfig;
import ru.sut.udptest.protocol.TestPacket;

import java.io.IOException;
import java.net.BindException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Принимает тестовые пакеты в отдельном потоке. Корректные пакеты
 * передаются слушателю, некорректные учитываются только счётчиком.
 */
public final class UdpReceiver implements Runnable {

    private static final Logger log = LogManager.getLogger(UdpReceiver.class);

    private static final int MAX_DATAGRAM = 65_535;
    private static final int TIMEOUT_MS = 200;
    private static final int SOCKET_BUFFER = 4 * 1024 * 1024;
    private static final long DROP_LOG_PERIOD_NS = 1_000_000_000L;

    private final int port;
    private final PacketListener listener;
    private final Consumer<Throwable> onError;
    private final LongSupplier clockUs;

    private final CountDownLatch ready = new CountDownLatch(1);
    private final AtomicLong dropped = new AtomicLong();
    private final AtomicLong received = new AtomicLong();
    private volatile boolean running = true;
    private volatile boolean bound;
    private volatile int localPort = -1;

    /**
     * Создаёт получатель.
     * @param port порт приёма; 0 означает любой свободный
     * @param listener получатель корректных пакетов
     * @param onError обработчик ошибок сокета
     * @param clockUs источник времени, мкс
     */
    public UdpReceiver(int port, PacketListener listener,
                       Consumer<Throwable> onError, LongSupplier clockUs) {
        if (port < 0 || port > 65_535) {
            throw new IllegalArgumentException(TestConfig.PORT_ERROR);
        }
        this.port = port;
        this.listener = Objects.requireNonNull(listener, "listener");
        this.onError = Objects.requireNonNull(onError, "onError");
        this.clockUs = Objects.requireNonNull(clockUs, "clockUs");
    }

    @Override
    public void run() {
        try (DatagramSocket socket = new DatagramSocket(port)) {
            socket.setReceiveBufferSize(SOCKET_BUFFER);
            socket.setSoTimeout(TIMEOUT_MS);
            localPort = socket.getLocalPort();
            bound = true;
            ready.countDown();
            log.info("Приём запущен на порту {}", localPort);
            receiveLoop(socket);
            log.info("Приём остановлен, принято: {}, отброшено: {}",
                    received.get(), dropped.get());
        } catch (BindException e) {
            log.error("Порт {} занят", port, e);
            onError.accept(new IOException("Порт " + port + " занят", e));
        } catch (IOException | RuntimeException e) {
            log.error("Ошибка приёма", e);
            if (running) {
                onError.accept(e);
            }
        } finally {
            running = false;
            ready.countDown();
        }
    }

    private void receiveLoop(DatagramSocket socket) throws IOException {
        byte[] buf = new byte[MAX_DATAGRAM];
        DatagramPacket dp = new DatagramPacket(buf, buf.length);
        long nextLogNs = System.nanoTime() + DROP_LOG_PERIOD_NS;
        long loggedDrops = 0;
        while (running) {
            dp.setLength(buf.length);
            boolean got = true;
            try {
                socket.receive(dp);
            } catch (SocketTimeoutException e) {
                got = false;
            }
            if (got) {
                long recvTimeUs = clockUs.getAsLong();
                long n = received.incrementAndGet();
                if (n <= 3 || n % 1000 == 0) {
                    log.debug("Датаграмма #{}: {} байт от {}:{}",
                            n, dp.getLength(), dp.getAddress(), dp.getPort());
                }
                TestPacket.decode(buf, dp.getOffset(), dp.getLength())
                        .ifPresentOrElse(
                                p -> listener.onPacket(p, dp.getLength(), recvTimeUs),
                                dropped::incrementAndGet);
            }
            long nowNs = System.nanoTime();
            if (nowNs - nextLogNs >= 0) {
                long d = dropped.get();
                if (d > loggedDrops) {
                    log.warn("Отброшено некорректных датаграмм за секунду: {}", d - loggedDrops);
                    loggedDrops = d;
                }
                nextLogNs = nowNs + DROP_LOG_PERIOD_NS;
            }
        }
    }

    /**
     * Ждёт открытия сокета.
     * @param timeout максимальное время ожидания
     * @return true, если порт открыт
     * @throws InterruptedException если ожидание прервано
     */
    public boolean awaitBound(Duration timeout) throws InterruptedException {
        return ready.await(timeout.toMillis(), TimeUnit.MILLISECONDS) && bound;
    }

    /**
     * Останавливает приём не позднее чем через 200 мс.
     */
    public void stop()             { running = false; }
    /**
     * Проверяет, работает ли приём.
     * @return true, пока поток приёма работает
     */
    public boolean isRunning()     { return running; }
    /**
     * Возвращает фактический порт.
     * @return номер порта или −1 до открытия сокета
     */
    public int getLocalPort()      { return localPort; }
    /**
     * Возвращает число отброшенных датаграмм.
     * @return число датаграмм, не прошедших проверку формата
     */
    public long getDroppedCount()  { return dropped.get(); }
    /**
     * Возвращает число принятых датаграмм.
     * @return число датаграмм
     */
    public long getReceivedCount() { return received.get(); }
}