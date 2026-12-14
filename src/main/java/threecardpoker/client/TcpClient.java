package threecardpoker.client;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** TCP transport; keep blocking I/O off the FX thread. */
public class TcpClient implements NetworkClient {
    private static final int CONNECT_TIMEOUT_MS = 5000;

    private Socket socket;
    private BufferedReader in;
    private BufferedWriter out;

    @Override
    public void connect(String host, int port) throws IOException {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
            s.setTcpNoDelay(true);
        } catch (IOException e) {
            s.close();
            throw e;
        }
        socket = s;
        in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        out = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
    }

    @Override
    public void send(String message) throws IOException {
        if (out == null) throw new IOException("Not connected");
        out.write(message);
        out.write('\n');
        out.flush();
    }

    @Override
    public String readLine() throws IOException {
        if (in == null) throw new IOException("Not connected");
        return in.readLine();
    }

    @Override
    public void close() {
        try { if (socket != null) socket.close(); }
        catch (IOException ignored) { }
    }
}
