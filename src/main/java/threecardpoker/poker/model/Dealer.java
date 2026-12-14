package threecardpoker.poker.model;

import java.util.ArrayList;

/** Manages the deck and deals three cards without replacement. */
public class Dealer {
    private final Deck theDeck;
    private ArrayList<Card> dealersHand = new ArrayList<>();

    public Dealer() { this(new Deck()); }
    public Dealer(Deck deck) { theDeck = java.util.Objects.requireNonNull(deck); }

    /** Call at the start of each round, not between the individual hands. */
    public void prepareRound() {
        if (theDeck.size() < 9 || theDeck.size() <= 34) theDeck.newDeck();
    }

    public ArrayList<Card> dealHand() {
        if (theDeck.size() < 3) throw new IllegalStateException("Not enough cards");
        ArrayList<Card> hand = new ArrayList<>(3);
        for (int i = 0; i < 3; i++) hand.add(theDeck.draw());
        return hand;
    }

    public ArrayList<Card> dealDealerHand() {
        dealersHand = dealHand();
        return new ArrayList<>(dealersHand);
    }

    public ArrayList<Card> getDealersHand() { return new ArrayList<>(dealersHand); }
    public Deck getDeck() { return theDeck; }
}
