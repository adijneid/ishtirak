package org.example.ishtirak.client;

import javafx.application.Application;

/** Entry point of the client: a plain main class that starts the JavaFX application. */
public class Launcher {
    /**
     * Starts the JavaFX runtime with {@link IshtirakApplication} and returns when the application exits.
     *
     * @param args command-line arguments, passed on to JavaFX
     */
    public static void main(String[] args) {
        Application.launch(IshtirakApplication.class, args);
    }
}
