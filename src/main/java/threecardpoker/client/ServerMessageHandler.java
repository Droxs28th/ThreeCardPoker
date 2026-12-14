package threecardpoker.client;

/** The current screen's controller gets these. */
public interface ServerMessageHandler {
    default void onStateChanged() { }
    default void onCards() { }
    default void onResult() { }
    default void onServerError(String message) { }
}
