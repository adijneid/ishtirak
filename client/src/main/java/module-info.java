/**
 * The JavaFX client, organised in layers (MVC):
 * view (FXML + CSS resources) -> controller -> service / model -> api (REST and gRPC clients).
 */
module org.example.ishtirak.client {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.net.http;

    requires org.example.ishtirak.common;
    requires com.fasterxml.jackson.databind;
    requires com.fasterxml.jackson.datatype.jsr310;
    // transport of the gRPC channel (found through ServiceLoader, so it must be in the module graph)
    requires io.grpc.netty.shaded;

    // JavaFX starts the Application class
    exports org.example.ishtirak.client;
    // FXMLLoader creates the controllers and the custom controls and injects their @FXML members by reflection
    opens org.example.ishtirak.client.controller to javafx.fxml;
    opens org.example.ishtirak.client.component to javafx.fxml;
    // table cells read the properties of the view-models
    opens org.example.ishtirak.client.model to javafx.base;
}
