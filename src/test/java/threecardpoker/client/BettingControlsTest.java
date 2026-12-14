package threecardpoker.client;

import static org.junit.jupiter.api.Assertions.*;
import static org.testfx.api.FxAssert.verifyThat;
import static org.testfx.matcher.base.NodeMatchers.isDisabled;
import static org.testfx.matcher.base.NodeMatchers.isEnabled;

import javafx.scene.layout.HBox;
import org.junit.jupiter.api.Test;

// betting controls + enabled/disabled
class BettingControlsTest extends ClientTestBase {

    @Test void dealValid() {
        joinAsAlex();
        verifyThat("#playButton", isDisabled());
        verifyThat("#foldButton", isDisabled());

        type("#anteField", "30");
        verifyThat("#dealButton", isDisabled());
        assertTrue(text("#statusLabel").startsWith("Invalid wager"));

        type("#anteField", "10");
        type("#pairField", "3");
        verifyThat("#dealButton", isDisabled());

        type("#pairField", "");
        verifyThat("#dealButton", isEnabled());
        type("#pairField", "5");
        verifyThat("#dealButton", isEnabled());
        assertEquals("Ready to deal. Your wagers are valid.", text("#statusLabel"));
    }

    @Test void dealLocks() {
        joinAsAlex();
        deal("10", "5");

        assertEquals("BET|10|5", network.sent.get(1));
        assertEquals("PHASE 2 — PLAY OR FOLD", text("#phaseLabel"));
        verifyThat("#anteField", isDisabled());
        verifyThat("#pairField", isDisabled());
        verifyThat("#dealButton", isDisabled());
        verifyThat("#playButton", isEnabled());
        verifyThat("#foldButton", isEnabled());
        assertEquals(3, node("#playerCards", HBox.class).getChildren().size());
        assertEquals("Ante: $10   Pair Plus: $5   Play: $0", text("#betsLabel"));
    }

    @Test void playDisables() {
        script = line -> line.equals("PLAY") ? java.util.List.of() : FakeNetworkClient.standardServer(line);
        joinAsAlex();
        deal("10", "0");
        clickOn("#playButton");
        verifyThat("#playButton", isDisabled());
        verifyThat("#foldButton", isDisabled());
        assertTrue(text("#statusLabel").contains("Waiting for the dealer"));
    }
}
