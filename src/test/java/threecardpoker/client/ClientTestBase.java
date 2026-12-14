package threecardpoker.client;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.testfx.framework.junit5.ApplicationTest;
import org.testfx.util.WaitForAsyncUtils;

/**
 * Real client screens/controllers/threads but with FakeNetworkClient instead of a socket,
 * so no server is needed. Tests wait for the UI to change instead of sleeping.
 */
abstract class ClientTestBase extends ApplicationTest {
    // change before connecting to make the fake server answer differently
    protected Function<String, List<String>> script = FakeNetworkClient::standardServer;
    protected final AtomicBoolean refuseConnection = new AtomicBoolean(false);
    protected volatile FakeNetworkClient network;
    protected ScreenRouter router;

    @Override
    public void start(Stage stage) {
        router = new ScreenRouter(stage, () -> {
            network = new FakeNetworkClient(line -> script.apply(line), refuseConnection.get());
            return network;
        });
        router.showConnection();
        stage.toFront();
    }

    /***** helpers *****/

    protected <T extends Node> T node(String query, Class<T> type) {
        return lookup(query).queryAs(type);
    }

    protected String text(String query) {
        return node(query, Label.class).getText();
    }

    protected boolean disabled(String query) {
        return lookup(query).query().isDisabled();
    }

    protected boolean exists(String query) {
        return lookup(query).tryQuery().isPresent();
    }

    // types into a field like a user would
    protected void type(String fieldQuery, String value) {
        TextField field = node(fieldQuery, TextField.class);
        doubleClickOn(field);
        interact(field::selectAll);
        if (value.isEmpty()) eraseText(1);
        else write(value);
        WaitForAsyncUtils.waitForFxEvents();
    }

    protected void waitUntil(BooleanSupplier condition) {
        try {
            WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, () -> {
                WaitForAsyncUtils.waitForFxEvents();
                return condition.getAsBoolean();
            });
        } catch (java.util.concurrent.TimeoutException e) {
            throw new AssertionError("Condition not reached within 10 seconds", e);
        }
        WaitForAsyncUtils.waitForFxEvents();
    }

    // connect as Alex -> game screen
    protected void joinAsAlex() {
        type("#playerNameField", "Alex");
        clickOn("#connectButton");
        waitUntil(() -> exists("#phaseLabel"));
    }

    // bet + wait for Play to turn on
    protected void deal(String ante, String pairPlus) {
        type("#anteField", ante);
        type("#pairField", pairPlus);
        clickOn("#dealButton");
        waitUntil(() -> !disabled("#playButton"));
    }

    protected Button button(String query) {
        return node(query, Button.class);
    }
}
