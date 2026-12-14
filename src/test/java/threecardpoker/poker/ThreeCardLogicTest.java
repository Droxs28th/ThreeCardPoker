
package threecardpoker.poker;

import threecardpoker.poker.model.Card;
import threecardpoker.poker.logic.ThreeCardLogic;
import java.util.ArrayList;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ThreeCardLogicTest {

    private static ArrayList<Card> hand(Card... cards) { return new ArrayList<>(Arrays.asList(cards)); }
    private static Card c(char suit, int rank) { return new Card(suit, rank); }

    @Test void strFlush() {
        assertEquals(1, ThreeCardLogic.evalHand(hand(c('H', 10), c('H', 11), c('H', 12))));
    }

    @Test void threeKind() {
        assertEquals(2, ThreeCardLogic.evalHand(hand(c('C', 8), c('H', 8), c('S', 8))));
    }

    @Test void str() {
        assertEquals(3, ThreeCardLogic.evalHand(hand(c('H', 7), c('D', 8), c('C', 9))));
    }


    @Test void flush() {
        assertEquals(4, ThreeCardLogic.evalHand(hand(c('S', 2), c('S', 7), c('S', 13))));
    }

    @Test void pair() {
        assertEquals(5, ThreeCardLogic.evalHand(hand(c('C', 10), c('S', 10), c('H', 3))));
    }

    @Test void high() {
        assertEquals(0, ThreeCardLogic.evalHand(hand(c('C', 2), c('S', 9), c('H', 13))));
    }


    @Test void aceLow() {
        assertEquals(3, ThreeCardLogic.evalHand(hand(c('C', 14), c('H', 2), c('D', 3))));
    }

    @Test void notStr() {
        assertEquals(0, ThreeCardLogic.evalHand(hand(c('C', 14), c('H', 2), c('D', 4))));
    }


    @Test void strVsFlush() {
        assertEquals(2, ThreeCardLogic.compareHands(
                hand(c('H', 14), c('H', 11), c('H', 7)), hand(c('C', 4), c('S', 5), c('D', 6))));
    }

    @Test void tripsVsStr() {
        assertEquals(1, ThreeCardLogic.compareHands(
                hand(c('C', 5), c('D', 5), c('H', 5)), hand(c('C', 12), c('D', 13), c('H', 14))));
    }

    @Test void highPair() {
        assertEquals(2, ThreeCardLogic.compareHands(
                hand(c('C', 10), c('D', 10), c('H', 14)), hand(c('C', 12), c('D', 12), c('S', 2))));
    }

    @Test void pairKick() {
        assertEquals(1, ThreeCardLogic.compareHands(
                hand(c('C', 8), c('H', 8), c('D', 14)), hand(c('D', 8), c('S', 8), c('C', 13))));
    }


    @Test void aceLowVs4() {
        assertEquals(2, ThreeCardLogic.compareHands(
                hand(c('C', 14), c('S', 2), c('D', 3)), hand(c('H', 2), c('C', 3), c('S', 4))));
    }

    @Test void flushKick() {
        assertEquals(1, ThreeCardLogic.compareHands(
                hand(c('H', 14), c('H', 9), c('H', 6)), hand(c('S', 14), c('S', 9), c('S', 4))));
    }


    @Test void ppStrFlush() {
        assertEquals(400, ThreeCardLogic.evalPPWinnings(hand(c('H', 10), c('H', 11), c('H', 12)), 10));
    }

    @Test void ppTrips() {
        assertEquals(150, ThreeCardLogic.evalPPWinnings(hand(c('H', 4), c('S', 4), c('C', 4)), 5));
    }

    @Test void ppStr() {
        assertEquals(60, ThreeCardLogic.evalPPWinnings(hand(c('H', 8), c('D', 9), c('C', 10)), 10));
    }

    @Test void ppFlush() {
        assertEquals(30, ThreeCardLogic.evalPPWinnings(hand(c('H', 2), c('H', 6), c('H', 10)), 10));
    }

    @Test void ppPair() {
        assertEquals(25, ThreeCardLogic.evalPPWinnings(hand(c('H', 2), c('D', 2), c('H', 10)), 25));
    }

    @Test void ppHigh() {
        assertEquals(0, ThreeCardLogic.evalPPWinnings(hand(c('H', 2), c('D', 9), c('C', 12)), 20));
    }

    @Test void dealerQ() {
        assertTrue(ThreeCardLogic.dealerQualifies(hand(c('H', 3), c('C', 9), c('D', 12))));
    }

    @Test void dealerJ() {
        assertFalse(ThreeCardLogic.dealerQualifies(hand(c('H', 3), c('C', 9), c('D', 11))));
    }

    @Test void dupCards() {
        assertThrows(IllegalArgumentException.class, () -> ThreeCardLogic.evalHand(
                hand(c('H', 3), c('H', 3), c('D', 6))));
    }

    @Test void badHandSize() {
        assertThrows(IllegalArgumentException.class, () -> ThreeCardLogic.evalHand(hand(c('H', 3), c('D', 6))));
    }
}
