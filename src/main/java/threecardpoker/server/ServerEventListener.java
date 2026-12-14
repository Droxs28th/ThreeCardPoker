package threecardpoker.server;

import java.util.List;

/** Worker-thread callbacks; marshal UI updates to the FX thread. */
public interface ServerEventListener {
    void onServerStarted(int port);
    void onServerStopped();
    void onClientsChanged(List<ClientInfo> clients);
    void onConnectionEvent(String message);
    void onGameActivity(String message);
    void onError(String message);

    // No-op listener
    ServerEventListener NONE = new ServerEventListener() {
        @Override public void onServerStarted(int port) { }
        @Override public void onServerStopped() { }
        @Override public void onClientsChanged(List<ClientInfo> clients) { }
        @Override public void onConnectionEvent(String message) { }
        @Override public void onGameActivity(String message) { }
        @Override public void onError(String message) { }
    };
}
