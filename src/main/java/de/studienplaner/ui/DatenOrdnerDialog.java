package de.studienplaner.ui;

import de.studienplaner.service.DatenExport;
import de.studienplaner.service.DatenOrdnerPruefung;
import de.studienplaner.service.DatenOrtDatei;
import de.studienplaner.service.DatenOrtText;
import de.studienplaner.service.DatenPfad;
import de.studienplaner.service.DatenSicherungText;
import de.studienplaner.service.DatenWiederherstellung;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.DirectoryChooser;
import javafx.scene.Node;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Die Dialoge zum Ändern von Datenordner und Sicherungsordner (Optionen, Reiter Allgemein, Ordner). Sie prüfen den gewählten Ordner
 * ({@link DatenOrdnerPruefung}), fragen beim Wechsel des Datenordners, ob die Datenbank KOPIERT werden soll (nie verschoben, nie gelöscht),
 * und merken den Wunsch in der Einstellungsdatei vor; der Wechsel selbst läuft beim nächsten Start ({@link de.studienplaner.service.DatenUmzug}),
 * "Gilt nach dem Neustart". Liegt im gewählten Ordner schon eine Datenbank, wird sie verwendet (Warnung mit der Zahl der Profile), nichts
 * wird überschrieben.
 */
final class DatenOrdnerDialog {

    /** Was die Dialoge wissen müssen: der Ort, den die App gerade benutzt, die Einstellungsdatei und der Standard-Datenordner. */
    record Angaben(DatenPfad.Ort ort, Path datei, Path standardDaten) {
    }

    private DatenOrdnerDialog() {
    }

    /** "Ändern" beim Datenordner: Ordner wählen, prüfen, Kopierfrage, vormerken. Fehler stehen als Blase am {@code knopf}. @return ob etwas vorgemerkt wurde */
    static boolean datenordnerAendern(Window fenster, Angaben a, Node knopf) {
        Path ziel = ordnerWaehlen(fenster, DatenOrtText.WAHL_DATENORDNER, a.ort().datenordner());
        return ziel != null && datenordnerVormerken(a, ziel, false, knopf);
    }

    /** "Auf Standard zurück" beim Datenordner. @return ob etwas vorgemerkt wurde */
    static boolean datenordnerStandard(Angaben a, Node knopf) {
        if (a.ort().datenordner().equals(a.standardDaten()) && !DatenOrtDatei.lesen(a.datei()).datenordnerNeu().vorhanden()) {
            Statusband.zeigen(MeldungBox.Typ.HINWEIS, DatenOrtText.SCHON_STANDARD);
            return false;
        }
        return datenordnerVormerken(a, a.standardDaten(), true, knopf);
    }

    private static boolean datenordnerVormerken(Angaben a, Path ziel, boolean standard, Node knopf) {
        DatenOrdnerPruefung.Befund befund = standard && !Files.exists(ziel)
                ? new DatenOrdnerPruefung.Befund(Optional.empty(), false, Optional.empty())
                : DatenOrdnerPruefung.pruefen(ziel, a.ort().datenordner());
        if (!befund.brauchbar()) {
            FehlerKonzept.amKnopf(befund.problem().orElse(""), knopf);
            return false;
        }
        String cloud = DatenOrdnerPruefung.cloudVerdacht(ziel) ? "\n\n" + DatenOrtText.CLOUD_HINWEIS : "";
        boolean kopieren = false;
        ButtonType abbrechen = new ButtonType(DatenOrtText.ABBRECHEN, ButtonBar.ButtonData.CANCEL_CLOSE);
        if (befund.datenbankVorhanden()) {
            ButtonType verwenden = new ButtonType(DatenOrtText.VERWENDEN, ButtonBar.ButtonData.OK_DONE);
            if (!frage(DatenOrtText.VERWENDEN_TITEL, DatenOrtText.schonEineDatenbank(befund.profile().orElse(null)) + cloud, verwenden,
                    abbrechen).filter(verwenden::equals).isPresent()) {
                return false;
            }
        } else if (Files.isRegularFile(a.ort().dbDatei())) {
            ButtonType kopierenKnopf = new ButtonType(DatenOrtText.KOPIEREN, ButtonBar.ButtonData.OK_DONE);
            ButtonType nichtKopieren = new ButtonType(DatenOrtText.NICHT_KOPIEREN, ButtonBar.ButtonData.NO);
            Optional<ButtonType> wahl = frage(DatenOrtText.KOPIEREN_TITEL, DatenOrtText.KOPIEREN_FRAGE + cloud, kopierenKnopf,
                    nichtKopieren, abbrechen);
            if (wahl.isEmpty() || wahl.get() == abbrechen) {
                return false;
            }
            kopieren = wahl.get() == kopierenKnopf;
        } else if (!cloud.isEmpty()) {
            ButtonType weiter = new ButtonType(DatenOrtText.AENDERN, ButtonBar.ButtonData.OK_DONE);
            if (!frage(DatenOrtText.DIALOG_TITEL_DATEN, cloud.strip(), weiter, abbrechen).filter(weiter::equals).isPresent()) {
                return false;
            }
        }
        if (!DatenOrtDatei.datenordnerVormerken(a.datei(), standard ? null : ziel, kopieren)) {
            FehlerKonzept.amKnopf(DatenOrtText.NICHT_BESCHREIBBAR, knopf);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, standard ? DatenOrtText.VORGEMERKT_STANDARD : DatenOrtText.vorgemerkt(ziel));
        return true;
    }

