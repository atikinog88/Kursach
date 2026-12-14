package ru.sut.udptest;

import javafx.application.Application;
import javafx.stage.Stage;
import ru.sut.udptest.ui.MainWindow;

/**
 * Класс приложения JavaFX, создаёт главное окно.
 */
public final class Main extends Application {

    @Override
    public void start(Stage stage) {
        new MainWindow(stage).show();
    }

    /**
     * Запускает JavaFX.
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        launch(args);
    }
}