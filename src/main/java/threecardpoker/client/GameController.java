package threecardpoker.client;

import threecardpoker.poker.model.Card;
import threecardpoker.protocol.ProtocolMessage;
import java.util.List;
import javafx.animation.Animation;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.util.Duration;

/** Game screen controller. */
public final class GameController implements ServerMessageHandler {
    // Face-down placeholders until the server reveals the dealer hand.
    private static final List<Card> HIDDEN_DEALER_HAND = List.of(new Card('C', 2), new Card('C', 3), new Card('C', 4));

    @FXML private HBox dealerCards, playerCards;
    @FXML private ImageView deckImage;
    @FXML private TextField anteField, pairField;
    @FXML private Label phaseLabel, statusLabel, serverLabel, totalLabel, betsLabel, playerTitle, connectionLabel, roundLabel;
    @FXML private Button dealButton, playButton, foldButton;
    @FXML private Button themeButton, rulesButton;

    private ScreenRouter router;
    private ClientGameState game;
    private boolean awaitingServer; // sent something, waiting on the reply
    private boolean showingShowdown;
    private boolean dealAnimationPending; // animate after the DECISION state comes in

    public void configure(ScreenRouter router) {
        this.router = router;
        this.game = router.getState();
        themeButton.setText("Theme: " + router.themeName());
        deckImage.setImage(CardViews.image("BACK.png").getImage());
        for (TextField field : List.of(anteField, pairField)) {
            field.textProperty().addListener((observable, oldValue, newValue) -> updateDealAvailability());
        }
        if (game.getAnte() > 0) {
            anteField.setText(Integer.toString(game.getAnte()));
            pairField.setText(Integer.toString(game.getPairPlus()));
        }
        render();
        showServer(game.getServerMessage(), false);
    }

    // Button actions

    @FXML private void handleDeal() {
        if (game.getPhase() == ClientGameState.Phase.RESULTS) {
            awaitingServer = true;
            router.send(ProtocolMessage.NEW_ROUND);
            render();
            return;
        }
        try {
            int ante = wager(anteField, "Ante");
            int pairPlus = optionalWager(pairField, "Pair Plus");
            awaitingServer = true;
            router.send(ProtocolMessage.encode(ProtocolMessage.BET, ante, pairPlus));
            render();
            setStatus("Bets sent. Waiting for the dealer…", false);
        } catch (IllegalArgumentException ex) {
            setStatus("Invalid wager: " + ex.getMessage(), true);
        }
    }

    private int wager(TextField input, String name) {
        try { return Integer.parseInt(input.getText().trim()); }
        catch (NumberFormatException e) { throw new IllegalArgumentException(name + " must be a whole dollar amount"); }
    }

    private int optionalWager(TextField input, String name) {
        if (input.getText().trim().isEmpty()) return 0;
        return wager(input, name);
    }

    @FXML private void playHand() { decide(true); }
    @FXML private void foldHand() { decide(false); }

    private void decide(boolean play) {
        if (game.getPhase() != ClientGameState.Phase.DECISION || awaitingServer) return;
        awaitingServer = true;
        router.send(play ? ProtocolMessage.PLAY : ProtocolMessage.FOLD);
        render();
        setStatus(play ? "You chose Play. Waiting for the dealer's reveal…" : "You folded. Waiting for the dealer's reveal…", false);
    }

    // Server messages

    @Override public void onStateChanged() {
        awaitingServer = false;
        showServer(game.getServerMessage(), false);
        if (showingShowdown) { // don't interrupt the flip
            renderLabels();
            return;
        }
        render();
        if (dealAnimationPending && game.getPhase() == ClientGameState.Phase.DECISION) {
            dealAnimationPending = false;
            CardViews.animateDealing(playerCards);
            CardViews.animateDealing(dealerCards);
        }
    }

    @Override public void onCards() {
        dealAnimationPending = true;
    }

    @Override public void onResult() {
        RoundResult result = game.getLastResult();
        showingShowdown = true;
        awaitingServer = false;
        render();
        setStatus("Revealing the dealer's cards…", false);
        phaseLabel.setText("SHOWDOWN");
        Animation flip = CardViews.flipDealer(dealerCards, result.dealerCards());
        Animation pulse = result.net() > 0 ? CardViews.pulse(playerCards) : new PauseTransition(Duration.millis(100));
        SequentialTransition sequence = new SequentialTransition(flip, pulse, new PauseTransition(Duration.millis(550)));
        sequence.setOnFinished(e -> router.showResults());
        sequence.play();
    }

