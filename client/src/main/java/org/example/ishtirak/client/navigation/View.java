package org.example.ishtirak.client.navigation;

/** Every screen of the application and the FXML file that draws it. */
public enum View {
    LOGIN("login-view.fxml"),
    MAIN("main-view.fxml"),
    DASHBOARD("dashboard-view.fxml"),
    SUBSCRIBERS("subscribers-view.fxml"),
    SUBSCRIBER_DETAILS("subscriber-details-view.fxml"),
    READINGS("readings-view.fxml"),
    TARIFFS("tariffs-view.fxml"),
    BILLING_RUN("billing-run-view.fxml"),
    PAYMENT_COUNTER("payment-counter-view.fxml"),
    ARREARS("arrears-view.fxml"),
    CASHUP("cashup-view.fxml"),
    ZONES("zones-view.fxml"),
    USERS("users-view.fxml"),
    AUDIT("audit-view.fxml"),
    PASSWORD("password-view.fxml");

    private final String fxml;

    /**
     * @param fxml name of the FXML file in the view folder
     */
    View(String fxml) {
        this.fxml = fxml;
    }

    /**
     * @return name of the FXML file in the view folder
     */
    public String fxml() {
        return fxml;
    }
}
