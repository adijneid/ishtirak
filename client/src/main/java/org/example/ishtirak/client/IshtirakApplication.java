package org.example.ishtirak.client;

import javafx.application.Application;
import javafx.stage.Stage;
import org.example.ishtirak.client.navigation.SceneManager;
import org.example.ishtirak.client.service.Services;

/** The JavaFX application of the client: one window that opens on the login screen. */
public class IshtirakApplication extends Application {
    /**
     * Called by JavaFX at start-up: gives the window to the SceneManager and shows the login screen.
     *
     * @param stage the window of the application, created by JavaFX
     * @throws IllegalStateException if the login view cannot be loaded
     */
    @Override
    public void start(Stage stage) {
        SceneManager.setStage(stage);
        SceneManager.setHostServices(getHostServices());
        SceneManager.showLogin(null);
        stage.setTitle("Ishtirak");
        stage.show();
    }

    /** Called by JavaFX when the last window closes: releases the gRPC channel and its threads. */
    @Override
    public void stop() {
        Services.shutdown();
    }
}
