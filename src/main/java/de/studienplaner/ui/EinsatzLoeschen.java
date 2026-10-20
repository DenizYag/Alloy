package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.service.JobService;
import de.studienplaner.service.JobService.Umfang;
import de.studienplaner.service.SerienBegriffe;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Das Löschen (✕) eines Einsatzes mit Rückfrage, gemeinsam für Arbeit, Kalender und Einsatz-Formular. Bei einem
 * einzelnen Einsatz fragt es wie bisher; bei einem Einsatz einer Serie bietet es "Nur diesen Einsatz" (sagt ihn ab:
 * Status Ausgefallen, rückgängig machbar), "Ganze Serie" (löscht Serie, Ausnahmen und Status) und "Abbrechen" (Standard).
 * Der Service führt aus; hier steht nur die Frage.
 */
final class EinsatzLoeschen {

    private EinsatzLoeschen() {
    }

    /**
     * Fragt nach und löscht.
     *
     * @param serie  der Einsatz gehört zu einer Serie
     * @param gehalt Gehalt-Job-Profil: dort gibt es "Nur diesen Einsatz" nicht (kein Status pro Einsatz)
     * @return der Erfolgstext; null, wenn der Nutzer abgebrochen hat
     * @throws IllegalArgumentException wenn der Service ablehnt (die Seite zeigt den Text als FEHLER)
     */
    static String fragenUndLoeschen(JobService service, Long eintragId, LocalDate datum, String titel, boolean serie,
                                    boolean gehalt) {
        if (!serie) {
            if (!Formularbausteine.bestaetigen("Einsatz löschen",
                    "Einsatz '" + titel + "' am " + Datumsformat.datum(datum) + " löschen?", "Einsatz löschen")) {
                return null;
            }
            service.einsatzLoeschen(eintragId, datum, Umfang.SERIE);
            return "Einsatz '" + titel + "' gelöscht.";
        }
        if (gehalt) {
            if (!Formularbausteine.bestaetigen("Einsatz löschen",
                    "Einsatz '" + titel + "' mit allen Wiederholungen löschen?", "Ganze Serie")) {
                return null;
            }
            service.einsatzLoeschen(eintragId, datum, Umfang.SERIE);
            return "Einsatz '" + titel + "' gelöscht.";
        }
        Optional<Umfang> wahl = serieFragen(KalenderArt.ARBEIT, titel, datum);
        if (wahl.isEmpty()) {
            return null;
        }
        service.einsatzLoeschen(eintragId, datum, wahl.get());
        return wahl.get() == Umfang.SERIE ? "Einsatz '" + titel + "' mit allen Wiederholungen gelöscht."
                : "Einsatz '" + titel + "' am " + Datumsformat.datum(datum) + " ist ausgefallen.";
    }

    /**
     * Der Dialog für einen Eintrag einer Serie (jede wiederholende Art) mit den drei Knöpfen "Nur diesen …", "Ganze
     * Serie" und "Abbrechen" (Standard, hat beim Öffnen den Fokus). Die Wörter passen zur Art (Einsatz, Termin, Aufgabe).
     *
     * @return die Wahl; leer bei "Abbrechen"
     */
    static Optional<Umfang> serieFragen(KalenderArt art, String titel, LocalDate datum) {
        String begriff = SerienBegriffe.begriff(art);
        ButtonType nurDieser = new ButtonType(SerienBegriffe.nurDieser(art), ButtonBar.ButtonData.OTHER);
        ButtonType ganze = new ButtonType("Ganze Serie", ButtonBar.ButtonData.OTHER);
        ButtonType abbrechen = new ButtonType("Abbrechen", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert abfrage = new Alert(Alert.AlertType.CONFIRMATION, begriff + " '" + titel + "' am "
                + Datumsformat.datum(datum) + " gehört zu einer Serie.\n\n"
                + SerienBegriffe.nurDieser(art) + ": " + SerienBegriffe.nurDieserLoeschen(art) + "\n"
                + "Ganze Serie: Alle " + SerienBegriffe.mehrzahl(art) + " der Serie werden mit ihren Ausnahmen"
                + (art == KalenderArt.ARBEIT ? " und Status" : "") + " gelöscht.",
                nurDieser, ganze, abbrechen);
        abfrage.setTitle(begriff + " löschen");
        abfrage.setHeaderText(null);
        for (ButtonType typ : new ButtonType[] {nurDieser, ganze, abbrechen}) {
            ((Button) abfrage.getDialogPane().lookupButton(typ)).setDefaultButton(typ == abbrechen);
        }
        Button abbrechenKnopf = (Button) abfrage.getDialogPane().lookupButton(abbrechen);
        abfrage.setOnShown(event -> abbrechenKnopf.requestFocus());
        Optional<ButtonType> antwort = abfrage.showAndWait();
        if (antwort.isEmpty() || antwort.get() == abbrechen) {
            return Optional.empty();
        }
        return Optional.of(antwort.get() == nurDieser ? Umfang.NUR_DIESER : Umfang.SERIE);
    }
}
