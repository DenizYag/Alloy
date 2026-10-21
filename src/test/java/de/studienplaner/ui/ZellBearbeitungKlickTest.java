package de.studienplaner.ui;

import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Regel "Klick außerhalb des Editors beendet die Zellbearbeitung" als reine Logik (ohne Fenster). */
class ZellBearbeitungKlickTest {

    private final Pane seite = new Pane();
    private final StackPane zelle = new StackPane();
    private final Pane editor = new Pane(); // steht für den DatePicker bzw. das Textfeld
    private final Pane teilDesEditors = new Pane(); // z. B. Textfeld oder Pfeilknopf im DatePicker
    private final Pane daneben = new Pane();

    ZellBearbeitungKlickTest() {
        editor.getChildren().add(teilDesEditors);
        zelle.getChildren().add(editor);
        seite.getChildren().addAll(zelle, daneben);
    }

    @AfterEach
    void aufraeumen() {
        ZellBearbeitung.editorGeschlossen(editor);
    }

    @Test
    void einKlickAufDenEditorOderSeineTeileGehoertDazu() {
        assertThat(ZellBearbeitung.ausserhalb(editor, editor)).isFalse();
        assertThat(ZellBearbeitung.ausserhalb(teilDesEditors, editor)).isFalse();
    }

    @Test
    void einKlickAnderswoAuchInsLeereIstAusserhalb() {
        assertThat(ZellBearbeitung.ausserhalb(daneben, editor)).isTrue();
        assertThat(ZellBearbeitung.ausserhalb(zelle, editor)).isTrue();
        assertThat(ZellBearbeitung.ausserhalb(seite, editor)).isTrue();
        assertThat(ZellBearbeitung.ausserhalb(null, editor)).isTrue();
        assertThat(ZellBearbeitung.ausserhalb("die Szene selbst", editor)).isTrue();
    }

    @Test
    void ausserhalbBeendetDenEditorEinmalImEditorNicht() {
        AtomicInteger beendet = new AtomicInteger();
        ZellBearbeitung.editorOffen(editor, beendet::incrementAndGet);

        ZellBearbeitung.klick(teilDesEditors);
        assertThat(beendet.get()).as("Klick im Editor").isZero();

        ZellBearbeitung.klick(daneben);
        assertThat(beendet.get()).as("Klick ins Leere").isEqualTo(1);

        ZellBearbeitung.klick(daneben);
        assertThat(beendet.get()).as("der Editor ist nur einmal dran").isEqualTo(1);
    }

    @Test
    void einFertigerEditorWirdNichtMehrBeendet() {
        AtomicInteger beendet = new AtomicInteger();
        ZellBearbeitung.editorOffen(editor, beendet::incrementAndGet);
        ZellBearbeitung.editorGeschlossen(editor);
        ZellBearbeitung.klick(daneben);
        assertThat(beendet.get()).isZero();
    }
}
