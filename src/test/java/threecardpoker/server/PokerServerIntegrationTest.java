package threecardpoker.server;

import static org.junit.jupiter.api.Assertions.*;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// extra server tests with real sockets on localhost (no JavaFX)
class PokerServerIntegrationTest {
    private PokerServer server;
    private final List<Line> opened = new ArrayList<>();

    // tiny raw client
    private static final class Line implements AutoCloseable {
        final Socket socket;
        final BufferedReader in;
        final PrintWriter out;

        Line(int port) throws IOException {
            socket = new Socket("localhost", port);
            socket.setSoTimeout(5000);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
        }

        String send(String line) throws IOException {
            out.print(line + "\n");
            out.flush();
            return in.readLine();
        }

        String read() throws IOException { return in.readLine(); }

        @Override public void close() throws IOException { socket.close(); }
    }

    @BeforeEach void startServer() throws IOException {
        server = new PokerServer(0); // 0 = any free port
        server.start();
    }

    @AfterEach void stopServer() throws IOException {
        for (Line l : opened) l.close();
        server.stop();
    }

    private Line connect() throws IOException {
        Line l = new Line(server.getPort());
        opened.add(l);
        return l;
    }

    private Line join(String name) throws IOException {
        Line l = connect();
        String welcome = l.send("JOIN|" + name);
        assertTrue(welcome.startsWith("WELCOME|"), welcome);
        assertTrue(l.read().startsWith("STATE|phase=BETTING"));
        return l;
    }

    private void waitForCount(int expected) throws InterruptedException {
        for (int i = 0; i < 100 && server.getRegistry().count() != expected; i++) Thread.sleep(20);
        assertEquals(expected, server.getRegistry().count());
    }

    @Test void threeJoin() throws Exception {
        Line a = connect(), b = connect(), c = connect();
        String wa = a.send("JOIN|Alex"), wb = b.send("JOIN|Blair"), wc = c.send("JOIN|Casey");
        assertNotEquals(wa, wb);
        assertNotEquals(wb, wc);
        waitForCount(3);
        assertEquals(List.of("Alex", "Blair", "Casey"),
                server.getRegistry().snapshot().stream().map(ClientInfo::playerName).toList());
    }

    @Test void dupName() throws Exception {
        join("Alex");
        Line dup = connect();
        assertTrue(dup.send("JOIN|alex").startsWith("ERROR|"));
        assertTrue(dup.send("JOIN|Alex2").startsWith("WELCOME|"));
    }

    @Test void badMsgs() throws Exception {
        Line l = connect();
        assertTrue(l.send("BET|10|5").startsWith("ERROR|Send JOIN"));
        assertTrue(l.send("HELLO").startsWith("ERROR|Unknown command"));
        assertTrue(l.send("|||").startsWith("ERROR|"));
    }

    @Test void badBets() throws Exception {
        Line l = join("Alex");
        assertTrue(l.send("BET|30|0").startsWith("ERROR|Ante must be"));
        assertTrue(l.send("BET|10|3").startsWith("ERROR|Pair Plus must be"));
        assertTrue(l.send("BET|ten|0").startsWith("ERROR|Ante must be a whole number"));
        assertTrue(l.send("PLAY").startsWith("ERROR|"));
        assertTrue(l.send("NEW_ROUND").startsWith("ERROR|"));
    }

    @Test void fullRound() throws Exception {
        Line l = join("Alex");
        String cards = l.send("BET|10|5");
        assertTrue(cards.matches("CARDS\\|[0-9JQKA]+[CDHS],[0-9JQKA]+[CDHS],[0-9JQKA]+[CDHS]"), cards);
        assertTrue(l.read().startsWith("STATE|phase=DECISION|ante=10|pairPlus=5|play=0"));
        String result = l.send("PLAY");
        assertTrue(result.startsWith("RESULT|dealer="), result);
        assertTrue(result.contains("|ante=10|play=10|pairPlus=5|"), result);
        assertTrue(l.read().startsWith("STATE|phase=RESULTS"));
        assertTrue(l.send("NEW_ROUND").startsWith("STATE|phase=BETTING|ante=0"));
    }

    @Test void foldLoses() throws Exception {
        Line l = join("Alex");
        l.send("BET|15|5");
        l.read();
        String result = l.send("FOLD");
        assertTrue(result.contains("|folded=true|"), result);
        assertTrue(result.contains("|net=-20|total=-20"), result);
    }

    @Test void noPeeking() throws Exception {
        Line a = join("Alex");
        Line b = join("Blair");
        a.send("BET|10|0");
        a.read();
        // Blair still betting, Alex dealing didn't change anything for Blair
        assertTrue(b.send("PLAY").startsWith("ERROR|"));
        assertTrue(b.send("BET|5|0").startsWith("CARDS|"));
        b.socket.setSoTimeout(300);
        b.read(); // Blair's own STATE
        assertThrows(java.net.SocketTimeoutException.class, b::read); // nothing from Alex
    }

    @Test void oneLeaves() throws Exception {
        Line a = join("Alex");
        join("Blair");
        Line c = join("Casey");
        waitForCount(3);
        a.close();
        waitForCount(2);
        assertTrue(c.send("BET|5|0").startsWith("CARDS|"));
    }

    @Test void quitBye() throws Exception {
        Line l = join("Alex");
        assertEquals("GOODBYE", l.send("QUIT"));
        assertNull(l.read());
        waitForCount(0);
    }

    @Test void stopAll() throws Exception {
        Line a = join("Alex");
        Line b = join("Blair");
        server.stop();
        assertTrue(a.read().startsWith("GOODBYE"));
        assertTrue(b.read().startsWith("GOODBYE"));
        assertEquals(0, server.getRegistry().count());
    }

    @Test void sameNameRace() throws Exception {
        int n = 12;
        CountDownLatch go = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<>();
        List<String> replies = java.util.Collections.synchronizedList(new ArrayList<>());
        for (int i = 0; i < n; i++) {
            Line l = connect();
            Thread t = new Thread(() -> {
                try {
                    go.await();
                    replies.add(l.send("JOIN|Sam"));
                } catch (Exception e) {
                    replies.add("EXCEPTION " + e);
                }
            });
            threads.add(t);
            t.start();
        }
        go.countDown();
        for (Thread t : threads) t.join(TimeUnit.SECONDS.toMillis(10));
        assertEquals(1, replies.stream().filter(r -> r.startsWith("WELCOME|")).count(), replies.toString());
    }
}
