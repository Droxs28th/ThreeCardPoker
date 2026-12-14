package threecardpoker.client;

import threecardpoker.protocol.ProtocolMessage;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Supplier;

/** Connect/read workers and an ordered writer queue. Callbacks use uiExecutor. */
public final class ServerConnection {
    public interface Listener {
        void onConnectFailed(String reason);
        void onMessage(ProtocolMessage message);
        void onMalformedMessage(String line, String problem);
        void onConnectionLost(String reason);
    }

    private final Supplier<NetworkClient> clientFactory;
    private final Executor uiExecutor;
    private final Listener listener;
    private volatile Session current;

    public ServerConnection(Supplier<NetworkClient> clientFactory, Executor uiExecutor, Listener listener) {
        this.clientFactory = clientFactory;
        this.uiExecutor = uiExecutor;
        this.listener = listener;
    }

    // Connect asynchronously.
    public void connect(String host, int port, String playerName) {
        disconnectQuietly();
        Session s = new Session(clientFactory.get());
        current = s;
        Thread t = new Thread(() -> s.open(host, port, playerName), "net-connect");
        t.setDaemon(true);
        t.start();
    }

    public void send(String line) {
        Session s = current;
        if (s != null) s.enqueue(line);
    }

    // Send QUIT before closing; suppress disconnect callbacks.
    public void disconnect() {
        Session s = current;
        current = null;
        if (s != null) s.quit();
    }

    public boolean isActive() { return current != null; }

    private void disconnectQuietly() {
        Session s = current;
        current = null;
        if (s != null) s.shutdown();
    }

    /** Session callbacks are ignored after replacement. */
    private final class Session {
        private final NetworkClient client;
        private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "net-writer");
            t.setDaemon(true);
            return t;
        });
        private volatile boolean closing;

        Session(NetworkClient client) { this.client = client; }

        void open(String host, int port, String playerName) {
            try {
                client.connect(host, port);
            } catch (IOException e) {
                writer.shutdownNow();
                if (current == this) {
                    current = null;
                    ui(() -> listener.onConnectFailed(describe(e, host, port)));
                }
                return;
            }
            if (current != this) { // cancelled while connecting
                client.close();
                writer.shutdownNow();
                return;
            }
            enqueue(ProtocolMessage.encode(ProtocolMessage.JOIN, playerName));

            Thread reader = new Thread(this::readLoop, "net-reader");
            reader.setDaemon(true);
            reader.start();
        }

        private void readLoop() {
            String reason = "The server closed the connection.";
            try {
                String line;
                while ((line = client.readLine()) != null) {
                    if (line.isBlank()) continue;
                    String received = line;
                    try {
                        ProtocolMessage msg = ProtocolMessage.parse(received);
                        ui(() -> { if (current == this) listener.onMessage(msg); });
                    } catch (IllegalArgumentException e) {
                        ui(() -> { if (current == this) listener.onMalformedMessage(received, e.getMessage()); });
                    }
                }
            } catch (IOException e) {
                reason = "Network error: " + e.getMessage();
            }
            lost(reason);
        }

        void enqueue(String line) {
            submit(() -> {
                try { client.send(line); }
                catch (IOException e) { lost("Could not send to the server: " + e.getMessage()); }
            });
        }

        void quit() {
            closing = true;
            enqueue(ProtocolMessage.QUIT);
            submit(client::close); // runs after QUIT is written
            writer.shutdown();
            if (writer.isTerminated()) client.close();
        }

        private void submit(Runnable task) {
            try { writer.execute(task); }
            catch (RejectedExecutionException e) { /* already closed */ }
        }

        void shutdown() {
            closing = true;
            client.close();
            writer.shutdownNow();
        }

        private void lost(String reason) {
            client.close();
            writer.shutdownNow();
            if (closing) return;
            closing = true;
            ui(() -> {
                if (current == this) {
                    current = null;
                    listener.onConnectionLost(reason);
                }
            });
        }
    }

    private void ui(Runnable r) { uiExecutor.execute(r); }

    // Connection error messages.
    static String describe(IOException e, String host, int port) {
        String where = host + ":" + port;
        if (e instanceof UnknownHostException) return "Unknown host \"" + host + "\".";
        if (e instanceof ConnectException) return "Server unavailable at " + where + " (connection refused). Is the server running?";
        if (e instanceof SocketTimeoutException) return "Timed out connecting to " + where + ".";
        return "Could not connect to " + where + ": " + e.getMessage();
    }
}
