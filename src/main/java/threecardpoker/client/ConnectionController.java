package threecardpoker.client;

import java.util.List;
import java.util.regex.Pattern;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;

/** Connection screen controller. */
public final class ConnectionController {
    // Match server-side name validation.
    static final Pattern NAME = Pattern.compile("[A-Za-z0-9 _-]{1,16}");

    @FXML private ImageView cardBack;
    @FXML private Button themeButton, connectButton;
    @FXML private TextField hostField, portField, playerNameField;
    @FXML private Label connectionStatusLabel, feedbackLabel;

    private ScreenRouter router;
    private boolean connecting;

    public void configure(ScreenRouter router) {
        this.router = router;
        cardBack.setImage(CardViews.image("BACK.png").getImage());
        themeButton.setText("Switch Theme (" + router.themeName() + ")");
        ClientGameState s = router.getState();
        hostField.setText(s.getHost());
        portField.setText(Integer.toString(s.getPort()));
        playerNameField.setText(s.getPlayerName());
        for (TextField f : List.of(hostField, portField, playerNameField)) {
            f.textProperty().addListener((obs, oldValue, newValue) -> validate());
        }
        setStatus("Not connected", "status-disconnected");
        validate();
    }

    @FXML private void handleConnect() {
        if (connecting || validate() != null) return;
        String host = hostField.getText().trim();
        int port = Integer.parseInt(portField.getText().trim());
        String name = playerNameField.getText().trim();
        setBusy(true);
        setStatus("Connecting to " + host + ":" + port + "…", "status-connecting");
        showFeedback("Waiting for the server…", false);
        router.connect(host, port, name); // doesn't block
    }

    // refused / unknown host / timeout / JOIN rejected
    public void showConnectFailed(String reason) {
        setBusy(false);
        setStatus("Connection failed", "status-error");
        showFeedback(reason, true);
    }

    // server stopped or network dropped mid game
    public void showConnectionLost(String reason) {
        setBusy(false);
        setStatus("Connection lost", "status-error");
        showFeedback("Connection to the server was lost: " + reason + " Press Connect to reconnect.", true);
    }

    public void showInfo(String message) {
        setBusy(false);
        setStatus("Not connected", "status-disconnected");
        showFeedback(message, false);
    }

    // first problem with the inputs, or null if fine
    private String validate() {
        String problem = null;
        String host = hostField.getText().trim();
        if (host.isEmpty() || host.contains(" ")) problem = "Enter the server host name or IP address.";
        else {
            try {
                int port = Integer.parseInt(portField.getText().trim());
                if (port < 1 || port > 65535) problem = "Port must be a number from 1 to 65535.";
            } catch (NumberFormatException e) {
                problem = "Port must be a number from 1 to 65535.";
            }
        }
        if (problem == null) {
            String name = playerNameField.getText().trim();
            if (name.isEmpty()) problem = "Enter a player name to connect.";
            else if (!NAME.matcher(name).matches()) problem = "Player name: 1–16 letters, digits, spaces, '_' or '-'.";
        }
        connectButton.setDisable(connecting || problem != null);
        if (!connecting && problem != null) showFeedback(problem, !playerNameField.getText().isBlank());
        else if (!connecting && feedbackLabel.getStyleClass().contains("feedback-hint")) showFeedback("", false);
        return problem;
    }

    private void setBusy(boolean busy) {
        connecting = busy;
        for (TextField f : List.of(hostField, portField, playerNameField)) f.setDisable(busy);
        validate();
    }

    private void setStatus(String text, String styleClass) {
        connectionStatusLabel.setText("Connection status: " + text);
        connectionStatusLabel.getStyleClass().removeAll("status-disconnected", "status-connecting", "status-error");
        connectionStatusLabel.getStyleClass().add(styleClass);
    }

    private void showFeedback(String text, boolean error) {
        feedbackLabel.setText(text);
        feedbackLabel.getStyleClass().removeAll("error-text", "feedback-hint");
        feedbackLabel.getStyleClass().add(error ? "error-text" : "feedback-hint");
    }

    @FXML private void handleThemeButton() {
        router.toggleTheme();
        themeButton.setText("Switch Theme (" + router.themeName() + ")");
    }

    @FXML private void handleRulesButton() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("How to Play");
        alert.setHeaderText("Three Card Poker • You vs the dealer");
        alert.setContentText(ScreenRouter.RULES_TEXT);
        DialogPane pane = alert.getDialogPane();
        alert.setGraphic(null);
        pane.setMinWidth(600);
        pane.setMinHeight(400);
        router.styleDialog(pane);
        alert.showAndWait();
    }

    @FXML
    private void handleExitButton() {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setGraphic(null);
        confirm.setTitle("Exit Game");
        confirm.setHeaderText("Exit Three Card Poker?");
        confirm.setContentText("Are you sure you want to exit?");
        confirm.getButtonTypes().setAll(ButtonType.YES, ButtonType.NO);
        DialogPane pane = confirm.getDialogPane();
        // Use the active theme.
        pane.getStylesheets().setAll(themeButton.getScene().getStylesheets());
        pane.getStyleClass().add("exit-dialog");
        ((Button) pane.lookupButton(ButtonType.YES)).getStyleClass().add("danger-button");
        ((Button) pane.lookupButton(ButtonType.NO)).getStyleClass().add("primary-button");
        if (confirm.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
            router.shutdown();
            Platform.exit();
        }
    }
}
