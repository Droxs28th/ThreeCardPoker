package threecardpoker.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

// navigation between screens
class NavigationTest extends ClientTestBase {

    @Test void toGame() {
        joinAsAlex();
        assertFalse(exists("#connectButton"));
        assertEquals("PHASE 1 — PLACE BETS", text("#phaseLabel"));
        assertEquals("Connected · localhost:5555 · Alex (#101)", text("#connectionLabel"));
        assertEquals("PLAYER — ALEX", text("#playerTitle"));
    }

    @Test void resultsAndBack() {
        joinAsAlex();
        deal("10", "5");
        clickOn("#playButton");
        waitUntil(() -> exists("#newRoundButton"));

        clickOn("#newRoundButton");
        waitUntil(() -> exists("#phaseLabel"));
        assertEquals("NEW_ROUND", network.sent.getLast());
        assertEquals("PHASE 1 — PLACE BETS", text("#phaseLabel"));
        assertEquals("Round 2", text("#roundLabel"));
        assertEquals("Cumulative: +$25", text("#totalLabel"));
    }

    @Test void disconnectReconnect() {
        joinAsAlex();
        deal("10", "5");
        clickOn("#foldButton");
        waitUntil(() -> exists("#resultsDisconnectButton"));
        FakeNetworkClient first = network;

        clickOn("#resultsDisconnectButton");
        waitUntil(() -> exists("#connectButton"));
        waitUntil(() -> first.sent.contains("QUIT"));
        assertTrue(text("#feedbackLabel").startsWith("Disconnected"));

        clickOn("#connectButton");
        waitUntil(() -> exists("#phaseLabel"));
        assertNotSame(first, network);
    }
}
