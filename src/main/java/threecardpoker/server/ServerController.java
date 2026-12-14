package threecardpoker.server;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

/** Server dashboard. Listener calls come from network threads -> always Platform.runLater */
public class ServerController implements ServerEventListener {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    @FXML private TextField portField;
    @FXML private Label statusLabel;
    @FXML private Label portLabel;
    @FXML private Label clientCountLabel;
    @FXML private ListView<String> clientsList;
    @FXML private TextArea activityArea;
    @FXML private TextArea errorArea;
    @FXML private Button startButton;
    @FXML private Button stopButton;

    private volatile PokerServer server;

    @FXML
    private void initialize() {
        stopButton.setDisable(true);
        setStatus("Stopped", false);
    }

    @FXML
    private void handleStartServer() {
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
            if (port < 1024 || port > 65535) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            error("Invalid port \"" + portField.getText() + "\": enter a number from 1024 to 65535.");
            return;
        }
        startButton.setDisable(true);
        portField.setDisable(true);
        statusLabel.setText("Starting…");
        PokerServer newServer = new PokerServer(port, this);
        Thread t = new Thread(() -> {
            try {
                newServer.start(); // can block, so not on the FX thread
                server = newServer;
            } catch (Exception e) {
                onError("Could not start server on port " + port + ": " + e.getMessage());
                Platform.runLater(() -> {
                    startButton.setDisable(false);
                    portField.setDisable(false);
                    setStatus("Stopped", false);
                });
            }
        }, "server-start");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void handleStopServer() {
        PokerServer s = server;
        if (s == null) return;
        stopButton.setDisable(true);
        statusLabel.setText("Stopping…");
        log("Server stop requested.");
        stopInBackground(s);
    }

    // window closed
    public void shutdown() {
        PokerServer s = server;
        if (s != null) s.stop();
    }

    private void stopInBackground(PokerServer s) {
        Thread t = new Thread(s::stop, "server-stop");
        t.setDaemon(true);
        t.start();
    }

    // Network callbacks

    @Override public void onServerStarted(int port) {
        log("Server started; listening on port " + port + ".");
        Platform.runLater(() -> {
            setStatus("Running", true);
            portLabel.setText("Listening port: " + port);
            stopButton.setDisable(false);
        });
    }

    @Override public void onServerStopped() {
        server = null;
        log("Server stopped.");
        Platform.runLater(() -> {
            setStatus("Stopped", false);
            portLabel.setText("Listening port: —");
            startButton.setDisable(false);
            stopButton.setDisable(true);
            portField.setDisable(false);
        });
    }

    @Override public void onClientsChanged(List<ClientInfo> clients) {
        showClients(clients.stream().map(ClientInfo::display).toList());
    }

    @Override public void onConnectionEvent(String message) { log("[CONNECTION] " + message); }

    @Override public void onGameActivity(String message) { log("[GAME] " + message); }

    @Override public void onError(String message) { error(message); }

    // UI helpers

    /** Thread-safe activity logging. */
    public void log(String message) {
        String line = LocalTime.now().format(TIME) + "  " + message;
        Platform.runLater(() -> activityArea.appendText(line + System.lineSeparator()));
    }

    // errors get their own box + also go in the activity log
    public void error(String message) {
        String line = LocalTime.now().format(TIME) + "  " + message;
        Platform.runLater(() -> {
            errorArea.appendText(line + System.lineSeparator());
            activityArea.appendText(LocalTime.now().format(TIME) + "  [ERROR] " + message + System.lineSeparator());
        });
    }

    /** Schedule a client list update on the FX thread. */
    public void showClients(List<String> clientNames) {
        Platform.runLater(() -> {
            clientsList.getItems().setAll(clientNames);
            clientCountLabel.setText("Connected clients: " + clientNames.size());
        });
    }

    private void setStatus(String text, boolean running) {
        statusLabel.setText(text);
        statusLabel.getStyleClass().removeAll("status-running", "status-stopped");
        statusLabel.getStyleClass().add(running ? "status-running" : "status-stopped");
    }
}
