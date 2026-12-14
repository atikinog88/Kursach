package ru.sut.udptest;

/**
 * Точка входа для запуска из JAR. Нужна, потому что класс-наследник
 * Application нельзя указать в Main-Class без модульного пути.
 */
public final class Launcher {

    private Launcher() {
    }

    /**
     * Запускает приложение.
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        Main.main(args);
    }
}