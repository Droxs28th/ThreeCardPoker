package threecardpoker.server;

import threecardpoker.poker.logic.ThreeCardLogic;
import threecardpoker.poker.model.Player;
import threecardpoker.poker.service.GameService;
import threecardpoker.protocol.ProtocolMessage;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** One worker per client, with its own GameService. */
public class ClientHandler implements Runnable {
    // Exclude protocol delimiters from names.
    static final Pattern NAME = Pattern.compile("[A-Za-z0-9 _-]{1,16}");
    private static final int MAX_LINE = 512;

    private final int clientId;
    private final Socket socket;
    private final ClientRegistry registry;
    private final ServerEventListener listener;
    private final String remoteAddress;
    private final LocalTime connectedAt = LocalTime.now();

    private BufferedWriter out;
    private GameService game; // only this thread uses it

    // the server UI reads these from other threads
    private volatile String playerName;
    private volatile String phase = "JOINING";
    private volatile int totalWinnings;
    private volatile int roundsPlayed;
    private volatile boolean closedByServer;

    public ClientHandler(Socket socket) { this(0, socket, new ClientRegistry(), ServerEventListener.NONE); }

    public ClientHandler(int clientId, Socket socket, ClientRegistry registry, ServerEventListener listener) {
        this.clientId = clientId;
        this.socket = socket;
        this.registry = registry;
        this.listener = listener;
        this.remoteAddress = socket.getInetAddress() == null ? "?" : socket.getInetAddress().getHostAddress();
    }

