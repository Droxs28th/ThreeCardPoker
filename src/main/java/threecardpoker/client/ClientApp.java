package threecardpoker.client;

import javafx.application.Application;
import javafx.stage.Stage;

public class ClientApp extends Application {
    private ScreenRouter router;

    @Override
    public void start(Stage stage) {
        router = new ScreenRouter(stage, TcpClient::new);
        router.showConnection();
    }

    @Override
    public void stop() {
        if (router != null) router.shutdown(); // sends QUIT so the server drops us right away
    }

    public static void main(String[] args) { launch(args); }
}
