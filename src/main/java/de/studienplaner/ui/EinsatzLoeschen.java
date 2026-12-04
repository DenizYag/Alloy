package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.service.DialogFrage;
import de.studienplaner.service.JobService;
import de.studienplaner.service.RueckfrageText;
import de.studienplaner.service.JobService.Umfang;
import de.studienplaner.service.SerienBegriffe;
import de.studienplaner.service.Sprache;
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
     * @param serie  der Einsatz gehört zu einer Serie ("Nur diesen Einsatz" = Ausgefallen gilt auch bei Gehalt)
     * @return der Erfolgstext; null, wenn der Nutzer abgebrochen hat
     * @throws IllegalArgumentException wenn der Service ablehnt (die Seite zeigt den Text als FEHLER)
     */
    static String fragenUndLoeschen(JobService service, Long eintragId, LocalDate datum, String titel, boolean serie) {
        if (!serie) {
            if (!Formularbausteine.loeschen(RueckfrageText.einsatzLoeschen(titel, Datumsformat.datum(datum)))) {
                return null;
            }
            service.einsatzLoeschen(eintragId, datum, Umfang.SERIE);
            return Sprache.englisch() ? "Shift '" + titel + "' deleted." : "Einsatz '" + titel + "' gelöscht.";
        }
        Optional<Umfang> wahl = serieFragen(KalenderArt.ARBEIT, titel, datum);
        if (wahl.isEmpty()) {
            return null;
        }
        service.einsatzLoeschen(eintragId, datum, wahl.get());
        if (Sprache.englisch()) {
            return wahl.get() == Umfang.SERIE ? "Shift '" + titel + "' deleted with all repeats."
                    : "Shift '" + titel + "' on " + Datumsformat.datum(datum) + " is cancelled.";
        }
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
        ButtonType ganze = new ButtonType(Sprache.t("Ganze Serie", "Whole series"), ButtonBar.ButtonData.OTHER);
        ButtonType abbrechen = new ButtonType(Sprache.t("Abbrechen", "Cancel"),ButtonBar.ButtonData.CANCEL_CLOSE);
        DialogFrage frage = RueckfrageText.serieLoeschen(begriff, titel, Datumsformat.datum(datum), SerienBegriffe.nurDieser(art),
                SerienBegriffe.nurDieserLoeschen(art), SerienBegriffe.mehrzahl(art), art == KalenderArt.ARBEIT);
        Alert abfrage = new Alert(Alert.AlertType.CONFIRMATION, frage.text(), nurDieser, ganze, abbrechen);
        Formularbausteine.frageAufbauen(abfrage, frage); // Runde 13c: Frage als Titel, je Weg ein Punkt
        Formularbausteine.gefahr(abfrage, ganze);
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
