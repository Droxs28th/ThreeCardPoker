package threecardpoker.protocol;

import threecardpoker.poker.model.Card;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Shared text protocol codec; see docs/PROTOCOL.md. */
public record ProtocolMessage(String command, List<String> args) {
    public static final char SEPARATOR = '|';

    // client -> server
    public static final String JOIN = "JOIN";
    public static final String BET = "BET";
    public static final String PLAY = "PLAY";
    public static final String FOLD = "FOLD";
    public static final String NEW_ROUND = "NEW_ROUND";
    public static final String QUIT = "QUIT";

    // server -> client
    public static final String WELCOME = "WELCOME";
    public static final String CARDS = "CARDS";
    public static final String STATE = "STATE";
    public static final String RESULT = "RESULT";
    public static final String ERROR = "ERROR";
    public static final String GOODBYE = "GOODBYE";

    public ProtocolMessage {
        command = command.toUpperCase(Locale.ROOT);
        args = List.copyOf(args);
    }

    public static ProtocolMessage parse(String line) {
        if (line == null || line.isBlank()) throw new IllegalArgumentException("Empty message");

        List<String> parts = new ArrayList<>();
        int start = 0;
        for (int i = 0; i <= line.length(); i++) {
            if (i == line.length() || line.charAt(i) == SEPARATOR) {
                parts.add(line.substring(start, i).trim());
                start = i + 1;
            }
        }
        String command = parts.removeFirst();
        if (command.isEmpty()) throw new IllegalArgumentException("Missing command");
        return new ProtocolMessage(command, parts);
    }

    // builds a line (no \n at the end)
    public static String encode(String command, Object... args) {
        StringBuilder sb = new StringBuilder(command);
        for (Object arg : args) sb.append(SEPARATOR).append(clean(String.valueOf(arg)));
        return sb.toString();
    }

    // Encode named fields.
    public static String encodeFields(String command, Map<String, ?> fields) {
        StringBuilder sb = new StringBuilder(command);
        fields.forEach((k, v) -> sb.append(SEPARATOR).append(k).append('=').append(clean(String.valueOf(v))));
        return sb.toString();
    }

    public int argCount() { return args.size(); }

    public String arg(int index) {
        if (index >= args.size()) throw new IllegalArgumentException(command + " is missing argument " + (index + 1));
        return args.get(index);
    }

    public int intArg(int index, String name) {
        try { return Integer.parseInt(arg(index)); }
        catch (NumberFormatException e) { throw new IllegalArgumentException(name + " must be a whole number"); }
    }

    // Parse key=value arguments; ignore other arguments.
    public Map<String, String> fields() {
        Map<String, String> map = new LinkedHashMap<>();
        for (String a : args) {
            int eq = a.indexOf('=');
            if (eq > 0) map.put(a.substring(0, eq), a.substring(eq + 1));
        }
        return Collections.unmodifiableMap(map);
    }

    // cards -> "AS,KD,10H"
    public static String cardsToText(List<Card> cards) {
        StringBuilder sb = new StringBuilder();
        for (Card c : cards) {
            if (!sb.isEmpty()) sb.append(',');
            sb.append(c);
        }
        return sb.toString();
    }

    // "AS,KD,10H" -> cards
    public static List<Card> textToCards(String text) {
        List<Card> cards = new ArrayList<>();
        if (text == null || text.isBlank()) return cards;

        for (String code : text.split(",")) {
            String t = code.trim().toUpperCase(Locale.ROOT);
            if (t.length() < 2) throw new IllegalArgumentException("Bad card code: " + code);
            char suit = t.charAt(t.length() - 1);
            String rank = t.substring(0, t.length() - 1);
            int value = switch (rank) {
                case "J" -> 11;
                case "Q" -> 12;
                case "K" -> 13;
                case "A" -> 14;
                default -> {
                    try { yield Integer.parseInt(rank); }
                    catch (NumberFormatException e) { throw new IllegalArgumentException("Bad card code: " + code); }
                }
            };
            cards.add(new Card(suit, value));
        }
        return cards;
    }

    // Escape protocol delimiters and line breaks.
    private static String clean(String value) {
        return value.replace('|', '/').replace('\n', ' ').replace('\r', ' ');
    }

    @Override public String toString() { return encode(command, args.toArray()); }
}
