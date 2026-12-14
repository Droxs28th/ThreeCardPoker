package threecardpoker.server;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

/** Shared client registry. All operations hold the lock; the map stays private. */
public final class ClientRegistry {
    private final Map<Integer, ClientHandler> clients = new LinkedHashMap<>();
    private final ReentrantLock lock = new ReentrantLock();

    public void add(ClientHandler handler) {
        lock.lock();
        try { clients.put(handler.getClientId(), handler); }
        finally { lock.unlock(); }
    }

    // Atomic name reservation.
    public boolean claimName(ClientHandler handler, String playerName) {
        lock.lock();
        try {
            if (!clients.containsKey(handler.getClientId())) return false;

            String wanted = playerName.toLowerCase(Locale.ROOT);
            for (ClientHandler other : clients.values()) {
                String name = other.getPlayerName();
                if (other != handler && name != null && name.toLowerCase(Locale.ROOT).equals(wanted)) return false;
            }
            handler.setPlayerName(playerName);
            return true;
        } finally {
            lock.unlock();
        }
    }

    // True only on actual removal.
    public boolean unregister(int clientId) {
        lock.lock();
        try { return clients.remove(clientId) != null; }
        finally { lock.unlock(); }
    }

    public Optional<ClientInfo> lookup(int clientId) {
        lock.lock();
        try {
            ClientHandler h = clients.get(clientId);
            return h == null ? Optional.empty() : Optional.of(h.toInfo());
        } finally {
            lock.unlock();
        }
    }

    public boolean contains(int clientId) {
        lock.lock();
        try { return clients.containsKey(clientId); }
        finally { lock.unlock(); }
    }

    public int count() {
        lock.lock();
        try { return clients.size(); }
        finally { lock.unlock(); }
    }

    /** Copy of everyone in connect order. */
    public List<ClientInfo> snapshot() {
        lock.lock();
        try {
            List<ClientInfo> copy = new ArrayList<>();
            for (ClientHandler h : clients.values()) copy.add(h.toInfo());
            return List.copyOf(copy);
        } finally {
            lock.unlock();
        }
    }

    // Close sockets after releasing the lock.
    public List<ClientHandler> removeAll() {
        lock.lock();
        try {
            List<ClientHandler> all = new ArrayList<>(clients.values());
            clients.clear();
            return all;
        } finally {
            lock.unlock();
        }
    }
}
