package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.FensterText;
import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.Umbuchungen;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Runde 9: die eigenen Konten mit ihrem IBAN-Teil (erste und letzte 4 Zeichen). Daran erkennt der Import Überweisungen zwischen eigenen Konten
 * (Umbuchung, zählt nirgends mit). Gespeichert werden nur die 8 Zeichen, nie die ganze IBAN ({@link Umbuchungen#teil}).
 */
final class KontenFenster {

    private final Stage fenster = new Stage();
    private final LebenService dienst;
    private final Long profilId;
    private final Runnable gespeichert;
    private final Map<String, TextField> felder = new LinkedHashMap<>();
    final TextField neuName = new TextField();
    final TextField neuIban = new TextField();
    private final Formularbausteine.GrundKnopf speichern;
    private String ausgang;

    private KontenFenster(LebenService dienst, Long profilId, Runnable gespeichert) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.gespeichert = gespeichert;
        Button knopf = new Button(FensterText.SPEICHERN);
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> speichern());
        speichern = new Formularbausteine.GrundKnopf(knopf);
    }

    static KontenFenster zeigen(Window besitzer, LebenService dienst, Long profilId, Runnable gespeichert) {
        KontenFenster f = new KontenFenster(dienst, profilId, gespeichert);
        f.aufbauen(besitzer);
        f.fenster.show();
        return f;
    }

    static KontenFenster fuerTest(LebenService dienst, Long profilId, Runnable gespeichert) {
        KontenFenster f = new KontenFenster(dienst, profilId, gespeichert);
        f.aufbauen(null);
        return f;
    }

    private void aufbauen(Window besitzer) {
        Map<String, String> teile = dienst.kontoIbanTeile(profilId);
        GridPane raster = new GridPane();
        raster.setHgap(8);
        raster.setVgap(8);
        raster.addRow(0, Formularbausteine.beschriftung(Sprache.t("Konto", "Account")), Formularbausteine.erklaertesLabel(Sprache.t("IBAN-Teil", "IBAN part"),
                Sprache.t("Erste und letzte 4 Zeichen der IBAN. Die App übernimmt sie aus deinen Kontoauszügen; mehr speichert sie nie.",
                        "First and last 4 characters of the IBAN. The app takes them from your bank statements; it never stores more.")));
        int z = 1;
        java.util.Set<String> namen = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        namen.addAll(dienst.konten(profilId));
        namen.addAll(teile.keySet());
        for (String konto : namen) {
            TextField f = ibanFeld(Umbuchungen.anzeige(teile.get(konto)));
            felder.put(konto, f);
            raster.addRow(z++, new Label(konto), f);
        }
        neuName.setPromptText(Sprache.t("Weiteres Konto, z. B. gemeinsames Konto", "Another account, e.g. joint account"));
        Formularbausteine.feldBreite(neuName, Formularbausteine.Feldbreite.LANG);
        Formularbausteine.feldBreite(neuIban, Formularbausteine.Feldbreite.MITTEL);
        neuName.textProperty().addListener((o, a, n) -> pruefen());
        raster.addRow(z, neuName, neuIban);
        neuIban.setPromptText(Sprache.t("Erste und letzte 4 Zeichen", "First and last 4 characters"));
        neuIban.textProperty().addListener((o, a, n) -> pruefen());
        Button abbrechen = new Button(FensterText.ABBRECHEN);
        abbrechen.setOnAction(e -> schliessenFragen());
        // Runde 10 (1.3): derselbe Abgleich wie beim ersten Öffnen; die Meldung nennt nur die Anzahl
        Button neuPruefen = new Button(AnsichtText.NEU_PRUEFEN);
        neuPruefen.setOnAction(e -> {
            int n = dienst.bestandAbgleichen(profilId);
            gespeichert.run();
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, n == 0 ? Sprache.t("Neu geprüft: keine weitere Umbuchung gefunden.", "Rechecked: no further transfers found.")
                    : Sprache.englisch() ? "Rechecked: " + n + (n == 1 ? " entry" : " entries") + " no longer count."
                    : "Neu geprüft: " + n + (n == 1 ? " Buchung zählt" : " Buchungen zählen") + " jetzt nicht mehr mit.");
        });
        neuPruefen.setTooltip(TooltipFabrik.neu(Sprache.t("Sucht in allen Buchungen nach Umbuchungen und Sparen, auch in alten ohne IBAN-Teil.",
                "Searches all entries for transfers and savings, including old ones without an IBAN part.")));
        HBox knoepfe = new HBox(8, speichern, abbrechen, neuPruefen);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        VBox inhalt = new VBox(12, Formularbausteine.ueberschrift(Sprache.t("Deine Konten", "Your accounts")),
                Formularbausteine.grauerText(Sprache.t("Geld zwischen diesen Konten ist eine Umbuchung und zählt nicht als Einnahme oder Ausgabe. "
                        + "Den IBAN-Teil übernimmt die App beim Import aus dem Kontoauszug.", "Money between these accounts is a transfer and does not count as income or expense. "
                        + "The app takes the IBAN part from the bank statement on import.")), raster, knoepfe);
        inhalt.setPadding(new Insets(16));
        inhalt.setPrefWidth(520);
        Scene szene = new Scene(new StackPane(inhalt, Sprechblase.installieren()));
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        fenster.setTitle(Sprache.t("Konten", "Accounts"));
        fenster.setResizable(false);
        fenster.setOnCloseRequest(e -> {
            e.consume();
            schliessenFragen();
        });
        if (besitzer != null) {
            fenster.initOwner(besitzer);
            fenster.initModality(Modality.WINDOW_MODAL);
        }
        ausgang = stand();
        pruefen();
    }

    private TextField ibanFeld(String wert) {
        TextField f = new TextField(wert == null ? "" : wert);
        f.setPromptText(Sprache.t("Kommt mit dem nächsten Kontoauszug", "Comes with the next bank statement")); // Runde 12: vorher „DE12…3456“, sah aus wie ein Wert
        Formularbausteine.feldBreite(f, Formularbausteine.Feldbreite.MITTEL); // Runde 10 (4.4)
        f.textProperty().addListener((o, a, n) -> pruefen());
        return f;
    }

    private void pruefen() {
        String fehler = null;
        for (TextField f : felder.values()) {
            fehler = fehler != null ? fehler : Umbuchungen.fehler(f.getText()).orElse(null);
        }
        if (fehler == null) {
            fehler = Umbuchungen.fehler(neuIban.getText()).orElse(null);
        }
        if (fehler == null && !neuIban.getText().isBlank() && neuName.getText().isBlank()) {
            fehler = Sprache.t("Gib dem weiteren Konto einen Namen.", "Give the additional account a name.");
        }
        speichern.setFehler(fehler);
    }

    private String stand() {
        StringBuilder b = new StringBuilder();
        felder.forEach((k, f) -> b.append(k).append('=').append(f.getText()).append('|'));
        return b + neuName.getText() + "=" + neuIban.getText();
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang);
    }

    boolean speichern() {
        String fehler = speichern.fehler();
        if (fehler != null) {
            FehlerKonzept.amKnopf(fehler, speichern);
            return false;
        }
        Map<String, String> alt = dienst.kontoIbanTeile(profilId);
        int umbuchungen = 0;
        for (Map.Entry<String, TextField> e : felder.entrySet()) {
            String neu = Umbuchungen.teil(e.getValue().getText()).orElse(null);
            if (!java.util.Objects.equals(neu, alt.get(e.getKey()))) {
                umbuchungen += dienst.kontoIbanSetzen(profilId, e.getKey(), e.getValue().getText());
            }
        }
        if (!neuName.getText().isBlank() && !neuIban.getText().isBlank()) {
            umbuchungen += dienst.kontoIbanSetzen(profilId, neuName.getText().strip(), neuIban.getText());
        }
        ausgang = stand();
        fenster.close();
        gespeichert.run();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, umbuchungen == 0 ? Sprache.t("Konten gespeichert.", "Accounts saved.")
                : Sprache.englisch() ? "Accounts saved. " + umbuchungen + (umbuchungen == 1 ? " entry is" : " entries are") + " now a transfer."
                : "Konten gespeichert. " + umbuchungen + (umbuchungen == 1 ? " Buchung ist" : " Buchungen sind") + " jetzt eine Umbuchung.");
        return true;
    }

    private void schliessenFragen() {
        if (FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, () -> ausgang = stand()).weiter()) {
            fenster.close();
        }
    }

    Stage fensterFuerTest() {
        return fenster;
    }

    TextField feldFuerTest(String konto) {
        return felder.get(konto);
    }
}
