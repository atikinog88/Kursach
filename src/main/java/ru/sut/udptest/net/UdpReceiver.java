package ru.sut.udptest.net;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sut.udptest.protocol.TestPacket;
import ru.sut.udptest.config.TestConfig;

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

public final class UdpReceiver implements Runnable {

    private static final Logger log = LogManager.getLogger(UdpReceiver.class);

    private static final int MAX_DATAGRAM = 65_535;
    private static final int TIMEOUT_MS = 200;
    private static final int SOCKET_BUFFER = 4 * 1024 * 1024;

    private final int port;
    private final PacketListener listener;
    private final Consumer<Throwable> onError;
    private final LongSupplier clockUs;

    private final CountDownLatch ready = new CountDownLatch(1);
    private final AtomicLong dropped = new AtomicLong();
    private volatile boolean running = true;
    private volatile boolean bound;
    private volatile int localPort = -1;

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
            log.info("Приём остановлен, отброшено пакетов: {}", dropped.get());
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
        while (running) {
            dp.setLength(buf.length);
            try {
                socket.receive(dp);
            } catch (SocketTimeoutException e) {
                continue;
            }
            long recvTimeUs = clockUs.getAsLong();
            TestPacket.decode(buf, dp.getOffset(), dp.getLength())
                    .ifPresentOrElse(
                            p -> listener.onPacket(p, dp.getLength(), recvTimeUs),
                            dropped::incrementAndGet);
        }
    }

    public boolean awaitBound(Duration timeout) throws InterruptedException {
        return ready.await(timeout.toMillis(), TimeUnit.MILLISECONDS) && bound;
    }

    public void stop()            { running = false; }
    public boolean isRunning()    { return running; }
    public int getLocalPort()     { return localPort; }
    public long getDroppedCount() { return dropped.get(); }
}