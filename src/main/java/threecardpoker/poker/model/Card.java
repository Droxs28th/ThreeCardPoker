package threecardpoker.poker.model;

/** Immutable playing card: suit C, D, H, or S; value 2..14 (Ace = 14). */
public final class Card {
    public final char suit;
    public final int value;


    public Card(char suit, int value) {
        char normalized = Character.toUpperCase(suit);
        if ("CDHS".indexOf(normalized) < 0) {
            throw new IllegalArgumentException("Suit must be C, D, H, or S");
        }
        if (value < 2 || value > 14) {
            throw new IllegalArgumentException("Card value must be 2 through 14");
        }
        this.suit = normalized;
        this.value = value;
    }


    public char getSuit() { return suit; }
    public int getValue() { return value; }
    public String filename() {
        String rank = switch (value) {
            case 11 -> "J";
            case 12 -> "Q";
            case 13 -> "K";
            case 14 -> "A";
            default -> Integer.toString(value);
        };
        return rank + suit + ".png";
    }

    @Override public String toString() {
        return filename().replace(".png", "");
    }
    @Override public boolean equals(Object other) {
        return other instanceof Card card && card.suit == suit && card.value == value;
    }

    @Override public int hashCode() { return 31 * value + suit; }
}
