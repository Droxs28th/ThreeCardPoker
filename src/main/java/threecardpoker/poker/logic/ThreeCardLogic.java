package threecardpoker.poker.logic;

import threecardpoker.poker.model.Card;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/* Pure poker rules, with no JavaFX dependencies. */
public final class ThreeCardLogic {
    private ThreeCardLogic() {}

    // Hand rank codes returned by evalHand:
    // 0 high card, 1 straight flush, 2 three of a kind, 3 straight, 4 flush, 5 pair.

    public static int evalHand(ArrayList<Card> hand) {
        validate(hand);
        boolean flush = hand.get(0).suit == hand.get(1).suit
                && hand.get(1).suit == hand.get(2).suit;

        boolean straight = straightHigh(hand) > 0;

        boolean threeKind = hand.get(0).value == hand.get(1).value
                && hand.get(1).value == hand.get(2).value;

        boolean pair = hand.get(0).value == hand.get(1).value
                || hand.get(0).value == hand.get(2).value
                || hand.get(1).value == hand.get(2).value;

        if (flush && straight) return 1;
        if (threeKind) return 2;
        if (straight) return 3;
        if (flush) return 4;
        if (pair) return 5;
        return 0;
    }

    /** Profit only (not returned stake). A losing Pair Plus returns 0. */

    public static int evalPPWinnings(ArrayList<Card> hand, int bet) {
        if (bet < 0) throw new IllegalArgumentException("Negative Pair Plus bet");
        return bet * switch (evalHand(hand)) {

            case 1 -> 40;
            case 2 -> 30;
            case 3 -> 6;
            case 4 -> 3;
            case 5 -> 1;
            default -> 0;
        };
    }

    /** 0 = tie, 1 = dealer wins, 2 = player wins. */

    public static int compareHands(ArrayList<Card> dealer, ArrayList<Card> player) {

        int dealerRank = strength(evalHand(dealer));
        int playerRank = strength(evalHand(player));

        if (dealerRank > playerRank) return 1;
        if (playerRank > dealerRank) return 2;

        int[] d = tiebreak(dealer);
        int[] p = tiebreak(player);

        for (int i = 0; i < d.length; i++) {
            if (d[i] > p[i]) return 1;
            if (p[i] > d[i]) return 2;
        }
        return 0;
    }

    public static boolean dealerQualifies(ArrayList<Card> dealer) {
        validate(dealer);
        // Any made hand (pair or better) outranks Queen-high.
        return evalHand(dealer) != 0 || dealer.stream().anyMatch(c -> c.value >= 12);
    }

    public static String nameOfHand(ArrayList<Card> hand) {
        return switch (evalHand(hand)) {

            case 1 -> "Straight Flush";
            case 2 -> "Three of a Kind";
            case 3 -> "Straight";
            case 4 -> "Flush";
            case 5 -> "Pair";
            default -> "High Card";
        };
    }

    private static int strength(int rank) {
        return rank == 0 ? 0 : 6 - rank; // [SF 5, Trips 4, Straight 3, Flush 2, Pair 1, High 0]
    }

    private static int[] tiebreak(List<Card> hand) {
        int kind = evalHand(new ArrayList<>(hand));
        int[] values = hand.stream().mapToInt(Card::getValue).sorted().toArray();
        return switch (kind) {

            case 1, 3 -> new int[] {straightHigh(hand)};
            case 2 -> new int[] {values[0]};
            case 5 -> {

                int pair = values[0] == values[1] ? values[0] : values[1];
                int kicker = values[0] == values[1] ? values[2] : values[0];
                yield new int[] {pair, kicker};
            }
            default -> new int[] {values[2], values[1], values[0]};
        };
    }

    /** A-2-3 is the lowest straight; Q-K-A is the highest. */

    private static int straightHigh(List<Card> hand) {

        int[] values = hand.stream().mapToInt(Card::getValue).sorted().toArray();
        if (Arrays.equals(values, new int[] {2, 3, 14})) return 3;
        if (values[0] + 1 == values[1] && values[1] + 1 == values[2]) return values[2];
        return 0;
    }

    private static void validate(List<Card> hand) {
        if (hand == null || hand.size() != 3 || hand.contains(null)) {
            throw new IllegalArgumentException("A hand must contain exactly three non-null cards");
        }
        if (hand.stream().distinct().count() != 3) {
            throw new IllegalArgumentException("Duplicate card in hand");
        }
    }
}
