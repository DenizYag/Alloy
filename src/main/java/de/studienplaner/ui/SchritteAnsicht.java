package de.studienplaner.ui;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.LifestyleService;
import de.studienplaner.service.Schritte;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Reiter „Schritte“ (Lifestyle › Sport): Schritte je Tag eintragen oder aus Apple Health übernehmen (export.zip oder export.xml aus „Alle
 * Gesundheitsdaten exportieren“; die Datei wird nur gelesen). Links Heute, Schnitt 7 und 30 Tage und die letzten 14 Tage als Balken.
 */
final class SchritteAnsicht extends BorderPane implements Verlassbar {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter KURZ = DateTimeFormatter.ofPattern("dd.MM.");

    private final LifestyleService dienst;
    private final Long profilId;
    private final Supplier<javafx.stage.Window> fenster;
    private final DatePicker datum = new DatePicker();
    private final TextField anzahl = new TextField();
    private final TableView<LifestyleService.SchritteZeile> tabelle = new TableView<>();
    private final VBox links = new VBox(12);
    private Formularbausteine.GrundKnopf speichern;
    private final Ablagefeld importKnopf;

    SchritteAnsicht(LifestyleService dienst, Long profilId, Supplier<javafx.stage.Window> fenster) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.fenster = fenster;
        setPadding(new Insets(15));
        importKnopf = new Ablagefeld("APPLE HEALTH", LifestyleImporte.APPLE_FORMATE, LifestyleImporte.APPLE_ENDUNGEN, this::importieren,
                dateien -> importieren(dateien.get(0)));
        javafx.scene.control.Tooltip.install(importKnopf, TooltipFabrik.neu(LifestyleImporte.APPLE_HILFE));
        Ablagefeld importieren = importKnopf;
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox kopf = new HBox(12, LebenBausteine.kopf("Schritte", null), luecke);
        kopf.setAlignment(Pos.TOP_LEFT);
        setTop(kopf);
        setCenter(links);
        setRight(LebenBausteine.rechtsMitAblage(importieren, rechts()));
        BorderPane.setMargin(getRight(), new Insets(0, 0, 0, 16));
        neuLaden();
    }

    private Node rechts() {
        KalenderFormular.datumFeldEinrichten(datum);
        HeuteDatum.einrichten(datum, dienst::heute);
        anzahl.setPromptText("z. B. 8000");
        anzahl.textProperty().addListener((o, a, n) -> pruefen());
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, anzahl::clear, null, "", null);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        TableColumn<LifestyleService.SchritteZeile, String> d = Formularbausteine.spalte("Datum", z -> TAG.format(z.datum()));
        TableColumn<LifestyleService.SchritteZeile, String> s = Formularbausteine.spalte("Schritte",
                z -> String.format(Locale.GERMAN, "%,d", z.schritte()));
        TableColumn<LifestyleService.SchritteZeile, String> q = Formularbausteine.spalte("Quelle",
                z -> LifestyleService.APPLE.equals(z.quelle()) ? "Apple Health" : "Von Hand");
        tabelle.getColumns().add(d);
        tabelle.getColumns().add(s);
        tabelle.getColumns().add(q);
        tabelle.getColumns().add(Formularbausteine.<LifestyleService.SchritteZeile>aktionsSpalte(this::bearbeiten, this::loeschen));
        Formularbausteine.spaltenBreiten(tabelle);
        Formularbausteine.rechts(s);
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.setPlaceholder(new Label(AnsichtText.NOCH_KEIN_TAG_EINGETRAGEN));
        VBox box = new VBox(8, Formularbausteine.abschnittskopf("Eintrag"), KalenderFormular.feld("Datum", datum),
                KalenderFormular.feld("Schritte", anzahl), knoepfe, tabelle);
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        box.setPrefWidth(LebenBausteine.RECHTS_BREITE);
        box.setMinWidth(LebenBausteine.RECHTS_BREITE);
        pruefen();
        return box;
    }

    private Optional<Integer> wert() {
        String t = anzahl.getText() == null ? "" : anzahl.getText().strip().replace(".", "").replace(" ", "");
        try {
            return t.isEmpty() ? Optional.empty() : Optional.of(Integer.parseInt(t));
        } catch (NumberFormatException keineZahl) {
            return Optional.empty();
        }
    }

    private void pruefen() {
        String fehler = anzahl.getText().isBlank() ? "Gib die Schritte an." : wert().isEmpty() ? "Das ist keine ganze Zahl."
                : Schritte.fehler(wert().get()).orElse(null);
        speichern.setFehler(fehler);
    }

    boolean speichern() {
        pruefen();
        if (speichern.fehler() != null) {
            FehlerKonzept.amFeld(anzahl, speichern.fehler(), speichern);
            return false;
        }
        try {
            dienst.schritteSpeichern(profilId, datum.getValue(), wert().orElseThrow());
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(anzahl, falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Schritte gespeichert.");
        anzahl.clear();
        datum.setValue(dienst.heute());
        neuLaden();
        return true;
    }

    private void bearbeiten(LifestyleService.SchritteZeile z) {
        datum.setValue(z.datum());
        anzahl.setText(String.valueOf(z.schritte()));
        anzahl.requestFocus();
    }

    private void loeschen(LifestyleService.SchritteZeile z) {
        if (Formularbausteine.loeschen(de.studienplaner.service.RueckfrageText.tagLoeschen("Schritte", TAG.format(z.datum())))) {
            dienst.schritteLoeschen(z.id());
            neuLaden();
        }
    }

    void importieren() {
        FileChooser wahl = new FileChooser();
        wahl.setTitle("Apple-Health-Export wählen");
        wahl.getExtensionFilters().add(new FileChooser.ExtensionFilter("Apple Health (export.zip, export.xml)", "*.zip", "*.xml"));
        File datei = wahl.showOpenDialog(fenster.get());
        if (datei != null) {
            importieren(datei);
        }
    }

    /** Übernimmt alles aus dem Apple-Health-Export (Schritte, Essen, Gewicht, Schlaf); die Datei wird nicht gespeichert. */
    void importieren(File datei) {
        LifestyleImporte.appleHealthStarten(dienst, profilId, datei, importKnopf, this::neuLaden);
    }

    static List<Schritte.Tag> lesen(File datei) throws IOException {
        return AppleHealthDatei.lesen(datei, Schritte::appleHealth);
    }

    boolean hatAenderungen() {
        return !anzahl.getText().isBlank();
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, anzahl::clear).weiter();
    }

    void neuLaden() {
        List<LifestyleService.SchritteZeile> zeilen = dienst.schritte(profilId);
        tabelle.setItems(FXCollections.observableArrayList(zeilen));
        List<Schritte.Tag> tage = dienst.schritteListe(profilId);
        LocalDate heute = dienst.heute();
        links.getChildren().clear();
        if (tage.isEmpty()) {
            links.getChildren().add(LebenBausteine.leer("Trag rechts deine Schritte ein oder übernimm sie aus Apple Health. Die Schritte fließen in"
                    + " deinen Kalorienbedarf (Gewicht › Körper) und in die Übersicht ein.", anzahl::requestFocus));
            return;
        }
        List<String[]> stat = new ArrayList<>();
        int heuteWert = tage.stream().filter(t -> t.datum().equals(heute)).mapToInt(Schritte.Tag::schritte).findFirst().orElse(0);
        stat.add(new String[] {"Heute", String.format(Locale.GERMAN, "%,d", heuteWert)});
        stat.add(new String[] {"Schnitt 7 Tage", String.format(Locale.GERMAN, "%,d", Schritte.schnitt(tage, heute, 7))});
        stat.add(new String[] {"Schnitt 30 Tage", String.format(Locale.GERMAN, "%,d", Schritte.schnitt(tage, heute, 30))});
        Map<String, Integer> balken = new LinkedHashMap<>();
        for (int i = 13; i >= 0; i--) {
            LocalDate d = heute.minusDays(i);
            balken.put(KURZ.format(d), tage.stream().filter(t -> t.datum().equals(d)).mapToInt(Schritte.Tag::schritte).findFirst().orElse(0));
        }
        javafx.scene.chart.BarChart<String, Number> chart = LebenBausteine.balken("Schritte", balken);
        JetztMarke.kategorie(chart, KURZ.format(heute));
        VBox.setVgrow(chart, Priority.ALWAYS);
        links.getChildren().addAll(LebenBausteine.statistik(stat), chart);
    }

    TextField anzahlFuerTest() {
        return anzahl;
    }

    TableView<LifestyleService.SchritteZeile> tabelleFuerTest() {
        return tabelle;
    }
}
