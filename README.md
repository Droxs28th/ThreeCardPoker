# Networked Three Card Poker
## Authors
- Huzaifa Navaid
- Farshid Azarvash

## Requirements
- JDK **25**
- Maven 3.9+
- JavaFX 25.0.4 (managed by Maven)

## Build
```bash
mvn clean compile
```
## Run the server
```bash
mvn exec:java -Dexec.mainClass=threecardpoker.server.ServerApp
```
Type a port (default 5555) and press ****Start Server****.

## Run a client (one terminal per client)
```bash
mvn exec:java -Dexec.mainClass=threecardpoker.client.ClientApp
```
Enter host (`localhost`), port and a player name, then press **CONNECT**.
Tip: compile once first, then for the other clients only run the `exec:java` line so multiple Maven processes aren't rebuilding `target/` at the same time.

## Run the tests
```bash
mvn test
```
- 15 TestFX client tests (`src/test/java/threecardpoker/client/`). They use a fake network client so no server is needed.
- 11 extra server tests with real sockets (`PokerServerIntegrationTest`).
- 44 game-logic tests (`src/test/java/threecardpoker/poker/`).

TestFX opens real windows and moves the mouse, so don't touch the computer while it runs. On Linux without a screen: `xvfb-run -a -s "-screen 0 1920x1080x24" mvn test`

## Screens and controls
**Server:** port, Start/Stop, Running/Stopped status, listening port, number of clients, list of connected clients (id, name, address, phase, rounds, winnings), activity log (connects, disconnects, game activity) and a separate box for network/protocol errors.

