package threecardpoker.server;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** TCP server with listener-based notifications. */
public class PokerServer {
    private final int port;
    private final ServerEventListener listener;
    private final ClientRegistry registry = new ClientRegistry();
    private final AtomicInteger nextClientId = new AtomicInteger(101);

    private volatile ServerSocket serverSocket;
    private volatile boolean running;

    public PokerServer(int port) { this(port, ServerEventListener.NONE); }
    public PokerServer(int port, ServerEventListener listener) {
        if (port < 0 || port > 65535) throw new IllegalArgumentException("Port must be 0–65535");
        this.port = port;
        this.listener = listener;
    }

    /** Bind and start accepting; call off the FX thread. */
    public synchronized void start() throws IOException {
        if (running) return;

        ServerSocket socket = new ServerSocket();
        socket.setReuseAddress(true);
        try {
            socket.bind(new InetSocketAddress(port));
        } catch (IOException e) {
            socket.close();
            throw e;
        }
        serverSocket = socket;
        running = true;

        Thread acceptThread = new Thread(this::acceptLoop, "accept-loop");
        acceptThread.setDaemon(true);
        acceptThread.start();
        listener.onServerStarted(getPort());
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                socket.setTcpNoDelay(true);

                int id = nextClientId.getAndIncrement();
                ClientHandler handler = new ClientHandler(id, socket, registry, listener);
                registry.add(handler);

                // each client gets its own thread
                Thread worker = new Thread(handler, "client-" + id);
                worker.setDaemon(true);
                worker.start();

                listener.onConnectionEvent("+ Connection from " + socket.getInetAddress().getHostAddress()
                        + " assigned client #" + id);
                listener.onClientsChanged(registry.snapshot());
            } catch (IOException e) {
                if (running) listener.onError("Accept failed: " + e.getMessage());
            }
        }
    }

    /** Stop accepting and close all clients (they get GOODBYE first). */
    public synchronized void stop() {
        if (!running) return;
        running = false;
        try { serverSocket.close(); } // this unblocks accept()
        catch (IOException ignored) { }

        List<ClientHandler> all = registry.removeAll();
        for (ClientHandler h : all) h.closeFromServer("Server stopped");

        if (!all.isEmpty()) listener.onConnectionEvent("Closed " + all.size() + " client connection(s)");
        listener.onClientsChanged(registry.snapshot());
        listener.onServerStopped();
    }

    public boolean isRunning() { return running; }

    // Actual bound port, including ephemeral ports.
    public int getPort() {
        ServerSocket s = serverSocket;
        return s != null && s.isBound() ? s.getLocalPort() : port;
    }

    public ClientRegistry getRegistry() { return registry; }
}
