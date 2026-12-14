
package threecardpoker.poker.service;

import threecardpoker.poker.model.Card;
import threecardpoker.poker.model.Dealer;
import threecardpoker.poker.model.Player;
import threecardpoker.poker.logic.ThreeCardLogic;
import java.util.ArrayList;

public final class GameService {
    public enum Phase { BETTING, DECISION, RESULTS }
    private final Dealer dealer;
    private final Player[] players;
    private ArrayList<Card> dealerHand = new ArrayList<>();

    private Phase phase = Phase.BETTING;

    public GameService() { this(new Dealer()); }
    public GameService(Dealer dealer) { this(dealer, "Player 1", "Player 2"); }

    // networked version: 1 player vs their own dealer (one per client)
    public static GameService singlePlayer(String playerName) {
        return new GameService(new Dealer(), playerName);
    }

    private GameService(Dealer dealer, String... playerNames) {
        this.dealer = dealer;
        players = new Player[playerNames.length];
        for (int i = 0; i < playerNames.length; i++) players[i] = new Player(playerNames[i]);
    }

    public int playerCount() { return players.length; }

    public Player player(int index) {
        if (index < 0 || index >= players.length) throw new IllegalArgumentException("Player index must be 0 to " + (players.length - 1));
        return players[index];
    }

    public void setWager(int index, int ante, int pairPlus) {
        requirePhase(Phase.BETTING);
        // Validate wagers
        if (ante < 5 || ante > 25) throw new IllegalArgumentException("Ante must be $5–$25");
        if (pairPlus != 0 && (pairPlus < 5 || pairPlus > 25)) {
            throw new IllegalArgumentException("Pair Plus must be $0 or $5–$25");
        }

        player(index).setWagers(ante, pairPlus);
    }

    public void deal() {
        requirePhase(Phase.BETTING);
        for (Player player : players) {
            if (player.getAnteBet() < 5) throw new IllegalStateException(players.length == 1 ? "An Ante must be placed before dealing" : "Both players must place an Ante");
        }

        dealer.prepareRound();
        for (Player player : players) player.setHand(dealer.dealHand());

        dealerHand = dealer.dealDealerHand();
        phase = Phase.DECISION;
    }

    public void decide(int index, boolean play) {
        requirePhase(Phase.DECISION);
        Player player = player(index);

        if (player.hasDecided()) throw new IllegalStateException("This player already made a decision");

        if (play) player.choosePlay();
        else player.chooseFold();

        for (Player p : players) if (!p.hasDecided()) return;
        settle();
    }

    private void settle() {
        boolean qualifies = dealerQualifies();
        for (Player player : players) {

            int ante = player.getAnteBet();
            int ppBet = player.getPairPlusBet();

            if (player.isFolded()) {
                player.recordResult(-ante - ppBet, "Folded — Ante and Pair Plus lost");
                continue;
            }

            int ppProfit = ppBet == 0 ? 0
                    : (ThreeCardLogic.evalPPWinnings(player.getHand(), ppBet) > 0 ? ThreeCardLogic.evalPPWinnings(player.getHand(), ppBet) : -ppBet);


            int net;
            String label;

            if (!qualifies) {
                net = ppProfit;
                label = "Dealer does not qualify — Ante carried forward; Play returned";
            }
            else {
                int result = ThreeCardLogic.compareHands(dealerHand, player.getHand());

                net = result == 2 ? 2 * ante + ppProfit : result == 1 ? -2 * ante + ppProfit : ppProfit;

                label = result == 2 ? "Player wins against dealer" : result == 1 ? "Dealer wins" : "Tie — Ante and Play returned";
            }

            player.recordResult(net, label + (ppBet > 0 ? "; Pair Plus resolved" : ""));
        }
        phase = Phase.RESULTS;
    }

    public void nextRound() {
        requirePhase(Phase.RESULTS);
        for (Player player : players) player.resetForRound();
        dealerHand.clear();

        phase = Phase.BETTING;
    }

    public boolean dealerQualifies() {
        return !dealerHand.isEmpty() && ThreeCardLogic.dealerQualifies(dealerHand);
    }

    public ArrayList<Card> getDealerHand() { return new ArrayList<>(dealerHand); }
    public Phase getPhase() { return phase; }

    private void requirePhase(Phase required) {
        if (phase != required) throw new IllegalStateException("Action unavailable during " + phase);
    }
}
