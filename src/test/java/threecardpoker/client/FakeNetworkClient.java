package threecardpoker.client;

import java.io.IOException;
import java.net.ConnectException;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Function;

/** Fake TcpClient for tests. Records what the client sends and answers from a script. */
final class FakeNetworkClient implements NetworkClient {
    private static final String END = "\u0000END";

    final List<String> sent = new CopyOnWriteArrayList<>();
    private final BlockingQueue<String> fromServer = new LinkedBlockingQueue<>();
    private final Function<String, List<String>> script;
    private final boolean refuseConnection;
    private volatile boolean closed;

    FakeNetworkClient(Function<String, List<String>> script, boolean refuseConnection) {
        this.script = script;
        this.refuseConnection = refuseConnection;
    }

    @Override public void connect(String host, int port) throws IOException {
        if (refuseConnection) throw new ConnectException("Connection refused");
    }

    @Override public void send(String line) throws IOException {
        if (closed) throw new IOException("closed");
        sent.add(line);
        for (String reply : script.apply(line)) fromServer.add(reply);
    }

    @Override public String readLine() throws IOException {
        try {
            String line = fromServer.take();
            return END.equals(line) ? null : line;
        } catch (InterruptedException e) {
            throw new IOException("interrupted");
        }
    }

    @Override public void close() {
        closed = true;
        fromServer.add(END);
    }

    // server sends something on its own
    void serverSends(String line) { fromServer.add(line); }

    // server/network dies
    void serverDrops() { fromServer.add(END); }

    // fixed answers for a normal game
    static List<String> standardServer(String line) {
        String cmd = line.contains("|") ? line.substring(0, line.indexOf('|')) : line;
        return switch (cmd) {
            case "JOIN" -> List.of("WELCOME|101",
                    "STATE|phase=BETTING|ante=0|pairPlus=0|play=0|total=0|round=1|message=Welcome, Alex! Place your bets.");
            case "BET" -> {
                String[] p = line.split("\\|");
                yield List.of("CARDS|QH,QC,7D",
                        "STATE|phase=DECISION|ante=" + p[1] + "|pairPlus=" + p[2] + "|play=0|total=0|round=1|message=Cards dealt. Choose PLAY or FOLD.");
            }
            case "PLAY" -> List.of(
                    "RESULT|dealer=KS,9D,4C|dealerHand=High Card|qualifies=true|player=QH,QC,7D|playerHand=Pair|folded=false"
                            + "|outcome=Player wins against dealer; Pair Plus resolved|ante=10|play=10|pairPlus=5"
                            + "|mainNet=20|pairPlusNet=5|net=25|total=25",
                    "STATE|phase=RESULTS|ante=10|pairPlus=5|play=10|total=25|round=1|message=Round over.");
            case "FOLD" -> List.of(
                    "RESULT|dealer=KS,9D,4C|dealerHand=High Card|qualifies=true|player=QH,QC,7D|playerHand=Pair|folded=true"
                            + "|outcome=Folded — Ante and Pair Plus lost|ante=10|play=0|pairPlus=5"
                            + "|mainNet=-10|pairPlusNet=-5|net=-15|total=-15",
                    "STATE|phase=RESULTS|ante=10|pairPlus=5|play=0|total=-15|round=1|message=Round over.");
            case "NEW_ROUND" -> List.of(
                    "STATE|phase=BETTING|ante=0|pairPlus=0|play=0|total=25|round=2|message=New round. Place your bets.");
            case "QUIT" -> List.of("GOODBYE");
            default -> List.of("ERROR|Unknown command: " + cmd);
        };
    }
}
