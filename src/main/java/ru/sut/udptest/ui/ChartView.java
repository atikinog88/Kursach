package ru.sut.udptest.ui;

import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;

public final class ChartView extends LineChart<Number, Number> {

    public static final int MAX_POINTS = 240;

    private final XYChart.Series<Number, Number> series = new XYChart.Series<>();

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

    public void addPoint(double timeSec, double value) {
        var data = series.getData();
        data.add(new XYChart.Data<>(timeSec, value));
        int extra = data.size() - MAX_POINTS;
        if (extra > 0) {
            data.remove(0, extra);
        }
    }

    public void clear() {
        series.getData().clear();
    }
}