    @Override public void onServerError(String message) {
        awaitingServer = false;
        render();
        showServer(message, true);
        setStatus("The server rejected the request. Fix the problem and try again.", true);
    }


    private void render() {
        ClientGameState.Phase phase = game.getPhase();
        boolean betting = phase == ClientGameState.Phase.BETTING;
        boolean decision = phase == ClientGameState.Phase.DECISION;
        boolean results = phase == ClientGameState.Phase.RESULTS;
        phaseLabel.setText(betting ? "PHASE 1 — PLACE BETS" : decision ? "PHASE 2 — PLAY OR FOLD" : "SHOWDOWN");

        CardViews.fill(playerCards, game.getHand(), true);
        if (decision || showingShowdown) CardViews.fill(dealerCards, HIDDEN_DEALER_HAND, false);
        else if (results && game.getLastResult() != null) CardViews.fill(dealerCards, game.getLastResult().dealerCards(), true);
        else CardViews.fill(dealerCards, List.of(), false);

        for (TextField field : List.of(anteField, pairField)) field.setDisable(!betting || awaitingServer);
        playButton.setDisable(!decision || awaitingServer || showingShowdown);
        foldButton.setDisable(!decision || awaitingServer || showingShowdown);
        dealButton.setText(results ? "NEW ROUND" : "DEAL CARDS");
        renderLabels();
        updateDealAvailability();
    }

    private void renderLabels() {
        playerTitle.setText("PLAYER — " + game.getPlayerName().toUpperCase());
        connectionLabel.setText(game.connectionText());
        roundLabel.setText("Round " + game.getRound());
        betsLabel.setText("Ante: $" + game.getAnte() + "   Pair Plus: $" + game.getPairPlus() + "   Play: $" + game.getPlay());
        totalLabel.setText("Cumulative: " + dollars(game.getTotal()));
    }

    private void updateDealAvailability() {
        if (game == null) return;
        ClientGameState.Phase phase = game.getPhase();
        if (phase == ClientGameState.Phase.RESULTS) {
            dealButton.setDisable(awaitingServer || showingShowdown);
            return;
        }
        boolean betting = phase == ClientGameState.Phase.BETTING;
        boolean valid = validAmount(anteField, false) && validAmount(pairField, true);
        dealButton.setDisable(!betting || !valid || awaitingServer);
        if (betting && !awaitingServer) {
            if (!valid) setStatus("Invalid wager: Ante must be $5–$25; Pair Plus must be $0 or $5–$25.", true);
            else setStatus("Ready to deal. Your wagers are valid.", false);
        } else if (phase == ClientGameState.Phase.DECISION && !awaitingServer && !showingShowdown) {
            setStatus("Your move: Play (adds $" + game.getAnte() + ") or Fold.", false);
        }
    }

    private boolean validAmount(TextField field, boolean optional) {
        try {
            String text = field.getText().trim();
            int amount = text.isEmpty() && optional ? 0 : Integer.parseInt(text);
            return optional && amount == 0 || amount >= 5 && amount <= 25;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private void setStatus(String text, boolean error) {
        statusLabel.setText(text);
        statusLabel.getStyleClass().remove("error-text");
        if (error) statusLabel.getStyleClass().add("error-text");
    }

    private void showServer(String text, boolean error) {
        serverLabel.setText((error ? "SERVER ERROR: " : "SERVER: ") + (text == null || text.isBlank() ? "—" : text));
        serverLabel.getStyleClass().remove("error-text");
        if (error) serverLabel.getStyleClass().add("error-text");
    }

    private String dollars(int n) { return (n >= 0 ? "+$" : "-$") + Math.abs(n); }

    @FXML private void toggleTheme() {
        router.toggleTheme();
        themeButton.setText("Theme: " + router.themeName());
    }

    @FXML private void returnToMenu() {
        if (game.getPhase() == ClientGameState.Phase.DECISION && !showingShowdown) {
            Alert confirmation = new Alert(Alert.AlertType.INFORMATION,
                "Choose Play or Fold to finish this hand before disconnecting.");
            confirmation.setTitle("Active round");
            router.styleDialog(confirmation.getDialogPane());
            confirmation.showAndWait();
            return; // Never silently abandon a live round.
        }
        router.disconnect();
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
}
