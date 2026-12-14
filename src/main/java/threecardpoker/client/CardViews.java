package threecardpoker.client;

import threecardpoker.poker.model.Card;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import java.util.List;

/** Card rendering and animations. */
public final class CardViews {
    private CardViews() {}

    public static ImageView image(String filename) {

        var resource = CardViews.class.getResource("/cards/" + filename);
        if (resource == null) throw new IllegalArgumentException("Missing card resource: " + filename);

        ImageView view = new ImageView(new Image(resource.toExternalForm()));
        view.setFitWidth(76);
        view.setFitHeight(127);

        view.setPreserveRatio(false);
        view.setSmooth(true);

        view.getStyleClass().add("playing-card");
        view.setAccessibleText(filename.equals("BACK.png") ? "Face-down card" : "Card " + filename);

        return view;
    }

    public static void fill(HBox location, List<Card> hand, boolean faceUp) {

        location.getChildren().clear();

        if (hand.isEmpty()) {
            for (int i = 0; i < 3; i++) {
                StackPane slot = new StackPane();
                slot.setPrefSize(76, 127);
                slot.getStyleClass().add("card-slot");
                location.getChildren().add(slot);
            }
        }
        else {
            for (Card card : hand) location.getChildren().add(image(faceUp ? card.filename() : "BACK.png"));
        }
    }

    // Deal animation
    public static void animateDealing(HBox location) {
        for (int i = 0; i < location.getChildren().size(); i++) {

            Node node = location.getChildren().get(i);
            node.setOpacity(0);
            node.setTranslateY(-75);
            TranslateTransition move = new TranslateTransition(Duration.millis(1000), node);
            move.setFromY(-75);
            move.setToY(0);

            move.setInterpolator(Interpolator.EASE_OUT);
            FadeTransition fade = new FadeTransition(Duration.millis(1000), node);
            fade.setFromValue(0);
            fade.setToValue(1);
            ParallelTransition animation = new ParallelTransition(move, fade);
            animation.setDelay(Duration.millis(i * 200));

            animation.play();
        }
    }

    // Dealer reveal

    public static Animation flipDealer(HBox location, List<Card> dealerHand) {
        SequentialTransition sequence = new SequentialTransition();

        for (int i = 0; i < 3; i++) {
            ImageView card = (ImageView) location.getChildren().get(i);
            String filename = dealerHand.get(i).filename();
            ScaleTransition out = new ScaleTransition(Duration.millis(300), card);
            out.setFromX(1.0);
            out.setToX(0.0);
            out.setOnFinished(e -> {
                card.setImage(image(filename).getImage());
                card.setAccessibleText("Card " + filename);
            });

            ScaleTransition in = new ScaleTransition(Duration.millis(300), card);
            in.setFromX(0.0);
            in.setToX(1.0);
            sequence.getChildren().addAll(out, in);
        }

        return sequence;
    }

    // Winner animation
    public static Animation pulse(Node node) {
        ScaleTransition grow = new ScaleTransition(Duration.millis(600), node);

        grow.setToX(1.06); grow.setToY(1.06);

        ScaleTransition shrink = new ScaleTransition(Duration.millis(600), node);
        shrink.setToX(1); shrink.setToY(1);
        return new SequentialTransition(grow, shrink);
    }
}