**Client:**
1. **Connection** (`connection.fxml`): welcome screen with host, port and name. CONNECT is disabled until the input is valid. Shows connection status and errors (server unavailable, name taken, connection lost). How to Play, Switch Theme and Exit are still there.
2. **Game** (`game.fxml`): one player per client. Ante/Pair Plus, DEAL / PLAY / FOLD (only enabled when they're allowed), wagers, cumulative winnings, phase, connection status, a status line and a SERVER line with the last server message/error.
3. **Results** (`results.fxml`): dealer and player hands with rankings, outcome, wagers, Ante+Play and Pair Plus payouts, round and cumulative winnings. PLAY ANOTHER ROUND goes back to the game, DISCONNECT goes to the connection screen.

Two themes (casino and light) and three animations (dealing, dealer reveal, winner pulse).

## Architecture
- `server/ServerApp`, `ServerController`: server JavaFX app + dashboard (implements `ServerEventListener`).
- `server/PokerServer`: ServerSocket, accept thread, start/stop.
- `server/ClientHandler`: one thread per client, reads messages and runs that player's game.
- `server/ClientRegistry`: the shared list of connected clients (thread-safe).
- `server/ClientInfo`: read-only copy of a client for the UI.
- `protocol/ProtocolMessage`: builds/parses protocol lines. No game rules in it.
- `client/ClientApp`, `ScreenRouter`: client app, navigation, themes, sends server messages to the current screen.
- `client/ConnectionController`, `GameController`, `ResultsController`: the three screens.
- `client/ServerConnection`: the client network threads (connect, reader, writer).
- `client/NetworkClient` + `TcpClient`: the network part, can be swapped for a fake in tests.
- `client/ClientGameState`, `RoundResult`: what the server told us. The client never calculates results.
- `poker/model`, `poker/logic`, `poker/service`: the game model and rules. `GameService` has a one-player mode so every client has their own game.

Protocol: `docs/PROTOCOL.md`. UML diagrams: `docs/uml/`.

## Demonstration
Start the server, open 3 clients and connect them with different names. They all show up in the server list. Play a round on each one. Disconnect one client and it disappears from the list while the others keep playing. Press CONNECT on it again to reconnect. Then press Stop Server and every client goes back to the connection screen with "Connection to the server was lost: Server stopped."

## Concurrency and synchronization
Threads:
- Server: FX thread (dashboard only), `server-start`/`server-stop` (open/close the server socket), `accept-loop` (accept()), and one `client-<id>` thread per client.
- Client: FX thread (screens), `net-connect` (opens the socket and sends JOIN), `net-reader` (readLine loop), `net-writer` (sends messages in order).

Shared state:
- `ClientRegistry` is the shared collection. Every method uses the same `ReentrantLock` for the whole operation. The map is never given out, only copies.
- Each player's `GameService` (and their `Player`, `Dealer`, `Deck`) is only used by that client's own thread, so it doesn't need a lock and players can't affect each other.
- Small stuff: `running` and `serverSocket` are volatile, client ids come from an `AtomicInteger`, `ClientHandler.send()` is synchronized, and `start()`/`stop()` are synchronized so double clicking can't start two servers.
- On the client, `ClientGameState` is only touched on the FX thread.

## Design notes
1. **Why both apps use worker threads**
   Socket calls block. accept() waits for a client, readLine() waits for data, and connecting can take a few seconds. If that happened on the JavaFX thread the window would freeze. The server also has to talk to many clients at once, and one thread stuck waiting on one client can't serve the others.

2. **Keeping networking off the JavaFX thread**
   The controllers never touch the socket. They call `ScreenRouter`, which hands the work to `ServerConnection`. Connecting happens on its own thread, sending just puts the message in a queue for the writer thread, and a reader thread waits for server messages. Everything coming back goes through `Platform.runLater()`, so the screens are only updated on the FX thread. While waiting for a reply the related buttons are disabled.

3. **Handling many clients at once**
   The accept thread waits for connections. Each new socket gets an id (101, 102, ...), a `ClientHandler`, a spot in the registry and its own thread. Each handler has its own one-player `GameService` with its own dealer and deck, and only writes to its own socket. That way players are independent and nobody gets another player's cards.

4. **Shared mutable state on the server**
   `ClientRegistry` (used by the accept thread, all the client threads and the stop thread), `PokerServer` (`running`, `serverSocket`, `nextClientId`), each `ClientHandler`'s output stream (its own thread plus the stop thread sending GOODBYE) and the fields the dashboard reads (name, phase, winnings, rounds), and the dashboard controls (only changed with `Platform.runLater()`). The game objects are mutable but each one only belongs to one thread.

5. **Client registry thread safety**
   Explicit locking with one `ReentrantLock`, held for the whole method (add, claimName, unregister, lookup, contains, count, snapshot, removeAll). This also covers steps that have to happen together. For example, `claimName` checks that nobody has the name and then gives it to the new player in one locked step, so two people joining as "Alex" at the same time can't both get in (`PokerServerIntegrationTest.sameNameRace` tries this with 12 clients at once). Other code only gets copies, and nothing slow like socket writes happens while the lock is held.

6. **Why not a plain HashMap**
   HashMap isn't thread-safe. If two threads add or remove at the same time it can lose entries or break its internal table while resizing. Looping over it while another thread changes it can throw `ConcurrentModificationException` or show half-updated data. Without synchronization one thread might not even see what another thread added. And even with a thread-safe map, "check if the name is free, then add" is two steps, so two threads could both pass the check.

7. **Unexpected disconnections**
   On the server, the handler's readLine() returns null or throws, and the `finally` block closes the socket and removes the client from the registry. Only the call that actually removes it reports the disconnect, so it's never logged twice. The dashboard list updates and that player's game is thrown away. The other players aren't affected. When the server is stopped every client gets `GOODBYE|Server stopped` first.
   On the client, if the connection ends, errors out or the server sends GOODBYE, the client goes back to the connection screen with "Connection lost" in red. Host, port and name are still filled in so you can just press CONNECT again. If connecting fails (refused, unknown host, timeout) or the server rejects the name, it stays on the connection screen and shows why.

8. **Deterministic UI tests**
   The client uses the `NetworkClient` interface instead of a Socket directly. The app passes in `TcpClient`, and the tests pass in `FakeNetworkClient`, which records what the client sends and answers with fixed cards and results. Tests can change the answers (like ERROR for a bet), refuse the connection, send GOODBYE or drop the connection. The real screens, controllers and network threads still run. Instead of sleeping, the tests wait (up to 10s) until the UI shows what they expect, so timing doesn't matter. Tests: connection screen (3), navigation (3), betting controls (3), server messages/results/connection errors (6).

## Implementation choices
- Messages use a plain-text line protocol (`ProtocolMessage`) instead of serialized Java objects.
- Hand evaluation and payouts live in `ThreeCardLogic`, and each client gets its own one-player `GameService`.
- No Ante bonus is paid; the rules are listed in `docs/PROTOCOL.md`.
- Screen changes go through `ScreenRouter` and network I/O through `ServerConnection`. A lost connection is shown on the connection screen instead of a popup.

## Card images
The card images in `src/main/resources/cards/` are generated by `tools/generate_cards.py` (needs Python 3 with Pillow and the DejaVu fonts). Run `python3 tools/generate_cards.py` to rebuild them.
