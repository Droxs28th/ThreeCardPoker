package threecardpoker.client;

import static org.junit.jupiter.api.Assertions.*;
import static org.testfx.api.FxAssert.verifyThat;
import static org.testfx.matcher.base.NodeMatchers.isEnabled;

import java.util.List;
import org.junit.jupiter.api.Test;

// server messages, results, connection errors
class ServerFeedbackTest extends ClientTestBase {

    @Test void showsResult() {
        joinAsAlex();
        deal("10", "5");
        clickOn("#playButton");
        waitUntil(() -> exists("#playerResult"));

        assertEquals("High Card • Dealer qualifies", text("#dealerResult"));
        assertEquals("Player wins against dealer; Pair Plus resolved\nPair", text("#playerResult"));
        assertEquals("Ante: $10   Play: $10   Pair Plus: $5", text("#playerWagers"));
        assertEquals("Ante + Play: +$20   |   Pair Plus: +$5", text("#payoutLabel"));
        assertEquals("Round: +$25   |   Cumulative: +$25", text("#playerNet"));
    }

    @Test void betRejected() {
        script = line -> line.startsWith("BET")
                ? List.of("ERROR|Ante must be $5–$25")
                : FakeNetworkClient.standardServer(line);
        joinAsAlex();
        type("#anteField", "10");
        clickOn("#dealButton");
        waitUntil(() -> text("#serverLabel").startsWith("SERVER ERROR"));

        assertEquals("SERVER ERROR: Ante must be $5–$25", text("#serverLabel"));
        assertEquals("PHASE 1 — PLACE BETS", text("#phaseLabel"));
        verifyThat("#dealButton", isEnabled());
        verifyThat("#anteField", isEnabled());
    }

    @Test void noServer() {
        refuseConnection.set(true);
        type("#playerNameField", "Alex");
        clickOn("#connectButton");
        waitUntil(() -> text("#connectionStatusLabel").contains("failed"));

        assertTrue(text("#feedbackLabel").startsWith("Server unavailable at localhost:5555"));
        verifyThat("#connectButton", isEnabled());
        verifyThat("#playerNameField", isEnabled());
    }

    @Test void nameTaken() {
        script = line -> line.startsWith("JOIN")
                ? List.of("ERROR|The name \"Alex\" is already in use on this server")
                : FakeNetworkClient.standardServer(line);
        type("#playerNameField", "Alex");
        clickOn("#connectButton");
        waitUntil(() -> text("#feedbackLabel").contains("already in use"));
        assertTrue(exists("#connectButton"));
    }

    @Test void connLost() {
        joinAsAlex();
        network.serverDrops();
        waitUntil(() -> exists("#connectButton"));

        assertEquals("Connection status: Connection lost", text("#connectionStatusLabel"));
        assertTrue(text("#feedbackLabel").contains("Press Connect to reconnect"));
        verifyThat("#connectButton", isEnabled());
    }

    @Test void serverStop() {
        joinAsAlex();
        network.serverSends("GOODBYE|Server stopped");
        waitUntil(() -> exists("#connectButton"));
        assertTrue(text("#feedbackLabel").contains("Server stopped"));
    }
}