    @Override
    public void run() {
        String reason = "connection closed";
        try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            synchronized (this) {
                out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            }
            String line;
            while ((line = in.readLine()) != null) {
                if (!handleLine(line)) { reason = "quit"; break; }
            }
            if (line == null) reason = "connection closed by client";
        } catch (SocketException e) {
            reason = closedByServer ? "server stopped" : "connection lost (" + e.getMessage() + ")";
        } catch (IOException e) {
            reason = "network error (" + e.getMessage() + ")";
            if (!closedByServer) listener.onError("Client #" + clientId + " " + label() + ": " + e.getMessage());
        } finally {
            close();
            // Log removal only once.
            if (registry.unregister(clientId)) {
                listener.onConnectionEvent("- " + label() + " disconnected: " + reason);
                listener.onClientsChanged(registry.snapshot());
            }
        }
    }

    /** Process a command; return false on QUIT and send ERROR for invalid input. */
    boolean handleLine(String line) {
        ProtocolMessage msg;
        try {
            if (line.length() > MAX_LINE) throw new IllegalArgumentException("Message too long");
            msg = ProtocolMessage.parse(line);
        } catch (IllegalArgumentException e) {
            reject(line, "Malformed message: " + e.getMessage());
            return true;
        }

        try {
            switch (msg.command()) {
                case ProtocolMessage.JOIN -> handleJoin(msg);
                case ProtocolMessage.QUIT -> {
                    send(ProtocolMessage.GOODBYE);
                    return false;
                }
                case ProtocolMessage.BET -> handleBet(msg);
                case ProtocolMessage.PLAY -> handleDecision(true);
                case ProtocolMessage.FOLD -> handleDecision(false);
                case ProtocolMessage.NEW_ROUND -> handleNewRound();
                default -> throw new IllegalArgumentException("Unknown command: " + msg.command());
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            reject(line, e.getMessage());
        }
        return true;
    }

    private void handleJoin(ProtocolMessage msg) {
        if (game != null) throw new IllegalStateException("Already joined as " + playerName);

        String name = msg.argCount() == 0 ? "" : msg.arg(0).trim();
        if (!NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Player name must be 1–16 letters, digits, spaces, '_' or '-'");
        }
        if (!registry.claimName(this, name)) {
            throw new IllegalArgumentException("The name \"" + name + "\" is already in use on this server");
        }

        game = GameService.singlePlayer(name);
        phase = game.getPhase().name();
        send(ProtocolMessage.encode(ProtocolMessage.WELCOME, clientId));
        sendState("Welcome, " + name + "! Place an Ante ($5–$25) and an optional Pair Plus.");

        listener.onConnectionEvent("+ " + label() + " joined from " + remoteAddress);
        listener.onClientsChanged(registry.snapshot());
    }

    private void handleBet(ProtocolMessage msg) {
        requireJoined();
        if (msg.argCount() < 1 || msg.argCount() > 2) throw new IllegalArgumentException("BET needs an Ante and an optional Pair Plus, e.g. BET|10|5");

        int ante = msg.intArg(0, "Ante");
        int pairPlus = msg.argCount() == 2 && !msg.arg(1).isEmpty() ? msg.intArg(1, "Pair Plus") : 0;
        game.setWager(0, ante, pairPlus); // same wager validation as the single-player game
        game.deal();

        Player p = me();
        send(ProtocolMessage.encode(ProtocolMessage.CARDS, ProtocolMessage.cardsToText(p.getHand())));
        sendState("Cards dealt. Choose PLAY (adds $" + ante + ") or FOLD.");

        listener.onGameActivity(label() + " bet Ante $" + ante + ", Pair Plus $" + pairPlus + " — cards dealt");
        listener.onClientsChanged(registry.snapshot());
    }

    private void handleDecision(boolean play) {
        requireJoined();
        game.decide(0, play); // settles the round
        Player p = me();
        roundsPlayed++;
        totalWinnings = p.getTotalWinnings();

        sendResult(p);
        sendState("Round over: " + p.getLastOutcome() + ". Press New Round to play again.");

        listener.onGameActivity(label() + (play ? " played" : " folded") + " → " + p.getLastOutcome()
                + " (" + signed(p.getLastRoundNet()) + ", total " + signed(p.getTotalWinnings()) + ")");
        listener.onClientsChanged(registry.snapshot());
    }

    private void handleNewRound() {
        requireJoined();
        game.nextRound();
        sendState("New round. Place an Ante ($5–$25) and an optional Pair Plus.");
        listener.onGameActivity(label() + " started a new round");
        listener.onClientsChanged(registry.snapshot());
    }

    private void sendResult(Player p) {
        // Separate Pair Plus payout.
        int pp = p.getPairPlusBet();
        int ppNet;
        if (pp == 0) ppNet = 0;
        else if (p.isFolded()) ppNet = -pp;
        else {
            int profit = ThreeCardLogic.evalPPWinnings(p.getHand(), pp);
            ppNet = profit > 0 ? profit : -pp;
        }

        Map<String, Object> f = new LinkedHashMap<>();
        f.put("dealer", ProtocolMessage.cardsToText(game.getDealerHand()));
        f.put("dealerHand", ThreeCardLogic.nameOfHand(game.getDealerHand()));
        f.put("qualifies", game.dealerQualifies());
        f.put("player", ProtocolMessage.cardsToText(p.getHand()));
        f.put("playerHand", ThreeCardLogic.nameOfHand(p.getHand()));
        f.put("folded", p.isFolded());
        f.put("outcome", p.getLastOutcome());
        f.put("ante", p.getAnteBet());
        f.put("play", p.getPlayBet());
        f.put("pairPlus", pp);
        f.put("mainNet", p.getLastRoundNet() - ppNet);
        f.put("pairPlusNet", ppNet);
        f.put("net", p.getLastRoundNet());
        f.put("total", p.getTotalWinnings());
        send(ProtocolMessage.encodeFields(ProtocolMessage.RESULT, f));
    }

    private void sendState(String message) {
        Player p = me();
        phase = game.getPhase().name();

        Map<String, Object> f = new LinkedHashMap<>();
        f.put("phase", phase);
        f.put("ante", p.getAnteBet());
        f.put("pairPlus", p.getPairPlusBet());
        f.put("play", p.getPlayBet());
        f.put("total", p.getTotalWinnings());
        f.put("round", roundsPlayed + (game.getPhase() == GameService.Phase.RESULTS ? 0 : 1));
        f.put("message", message);
        send(ProtocolMessage.encodeFields(ProtocolMessage.STATE, f));
    }

    private void reject(String line, String reason) {
        String shown = line.length() > 60 ? line.substring(0, 60) + "…" : line;
        listener.onError("Rejected \"" + shown + "\" from " + label() + ": " + reason);
        send(ProtocolMessage.encode(ProtocolMessage.ERROR, reason));
    }

    private void requireJoined() {
        if (game == null) throw new IllegalStateException("Send JOIN|<name> first");
    }

    private Player me() { return game.player(0); }

    // synchronized because stop() can send GOODBYE from another thread
    public synchronized void send(String line) {
        if (out == null) return;
        try {
            out.write(line);
            out.write('\n');
            out.flush();
        } catch (IOException e) {
            // read loop will see the broken socket and clean up
        }
    }

    /** Called from PokerServer.stop() */
    public void closeFromServer(String reason) {
        closedByServer = true;
        send(ProtocolMessage.encode(ProtocolMessage.GOODBYE, reason));
        close();
    }

    public void close() {
        try { socket.close(); } // also unblocks readLine()
        catch (IOException ignored) { }
    }

    public ClientInfo toInfo() {
        String name = playerName;
        return new ClientInfo(clientId, name == null ? "(joining…)" : name, remoteAddress, connectedAt,
                phase, totalWinnings, roundsPlayed);
    }

    public int getClientId() { return clientId; }
    public String getPlayerName() { return playerName; }

    // Called under the registry lock.
    void setPlayerName(String name) { playerName = name; }

    private String label() {
        String name = playerName;
        return name == null ? "client #" + clientId : name + " (#" + clientId + ")";
    }

    private static String signed(int n) { return (n >= 0 ? "+$" : "-$") + Math.abs(n); }
}
