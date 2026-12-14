package ru.sut.udptest.ui;

import java.util.Locale;

/**
 * Форматирование значений для вывода.
 */
public final class Format {

    private Format() {
    }

    /**
     * Форматирует скорость.
     * @param bps скорость, бит/с
     * @return строка с единицами
     */
    public static String bitrate(double bps) {
        if (bps >= 1e9) {
            return String.format(Locale.ROOT, "%.2f Гбит/с", bps / 1e9);
        }
        if (bps >= 1e6) {
            return String.format(Locale.ROOT, "%.2f Мбит/с", bps / 1e6);
        }
        if (bps >= 1e3) {
            return String.format(Locale.ROOT, "%.2f кбит/с", bps / 1e3);
        }
        return String.format(Locale.ROOT, "%.0f бит/с", bps);
    }

    /**
     * Форматирует время.
     * @param ms время, мс
     * @return строка с единицами
     */
    public static String millis(double ms) {
        return String.format(Locale.ROOT, "%.3f мс", ms);
    }

    /**
     * Форматирует проценты.
     * @param value значение, %
     * @return строка со знаком %
     */
    public static String percent(double value) {
        return String.format(Locale.ROOT, "%.2f %%", value);
    }
}