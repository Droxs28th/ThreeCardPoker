package threecardpoker.server;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class ServerApp extends Application {
    private ServerController controller;

    @Override
    public void start(Stage stage) throws Exception {
        var url = ServerApp.class.getResource("/threecardpoker/server/server.fxml");
        FXMLLoader loader = new FXMLLoader(url);
        Parent root = loader.load();
        controller = loader.getController();
        var scene = new Scene(root, 1060, 660);
        scene.getStylesheets().add(
            ServerApp.class.getResource("/threecardpoker/server/server.css").toExternalForm()
        );
        stage.setTitle("Three Card Poker Server");
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        // closing the window stops the server too
        if (controller != null) controller.shutdown();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
