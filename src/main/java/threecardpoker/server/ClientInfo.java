package threecardpoker.server;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Immutable client snapshot for the UI. */
public record ClientInfo(int clientId, String playerName, String remoteAddress,
                         LocalTime connectedAt, String phase, int totalWinnings, int roundsPlayed) {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    // shown in the server client list (2 lines)
    public String display() {
        return "#" + clientId + "  " + playerName + "   winnings " + (totalWinnings >= 0 ? "+$" : "-$") + Math.abs(totalWinnings)
                + "\n     " + remoteAddress + " · since " + connectedAt.format(TIME)
                + " · " + phase + " · rounds: " + roundsPlayed;
    }
}
