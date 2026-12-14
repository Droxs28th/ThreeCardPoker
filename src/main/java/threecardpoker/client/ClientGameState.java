package threecardpoker.client;

import threecardpoker.poker.model.Card;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Server-supplied game state, confined to the FX thread. */
public final class ClientGameState {
    public enum Phase { BETTING, DECISION, RESULTS }

    private String host = "localhost";
    private int port = 5555;
    private String playerName = "";
    private int clientId;
    private boolean joined;

    private Phase phase = Phase.BETTING;
    private int ante, pairPlus, play, total, round = 1;
    private String serverMessage = "";
    private List<Card> hand = new ArrayList<>();
    private RoundResult lastResult;

    void connecting(String host, int port, String playerName) {
        this.host = host;
        this.port = port;
        this.playerName = playerName;
        resetGame();
    }

    void welcomed(int clientId) { this.clientId = clientId; joined = true; }

    void disconnected() {
        clientId = 0;
        resetGame();
    }

    private void resetGame() {
        joined = false;
        phase = Phase.BETTING;
        ante = pairPlus = play = total = 0;
        round = 1;
        serverMessage = "";
        hand = new ArrayList<>();
        lastResult = null;
    }

    // Validate the phase and required wagers before applying them.
    void applyState(Map<String, String> f) {
        Phase newPhase;
        try { newPhase = Phase.valueOf(f.getOrDefault("phase", "")); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("unknown phase " + f.get("phase")); }

        int newAnte = RoundResult.num(f, "ante"), newPair = RoundResult.num(f, "pairPlus"),
            newPlay = RoundResult.num(f, "play"), newTotal = RoundResult.num(f, "total");
        phase = newPhase;
        ante = newAnte;
        pairPlus = newPair;
        play = newPlay;
        total = newTotal;
        if (f.containsKey("round")) round = RoundResult.num(f, "round");
        serverMessage = f.getOrDefault("message", "");
        if (phase == Phase.BETTING) hand = new ArrayList<>();
    }

    void setHand(List<Card> cards) { hand = new ArrayList<>(cards); }
    void setLastResult(RoundResult result) { lastResult = result; }

    public String getHost() { return host; }
    public int getPort() { return port; }
    public String getPlayerName() { return playerName; }
    public int getClientId() { return clientId; }
    public boolean isJoined() { return joined; }

    public Phase getPhase() { return phase; }
    public int getAnte() { return ante; }
    public int getPairPlus() { return pairPlus; }
    public int getPlay() { return play; }
    public int getTotal() { return total; }
    public int getRound() { return round; }

    public String getServerMessage() { return serverMessage; }
    public List<Card> getHand() { return new ArrayList<>(hand); }
    public RoundResult getLastResult() { return lastResult; }

    // e.g. "Connected · localhost:5555 · Alex (#101)"
    public String connectionText() {
        return joined ? "Connected · " + host + ":" + port + " · " + playerName + " (#" + clientId + ")" : "Not connected";
    }
}
