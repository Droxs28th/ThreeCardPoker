package threecardpoker.poker.model;

import java.util.ArrayList;

/** Player state is independent of the display and JavaFX. */
public class Player {
    private final String name;
    private ArrayList<Card> hand = new ArrayList<>();

    private int anteBet;
    private int pairPlusBet;
    private int playBet;

    // Cumulative net winnings
    private int totalWinnings;
    private boolean folded;

    private boolean decided;

    private int lastRoundNet;
    private String lastOutcome = "";

    public Player() { this("Player"); }
    public Player(String name) { this.name = java.util.Objects.requireNonNull(name); }

    public void resetForRound() {
        hand.clear();

        anteBet = pairPlusBet = playBet = 0;
        folded = decided = false;

        lastRoundNet = 0;
        lastOutcome = "";
    }

    public void setWagers(int ante, int pairPlus) {
        anteBet = ante;
        pairPlusBet = pairPlus;
    }

    public void setHand(ArrayList<Card> cards) { hand = new ArrayList<>(cards); }

    public void choosePlay() { playBet = anteBet; decided = true; folded = false; }
    public void chooseFold() { playBet = 0; decided = true; folded = true; }

    public void recordResult(int net, String outcome) {
        lastRoundNet = net;
        totalWinnings += net;
        lastOutcome = outcome;
    }

    public String getName() { return name; }
    public ArrayList<Card> getHand() { return new ArrayList<>(hand); }

    public int getAnteBet() { return anteBet; }
    public int getPairPlusBet() { return pairPlusBet; }
    public int getPlayBet() { return playBet; }

    public int getTotalWinnings() { return totalWinnings; }

    public boolean isFolded() { return folded; }
    public boolean hasDecided() { return decided; }

    public int getLastRoundNet() { return lastRoundNet; }
    public String getLastOutcome() { return lastOutcome; }
}
