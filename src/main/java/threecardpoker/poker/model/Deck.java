package threecardpoker.poker.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

/** Standard 52-card mutable deck. A new deck is automatically shuffled. */
public class Deck extends ArrayList<Card> {
    private final Random random;

    public Deck() { this(new Random()); }
    public Deck(Random random) {
        this.random = java.util.Objects.requireNonNull(random);
        newDeck();
    }


    public final void newDeck() {
        clear();
        for (char suit : new char[] {'C', 'D', 'H', 'S'}) {
            for (int value = 2; value <= 14; value++) add(new Card(suit, value));
        }
        shuffle();
    }

    public void reset() { newDeck(); }

    public void shuffle() { Collections.shuffle(this, random); }


    public Card draw() {
        if (isEmpty()) throw new IllegalStateException("The deck is empty");
        return remove(size() - 1);
    }
}
