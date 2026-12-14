
package threecardpoker.poker;

import threecardpoker.poker.model.Card;
import threecardpoker.poker.model.Deck;
import threecardpoker.poker.model.Dealer;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeckDealerTest {

    @Test void deck52() {
        assertEquals(52, new Deck().size());
    }

    @Test void noDupCards() {
        Deck deck = new Deck(); assertEquals(52, new HashSet<>(deck).size());
    }

    @Test void suit13() {
        Deck deck = new Deck();
        for (char suit : new char[] {'C', 'D', 'H', 'S'}) {
            assertEquals(13, deck.stream().filter(card -> card.suit == suit).count());
        }
    }


    @Test void draw1() {
        Deck deck = new Deck(); deck.draw(); assertEquals(51, deck.size());
    }

    @Test void reset52() {
        Deck deck = new Deck(); deck.draw(); deck.reset(); assertEquals(52, deck.size());
    }


    @Test void emptyDraw() {
        Deck deck = new Deck(); deck.clear();
        assertThrows(IllegalStateException.class, deck::draw);
    }

    @Test void deal3() {
        assertEquals(3, new Dealer().dealHand().size());
    }


    @Test void dealerReset() {
        Dealer dealer = new Dealer();
        for (int i = 0; i < 7; i++) dealer.dealHand();
        dealer.prepareRound(); assertEquals(52, dealer.getDeck().size());
    }

    @Test void badValue() {
        assertThrows(IllegalArgumentException.class, () -> new Card('C', 15));
    }

    @Test void cardFile() {
        assertEquals("AS.png", new Card('S',14).filename());
        assertEquals("10D.png", new Card('D',10).filename());
    }
}
