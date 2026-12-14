package threecardpoker.client;

import java.io.IOException;

/** Network transport interface for real and test clients. I/O may block. */
public interface NetworkClient {
    void connect(String host, int port) throws IOException;
    void send(String line) throws IOException; // Append newline.
    String readLine() throws IOException; // Null means end of stream.
    void close(); // Unblock readLine().
}
