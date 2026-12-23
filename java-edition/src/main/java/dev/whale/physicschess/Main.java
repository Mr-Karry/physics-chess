package dev.whale.physicschess;

import javafx.application.Application;

/** 入口：Physics Chess · Java 桌面版（Windows / macOS / Linux）。 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        System.setProperty("file.encoding", "UTF-8");
        Application.launch(AppFrame.class, args);
    }
}
