package de.studienplaner.ui;

import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.TippText;
import javafx.scene.control.Hyperlink;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.function.Consumer;

/**
 * Ein Satz, in dem einzelne Wörter zu anderen Seiten führen (der EINE Baustein dafür): Im Text steht {@code [Wort|ZIEL]} wie bei den
 * Tipps (ZIEL ist der Name eines {@link Navigationsziel}); das Wort wird ein Text-Link (Stil text-link), der Klick geht über die
 * Navigation. Der übrige Text bricht um und wird nie abgeschnitten.
 */
final class VerweisText {

    private VerweisText() {
    }

    static TextFlow bauen(String markup, String textKlasse, Consumer<Navigationsziel> navigation) {
        TextFlow fluss = new TextFlow();
        for (TippText.Teil teil : TippText.Tipp.aus(markup, null).teile()) {
            if (teil.istLink() && teil.ziel() != null) {
                Hyperlink link = new Hyperlink(teil.text());
                link.getStyleClass().add("text-link");
                link.setOnAction(event -> navigation.accept(teil.ziel()));
                fluss.getChildren().add(link);
            } else {
                Text text = new Text(teil.text());
                text.getStyleClass().add(textKlasse);
                fluss.getChildren().add(text);
            }
        }
        return fluss;
    }
}
