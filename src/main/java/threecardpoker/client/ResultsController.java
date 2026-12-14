package threecardpoker.client;

import threecardpoker.protocol.ProtocolMessage;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;

public final class ResultsController implements ServerMessageHandler {
    @FXML private HBox dealerCards, playerCards;
    @FXML private Label dealerResult, playerResult, playerNet, playerWagers, payoutLabel, themeLabel,
            playerTitle, connectionLabel, messageLabel;
    @FXML private Button newRoundButton;
    private ScreenRouter router;

    public void configure(ScreenRouter router) {
        this.router = router;
        ClientGameState game = router.getState();
        RoundResult r = game.getLastResult();
        playerTitle.setText("PLAYER — " + game.getPlayerName().toUpperCase());
        connectionLabel.setText(game.connectionText());
        themeLabel.setText(router.themeName());
        messageLabel.setText("");
        if (r == null) return;

        CardViews.fill(dealerCards, r.dealerCards(), true);
        dealerResult.setText(r.dealerHand() + (r.dealerQualifies() ? " • Dealer qualifies" : " • Dealer does not qualify"));

        CardViews.fill(playerCards, r.playerCards(), !r.folded());
        playerResult.setText(r.outcome() + "\n" + (r.folded() ? "Folded hand" : r.playerHand()));
        playerWagers.setText("Ante: $" + r.ante() + "   Play: $" + r.play() + "   Pair Plus: $" + r.pairPlus());
        payoutLabel.setText("Ante + Play: " + signed(r.mainNet())
                + "   |   Pair Plus: " + (r.pairPlus() == 0 ? "no bet" : signed(r.pairPlusNet())));
        playerNet.setText("Round: " + signed(r.net()) + "   |   Cumulative: " + signed(r.total()));
        playerNet.getStyleClass().add(r.net() >= 0 ? "win-label" : "loss-label");
    }

    private String signed(int amount) {
        return (amount >= 0 ? "+$" : "-$") + Math.abs(amount);
    }

    @FXML private void anotherRound() {
        newRoundButton.setDisable(true);
        messageLabel.getStyleClass().remove("error-text");
        messageLabel.setText("Starting a new round…");
        router.send(ProtocolMessage.NEW_ROUND); // game screen opens when the server answers
    }

    @Override public void onStateChanged() {
        if (router.getState().getPhase() == ClientGameState.Phase.BETTING) router.showGame();
    }

    @Override public void onServerError(String message) {
        newRoundButton.setDisable(false);
        messageLabel.getStyleClass().remove("error-text");
        messageLabel.getStyleClass().add("error-text");
        messageLabel.setText("SERVER ERROR: " + message);
    }

    @FXML private void backToMenu() {
        router.disconnect();
    }

    @FXML private void toggleTheme() {
        router.toggleTheme();
        themeLabel.setText(router.themeName());
    }
}
