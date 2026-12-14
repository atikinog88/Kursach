package ru.sut.udptest.ui;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.util.Duration;
import ru.sut.udptest.config.TestConfig;
import ru.sut.udptest.net.UdpReceiver;
import ru.sut.udptest.net.UdpSender;
import ru.sut.udptest.protocol.MicroClock;
import ru.sut.udptest.stats.StatsCollector;
import ru.sut.udptest.stats.StatsSnapshot;

import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Главное окно: форма параметров, графики и сводка.
 */
public final class MainWindow {

    private static final String LOCAL_HOST = "127.0.0.1";
    private static final long FIN_WAIT_US = 1_000_000;
    private static final long SESSION_TIMEOUT_US = 3_000_000;

    private final Stage stage;
    private final StatsCollector stats = new StatsCollector();

    private final ChartView rateChart = new ChartView("Текущая скорость", "Мбит/с");
    private final ChartView delayChart = new ChartView("Задержка", "мс");
    private final ChartView jitterChart = new ChartView("Джиттер", "мс");
    private final VBox charts = new VBox(5, rateChart, delayChart, jitterChart);
    private final Label senderHint = new Label(
            "В режиме отправителя графики не строятся.\n"
                    + "Задержку, джиттер, скорость и потери измеряет получатель.");

    private final ToggleGroup mode = new ToggleGroup();
    private final RadioButton localMode = new RadioButton("Локальный тест");
    private final RadioButton senderMode = new RadioButton("Отправитель");
    private final RadioButton receiverMode = new RadioButton("Получатель");
    private final TextField host = new TextField(LOCAL_HOST);
    private final TextField port = new TextField("5000");
    private final TextField size = new TextField("1400");
    private final TextField rate = new TextField("1000");
    private final TextField count = new TextField("10000");
    private final Button start = new Button("Старт");
    private final Button stop = new Button("Стоп");
    private final Label summary = new Label();
    private final Label status = new Label("Готов");
    private final Timeline timer = new Timeline(new KeyFrame(Duration.millis(500), e -> refresh()));

    private UdpSender sender;
    private UdpReceiver receiver;
    private long senderTotal;
    private boolean localRun;
    private boolean stopRequested;
    private int receiverPort;
    private long senderDoneUs = -1;
    private long chartSession = Long.MIN_VALUE;
    private long chartStartUs;

    private long lastCount;
    private long lastProgressUs;
    private long rateSampleUs;
    private long rateSampleCount;
    private double packetsPerSec;

    /**
     * Строит окно.
     * @param stage окно JavaFX
     */
    public MainWindow(Stage stage) {
        this.stage = stage;
        timer.setCycleCount(Animation.INDEFINITE);

        localMode.setToggleGroup(mode);
        senderMode.setToggleGroup(mode);
        receiverMode.setToggleGroup(mode);
        localMode.setSelected(true);
        mode.selectedToggleProperty().addListener((obs, old, now) -> updateFields());

        start.setOnAction(e -> start());
        stop.setOnAction(e -> requestStop());
        stop.setDisable(true);

        senderHint.setWrapText(true);
        StackPane center = new StackPane(charts, senderHint);

        BorderPane root = new BorderPane();
        root.setTop(buildForm());
        root.setCenter(center);
        summary.setMinWidth(260);
        root.setRight(summary);
        root.setBottom(status);
        BorderPane.setMargin(summary, new Insets(10));
        BorderPane.setMargin(status, new Insets(5, 10, 5, 10));

        updateFields();
        stage.setTitle("Измерение характеристик UDP-канала");
        stage.setScene(new Scene(root, 1100, 800));
        stage.setOnCloseRequest(e -> stopAll());
    }

    /**
     * Показывает окно.
     */
    public void show() {
        stage.show();
    }

    private Pane buildForm() {
        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(6);
        form.setPadding(new Insets(10));
        form.addRow(0, localMode, senderMode, receiverMode);
        form.addRow(1, new Label("Адрес"), host, new Label("Порт"), port);
        form.addRow(2, new Label("Размер, байт"), size, new Label("Пакетов/с (0 — макс.)"), rate);
        form.addRow(3, new Label("Количество пакетов"), count, start, stop);
        return form;
    }

