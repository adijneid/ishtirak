package org.example.ishtirak.client.navigation;

import javafx.application.HostServices;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.TableView;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.example.ishtirak.client.model.AppStatus;

import java.io.IOException;
import java.net.URL;

/**
 * Central navigation (router) of the client. There is one stage; it shows either the login scene or
 * the main scene, and the main scene swaps the selected view into its content pane. Controllers never
 * load FXML themselves: they ask this class for a {@link View}.
 */
public final class SceneManager {
    /** Folder of the views (FXML files and the stylesheet) on the classpath. */
    private static final String VIEWS = "/org/example/ishtirak/client/view/";

    private static Stage stage;
    private static Pane contentPane;
    private static String loginMessage;
    private static HostServices hostServices;

    /** Not instantiated: the class only has static members. */
    private SceneManager() {
    }

    /**
     * @param primaryStage the window of the application, given by JavaFX at start-up
     */
    public static void setStage(Stage primaryStage) {
        stage = primaryStage;
    }

    /**
     * @return the window of the application, e.g. as the owner of a dialog
     */
    public static Stage getStage() {
        return stage;
    }

    /**
     * Gives the router access to the desktop, to open links outside the application.
     *
     * @param services the host services of the JavaFX application, available once it has started
     */
    public static void setHostServices(HostServices services) {
        hostServices = services;
    }

    /**
     * Opens a link with the default application of the computer (the browser, or WhatsApp for a
     * wa.me link when it is installed).
     *
     * @param url the link to open
     * @throws IllegalStateException if the application has not given its host services yet
     */
    public static void openLink(String url) {
        if (hostServices == null) {
            throw new IllegalStateException("The application is not started");
        }
        hostServices.showDocument(url);
    }

    /**
     * Shows the login screen.
     *
     * @param message text to show on it (e.g. why the session ended), or null
     * @throws IllegalStateException if the view cannot be loaded
     */
    public static void showLogin(String message) {
        loginMessage = message;
        contentPane = null;
        showScene(View.LOGIN);
    }

    /**
     * @return the message given to the last {@link #showLogin}, once; null afterwards
     */
    public static String takeLoginMessage() {
        String message = loginMessage;
        loginMessage = null;
        return message;
    }

    /**
     * Shows the main window (side menu and content area) after a successful login.
     *
     * @throws IllegalStateException if the view cannot be loaded
     */
    public static void showMain() {
        showScene(View.MAIN);
    }

    /**
     * Called by the main window's controller: tells the router where views are displayed.
     *
     * @param pane the content area of the main window
     */
    public static void setContentPane(Pane pane) {
        contentPane = pane;
    }

    /**
     * Displays a view in the content area of the main window.
     *
     * @param view the screen to show
     * @param <C>  type of the view's controller
     * @return the controller of the new view, e.g. to hand it the record to display
     * @throws IllegalStateException if the main window is not shown or the view cannot be loaded
     */
    public static <C> C showView(View view) {
        if (contentPane == null) {
            throw new IllegalStateException("The main window is not open");
        }
        FXMLLoader loader = loader(view);
        Parent root = load(loader);
        AppStatus.forgetRetries();   // failed calls of the previous screen are no longer relevant
        // every table uses its full width, whatever the size of the window
        for (Node table : root.lookupAll(".table-view")) {
            ((TableView<?>) table).setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        }
        contentPane.getChildren().setAll(root);
        return loader.getController();
    }

    /**
     * Replaces the scene of the stage by a view with the application stylesheet, then resizes and centres
     * the window.
     *
     * @param view the screen that fills the whole window (login or main)
     * @throws IllegalStateException if the view or the stylesheet cannot be loaded
     */
    private static void showScene(View view) {
        Scene scene = new Scene(load(loader(view)));
        scene.getStylesheets().add(resource("ishtirak.css").toExternalForm());
        stage.setScene(scene);
        stage.sizeToScene();
        stage.centerOnScreen();
    }

    /**
     * Prepares the loader of a view; the FXML file is not read yet.
     *
     * @param view the screen to load
     * @return a loader pointing at the FXML file of the view
     * @throws IllegalStateException if the FXML file is not on the classpath
     */
    private static FXMLLoader loader(View view) {
        return new FXMLLoader(resource(view.fxml()));
    }

    /**
     * Reads the FXML file of a loader and creates its controller.
     *
     * @param loader a loader made by {@link #loader}
     * @return the root node of the view
     * @throws IllegalStateException if the FXML file cannot be read or is not valid
     */
    private static Parent load(FXMLLoader loader) {
        try {
            return loader.load();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load view " + loader.getLocation(), e);
        }
    }

    /**
     * Finds a file of the view folder on the classpath.
     *
     * @param name file name, e.g. "login-view.fxml" or "ishtirak.css"
     * @return the location of the file
     * @throws IllegalStateException if the file does not exist
     */
    private static URL resource(String name) {
        URL url = SceneManager.class.getResource(VIEWS + name);
        if (url == null) {
            throw new IllegalStateException("Missing view resource " + name);
        }
        return url;
    }
}
