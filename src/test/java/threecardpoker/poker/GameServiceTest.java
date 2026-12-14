
package threecardpoker.poker;

import threecardpoker.poker.service.GameService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GameServiceTest {

    @Test void startBet() {
        assertEquals(GameService.Phase.BETTING, new GameService().getPhase());
    }

    @Test void lowAnte() {
        GameService service = new GameService();
        assertThrows(IllegalArgumentException.class, () -> service.setWager(0, 4, 0));
    }

    @Test void highAnte() {
        GameService service = new GameService();
        assertThrows(IllegalArgumentException.class, () -> service.setWager(0, 26, 0));
    }

    @Test void lowPairPlus() {
        GameService service = new GameService();
        assertThrows(IllegalArgumentException.class, () -> service.setWager(0, 5, 3));
    }

    @Test void bothAnte() {
        GameService service = new GameService(); service.setWager(0, 10, 0);
        assertThrows(IllegalStateException.class, service::deal);
    }


    @Test void dealPhase() {
        GameService service = new GameService();
        service.setWager(0, 5, 0); service.setWager(1, 10, 5); service.deal();
        assertEquals(GameService.Phase.DECISION, service.getPhase());
    }

    @Test void playBet() {
        GameService service = new GameService();
        service.setWager(0, 15, 0); service.setWager(1, 5, 0);
        service.deal(); service.decide(0, true);
        assertEquals(15, service.player(0).getPlayBet());
    }


    @Test void foldBet() {
        GameService service = new GameService();
        service.setWager(0, 15, 5); service.setWager(1, 5, 0);
        service.deal(); service.decide(0, false);
        assertEquals(0, service.player(0).getPlayBet());
    }

    @Test void roundResult() {
        GameService service = new GameService();
        service.setWager(0, 15, 5); service.setWager(1, 5, 0);
        service.deal(); service.decide(0, false); service.decide(1, true);
        assertEquals(GameService.Phase.RESULTS, service.getPhase());
        assertEquals(-20, service.player(0).getLastRoundNet());
    }

    @Test void nextRnd() {
        GameService service = new GameService();
        service.setWager(0, 15, 5); service.setWager(1, 5, 0);
        service.deal(); service.decide(0, false); service.decide(1, false);
        assertEquals(-20, service.player(0).getTotalWinnings());
        service.nextRound();
        assertEquals(0, service.player(0).getAnteBet());
        assertEquals(-20, service.player(0).getTotalWinnings());
        assertEquals(GameService.Phase.BETTING, service.getPhase());
    }
}
