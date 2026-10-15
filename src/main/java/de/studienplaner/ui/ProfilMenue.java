package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import static de.studienplaner.ui.Formularbausteine.semesterMitLage;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Menü eines geöffneten Profils: Kurzinfo und Kacheln zu den Unterseiten.
 * <p>
 * Das Menü weiß nicht, wie die Unterseiten aussehen. Es bekommt für jede Kachel
 * ein Runnable, das beim Klick ausgeführt wird.
 */
public class ProfilMenue extends VBox {

    private static final double KACHEL_BREITE = 180;
    private static final double KACHEL_HOEHE = 90;

    /**
     * @param erreichteCp erreichte CP laut StatistikService (Startwert + alle bestandenen Module);
     *                    das Menü rechnet nicht selbst
     */
    public ProfilMenue(Studiengang studiengang, int erreichteCp, Runnable modulbereiche, Runnable module,
                       Runnable planer, Runnable klausuren, Runnable profilBearbeiten, Runnable profilWechseln) {
        // Nur einfache Felder lesen, keine Module (LAZY).
        // semesterMitLage baut z. B. "Semester 1 (WiSe)".
        Label info = new Label(semesterMitLage(studiengang)
                + "   |   CP erreicht: " + erreichteCp + " von " + studiengang.getGesamtCp());

        // Kacheln in einem Raster mit 3 Spalten; "Profil wechseln" als letzte Kachel in Zeile 3.
        GridPane kacheln = new GridPane();
        kacheln.setHgap(15);
        kacheln.setVgap(15);
        kacheln.add(kachel("Modulbereiche", modulbereiche), 0, 0);
        kacheln.add(kachel("Module", module), 1, 0);
        kacheln.add(kachel("Planer", planer), 2, 0);
        // null = noch keine Funktion: Die Kachel wird ausgegraut.
        kacheln.add(kachel("Lernplaner", null), 0, 1);
        kacheln.add(kachel("Klausurübersicht", klausuren), 1, 1);
        kacheln.add(kachel("Profil bearbeiten", profilBearbeiten), 2, 1);
        // Ersetzt den früheren Knopf "Zurück zu den Profilen" in der Leiste oben.
        kacheln.add(kachel("Profil wechseln", profilWechseln), 0, 2);

        setSpacing(15);
        setPadding(new Insets(20));
        // Begrüßung über den Kacheln, etwas größer; ohne Namen ein neutraler Gruß.
        String nutzerName = studiengang.getNutzerName();
        Label begruessung = new Label(nutzerName == null
                ? "Willkommen im Studienplaner" : "Hallo " + nutzerName + "!");
        begruessung.setFont(Font.font(20));

        getChildren().addAll(ueberschrift(studiengang.getProfilName()), info, begruessung, kacheln);
    }

    /**
     * Eine Kachel ist ein großer Button. Ohne Aktion (null) ist sie deaktiviert und zeigt
     * "noch nicht verfügbar".
     */
    private static Button kachel(String text, Runnable aktion) {
        Button kachel = new Button(aktion == null ? text + "\n(noch nicht verfügbar)" : text);
        kachel.setPrefSize(KACHEL_BREITE, KACHEL_HOEHE);
        kachel.setFont(Font.font(15));
        kachel.setWrapText(true);
        kachel.setTextAlignment(TextAlignment.CENTER);
        if (aktion == null) {
            kachel.setDisable(true);
        } else {
            kachel.setOnAction(event -> aktion.run());
        }
        return kachel;
    }
}
