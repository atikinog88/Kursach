package ru.sut.udptest.ui;

import java.util.Locale;

public final class Format {

    private Format() {
    }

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

    public static String millis(double ms) {
        return String.format(Locale.ROOT, "%.3f мс", ms);
    }

    public static String percent(double value) {
        return String.format(Locale.ROOT, "%.2f %%", value);
    }
}