package ru.sut.udptest;

import javafx.application.Application;
import javafx.stage.Stage;
import ru.sut.udptest.ui.MainWindow;

public final class Main extends Application {

    @Override
    public void start(Stage stage) {
        new MainWindow(stage).show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}