package ru.sut.udptest.ui;

import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;

/**
 * График показателя от времени на основе LineChart.
 */
public final class ChartView extends LineChart<Number, Number> {

    /**
     * Максимальное число точек на графике.
     */
    public static final int MAX_POINTS = 240;

    private final XYChart.Series<Number, Number> series = new XYChart.Series<>();

    /**
     * Создаёт график.
     * @param title заголовок
     * @param yLabel подпись оси Y
     */
    public ChartView(String title, String yLabel) {
        super(new NumberAxis(), new NumberAxis());
        setTitle(title);
        getXAxis().setLabel("Время, с");
        getYAxis().setLabel(yLabel);
        ((NumberAxis) getXAxis()).setForceZeroInRange(false);
        setAnimated(false);
        setCreateSymbols(false);
        setLegendVisible(false);
        getData().add(series);
    }

    /**
     * Добавляет точку и удаляет самые старые.
     * @param timeSec время, с
     * @param value значение
     */
    public void addPoint(double timeSec, double value) {
        var data = series.getData();
        data.add(new XYChart.Data<>(timeSec, value));
        int extra = data.size() - MAX_POINTS;
        if (extra > 0) {
            data.remove(0, extra);
        }
    }

    /**
     * Удаляет все точки.
     */
    public void clear() {
        series.getData().clear();
    }
}