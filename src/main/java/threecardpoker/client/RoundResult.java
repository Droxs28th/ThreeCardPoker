package threecardpoker.client;

import threecardpoker.poker.model.Card;
import threecardpoker.protocol.ProtocolMessage;
import java.util.List;
import java.util.Map;

/** Server-calculated round results. */
public record RoundResult(List<Card> dealerCards, String dealerHand, boolean dealerQualifies,
                          List<Card> playerCards, String playerHand, boolean folded, String outcome,
                          int ante, int play, int pairPlus, int mainNet, int pairPlusNet, int net, int total) {

    public static RoundResult fromFields(Map<String, String> f) {
        return new RoundResult(
                ProtocolMessage.textToCards(f.getOrDefault("dealer", "")),
                f.getOrDefault("dealerHand", "?"),
                Boolean.parseBoolean(f.get("qualifies")),
                ProtocolMessage.textToCards(f.getOrDefault("player", "")),
                f.getOrDefault("playerHand", "?"),
                Boolean.parseBoolean(f.get("folded")),
                f.getOrDefault("outcome", ""),
                num(f, "ante"), num(f, "play"), num(f, "pairPlus"),
                num(f, "mainNet"), num(f, "pairPlusNet"), num(f, "net"), num(f, "total"));
    }

    static int num(Map<String, String> f, String key) {
        String v = f.get(key);
        if (v == null) throw new IllegalArgumentException("missing field " + key);
        try { return Integer.parseInt(v.trim()); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("field " + key + " is not a number"); }
    }
}
