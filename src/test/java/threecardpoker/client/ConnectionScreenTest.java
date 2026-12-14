package threecardpoker.client;

import static org.junit.jupiter.api.Assertions.*;
import static org.testfx.api.FxAssert.verifyThat;
import static org.testfx.matcher.base.NodeMatchers.isDisabled;
import static org.testfx.matcher.base.NodeMatchers.isEnabled;
import static org.testfx.matcher.control.TextInputControlMatchers.hasText;

import org.junit.jupiter.api.Test;

// connection screen controls + input
class ConnectionScreenTest extends ClientTestBase {

    @Test void defaults() {
        verifyThat("#hostField", hasText("localhost"));
        verifyThat("#portField", hasText("5555"));
        verifyThat("#playerNameField", hasText(""));
        verifyThat("#connectButton", isDisabled());
        assertTrue(text("#connectionStatusLabel").contains("Not connected"));
        assertEquals("Enter a player name to connect.", text("#feedbackLabel"));
    }

    @Test void badInput() {
        type("#playerNameField", "Alex");
        verifyThat("#connectButton", isEnabled());

        type("#portField", "abc");
        verifyThat("#connectButton", isDisabled());
        assertTrue(text("#feedbackLabel").contains("Port must be a number"));

        type("#portField", "5555");
        type("#playerNameField", "Bad|Name");
        verifyThat("#connectButton", isDisabled());
        assertTrue(text("#feedbackLabel").startsWith("Player name"));

        type("#playerNameField", "Alex");
        type("#hostField", "");
        verifyThat("#connectButton", isDisabled());
        assertTrue(text("#feedbackLabel").contains("host"));
    }

    @Test void joinSent() {
        type("#playerNameField", "Alex");
        clickOn("#connectButton");
        waitUntil(() -> exists("#phaseLabel"));
        assertEquals("JOIN|Alex", network.sent.getFirst());
    }
}
