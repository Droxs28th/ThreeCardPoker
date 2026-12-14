package threecardpoker.client;

import threecardpoker.protocol.ProtocolMessage;
import java.io.IOException;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.DialogPane;
import javafx.stage.Stage;

/** Routes screens, themes and server messages. */
public final class ScreenRouter implements ServerConnection.Listener {
    private static final String RESOURCE_ROOT = "/threecardpoker/client/";
    private final Stage stage;
    private final ClientGameState state = new ClientGameState();
    private final ServerConnection connection;

    private Scene scene;
    private boolean alternateTheme;
    private Object controller;

    public ScreenRouter(Stage stage, Supplier<NetworkClient> clientFactory) {
        this.stage = stage;
        this.connection = new ServerConnection(clientFactory, Platform::runLater, this);
        stage.setMinWidth(900);
        stage.setMinHeight(700);
    }

    // Navigation

    public ConnectionController showConnection() {
        return (ConnectionController) load("connection.fxml", "Three Card Poker — Connect");
    }

    public GameController showGame() {
        return (GameController) load("game.fxml", "Three Card Poker — Game");
    }

    public ResultsController showResults() {
        return (ResultsController) load("results.fxml", "Three Card Poker — Results");
    }

    public void toggleTheme() {
        alternateTheme = !alternateTheme;
        applyTheme();
    }

    public String themeName() {
        return alternateTheme ? "Light Theme" : "Casino Theme";
    }

    public ClientGameState getState() {
        return state;
    }

    // Nonblocking actions

    public void connect(String host, int port, String playerName) {
        state.connecting(host, port, playerName);
        connection.connect(host, port, playerName);
    }

    public void send(String line) {
        connection.send(line);
    }

    // player pressed disconnect
    public void disconnect() {
        connection.disconnect();
        state.disconnected();
        showConnection().showInfo("Disconnected from the server. Press Connect to join again.");
    }

    // app closing
    public void shutdown() {
        connection.disconnect();
    }

    // FX-thread callbacks

    @Override
    public void onConnectFailed(String reason) {
        state.disconnected();
        connectionScreen().showConnectFailed(reason);
    }

    @Override
    public void onMessage(ProtocolMessage m) {
        try {
            switch (m.command()) {
                case ProtocolMessage.WELCOME -> {
                    state.welcomed(m.intArg(0, "Client id"));
                    showGame();
                }
                case ProtocolMessage.STATE -> {
                    state.applyState(m.fields());
                    handler().onStateChanged();
                }
                case ProtocolMessage.CARDS -> {
                    state.setHand(ProtocolMessage.textToCards(m.argCount() == 0 ? "" : m.arg(0)));
                    handler().onCards();
                }
                case ProtocolMessage.RESULT -> {
                    state.setLastResult(RoundResult.fromFields(m.fields()));
                    handler().onResult();
                }
                case ProtocolMessage.ERROR -> {
                    String text = m.argCount() == 0 ? "Request rejected" : m.arg(0);
                    if (!state.isJoined()) { // JOIN got refused (name taken etc)
                        connection.disconnect();
                        state.disconnected();
                        connectionScreen().showConnectFailed("The server refused to join: " + text);
                    } else {
                        handler().onServerError(text);
                    }
                }
                case ProtocolMessage.GOODBYE -> {
                    // server ended it (our own QUIT stops callbacks so it's not that)
                    connection.disconnect();
                    onConnectionLost(m.argCount() == 0 ? "The server ended the session." : m.arg(0) + ".");
                }
                default -> handler().onServerError("Unknown message from server: " + m.command());
            }
        } catch (IllegalArgumentException e) {
            handler().onServerError("Bad message from server (" + m.command() + "): " + e.getMessage());
        }
    }

    @Override
    public void onMalformedMessage(String line, String problem) {
        handler().onServerError("Ignored malformed message from server: " + problem);
    }

    @Override
    public void onConnectionLost(String reason) {
        state.disconnected();
        showConnection().showConnectionLost(reason);
    }

    // Helpers

    private ServerMessageHandler handler() {
        return controller instanceof ServerMessageHandler h ? h : new ServerMessageHandler() { };
    }

    private ConnectionController connectionScreen() {
        return controller instanceof ConnectionController c ? c : showConnection();
    }

    private Object load(String view, String title) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(RESOURCE_ROOT + view));
            Parent root = loader.load();
            Object c = loader.getController();
            controller = c;

            if (scene == null) {
                scene = new Scene(root, 1100, 760);
                stage.setScene(scene);
            } else {
                scene.setRoot(root);
            }
            applyTheme();

            if (c instanceof ConnectionController cc) cc.configure(this);
            if (c instanceof GameController gc) gc.configure(this);
            if (c instanceof ResultsController rc) rc.configure(this);

            stage.setTitle(title);
            stage.show();
            return c;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load JavaFX screen: " + view, e);
        }
    }

    private void applyTheme() {
        if (scene == null) return;
        scene.getStylesheets().setAll(
                getClass().getResource(RESOURCE_ROOT + (alternateTheme ? "light.css" : "casino.css")).toExternalForm(),
                getClass().getResource(RESOURCE_ROOT + "client.css").toExternalForm());
    }

    public void styleDialog(DialogPane pane) {
        pane.getStylesheets().setAll(scene.getStylesheets());
        pane.getStyleClass().add("rules-dialog");
    }

    static final String RULES_TEXT =
              "1. Place an Ante ($5–$25) and an optional Pair Plus ($5–$25), then press DEAL CARDS.\n\n"
            + "2. The server's dealer gives you three cards and keeps three hidden.\n\n"
            + "3. Choose Play (same amount as the Ante) or Fold (lose the Ante and Pair Plus).\n\n"
            + "4. Dealer reveals cards: Queen-high or better qualifies.\n\n"
            + "5. The server compares hands and settles Pair Plus independently.\n\n"
            + "Every connected player plays their own game against the dealer.\n\n"
            + "Hand strength: Straight Flush > Three of a Kind > Straight > Flush > Pair > High Card.";
}