    private void updateFields() {
        boolean sends = !receiverMode.isSelected();
        host.setDisable(!senderMode.isSelected());
        if (localMode.isSelected()) {
            host.setText(LOCAL_HOST);
        }
        size.setDisable(!sends);
        rate.setDisable(!sends);
        count.setDisable(!sends);

        boolean showCharts = !senderMode.isSelected();
        charts.setVisible(showCharts);
        senderHint.setVisible(!showCharts);
    }

    private void start() {
        boolean started;
        try {
            if (localMode.isSelected()) {
                started = startLocal();
            } else if (receiverMode.isSelected()) {
                startReceiver(TestConfig.parsePort(port.getText()));
                started = true;
            } else {
                startSender(TestConfig.parse(host.getText(), port.getText(),
                        size.getText(), rate.getText(), count.getText()));
                started = true;
            }
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            return;
        }
        if (started) {
            setRunning(true);
            timer.play();
        }
    }

    /**
     * Кнопка «Стоп». Если работает отправитель, окно не обнуляет его сразу,
     * а ждёт завершения потока, чтобы показать итоговое число отправленных пакетов.
     */
    private void requestStop() {
        if (sender != null && sender.isRunning()) {
            sender.stop();
            stopRequested = true;
            stop.setDisable(true);
            status.setText("Остановка…");
            return;
        }
        stopAll();
        status.setText("Остановлено");
    }