    /** "Ändern" beim Sicherungsordner. @return ob etwas vorgemerkt wurde */
    static boolean sicherungsordnerAendern(Window fenster, Angaben a, Node knopf) {
        Path ziel = ordnerWaehlen(fenster, DatenOrtText.WAHL_SICHERUNGSORDNER, a.ort().sicherungsordner());
        if (ziel == null) {
            return false;
        }
        DatenOrdnerPruefung.Befund befund = DatenOrdnerPruefung.pruefen(ziel, null);
        if (!befund.brauchbar()) {
            FehlerKonzept.amKnopf(befund.problem().orElse(""), knopf);
            return false;
        }
        if (ziel.toAbsolutePath().normalize().equals(a.ort().sicherungsordner())) {
            Statusband.zeigen(MeldungBox.Typ.HINWEIS, DatenOrtText.GLEICHER_ORDNER);
            return false;
        }
        ButtonType aendern = new ButtonType(DatenOrtText.AENDERN, ButtonBar.ButtonData.OK_DONE);
        ButtonType abbrechen = new ButtonType(DatenOrtText.ABBRECHEN, ButtonBar.ButtonData.CANCEL_CLOSE);
        String cloud = DatenOrdnerPruefung.cloudVerdacht(ziel) ? "\n\n" + DatenOrtText.CLOUD_HINWEIS : "";
        if (!frage(DatenOrtText.DIALOG_TITEL_SICHERUNG, DatenOrtText.SICHERUNG_FRAGE + "\n\n" + DatenOrtText.UNVERSCHLUESSELT_HINWEIS + cloud,
                aendern, abbrechen).filter(aendern::equals).isPresent()) {
            return false;
        }
        if (!DatenOrtDatei.sicherungsordnerVormerken(a.datei(), ziel)) {
            FehlerKonzept.amKnopf(DatenOrtText.NICHT_BESCHREIBBAR, knopf);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, DatenOrtText.vorgemerkt(ziel));
        return true;
    }

    /** "Auf Standard zurück" beim Sicherungsordner. @return ob etwas vorgemerkt wurde */
    static boolean sicherungsordnerStandard(Angaben a, Node knopf) {
        if (a.ort().sicherungStandard() && !DatenOrtDatei.lesen(a.datei()).sicherungsordnerNeu().vorhanden()) {
            Statusband.zeigen(MeldungBox.Typ.HINWEIS, DatenOrtText.SCHON_STANDARD);
            return false;
        }
        if (!DatenOrtDatei.sicherungsordnerVormerken(a.datei(), null)) {
            FehlerKonzept.amKnopf(DatenOrtText.NICHT_BESCHREIBBAR, knopf);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, DatenOrtText.VORGEMERKT_STANDARD);
        return true;
    }

    /**
     * "Aus Sicherung wiederherstellen": nur ein nachweislich vollständiger Export, Rückfrage, dann vorgemerkt. Der Tausch läuft beim nächsten Start
     * ({@link DatenWiederherstellung#ausfuehren}) und kopiert vorher die jetzige Datenbank; hier wird nichts geändert außer der Marke.
     *
     * @return ob etwas vorgemerkt wurde
     */
    static boolean ausSicherungWiederherstellen(Angaben a, DatenExport.Eintrag sicherung, Node knopf) {
        if (sicherung == null) {
            FehlerKonzept.amKnopf(DatenOrtText.ZUERST_WAEHLEN, knopf);
            return false;
        }
        Optional<DatenWiederherstellung.Angebot> angebot = DatenWiederherstellung.angebotFuer(a.ort(), sicherung.datei());
        if (angebot.isEmpty()) {
            FehlerKonzept.amKnopf(DatenOrtText.NICHT_VOLLSTAENDIG, knopf);
            return false;
        }
        if (!Formularbausteine.bestaetigen(DatenOrtText.WIEDERHERSTELLEN_FRAGE_TITEL, DatenOrtText.wiederherstellenFrage(sicherung.zeit()),
                DatenOrtText.WIEDERHERSTELLEN_JA)) {
            return false;
        }
        if (!DatenWiederherstellung.vormerken(a.ort(), angebot.get())) {
            FehlerKonzept.amKnopf(DatenSicherungText.VORMERKEN_FEHLER, knopf);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, DatenOrtText.WIEDERHERSTELLEN_VORGEMERKT);
        return true;
    }

    private static Path ordnerWaehlen(Window fenster, String titel, Path start) {
        DirectoryChooser wahl = new DirectoryChooser();
        wahl.setTitle(titel);
        if (start != null && Files.isDirectory(start)) {
            wahl.setInitialDirectory(start.toFile());
        }
        File ordner = wahl.showDialog(fenster);
        return ordner == null ? null : ordner.toPath();
    }

    private static Optional<ButtonType> frage(String titel, String text, ButtonType... knoepfe) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, text, knoepfe);
        Formularbausteine.frageAufbauen(alert, de.studienplaner.service.DialogFrage.kurz(titel, text)); // Runde 13c: der eine Aufbau
        return alert.showAndWait();
    }
}
