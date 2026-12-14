# Communication Protocol — Networked Three Card Poker

Text protocol, one TCP connection per client (Java `Socket` / `ServerSocket`, UTF-8).

## Framing

* **One message = one line**, terminated by `\n`. Lines are read with `BufferedReader.readLine()`, so the newline is the message boundary.
* Fields are separated by `|`. The first field is the **command** (case-insensitive); the rest are arguments.
* `STATE` and `RESULT` use `key=value` arguments so fields can be read by name and new fields can be added without breaking clients.
* Values never contain `|` or newlines: player names are restricted to `[A-Za-z0-9 _-]{1,16}` and the encoder replaces any `|` in text with `/`.
* Cards are written as rank + suit, comma-separated: `AS,10D,QH` (ranks `2`–`10`, `J`, `Q`, `K`, `A`; suits `C D H S`).
* Lines longer than 512 characters are rejected with `ERROR`.

Implementation: `threecardpoker.protocol.ProtocolMessage` (parsing and formatting only; no game rules).

## Client → server

| Message | Meaning | Valid when |
|---|---|---|
| `JOIN\|Alex` | Join with player name `Alex` (must be unique among connected players, case-insensitive) | Not yet joined |
| `BET\|10\|5` | Place $10 Ante and $5 Pair Plus, and deal. Pair Plus may be `0` or omitted (`BET\|10`) | Phase `BETTING` |
| `PLAY` | Continue the hand (Play wager = Ante) | Phase `DECISION` |
| `FOLD` | Fold the hand (Ante and Pair Plus are lost) | Phase `DECISION` |
| `NEW_ROUND` | Start another round | Phase `RESULTS` |
| `QUIT` | Disconnect | Any time |

## Server → client

| Message | Meaning |
|---|---|
| `WELCOME\|101` | JOIN accepted; `101` is this client's identifier |
| `CARDS\|QH,QC,7D` | This player's three cards (sent only to this player) |
| `STATE\|phase=…\|ante=…\|pairPlus=…\|play=…\|total=…\|round=…\|message=…` | Game-state update for this player |
| `RESULT\|…` | Round outcome (fields below) |
| `ERROR\|reason` | The last request was invalid or malformed; the connection stays open |
| `GOODBYE` / `GOODBYE\|reason` | Disconnection confirmed (after `QUIT`), or the server is ending the session (`GOODBYE\|Server stopped`) |

### STATE fields

| Field | Example | Meaning |
|---|---|---|
| `phase` | `BETTING`, `DECISION`, `RESULTS` | Current phase of this player's round |
| `ante`, `pairPlus`, `play` | `10`, `5`, `0` | Current wagers in dollars |
| `total` | `-15` | Cumulative winnings across rounds |
| `round` | `2` | Round number |
| `message` | `Cards dealt. Choose PLAY …` | Human-readable status for the UI |

### RESULT fields

| Field | Example | Meaning |
|---|---|---|
| `dealer` | `KS,9D,4C` | Dealer's cards (revealed only now) |
| `dealerHand` | `High Card` | Dealer hand ranking |
| `qualifies` | `true` | Dealer has Queen-high or better |
| `player` | `QH,QC,7D` | Player's cards |
| `playerHand` | `Pair` | Player hand ranking |
| `folded` | `false` | Whether the player folded |
| `outcome` | `Player wins against dealer; Pair Plus resolved` | Outcome text |
| `ante`, `play`, `pairPlus` | `10`, `10`, `5` | Wagers for the round |
| `mainNet` | `20` | Net result of Ante + Play |
| `pairPlusNet` | `5` | Net result of Pair Plus |
| `net` | `25` | Net result of the round |
| `total` | `25` | New cumulative winnings |

The client only displays these values; every ranking, comparison and payout is computed by the server.

## Typical session

```
C: JOIN|Alex
S: WELCOME|101
S: STATE|phase=BETTING|ante=0|pairPlus=0|play=0|total=0|round=1|message=Welcome, Alex! …
C: BET|10|5
S: CARDS|QH,QC,7D
S: STATE|phase=DECISION|ante=10|pairPlus=5|play=0|total=0|round=1|message=Cards dealt. …
C: PLAY
S: RESULT|dealer=KS,9D,4C|dealerHand=High Card|qualifies=true|player=QH,QC,7D|playerHand=Pair|folded=false|outcome=Player wins against dealer; Pair Plus resolved|ante=10|play=10|pairPlus=5|mainNet=20|pairPlusNet=5|net=25|total=25
S: STATE|phase=RESULTS|ante=10|pairPlus=5|play=10|total=25|round=1|message=Round over: …
C: NEW_ROUND
S: STATE|phase=BETTING|ante=0|pairPlus=0|play=0|total=25|round=2|message=New round. …
C: QUIT
S: GOODBYE
```

## Errors

The server never closes the connection or stops because of a bad request. It answers `ERROR|reason`, logs the problem in the server's error panel, and keeps the player's state unchanged:

| Request | Reply |
|---|---|
| Any game command before JOIN | `ERROR\|Send JOIN\|<name> first` |
| `JOIN` with a name already in use | `ERROR\|The name "Alex" is already in use on this server` |
| `BET\|30\|0` | `ERROR\|Ante must be $5–$25` |
| `BET\|10\|3` | `ERROR\|Pair Plus must be $0 or $5–$25` |
| `BET\|ten\|0` | `ERROR\|Ante must be a whole number` |
| `PLAY` during BETTING | `ERROR\|Action unavailable during BETTING` |
| `HELLO` | `ERROR\|Unknown command: HELLO` |
| empty or `\|\|\|` | `ERROR\|Malformed message: …` |

If the client receives a line it cannot parse, it shows the problem and ignores the line. A JOIN rejected with `ERROR` returns the client to the Connection screen with the reason.

## Rules used

* Ante $5–$25; Pair Plus $0 (no bet) or $5–$25; Play = Ante.
* Dealer qualifies with Queen-high or better.
* Fold: lose Ante and Pair Plus.
* Dealer does not qualify: Ante and Play are returned (push); Pair Plus is still settled.
* Dealer qualifies: player wins → +Ante +Play (1:1); dealer wins → −Ante −Play; tie → push.
* Pair Plus profit: Straight Flush 40:1, Three of a Kind 30:1, Straight 6:1, Flush 3:1, Pair 1:1; otherwise the stake is lost.