    private boolean startLocal() {
        TestConfig cfg = TestConfig.parse(LOCAL_HOST, port.getText(),
                size.getText(), rate.getText(), count.getText());
        startReceiver(cfg.port());
        boolean bound;
        try {
            bound = receiver.awaitBound(java.time.Duration.ofSeconds(1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            bound = false;
        }
        if (!bound) {
            stopAll();
            return false;
        }
        localRun = true;
        startSender(cfg);
        return true;
    }

    private void startReceiver(int p) {
        stats.reset();
        clearCharts();
        summary.setText("");
        receiverPort = p;
        receiver = new UdpReceiver(p, stats::onPacket, this::onError, MicroClock::nowUs);
        startThread(receiver, "udp-receiver");
        status.setText("Ожидание пакетов на порту " + p + "…");
    }

    private void startSender(TestConfig cfg) {
        senderDoneUs = -1;
        stopRequested = false;
        senderTotal = cfg.packetCount();
        summary.setText("");
        sender = new UdpSender(cfg, MicroClock::nowUs, this::onError);
        startThread(sender, "udp-sender");
        status.setText("Отправка на " + cfg.host() + ":" + cfg.port()
                + ", сессия " + Integer.toHexString(sender.getSessionId()));
    }

    private static void startThread(Runnable task, String name) {
        Thread t = new Thread(task, name);
        t.setDaemon(true);
        t.start();
    }

    private String sentText() {
        return "Отправлено пакетов: " + sender.getSentCount() + " из " + senderTotal;
    }

    private void refresh() {
        long now = MicroClock.nowUs();

        if (sender != null && !sender.isRunning() && senderDoneUs < 0) {
            senderDoneUs = now;
            if (receiver == null) {
                // Поток отправки завершён, счётчик окончательный
                summary.setText(sentText());
                boolean manual = stopRequested;
                stopAll();
                status.setText(manual ? "Отправка остановлена" : "Отправка завершена");
                return;
            }
        }
        if (receiver == null) {
            if (sender != null) {
                summary.setText(sentText());
            }
            return;
        }

        StatsSnapshot s = stats.snapshot(now);
        if (s == null) {
            status.setText("Ожидание пакетов на порту " + receiverPort + "…");
            finishLocalIfDone(null, now);
            return;
        }
        if (s.sessionId() != chartSession) {
            clearCharts();
            chartSession = s.sessionId();
            chartStartUs = now;
            lastCount = s.received();
            lastProgressUs = now;
            rateSampleUs = now;
            rateSampleCount = s.received();
            packetsPerSec = 0;
        }
        updateReceiveRate(s.received(), now);

        double t = (now - chartStartUs) / 1e6;
        rateChart.addPoint(t, s.currentBps() / 1e6);
        delayChart.addPoint(t, s.lastDelayMs());
        jitterChart.addPoint(t, s.jitterMs());

        String text = describe(s, receiver.getDroppedCount(), packetsPerSec);
        if (sender != null) {
            text = sentText() + "\n" + text;
        }
        summary.setText(text);

        boolean timedOut = !s.finished() && now - lastProgressUs > SESSION_TIMEOUT_US;
        String state = s.finished() ? " (завершена)"
                : timedOut ? " (завершена по тайм-ауту, пакет FIN не получен)" : "";
        status.setText((localRun ? "Локальный тест" : "Приём") + ", сессия "
                + Integer.toHexString(s.sessionId()) + state);
        finishLocalIfDone(s, now);
    }

    private void updateReceiveRate(long received, long now) {
        if (received != lastCount) {
            lastCount = received;
            lastProgressUs = now;
        }
        long dt = now - rateSampleUs;
        if (dt > 0) {
            packetsPerSec = (received - rateSampleCount) * 1e6 / dt;
            rateSampleUs = now;
            rateSampleCount = received;
        }
    }

    private void finishLocalIfDone(StatsSnapshot s, long now) {
        if (!localRun || senderDoneUs < 0) {
            return;
        }
        boolean finReceived = s != null && s.finished();
        if (finReceived || now - senderDoneUs > FIN_WAIT_US) {
            boolean manual = stopRequested;
            stopAll();
            String result = manual ? "Локальный тест остановлен" : "Локальный тест завершён";
            status.setText(finReceived ? result : result + " (пакет FIN не получен)");
        }
    }

    private static String describe(StatsSnapshot s, long dropped, double pps) {
        return Stream.of(
                "Принято: " + s.received(),
                "Скорость приёма: " + String.format("%.0f пакетов/с", pps),
                "Ожидалось: " + s.expected(),
                "Потеряно: " + s.lost() + " (" + String.format("%.2f %%", s.lossPercent()) + ")",
                "Вне порядка: " + s.outOfOrder(),
                "Дубликаты: " + s.duplicates(),
                "Опоздавшие: " + s.late(),
                "Некорректные: " + (s.rejected() + dropped),
                "Задержка мин.: " + ms(s.minDelayMs()),
                "Задержка ср.: " + ms(s.avgDelayMs()),
                "Задержка макс.: " + ms(s.maxDelayMs()),
                "Джиттер: " + ms(s.jitterMs()),
                "Скорость текущая: " + mbps(s.currentBps()),
                "Скорость средняя: " + mbps(s.averageBps()))
                .collect(Collectors.joining("\n"));
    }

    private static String ms(double v) {
        return String.format("%.3f мс", v);
    }

    private static String mbps(double bps) {
        return String.format("%.2f Мбит/с", bps / 1e6);
    }

    private void onError(Throwable e) {
        Platform.runLater(() -> {
            stopAll();
            status.setText("Ошибка");
            showError(e.getMessage() != null ? e.getMessage() : e.toString());
        });
    }

    private void stopAll() {
        if (sender != null) {
            sender.stop();
            sender = null;
        }
        if (receiver != null) {
            receiver.stop();
            receiver = null;
        }
        localRun = false;
        stopRequested = false;
        senderDoneUs = -1;
        timer.stop();
        setRunning(false);
    }

    private void clearCharts() {
        Stream.of(rateChart, delayChart, jitterChart).forEach(ChartView::clear);
        chartSession = Long.MIN_VALUE;
    }

    private void setRunning(boolean running) {
        start.setDisable(running);
        stop.setDisable(!running);
        localMode.setDisable(running);
        senderMode.setDisable(running);
        receiverMode.setDisable(running);
        port.setDisable(running);
        if (running) {
            host.setDisable(true);
            size.setDisable(true);
            rate.setDisable(true);
            count.setDisable(true);
        } else {
            updateFields();
        }
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.initOwner(stage);
        alert.setHeaderText(null);
        alert.showAndWait();
    }
}